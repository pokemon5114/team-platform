package com.competition.team.config;

import com.competition.team.common.util.ProjectRiskCalculator;
import com.competition.team.dto.response.ProjectRiskView;
import com.competition.team.entity.Project;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.repository.MilestoneRepository;
import com.competition.team.repository.ProjectRepository;
import com.competition.team.repository.TaskRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 项目风险预警:每天巡检未完成项目,风险等级为 HIGH 时通知项目创建者与团队负责人。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ProjectRiskScheduler {

    private final ProjectRepository projectRepository;
    private final TaskRepository taskRepository;
    private final MilestoneRepository milestoneRepository;
    private final TeamRepository teamRepository;
    private final NotificationService notificationService;

    @Scheduled(cron = "0 30 8 * * *")
    @Transactional
    public void warnHighRiskProjects() {
        List<Project> projects = projectRepository.findActive();
        int notified = 0;
        for (Project project : projects) {
            ProjectRiskView risk = ProjectRiskCalculator.evaluate(project,
                    taskRepository.findByProjectId(project.getId(), null, null),
                    milestoneRepository.findByProjectId(project.getId()));
            if (!"HIGH".equals(risk.level())) {
                continue;
            }
            String reason = String.join(";", risk.reasons());
            String content = "项目「" + project.getName() + "」当前风险较高:" + reason
                    + "。请及时调整计划并同步团队。";
            notificationService.send(project.getCreatorId(), NotificationType.PROJECT, "项目风险预警", content);
            notified++;
            if (project.getTeamId() != null) {
                Team team = teamRepository.findById(project.getTeamId());
                if (team != null && team.getLeaderId() != null
                        && !team.getLeaderId().equals(project.getCreatorId())) {
                    notificationService.send(team.getLeaderId(), NotificationType.PROJECT, "项目风险预警", content);
                }
            }
        }
        if (notified > 0) {
            log.info("本次项目风险预警发送 {} 条", notified);
        }
    }
}
