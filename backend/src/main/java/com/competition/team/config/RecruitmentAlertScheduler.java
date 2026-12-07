package com.competition.team.config;

import com.competition.team.entity.Recruitment;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 招募遇冷预警:每天检查「已发布超过 N 天且零申请」的岗位,自动通知团队负责人。
 * 同一岗位 24 小时内只提醒一次,避免打扰。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class RecruitmentAlertScheduler {

    private static final int STALE_DAYS = 3;

    private final RecruitmentRepository recruitmentRepository;
    private final TeamRepository teamRepository;
    private final NotificationService notificationService;

    @Scheduled(cron = "0 0 9 * * *")
    @Transactional
    public void warnStaleRecruitments() {
        LocalDateTime now = LocalDateTime.now();
        List<Recruitment> staleList = recruitmentRepository.findOpenWithoutApplication();
        int notified = 0;
        for (Recruitment recruitment : staleList) {
            if (recruitment.getPublishTime() == null
                    || recruitment.getPublishTime().plusDays(STALE_DAYS).isAfter(now)) {
                continue;
            }
            if (recruitment.getNotifyTime() != null && recruitment.getNotifyTime().plusHours(24).isAfter(now)) {
                continue;
            }
            Team team = teamRepository.findById(recruitment.getTeamId());
            if (team == null) {
                continue;
            }
            notificationService.send(team.getLeaderId(), NotificationType.RECRUITMENT, "招募遇冷提醒",
                    "岗位「" + recruitment.getPositionName() + "」已发布超过 " + STALE_DAYS
                            + " 天仍无人申请,建议调整技能门槛/描述,或使用「反向推荐」主动邀请候选人");
            recruitmentRepository.updateNotifyTime(recruitment.getId());
            notified++;
        }
        if (notified > 0) {
            log.info("本次招募遇冷预警发送 {} 条", notified);
        }
    }
}
