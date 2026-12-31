package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.response.PlatformReportView;
import com.competition.team.dto.response.PlatformStatistics;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.StatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 平台统计报表接口(仅管理员) */
@RestController
@RequestMapping("/api/v1/admin/statistics")
@RequiredArgsConstructor
public class ReportController {

    private final StatisticsService statisticsService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    /** 实时统计 */
    @GetMapping
    public Result<PlatformStatistics> statistics(@RequestParam(required = false) String dimension,
                                                 @RequestParam(required = false) String period) {
        roleGuard.requireAdmin();
        return Result.success(statisticsService.generate(dimension, period));
    }

    /** 生成快照 */
    @PostMapping("/snapshot")
    public Result<PlatformReportView> snapshot(@RequestParam(required = false) String dimension,
                                               @RequestParam(required = false) String period) {
        roleGuard.requireAdmin();
        return Result.success("报表快照已生成",
                statisticsService.snapshot(authenticationFacade.getCurrentUserId(), dimension, period));
    }

    /** 快照历史 */
    @GetMapping("/snapshots")
    public Result<List<PlatformReportView>> snapshots(@RequestParam(required = false) Integer limit) {
        roleGuard.requireAdmin();
        return Result.success(statisticsService.history(limit));
    }

    /** 删除快照 */
    @DeleteMapping("/snapshots/{id}")
    public Result<Void> deleteSnapshot(@PathVariable Long id) {
        roleGuard.requireAdmin();
        statisticsService.deleteSnapshot(id);
        return Result.success("快照已删除", null);
    }
}
