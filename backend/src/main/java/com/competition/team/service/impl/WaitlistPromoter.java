package com.competition.team.service.impl;

import com.competition.team.dto.response.RecruitmentView;
import com.competition.team.entity.Application;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.ApplicationStatus;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.service.interfaces.MatchingService;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;

/**
 * 候补递补器:名额空出时,按综合分从候补队列自动递补为「待审核」。
 * 独立组件避免 ApplicationService 与 TeamService 的循环依赖。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class WaitlistPromoter {

    private final RecruitmentRepository recruitmentRepository;
    private final ApplicationRepository applicationRepository;
    private final TeamRepository teamRepository;
    private final MatchingService matchingService;
    private final NotificationService notificationService;
    private final SystemConfigService systemConfigService;

    public void promote(Long teamId) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            return;
        }
        for (RecruitmentView recruitment : recruitmentRepository.findByTeamId(teamId)) {
            if (recruitment.getStatus() != RecruitmentStatus.OPEN) {
                continue;
            }
            int needed = recruitment.getNeededNumber() == null ? 0 : recruitment.getNeededNumber();
            int approved = recruitment.getApprovedNumber() == null ? 0 : recruitment.getApprovedNumber();
            int pending = applicationRepository.countByRecruitmentAndStatus(recruitment.getId(), "PENDING");
            int slots = needed - approved - pending;
            if (slots <= 0) {
                continue;
            }
            List<Application> waitlist = applicationRepository.findWaitlistByRecruitment(recruitment.getId());
            if (waitlist.isEmpty()) {
                continue;
            }
            // 递补顺序受平台配置控制:SCORE 综合分优先 / FIFO 申请先后优先
            boolean fifo = "FIFO".equalsIgnoreCase(systemConfigService.getString("waitlist.order"));
            if (fifo) {
                waitlist.sort(Comparator.comparing(Application::getId));
            } else {
                waitlist.sort(Comparator.comparingDouble(
                                (Application application) -> matchingService
                                        .evaluateApplicant(application.getUserId(), recruitment.getId()).composite())
                        .reversed());
            }
            List<Application> promoted = waitlist.stream().limit(slots).toList();
            for (Application application : promoted) {
                applicationRepository.updateStatus(application.getId(), ApplicationStatus.PENDING.name());
                notificationService.send(application.getUserId(), NotificationType.APPLICATION,
                        "候补申请已递补",
                        "「" + team.getName() + "」-" + recruitment.getPositionName()
                                + " 名额空出,你的候补申请已自动递补为待审核,请留意审核结果");
            }
            if (!promoted.isEmpty()) {
                notificationService.send(team.getLeaderId(), NotificationType.APPLICATION, "候补申请已自动递补",
                        "「" + recruitment.getPositionName() + "」名额空出,系统已按"
                                + (fifo ? "申请先后" : "综合分") + "递补 "
                                + promoted.size() + " 名候补申请为待审核");
                log.info("团队 {} 岗位 {} 自动递补 {} 人", teamId, recruitment.getPositionName(), promoted.size());
            }
        }
    }
}
