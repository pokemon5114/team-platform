package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.ReviewWeeklyReportRequest;
import com.competition.team.dto.request.SubmitWeeklyReportRequest;
import com.competition.team.dto.request.SummaryWeeklyReportRequest;
import com.competition.team.dto.response.WeeklyReportView;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.WeeklyReportService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** 项目周报接口(成员提交 → 队长汇总 → 教师批阅) */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class WeeklyReportController {

    private final WeeklyReportService weeklyReportService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    @GetMapping("/projects/{projectId}/weekly-reports")
    public Result<List<WeeklyReportView>> list(
            @PathVariable Long projectId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate weekStart) {
        return Result.success(weeklyReportService.list(projectId, weekStart));
    }

    /** 成员提交/更新本人周报 */
    @PostMapping("/projects/{projectId}/weekly-reports")
    public Result<WeeklyReportView> submit(@PathVariable Long projectId,
                                           @Valid @RequestBody SubmitWeeklyReportRequest request) {
        return Result.success("周报已提交", weeklyReportService.submit(
                authenticationFacade.getCurrentUserId(), projectId, request));
    }

    /** 队长汇总本周周报 */
    @PostMapping("/projects/{projectId}/weekly-reports/summary")
    public Result<WeeklyReportView> summary(@PathVariable Long projectId,
                                            @Valid @RequestBody SummaryWeeklyReportRequest request) {
        return Result.success("汇总已提交", weeklyReportService.summary(
                authenticationFacade.getCurrentUserId(), projectId, request));
    }

    /** 指导教师批阅汇总周报 */
    @PutMapping("/projects/{projectId}/weekly-reports/{reportId}/review")
    public Result<WeeklyReportView> review(@PathVariable Long projectId,
                                           @PathVariable Long reportId,
                                           @Valid @RequestBody ReviewWeeklyReportRequest request) {
        roleGuard.requireTeacher();
        return Result.success("批阅完成", weeklyReportService.review(
                authenticationFacade.getCurrentUserId(), projectId, reportId, request));
    }
}
