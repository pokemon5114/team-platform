package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.FileStorage;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.AchievementContributorRequest;
import com.competition.team.dto.request.CreateAchievementRequest;
import com.competition.team.dto.response.AchievementContributorView;
import com.competition.team.dto.response.AchievementView;
import com.competition.team.entity.Achievement;
import com.competition.team.entity.AchievementContributor;
import com.competition.team.entity.Competition;
import com.competition.team.entity.Milestone;
import com.competition.team.entity.Project;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.AchievementStatus;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.AchievementRepository;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.MilestoneRepository;
import com.competition.team.repository.ProjectRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.AchievementService;
import com.competition.team.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.io.Resource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AchievementServiceImpl implements AchievementService {

    private final AchievementRepository achievementRepository;
    private final ProjectRepository projectRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final CompetitionRepository competitionRepository;
    private final MilestoneRepository milestoneRepository;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final FileStorage fileStorage;

    @Override
    @Transactional
    public AchievementView create(Long userId, CreateAchievementRequest request) {
        User uploader = userRepository.findById(userId);
        if (uploader == null || uploader.getRole() == UserRole.ADMIN) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "管理员仅可查看成果,不能上传成果");
        }
        Achievement achievement = new Achievement();
        achievement.setUploaderId(userId);
        achievement.setName(request.name());
        achievement.setCategory(request.category() == null ? "DOCUMENT" : request.category());
        achievement.setDescription(request.description());
        achievement.setDownloadCount(0);
        achievement.setStatus(AchievementStatus.PENDING);
        // 示例模板:由指导教师上传,供其指导的团队参考,无需审核
        boolean template = "TEMPLATE".equals(achievement.getCategory());
        if (template) {
            if (uploader.getRole() != UserRole.TEACHER) {
                throw BusinessException.of(ErrorCode.FORBIDDEN, "仅指导教师可上传示例模板");
            }
            achievement.setStatus(AchievementStatus.APPROVED);
        }
        if (!template && request.projectId() != null) {
            Project project = projectRepository.findById(request.projectId());
            if (project == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "关联项目不存在");
            }
            requireParticipant(userId, project);
            achievement.setProjectId(project.getId());
            achievement.setTeamId(project.getTeamId());
        }
        if (!template) {
            applyCompetitionAndMilestone(achievement, request);
            applyAward(achievement, request);
        }
        achievementRepository.insert(achievement);

        if (!template && request.contributors() != null && !request.contributors().isEmpty()) {
            saveContributors(achievement, request.contributors());
        }
        if (achievement.getProjectId() != null) {
            Project project = projectRepository.findById(achievement.getProjectId());
            notificationService.send(project.getCreatorId(), NotificationType.ACHIEVEMENT,
                    "项目新增成果", "项目「" + project.getName() + "」新增成果「" + achievement.getName() + "」");
        }
        return enrich(achievementRepository.findById(achievement.getId()));
    }

    @Override
    @Transactional
    public AchievementView uploadFile(Long userId, Long achievementId, MultipartFile file) {
        AchievementView existing = requireAchievement(achievementId);
        requireOwner(userId, existing);
        String stored = fileStorage.store(file);
        // 替换旧附件时清理磁盘文件
        if (existing.getFilePath() != null) {
            fileStorage.delete(existing.getFilePath());
        }
        Achievement update = new Achievement();
        update.setId(achievementId);
        update.setFileName(file.getOriginalFilename());
        update.setFilePath(stored);
        update.setFileSize(file.getSize());
        achievementRepository.updateFile(update);
        return achievementRepository.findById(achievementId);
    }

    @Override
    @Transactional
    public AchievementView uploadFile(Long userId, Long achievementId, String fileName, byte[] content) {
        AchievementView existing = requireAchievement(achievementId);
        requireOwner(userId, existing);
        String stored = fileStorage.store(content, fileName);
        if (existing.getFilePath() != null) {
            fileStorage.delete(existing.getFilePath());
        }
        Achievement update = new Achievement();
        update.setId(achievementId);
        update.setFileName(fileName);
        update.setFilePath(stored);
        update.setFileSize((long) content.length);
        achievementRepository.updateFile(update);
        return achievementRepository.findById(achievementId);
    }

    @Override
    public PageResult<AchievementView> page(Long projectId, AchievementStatus status, Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        if (projectId != null) {
            List<AchievementView> list = achievementRepository.findByProjectId(projectId).stream()
                    .filter(item -> status == null || item.getStatus() == status)
                    .toList();
            return PageResult.of(list.size(), num, size, enrich(list));
        }
        List<AchievementView> list = achievementRepository.page(status, PageUtils.offset(num, size), size);
        return PageResult.of(achievementRepository.count(status), num, size, enrich(list));
    }

    @Override
    public PageResult<AchievementView> pageForMember(Long userId, Long projectId, AchievementStatus status,
                                                     Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = achievementRepository.countForMember(userId, projectId, status);
        List<AchievementView> list = achievementRepository.pageForMember(userId, projectId, status,
                PageUtils.offset(num, size), size);
        return PageResult.of(total, num, size, enrich(list));
    }

    @Override
    public PageResult<AchievementView> pageForTeacher(Long teacherId, Long projectId, AchievementStatus status,
                                                      Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        List<AchievementView> all = achievementRepository.findByTeacherId(teacherId).stream()
                .filter(item -> projectId == null || projectId.equals(item.getProjectId()))
                .filter(item -> status == null || item.getStatus() == status)
                .toList();
        int offset = PageUtils.offset(num, size);
        List<AchievementView> list = all.stream().skip(offset).limit(size).toList();
        return PageResult.of(all.size(), num, size, enrich(list));
    }

    @Override
    @Transactional
    public AchievementView review(Long reviewerId, Long achievementId, boolean approved, String note) {
        AchievementView achievement = requireAchievement(achievementId);
        User reviewer = userRepository.findById(reviewerId);
        if (reviewer == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "审核人不存在");
        }
        if (achievement.getStatus() != null && achievement.getStatus() != AchievementStatus.PENDING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该成果已审核,无需重复处理");
        }
        if (reviewer.getRole() == UserRole.TEACHER) {
            if (achievement.getTeamId() == null) {
                throw BusinessException.of(ErrorCode.FORBIDDEN, "该成果未关联团队,无法审核");
            }
            Team team = teamRepository.findById(achievement.getTeamId());
            if (team == null || !reviewerId.equals(team.getTeacherId())) {
                throw BusinessException.of(ErrorCode.FORBIDDEN, "仅可审核自己指导团队的成果");
            }
        } else if (!isAchievementLeader(reviewerId, achievement)) {
            // 管理员仅可查看成果状态,不参与审核
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅成果所属团队负责人或指导教师可审核成果");
        }
        AchievementStatus status = approved ? AchievementStatus.APPROVED : AchievementStatus.REJECTED;
        achievementRepository.review(achievementId, status, note, reviewerId);
        notificationService.send(achievement.getUploaderId(), NotificationType.ACHIEVEMENT,
                approved ? "成果审核通过" : "成果被驳回",
                "成果「" + achievement.getName() + "」" + (approved ? "已通过审核" : "被驳回")
                        + (note == null || note.isBlank() ? "" : ":" + note));
        return enrich(achievementRepository.findById(achievementId));
    }

    @Override
    public PageResult<AchievementView> mine(Long userId, Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        List<AchievementView> list = achievementRepository.findByUploaderId(userId);
        return PageResult.of(list.size(), num, size, enrich(list));
    }

    @Override
    public AchievementView detail(Long achievementId) {
        return enrich(requireAchievement(achievementId));
    }

    @Override
    public Resource download(Long achievementId) {
        AchievementView achievement = requireAchievement(achievementId);
        if (achievement.getFilePath() == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "该成果未上传附件");
        }
        achievementRepository.increaseDownload(achievementId);
        return fileStorage.load(achievement.getFilePath());
    }

    @Override
    @Transactional
    public void delete(Long userId, Long achievementId) {
        AchievementView achievement = requireAchievement(achievementId);
        requireOwner(userId, achievement);
        fileStorage.delete(achievement.getFilePath());
        achievementRepository.deleteContributors(achievementId);
        achievementRepository.deleteById(achievementId);
    }

    private AchievementView requireAchievement(Long achievementId) {
        AchievementView achievement = achievementRepository.findById(achievementId);
        if (achievement == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "成果不存在");
        }
        return achievement;
    }

    /** 校验并写入成果的竞赛与里程碑关联 */
    private void applyCompetitionAndMilestone(Achievement achievement, CreateAchievementRequest request) {
        Long competitionId = request.competitionId();
        if (achievement.getProjectId() != null) {
            Project project = projectRepository.findById(achievement.getProjectId());
            if (competitionId == null) {
                competitionId = project.getCompetitionId();
            } else if (project.getCompetitionId() != null && !project.getCompetitionId().equals(competitionId)) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联竞赛与项目所属竞赛不一致");
            }
        }
        if (competitionId != null) {
            Competition competition = competitionRepository.findById(competitionId);
            if (competition == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "关联竞赛不存在");
            }
            achievement.setCompetitionId(competitionId);
        }
        if (request.milestoneId() != null) {
            if (achievement.getProjectId() == null) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联里程碑前需先选择项目");
            }
            Milestone milestone = milestoneRepository.findById(request.milestoneId());
            if (milestone == null || !milestone.getProjectId().equals(achievement.getProjectId())) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联里程碑不属于该项目");
            }
            achievement.setMilestoneId(milestone.getId());
        }
    }

    /** 获奖信息仅对「获奖证明」分类生效 */
    private void applyAward(Achievement achievement, CreateAchievementRequest request) {
        if (!"AWARD".equals(achievement.getCategory())) {
            return;
        }
        achievement.setAwardLevel(trimToNull(request.awardLevel()));
        achievement.setAwardName(trimToNull(request.awardName()));
        achievement.setCertificateNo(trimToNull(request.certificateNo()));
        achievement.setAwardDate(request.awardDate());
    }

    /** 保存成果贡献人,贡献人须为项目创建者或团队成员 */
    private void saveContributors(Achievement achievement, List<AchievementContributorRequest> requests) {
        if (achievement.getProjectId() == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "登记贡献人前需先选择关联项目");
        }
        Project project = projectRepository.findById(achievement.getProjectId());
        if (project == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "关联项目不存在");
        }
        Map<Long, String> merged = new LinkedHashMap<>();
        for (AchievementContributorRequest item : requests) {
            if (item == null || item.userId() == null) {
                continue;
            }
            requireContributor(item.userId(), project);
            merged.putIfAbsent(item.userId(), trimToNull(item.contribution()));
        }
        for (Map.Entry<Long, String> entry : merged.entrySet()) {
            AchievementContributor contributor = new AchievementContributor();
            contributor.setAchievementId(achievement.getId());
            contributor.setUserId(entry.getKey());
            contributor.setContribution(entry.getValue());
            achievementRepository.insertContributor(contributor);
        }
    }

    private void requireContributor(Long userId, Project project) {
        if (project.getCreatorId().equals(userId)) {
            return;
        }
        if (project.getTeamId() != null
                && teamMemberRepository.findByTeamAndUser(project.getTeamId(), userId) != null) {
            return;
        }
        throw BusinessException.of(ErrorCode.PARAM_ERROR, "贡献人必须是项目创建者或团队成员");
    }

    private AchievementView enrich(AchievementView view) {
        if (view == null) {
            return null;
        }
        view.setContributors(achievementRepository.findContributors(view.getId()));
        return view;
    }

    private List<AchievementView> enrich(List<AchievementView> list) {
        if (list == null || list.isEmpty()) {
            return list;
        }
        List<Long> ids = list.stream().map(AchievementView::getId).toList();
        Map<Long, List<AchievementContributorView>> grouped = achievementRepository.findContributorsByIds(ids)
                .stream().collect(Collectors.groupingBy(AchievementContributorView::getAchievementId));
        list.forEach(view -> view.setContributors(grouped.getOrDefault(view.getId(), List.of())));
        return list;
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }

    /** 成果所属团队的负责人或项目创建者 */
    private boolean isAchievementLeader(Long userId, AchievementView achievement) {
        if (achievement.getTeamId() != null) {
            Team team = teamRepository.findById(achievement.getTeamId());
            if (team != null && userId.equals(team.getLeaderId())) {
                return true;
            }
        }
        if (achievement.getProjectId() != null) {
            Project project = projectRepository.findById(achievement.getProjectId());
            if (project != null && userId.equals(project.getCreatorId())) {
                return true;
            }
        }
        return false;
    }

    /** 上传者、项目创建者、团队负责人与指导团队的教师可维护成果;管理员仅查看 */
    private void requireOwner(Long userId, AchievementView achievement) {
        if (achievement.getUploaderId().equals(userId)) {
            return;
        }
        User user = userRepository.findById(userId);
        if (user != null && user.getRole() == UserRole.ADMIN) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "管理员仅可查看成果,不能删除");
        }
        if (user != null && user.getRole() == UserRole.TEACHER && achievement.getTeamId() != null) {
            Team guidedTeam = teamRepository.findById(achievement.getTeamId());
            if (guidedTeam != null && userId.equals(guidedTeam.getTeacherId())) {
                return;
            }
        }
        if (achievement.getProjectId() != null) {
            Project project = projectRepository.findById(achievement.getProjectId());
            if (project != null && project.getCreatorId().equals(userId)) {
                return;
            }
        }
        if (achievement.getTeamId() != null) {
            Team team = teamRepository.findById(achievement.getTeamId());
            if (team != null && team.getLeaderId().equals(userId)) {
                return;
            }
            if (teamMemberRepository.findByTeamAndUser(achievement.getTeamId(), userId) != null) {
                return;
            }
        }
        throw BusinessException.of(ErrorCode.FORBIDDEN, "仅成果上传者、项目成员或指导教师可维护该成果");
    }

    /** 仅项目相关人员可向项目提交成果 */
    private void requireParticipant(Long userId, Project project) {
        if (project.getCreatorId().equals(userId) || isTeacherOrAdmin(userId)) {
            return;
        }
        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            if (team != null && (team.getLeaderId().equals(userId)
                    || teamMemberRepository.findByTeamAndUser(project.getTeamId(), userId) != null)) {
                return;
            }
        }
        throw BusinessException.of(ErrorCode.FORBIDDEN, "仅项目创建者、团队成员或指导教师可提交成果");
    }

    private boolean isTeacherOrAdmin(Long userId) {
        User user = userRepository.findById(userId);
        return user != null && (user.getRole() == UserRole.TEACHER || user.getRole() == UserRole.ADMIN);
    }
}
