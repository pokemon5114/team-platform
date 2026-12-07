package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.CreateFeedbackRequest;
import com.competition.team.dto.response.FeedbackView;
import com.competition.team.dto.response.TeacherWorkload;
import com.competition.team.entity.Project;
import com.competition.team.entity.Team;
import com.competition.team.entity.TeacherFeedback;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.repository.AchievementRepository;
import com.competition.team.repository.ProjectRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.TeacherFeedbackRepository;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.FeedbackService;
import com.competition.team.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class FeedbackServiceImpl implements FeedbackService {

    private final TeacherFeedbackRepository feedbackRepository;
    private final ProjectRepository projectRepository;
    private final TeamRepository teamRepository;
    private final AchievementRepository achievementRepository;
    private final NotificationService notificationService;
    private final RoleGuard roleGuard;

    @Override
    @Transactional
    public FeedbackView create(Long teacherId, Long projectId, CreateFeedbackRequest request) {
        Project project = projectRepository.findById(projectId);
        if (project == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "项目不存在");
        }
        TeacherFeedback feedback = new TeacherFeedback();
        feedback.setProjectId(projectId);
        feedback.setTeacherId(teacherId);
        feedback.setScore(request.score());
        feedback.setContent(request.content());
        feedback.setSuggestion(request.suggestion());
        feedbackRepository.insert(feedback);

        // 通知项目创建者与团队负责人
        notificationService.send(project.getCreatorId(), NotificationType.FEEDBACK,
                "收到指导教师反馈", "项目「" + project.getName() + "」收到一条新的指导反馈,评分 " + request.score() + " 分");
        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            if (team != null && !team.getLeaderId().equals(project.getCreatorId())) {
                notificationService.send(team.getLeaderId(), NotificationType.FEEDBACK,
                        "收到指导教师反馈", "团队「" + team.getName() + "」的项目收到指导教师反馈");
            }
        }
        return feedbackRepository.findById(feedback.getId());
    }

    @Override
    public List<FeedbackView> listByProject(Long projectId) {
        if (projectRepository.findById(projectId) == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "项目不存在");
        }
        return feedbackRepository.findByProjectId(projectId);
    }

    @Override
    public List<FeedbackView> listByTeacher(Long teacherId) {
        return feedbackRepository.findByTeacherId(teacherId);
    }

    @Override
    @Transactional
    public void delete(Long userId, Long feedbackId) {
        FeedbackView feedback = feedbackRepository.findById(feedbackId);
        if (feedback == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "反馈不存在");
        }
        boolean isAuthor = feedback.getTeacherId().equals(userId);
        if (!isAuthor && !roleGuard.isAdmin()) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅反馈作者或管理员可删除");
        }
        feedbackRepository.deleteById(feedbackId);
    }

    @Override
    public TeacherWorkload workload(Long teacherId) {
        TeacherWorkload workload = new TeacherWorkload();
        workload.setGuidedTeamCount(teamRepository.countByTeacherId(teacherId));
        workload.setGuidedProjectCount(projectRepository.countByTeacherId(teacherId));
        workload.setFeedbackCount(feedbackRepository.countByTeacher(teacherId));
        workload.setReviewedAchievementCount(achievementRepository.countReviewedByTeacher(teacherId));
        return workload;
    }
}
