package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.CreateReportRequest;
import com.competition.team.dto.request.HandleReportRequest;
import com.competition.team.dto.response.AdminOverview;
import com.competition.team.dto.response.ReportView;
import com.competition.team.entity.ContentReport;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.entity.enums.ReportStatus;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.repository.*;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.AuditService;
import com.competition.team.service.interfaces.NotificationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private static final List<String> TARGET_TYPES = List.of("TEAM", "PROJECT", "ACHIEVEMENT", "RECRUITMENT");

    private final ContentReportRepository reportRepository;
    private final TeacherFeedbackRepository teacherFeedbackRepository;
    private final TeamRepository teamRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final AchievementRepository achievementRepository;
    private final ProjectRepository projectRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final RoleGuard roleGuard;

    @Override
    public ReportView report(Long reporterId, CreateReportRequest request) {
        String type = request.targetType().toUpperCase();
        if (!TARGET_TYPES.contains(type)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "举报对象类型不合法");
        }
        long targetId;
        try {
            targetId = Long.parseLong(request.targetId());
        } catch (NumberFormatException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "举报对象 ID 不合法");
        }
        if (!existsTarget(type, targetId)) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "举报对象不存在");
        }
        ContentReport report = new ContentReport();
        report.setTargetType(type);
        report.setTargetId(targetId);
        report.setTargetName(resolveTargetName(type, targetId, request.targetName()));
        report.setReason(request.reason());
        report.setDetail(request.detail());
        report.setReporterId(reporterId);
        report.setStatus(ReportStatus.PENDING.name());
        reportRepository.insert(report);
        ReportView view = reportRepository.findById(report.getId());
        // 新举报立即成为管理员的审核待办:在线推送 + 站内通知,避免只在后台列表里才看得到
        notifyAdmins(view);
        return view;
    }

    /** 通知全部管理员有一条新的审核待办 */
    private void notifyAdmins(ReportView report) {
        String content = realNameOf(report.getReporterId())
                + " 举报了「" + (report.getTargetName() == null ? "内容" : report.getTargetName())
                + "」,原因:" + report.getReason() + ",请及时处理。";
        for (Long adminId : userRepository.findAdminIds()) {
            notificationService.send(adminId, NotificationType.AUDIT, "有新的举报待处理", content);
        }
    }

    private String realNameOf(Long userId) {
        var user = userRepository.findById(userId);
        return user == null ? "用户" : user.getRealName();
    }

    @Override
    public PageResult<ReportView> page(ReportStatus status, String targetType, Integer pageNum, Integer pageSize) {
        roleGuard.requireAdmin();
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = reportRepository.count(status, targetType);
        List<ReportView> list = reportRepository.page(status, targetType, PageUtils.offset(num, size), size);
        return PageResult.of(total, num, size, list);
    }

    @Override
    public List<ReportView> myReports(Long reporterId) {
        return reportRepository.findByReporter(reporterId);
    }

    @Override
    @Transactional
    public ReportView handle(Long auditorId, Long reportId, HandleReportRequest request) {
        roleGuard.requireAdmin();
        ReportView report = reportRepository.findById(reportId);
        if (report == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "举报记录不存在");
        }
        ReportStatus status;
        try {
            status = ReportStatus.valueOf(request.status().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "处理结果不合法");
        }
        if (status == ReportStatus.PENDING) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "处理结果不能为待处理");
        }
        // 判定成立则对被举报对象执行下架处理
        if (status == ReportStatus.RESOLVED) {
            takeDown(report.getTargetType(), report.getTargetId());
        }
        reportRepository.handle(reportId, status, request.handleNote(), auditorId);
        notificationService.send(report.getReporterId(), NotificationType.AUDIT,
                "举报处理结果",
                "你举报的「" + report.getTargetName() + "」已被处理:" + (status == ReportStatus.RESOLVED ? "举报成立" : "举报不成立"));
        return reportRepository.findById(reportId);
    }

    @Override
    public AdminOverview overview() {
        roleGuard.requireAdmin();
        return new AdminOverview(
                userRepository.count(),
                userRepository.countByRole(UserRole.STUDENT) + userRepository.countByRole(UserRole.LEADER),
                userRepository.countByRole(UserRole.TEACHER),
                teamRepository.countAll(),
                teamRepository.countByStatus(TeamStatus.RECRUITING),
                projectRepository.countAll(),
                recruitmentRepository.countByStatus(RecruitmentStatus.OPEN),
                achievementRepository.count(null),
                reportRepository.countPending(),
                teacherFeedbackRepository.countAll());
    }

    private boolean existsTarget(String type, Long targetId) {
        return switch (type) {
            case "TEAM" -> teamRepository.findById(targetId) != null;
            case "PROJECT" -> projectRepository.findById(targetId) != null;
            case "ACHIEVEMENT" -> achievementRepository.findById(targetId) != null;
            case "RECRUITMENT" -> recruitmentRepository.findViewById(targetId) != null;
            default -> false;
        };
    }

    private String resolveTargetName(String type, Long targetId, String fallback) {
        String name = switch (type) {
            case "TEAM" -> {
                Team team = teamRepository.findById(targetId);
                yield team == null ? null : team.getName();
            }
            case "PROJECT" -> {
                var project = projectRepository.findById(targetId);
                yield project == null ? null : project.getName();
            }
            case "ACHIEVEMENT" -> {
                var achievement = achievementRepository.findById(targetId);
                yield achievement == null ? null : achievement.getName();
            }
            case "RECRUITMENT" -> {
                var recruitment = recruitmentRepository.findViewById(targetId);
                yield recruitment == null ? null : recruitment.getPositionName();
            }
            default -> null;
        };
        return name != null ? name : fallback;
    }

    /** 举报成立:下架被举报内容 */
    private void takeDown(String targetType, Long targetId) {
        switch (targetType) {
            case "TEAM" -> {
                Team team = teamRepository.findById(targetId);
                if (team != null) {
                    team.setStatus(TeamStatus.CLOSED);
                    teamRepository.update(team);
                }
            }
            case "RECRUITMENT" -> {
                var recruitment = recruitmentRepository.findById(targetId);
                if (recruitment != null) {
                    recruitmentRepository.updateStatus(targetId, RecruitmentStatus.CLOSED);
                }
            }
            case "ACHIEVEMENT" -> achievementRepository.deleteById(targetId);
            default -> {
                // 项目类内容不做物理删除,仅在举报记录中留痕
            }
        }
    }
}
