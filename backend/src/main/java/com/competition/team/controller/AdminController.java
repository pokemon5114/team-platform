package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.AiConfigRequest;
import com.competition.team.dto.request.CreateReportRequest;
import com.competition.team.dto.request.HandleReportRequest;
import com.competition.team.dto.request.UpdateConfigRequest;
import com.competition.team.dto.request.UpdateUserRoleRequest;
import com.competition.team.dto.request.ResetPasswordRequest;
import com.competition.team.dto.response.UserResponse;
import com.competition.team.dto.response.AdminOverview;
import com.competition.team.dto.response.AdminDashboard;
import com.competition.team.dto.response.AiConfigView;
import com.competition.team.dto.response.AiQualityView;
import com.competition.team.dto.response.AiUsageView;
import com.competition.team.dto.response.OperationLogView;
import com.competition.team.dto.response.ReportView;
import com.competition.team.dto.response.SystemConfigItem;
import com.competition.team.entity.enums.ReportStatus;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.AdminDashboardService;
import com.competition.team.service.interfaces.AiChatService;
import com.competition.team.service.interfaces.AiConfigService;
import com.competition.team.service.interfaces.AiUsageService;
import com.competition.team.service.interfaces.AuditService;
import com.competition.team.service.interfaces.OperationLogService;
import com.competition.team.service.interfaces.SystemConfigService;
import com.competition.team.service.interfaces.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 内容举报与后台管理接口 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AdminController {

    private final AuditService auditService;
    private final SystemConfigService systemConfigService;
    private final AiConfigService aiConfigService;
    private final AiChatService aiChatService;
    private final AiUsageService aiUsageService;
    private final AdminDashboardService adminDashboardService;
    private final OperationLogService operationLogService;
    private final UserService userService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    /** 提交举报(任意登录用户) */
    @PostMapping("/reports")
    public Result<ReportView> report(@Valid @RequestBody CreateReportRequest request) {
        return Result.success("举报已提交,管理员会尽快处理",
                auditService.report(authenticationFacade.getCurrentUserId(), request));
    }

    /** 我提交的举报 */
    @GetMapping("/reports/mine")
    public Result<List<ReportView>> myReports() {
        return Result.success(auditService.myReports(authenticationFacade.getCurrentUserId()));
    }

    /** 举报列表(管理员) */
    @GetMapping("/admin/reports")
    public Result<PageResult<ReportView>> reports(@RequestParam(required = false) ReportStatus status,
                                                   @RequestParam(required = false) String targetType,
                                                   @RequestParam(required = false) Integer pageNum,
                                                   @RequestParam(required = false) Integer pageSize) {
        roleGuard.requireAdmin();
        return Result.success(auditService.page(status, targetType, pageNum, pageSize));
    }

    /** 审核处理举报(管理员) */
    @PutMapping("/admin/reports/{id}")
    public Result<ReportView> handle(@PathVariable Long id, @Valid @RequestBody HandleReportRequest request) {
        roleGuard.requireAdmin();
        return Result.success("处理完成", auditService.handle(authenticationFacade.getCurrentUserId(), id, request));
    }

    /** 账号管理:分页查询全部账号(管理员) */
    @GetMapping("/admin/users")
    public Result<PageResult<UserResponse>> users(@RequestParam(required = false) String keyword,
                                                  @RequestParam(required = false) String role,
                                                  @RequestParam(required = false) Integer pageNum,
                                                  @RequestParam(required = false) Integer pageSize) {
        roleGuard.requireAdmin();
        return Result.success(userService.adminPage(keyword, role, pageNum, pageSize));
    }

    /** 账号管理:调整角色(管理员) */
    @PutMapping("/admin/users/{id}/role")
    public Result<UserResponse> updateUserRole(@PathVariable Long id,
                                               @Valid @RequestBody UpdateUserRoleRequest request) {
        roleGuard.requireAdmin();
        UserResponse user = userService.adminUpdateRole(authenticationFacade.getCurrentUserId(), id, request.role());
        operationLogService.record(authenticationFacade.getCurrentUserId(), "USER_ROLE_UPDATE", "USER", id,
                user.realName() + " → " + user.role());
        return Result.success("角色已更新", user);
    }

    /** 账号管理:重置密码(管理员) */
    @PutMapping("/admin/users/{id}/password")
    public Result<Void> resetUserPassword(@PathVariable Long id,
                                          @Valid @RequestBody ResetPasswordRequest request) {
        roleGuard.requireAdmin();
        userService.adminResetPassword(authenticationFacade.getCurrentUserId(), id, request.password());
        operationLogService.record(authenticationFacade.getCurrentUserId(), "USER_PASSWORD_RESET", "USER", id,
                "重置账号密码");
        return Result.success("密码已重置", null);
    }

    /** 平台概览(管理员) */
    @GetMapping("/admin/overview")
    public Result<AdminOverview> overview() {
        roleGuard.requireAdmin();
        return Result.success(auditService.overview());
    }

    /** 业务规则配置列表(管理员) */
    @GetMapping("/admin/configs")
    public Result<List<SystemConfigItem>> configs() {
        roleGuard.requireAdmin();
        return Result.success(systemConfigService.list());
    }

    /** 修改业务规则配置(管理员) */
    @PutMapping("/admin/configs/{key}")
    public Result<SystemConfigItem> updateConfig(@PathVariable String key,
                                                 @Valid @RequestBody UpdateConfigRequest request) {
        roleGuard.requireAdmin();
        SystemConfigItem item = systemConfigService.update(key, request.value());
        operationLogService.record(authenticationFacade.getCurrentUserId(), "CONFIG_UPDATE", "CONFIG", null,
                key + " → " + request.value());
        return Result.success("规则已更新", item);
    }

    /** 数据看板(管理员) */
    @GetMapping("/admin/dashboard")
    public Result<AdminDashboard> dashboard() {
        roleGuard.requireAdmin();
        return Result.success(adminDashboardService.load());
    }

    /** AI 配置(管理员) */
    @GetMapping("/admin/ai-config")
    public Result<AiConfigView> aiConfig() {
        roleGuard.requireAdmin();
        return Result.success(aiConfigService.view());
    }

    /** AI 回答质量看板(管理员):好评率与最近点踩回答 */
    @GetMapping("/admin/ai-quality")
    public Result<AiQualityView> aiQuality() {
        roleGuard.requireAdmin();
        return Result.success(aiChatService.quality());
    }

    /** AI 用量统计(管理员):调用规模、成功率、耗时、Token 估算与近期趋势 */
    @GetMapping("/admin/ai-usage")
    public Result<AiUsageView> aiUsage() {
        roleGuard.requireAdmin();
        return Result.success(aiUsageService.usage());
    }

    /** 保存 AI 配置(管理员) */
    @PutMapping("/admin/ai-config")
    public Result<AiConfigView> updateAiConfig(@RequestBody AiConfigRequest request) {
        roleGuard.requireAdmin();
        AiConfigView view = aiConfigService.update(request);
        operationLogService.record(authenticationFacade.getCurrentUserId(), "AI_CONFIG_UPDATE", "CONFIG", null,
                "enabled=" + view.enabled() + ", model=" + view.model());
        return Result.success("AI 配置已保存", view);
    }

    /** 后台操作审计日志(管理员) */
    @GetMapping("/admin/operation-logs")
    public Result<PageResult<OperationLogView>> operationLogs(@RequestParam(required = false) String keyword,
                                                              @RequestParam(required = false) String action,
                                                              @RequestParam(required = false) String targetType,
                                                              @RequestParam(required = false) Integer pageNum,
                                                              @RequestParam(required = false) Integer pageSize) {
        roleGuard.requireAdmin();
        return Result.success(operationLogService.page(keyword, action, targetType, pageNum, pageSize));
    }
}
