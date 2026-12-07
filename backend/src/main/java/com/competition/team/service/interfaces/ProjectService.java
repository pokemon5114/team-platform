package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.*;
import com.competition.team.dto.response.ProjectDetailResponse;
import com.competition.team.dto.response.ProjectResponse;
import com.competition.team.dto.response.ProjectRiskView;
import com.competition.team.dto.response.TaskView;
import com.competition.team.entity.Milestone;

import java.util.List;

/**
 * 项目服务(含里程碑与任务)
 */
public interface ProjectService {

    ProjectResponse create(Long userId, CreateProjectRequest request);

    PageResult<ProjectResponse> page(String keyword, String status, Integer pageNum, Integer pageSize);

    /** 学生视角:仅返回本人加入团队或本人创建的项目 */
    PageResult<ProjectResponse> pageForMember(Long userId, String keyword, String status,
                                              Integer pageNum, Integer pageSize);

    /** 教师视角:仅返回所绑定团队的项目 */
    List<ProjectResponse> listGuidedByTeacher(Long teacherId);

    ProjectDetailResponse detail(Long projectId);

    /** 项目风险预警:按任务与里程碑进度实时计算 */
    ProjectRiskView risk(Long projectId);

    ProjectResponse update(Long userId, Long projectId, UpdateProjectRequest request);

    void delete(Long userId, Long projectId);

    Milestone createMilestone(Long userId, Long projectId, CreateMilestoneRequest request);

    List<Milestone> listMilestones(Long projectId);

    Milestone updateMilestone(Long userId, Long milestoneId, UpdateMilestoneRequest request);

    void deleteMilestone(Long userId, Long milestoneId);

    TaskView createTask(Long userId, Long projectId, CreateTaskRequest request);

    List<TaskView> listTasks(Long projectId, Long assigneeId, String status);

    /** 我的待办:分配给我自己的任务(跨项目) */
    List<TaskView> listMyTasks(Long userId, String status);

    TaskView updateTask(Long userId, Long taskId, UpdateTaskRequest request);

    TaskView assignTask(Long userId, Long taskId, Long assigneeId);

    /** 认领未分配的任务 */
    TaskView claimTask(Long userId, Long taskId);

    TaskView completeTask(Long userId, Long taskId, String outcome);
}
