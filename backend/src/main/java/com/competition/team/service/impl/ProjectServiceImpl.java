package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.CompetitionRules;
import com.competition.team.common.util.PageUtils;
import com.competition.team.common.util.ProjectRiskCalculator;
import com.competition.team.dto.request.*;
import com.competition.team.dto.response.ProjectDetailResponse;
import com.competition.team.dto.response.ProjectResponse;
import com.competition.team.dto.response.ProjectRiskView;
import com.competition.team.dto.response.TaskView;
import com.competition.team.entity.Competition;
import com.competition.team.entity.Milestone;
import com.competition.team.entity.Project;
import com.competition.team.entity.Task;
import com.competition.team.entity.Team;
import com.competition.team.entity.TeamMember;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.MilestoneStatus;
import com.competition.team.entity.enums.ProjectStatus;
import com.competition.team.entity.enums.TaskStatus;
import com.competition.team.entity.enums.TeamType;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.MilestoneRepository;
import com.competition.team.repository.ProjectRepository;
import com.competition.team.repository.TaskRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.ProjectService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private final ProjectRepository projectRepository;
    private final MilestoneRepository milestoneRepository;
    private final TaskRepository taskRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final CompetitionRepository competitionRepository;

    @Override
    @Transactional
    public ProjectResponse create(Long userId, CreateProjectRequest request) {
        User creator = userRepository.findById(userId);
        if (creator == null
                || (creator.getRole() != UserRole.STUDENT && creator.getRole() != UserRole.LEADER)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅学生可创建项目");
        }
        TeamType type;
        try {
            type = TeamType.valueOf(request.type());
        } catch (IllegalArgumentException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "项目类型不合法");
        }
        if (request.teamId() != null) {
            Team team = teamRepository.findById(request.teamId());
            if (team == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "关联团队不存在");
            }
            if (!team.getLeaderId().equals(userId)) {
                throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可为团队创建项目");
            }
        }
        Long competitionId = request.competitionId();
        if (request.teamId() != null) {
            Team team = teamRepository.findById(request.teamId());
            if (team.getCompetitionId() != null) {
                if (competitionId != null && !competitionId.equals(team.getCompetitionId())) {
                    throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联竞赛与团队所属竞赛不一致");
                }
                competitionId = team.getCompetitionId();
            }
        }
        if (competitionId == null && type == TeamType.COMPETITION) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "竞赛类项目必须关联竞赛");
        }
        if (competitionId != null) {
            Competition competition = competitionRepository.findById(competitionId);
            if (competition == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "关联竞赛不存在");
            }
            CompetitionRules.requirePublished(competition);
        }
        Project project = new Project();
        project.setName(request.name());
        project.setType(type);
        project.setCompetitionId(competitionId);
        project.setDescription(request.description());
        project.setStartDate(request.startDate());
        project.setEndDate(request.endDate());
        project.setStatus(ProjectStatus.PLANNING);
        project.setCreatorId(userId);
        project.setTeamId(request.teamId());
        projectRepository.insert(project);

        if (request.teamId() != null) {
            Team team = teamRepository.findById(request.teamId());
            if (team.getProjectId() == null) {
                teamRepository.updateProjectId(team.getId(), project.getId());
            }
        }
        return toResponse(projectRepository.findById(project.getId()));
    }

    @Override
    public PageResult<ProjectResponse> page(String keyword, String status, Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = projectRepository.count(keyword, status);
        List<ProjectResponse> list = projectRepository.page(keyword, status, PageUtils.offset(num, size), size)
                .stream().map(this::toResponse).toList();
        return PageResult.of(total, num, size, list);
    }

    @Override
    public PageResult<ProjectResponse> pageForMember(Long userId, String keyword, String status,
                                                     Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = projectRepository.countForMember(userId, keyword, status);
        List<ProjectResponse> list = projectRepository.pageForMember(userId, keyword, status,
                        PageUtils.offset(num, size), size)
                .stream().map(this::toResponse).toList();
        return PageResult.of(total, num, size, list);
    }

    @Override
    public List<ProjectResponse> listGuidedByTeacher(Long teacherId) {
        return projectRepository.findByTeacherId(teacherId).stream().map(this::toResponse).toList();
    }

    @Override
    public ProjectDetailResponse detail(Long projectId) {
        Project project = requireProject(projectId);
        List<Milestone> milestones = milestoneRepository.findByProjectId(projectId);
        List<TaskView> tasks = taskRepository.findByProjectId(projectId, null, null);
        ProjectResponse response = toResponse(project, tasks, milestones);
        return new ProjectDetailResponse(response, milestones, tasks);
    }

    @Override
    public ProjectRiskView risk(Long projectId) {
        Project project = requireProject(projectId);
        return ProjectRiskCalculator.evaluate(project,
                taskRepository.findByProjectId(projectId, null, null),
                milestoneRepository.findByProjectId(projectId));
    }

    @Override
    public ProjectResponse update(Long userId, Long projectId, UpdateProjectRequest request) {
        Project project = requireProject(projectId);
        requireOwner(project, userId);
        if (request.name() != null) {
            project.setName(request.name());
        }
        if (request.description() != null) {
            project.setDescription(request.description());
        }
        if (request.startDate() != null) {
            project.setStartDate(request.startDate());
        }
        if (request.endDate() != null) {
            project.setEndDate(request.endDate());
        }
        if (request.status() != null) {
            project.setStatus(ProjectStatus.valueOf(request.status()));
        }
        projectRepository.update(project);
        return toResponse(projectRepository.findById(projectId));
    }

    @Override
    @Transactional
    public void delete(Long userId, Long projectId) {
        Project project = requireProject(projectId);
        requireOwner(project, userId);
        taskRepository.deleteByProjectId(projectId);
        milestoneRepository.deleteByProjectId(projectId);
        projectRepository.deleteById(projectId);
    }

    @Override
    public Milestone createMilestone(Long userId, Long projectId, CreateMilestoneRequest request) {
        Project project = requireProject(projectId);
        requireParticipant(project, userId);
        Milestone milestone = new Milestone();
        milestone.setProjectId(projectId);
        milestone.setName(request.name());
        milestone.setDescription(request.description());
        milestone.setDeadline(request.deadline());
        milestone.setStatus(MilestoneStatus.PENDING);
        milestone.setOrderNum(request.orderNum() == null ? 0 : request.orderNum());
        milestoneRepository.insert(milestone);
        return milestone;
    }

    @Override
    public List<Milestone> listMilestones(Long projectId) {
        requireProject(projectId);
        return milestoneRepository.findByProjectId(projectId);
    }

    @Override
    public Milestone updateMilestone(Long userId, Long milestoneId, UpdateMilestoneRequest request) {
        Milestone milestone = requireMilestone(milestoneId);
        Project project = requireProject(milestone.getProjectId());
        requireOwner(project, userId);
        if (request.name() != null) {
            milestone.setName(request.name());
        }
        if (request.description() != null) {
            milestone.setDescription(request.description());
        }
        if (request.deadline() != null) {
            milestone.setDeadline(request.deadline());
        }
        if (request.status() != null) {
            milestone.setStatus(MilestoneStatus.valueOf(request.status()));
        }
        if (request.orderNum() != null) {
            milestone.setOrderNum(request.orderNum());
        }
        milestoneRepository.update(milestone);
        return milestoneRepository.findById(milestoneId);
    }

    @Override
    @Transactional
    public void deleteMilestone(Long userId, Long milestoneId) {
        Milestone milestone = requireMilestone(milestoneId);
        Project project = requireProject(milestone.getProjectId());
        requireOwner(project, userId);
        taskRepository.clearMilestone(milestoneId);
        milestoneRepository.deleteById(milestoneId);
    }

    @Override
    public TaskView createTask(Long userId, Long projectId, CreateTaskRequest request) {
        Project project = requireProject(projectId);
        requireParticipant(project, userId);
        if (request.milestoneId() != null) {
            Milestone milestone = milestoneRepository.findById(request.milestoneId());
            if (milestone == null || !milestone.getProjectId().equals(projectId)) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联里程碑不属于该项目");
            }
        }
        if (request.assigneeId() != null && userRepository.findById(request.assigneeId()) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "任务负责人不存在");
        }
        validateDependency(projectId, null, request.dependOnId());
        Task task = new Task();
        task.setProjectId(projectId);
        task.setMilestoneId(request.milestoneId());
        task.setAssigneeId(request.assigneeId());
        task.setDependOnId(request.dependOnId());
        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setPriority(request.priority() == null ? 2 : request.priority());
        task.setDeadline(request.deadline());
        task.setStatus(TaskStatus.TODO);
        taskRepository.insert(task);
        return taskRepository.findViewById(task.getId());
    }

    @Override
    public List<TaskView> listTasks(Long projectId, Long assigneeId, String status) {
        requireProject(projectId);
        return taskRepository.findByProjectId(projectId, assigneeId, status);
    }

    @Override
    public List<TaskView> listMyTasks(Long userId, String status) {
        return taskRepository.findMine(userId, status);
    }

    @Override
    public TaskView updateTask(Long userId, Long taskId, UpdateTaskRequest request) {
        Task task = requireTask(taskId);
        Project project = requireProject(task.getProjectId());
        requireOwner(project, userId);
        if (request.milestoneId() != null) {
            Milestone milestone = milestoneRepository.findById(request.milestoneId());
            if (milestone == null || !milestone.getProjectId().equals(task.getProjectId())) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联里程碑不属于该项目");
            }
            task.setMilestoneId(request.milestoneId());
        }
        if (request.title() != null) {
            task.setTitle(request.title());
        }
        if (request.description() != null) {
            task.setDescription(request.description());
        }
        if (request.outcome() != null) {
            task.setOutcome(request.outcome());
        }
        if (request.priority() != null) {
            task.setPriority(request.priority());
        }
        if (request.deadline() != null) {
            task.setDeadline(request.deadline());
        }
        taskRepository.update(task);
        validateDependency(task.getProjectId(), taskId, request.dependOnId());
        taskRepository.updateDependency(taskId, request.dependOnId());
        if ("IN_PROGRESS".equals(request.status())) {
            taskRepository.markInProgress(taskId);
        } else if ("DONE".equals(request.status())) {
            ensureDependencyDone(taskRepository.findById(taskId));
            if (request.outcome() != null) {
                taskRepository.completeWithOutcome(taskId, request.outcome());
            } else {
                taskRepository.markDone(taskId);
            }
        }
        return taskRepository.findViewById(taskId);
    }

    @Override
    public TaskView claimTask(Long userId, Long taskId) {
        Task task = requireTask(taskId);
        Project project = requireProject(task.getProjectId());
        if (task.getAssigneeId() != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该任务已被认领");
        }
        requireParticipant(project, userId);
        if (taskRepository.claim(taskId, userId) == 0) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该任务已被认领");
        }
        return taskRepository.findViewById(taskId);
    }

    @Override
    public TaskView assignTask(Long userId, Long taskId, Long assigneeId) {
        Task task = requireTask(taskId);
        Project project = requireProject(task.getProjectId());
        requireOwner(project, userId);
        if (userRepository.findById(assigneeId) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "任务负责人不存在");
        }
        taskRepository.assign(taskId, assigneeId);
        return taskRepository.findViewById(taskId);
    }

    @Override
    public TaskView completeTask(Long userId, Long taskId, String outcome) {
        Task task = requireTask(taskId);
        Project project = requireProject(task.getProjectId());
        boolean isAssignee = userId.equals(task.getAssigneeId());
        boolean isOwner = project.getCreatorId().equals(userId);
        if (!isAssignee && !isOwner) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅任务负责人或项目创建者可完成任务");
        }
        ensureDependencyDone(task);
        if (outcome != null && !outcome.isBlank()) {
            taskRepository.completeWithOutcome(taskId, outcome);
        } else {
            taskRepository.markDone(taskId);
        }
        return taskRepository.findViewById(taskId);
    }

    private ProjectResponse toResponse(Project project) {
        List<Milestone> milestones = milestoneRepository.findByProjectId(project.getId());
        List<TaskView> tasks = taskRepository.findByProjectId(project.getId(), null, null);
        return toResponse(project, tasks, milestones);
    }

    private ProjectResponse toResponse(Project project, List<TaskView> tasks, List<Milestone> milestones) {
        String teamName = null;
        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            teamName = team == null ? null : team.getName();
        }
        String competitionName = null;
        if (project.getCompetitionId() != null) {
            Competition competition = competitionRepository.findById(project.getCompetitionId());
            competitionName = competition == null ? null : competition.getName();
        }
        return ProjectResponse.from(project, teamName, competitionName)
                .withRisk(ProjectRiskCalculator.evaluate(project, tasks, milestones));
    }

    private Project requireProject(Long projectId) {
        Project project = projectRepository.findById(projectId);
        if (project == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "项目不存在");
        }
        return project;
    }

    private Milestone requireMilestone(Long milestoneId) {
        Milestone milestone = milestoneRepository.findById(milestoneId);
        if (milestone == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "里程碑不存在");
        }
        return milestone;
    }

    private Task requireTask(Long taskId) {
        Task task = taskRepository.findById(taskId);
        if (task == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "任务不存在");
        }
        return task;
    }

    private void requireOwner(Project project, Long userId) {
        if (!project.getCreatorId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅项目创建者可执行该操作");
        }
    }

    /**
     * 校验任务依赖:前置任务须属于同一项目且不能形成循环。
     *
     * @param taskId 当前任务 id(新建任务时为 null)
     */
    private void validateDependency(Long projectId, Long taskId, Long dependOnId) {
        if (dependOnId == null) {
            return;
        }
        if (dependOnId.equals(taskId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "任务不能依赖自身");
        }
        Task predecessor = requireTask(dependOnId);
        if (!predecessor.getProjectId().equals(projectId)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "前置任务不属于该项目");
        }
        Long cursor = predecessor.getDependOnId();
        int guard = 0;
        while (cursor != null && guard++ < 200) {
            if (cursor.equals(taskId)) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "任务依赖存在循环,请调整前置任务");
            }
            Task next = taskRepository.findById(cursor);
            if (next == null) {
                break;
            }
            cursor = next.getDependOnId();
        }
    }

    /** 前置任务未完成时不允许完成当前任务 */
    private void ensureDependencyDone(Task task) {
        if (task == null || task.getDependOnId() == null) {
            return;
        }
        Task predecessor = taskRepository.findById(task.getDependOnId());
        if (predecessor != null && predecessor.getStatus() != TaskStatus.DONE) {
            throw BusinessException.of(ErrorCode.CONFLICT,
                    "请先完成前置任务「" + predecessor.getTitle() + "」");
        }
    }

    /** 创建里程碑/任务/认领任务:项目创建者或关联团队成员 */
    private void requireParticipant(Project project, Long userId) {        if (project.getCreatorId().equals(userId)) {
            return;
        }
        if (project.getTeamId() != null) {
            TeamMember member = teamMemberRepository.findByTeamAndUser(project.getTeamId(), userId);
            if (member != null) {
                return;
            }
        }
        throw BusinessException.of(ErrorCode.FORBIDDEN, "仅项目创建者或团队成员可执行该操作");
    }
}
