package com.competition.team.config;

import com.competition.team.entity.Application;
import com.competition.team.entity.enums.ApplicationStatus;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 申请与候补规则定时任务:
 * 1. 负责人超时未处理的待审核申请自动关闭;
 * 2. 超过有效期的候补申请自动失效。
 * 两项规则均由平台配置控制,配置为 0 时关闭。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ApplicationRuleScheduler {

    private final ApplicationRepository applicationRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final NotificationService notificationService;
    private final SystemConfigService systemConfigService;

    @Scheduled(cron = "0 20 3 * * ?")
    @Transactional
    public void sweep() {
        LocalDateTime now = LocalDateTime.now();
        int timeoutHours = systemConfigService.getInt("application.leader.timeout.hours");
        int expireDays = systemConfigService.getInt("waitlist.expire.days");

        if (timeoutHours > 0) {
            List<Application> pending = applicationRepository.findPendingBefore(now.minusHours(timeoutHours));
            for (Application application : pending) {
                applicationRepository.review(application.getId(), ApplicationStatus.REJECTED.name(),
                        "负责人超过 " + timeoutHours + " 小时未处理,系统自动关闭");
                recruitmentRepository.adjustCurrentNumber(application.getRecruitmentId(), -1);
                notificationService.send(application.getUserId(), NotificationType.APPLICATION,
                        "入队申请已超时关闭",
                        "你的入队申请超过 " + timeoutHours + " 小时未获处理,已自动关闭,可关注其他岗位");
            }
            if (!pending.isEmpty()) {
                log.info("超时未处理申请自动关闭 {} 条", pending.size());
            }
        }

        if (expireDays > 0) {
            List<Application> waitlist = applicationRepository.findWaitlistBefore(now.minusDays(expireDays));
            for (Application application : waitlist) {
                applicationRepository.review(application.getId(), ApplicationStatus.REJECTED.name(),
                        "候补超过 " + expireDays + " 天未递补,系统自动失效");
                recruitmentRepository.adjustCurrentNumber(application.getRecruitmentId(), -1);
                notificationService.send(application.getUserId(), NotificationType.APPLICATION,
                        "候补申请已失效",
                        "你的候补申请超过 " + expireDays + " 天未获递补,已自动失效,可关注其他岗位");
            }
            if (!waitlist.isEmpty()) {
                log.info("候补超期失效 {} 条", waitlist.size());
            }
        }
    }
}
