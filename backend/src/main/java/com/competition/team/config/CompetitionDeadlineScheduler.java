package com.competition.team.config;

import com.competition.team.service.interfaces.TeamService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 竞赛报名截止联动:报名时间一过,该竞赛下仍在招募的团队自动关闭,
 * 同时关闭其开放中的岗位,避免「竞赛已截止但团队还在招人」。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CompetitionDeadlineScheduler {

    private final TeamService teamService;

    /** 应用启动后立即校正一次历史数据 */
    @EventListener(ApplicationReadyEvent.class)
    public void onStartup() {
        closeExpiredTeams();
    }

    /** 每小时检查一次,处理运行期间跨过截止时间的竞赛 */
    @Scheduled(cron = "0 5 * * * ?")
    public void hourlyCheck() {
        closeExpiredTeams();
    }

    private void closeExpiredTeams() {
        int closed = teamService.closeExpiredCompetitionTeams();
        if (closed > 0) {
            log.info("竞赛报名已截止,自动关闭 {} 个团队及其开放岗位", closed);
        }
    }
}
