package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.ReviewWeeklyReportRequest;
import com.competition.team.dto.request.SubmitWeeklyReportRequest;
import com.competition.team.dto.request.SummaryWeeklyReportRequest;
import com.competition.team.dto.response.WeeklyReportView;
import com.competition.team.entity.Project;
import com.competition.team.entity.ProjectWeeklyReport;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.repository.ProjectRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.repository.WeeklyReportRepository;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.OperationLogService;
import com.competition.team.service.interfaces.WeeklyReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class WeeklyReportServiceImpl implements WeeklyReportService {

    private static final String TYPE_MEMBER = "MEMBER";
    private static final String TYPE_SUMMARY = "SUMMARY";
    private static final String STATUS_SUBMITTED = "SUBMITTED";

    private final WeeklyReportRepository weeklyReportRepository;
    private final ProjectRepository projectRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final OperationLogService operationLogService;
    private final RoleGuard roleGuard;

    @Override
    public List<WeeklyReportView> list(Long projectId, LocalDate weekStart) {
        requireProject(projectId);
        if (weekStart == null) {
            return weeklyReportRepository.findByProject(projectId);
        }
        return weeklyReportRepository.findByProjectAndWeek(projectId, weekStart);
    }

    @Override
    @Transactional
    public WeeklyReportView submit(Long userId, Long projectId, SubmitWeeklyReportRequest request) {
        Project project = requireProject(projectId);
        requireMember(project, userId);
        LocalDate weekStart = request.weekStart();
        if (weekStart.isAfter(LocalDate.now())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能提交未来周次的周报");
        }
        ProjectWeeklyReport existing =
                weeklyReportRepository.findOne(projectId, userId, weekStart, TYPE_MEMBER);
        if (existing != null) {
            existing.setContent(request.content().trim());
            existing.setPlanNext(trimToNull(request.planNext()));
            existing.setIssues(trimToNull(request.issues()));
            weeklyReportRepository.updateContent(existing);
            return weeklyReportRepository.findViewById(existing.getId());
        }
        ProjectWeeklyReport report = new ProjectWeeklyReport();
        report.setProjectId(projectId);
        report.setUserId(userId);
        report.setReportType(TYPE_MEMBER);
        report.setWeekStart(weekStart);
        report.setWeekEnd(weekStart.plusDays(6));
        report.setContent(request.content().trim());
        report.setPlanNext(trimToNull(request.planNext()));
        report.setIssues(trimToNull(request.issues()));
        report.setStatus(STATUS_SUBMITTED);
        weeklyReportRepository.insert(report);

        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            if (team != null && !team.getLeaderId().equals(userId)) {
                notificationService.send(team.getLeaderId(), NotificationType.PROJECT, "收到成员周报",
                        displayName(userId) + " 提交了项目「" + project.getName() + "」" + weekStart + " 当周周报");
            }
        }
        return weeklyReportRepository.findViewById(report.getId());
    }

    @Override
    @Transactional
    public WeeklyReportView summary(Long userId, Long projectId, SummaryWeeklyReportRequest request) {
        Project project = requireProject(projectId);
        requireLeader(project, userId);
        LocalDate weekStart = request.weekStart();
        if (weekStart.isAfter(LocalDate.now())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "不能汇总未来周次的周报");
        }
        List<WeeklyReportView> memberReports = weeklyReportRepository
                .findByProjectAndWeek(projectId, weekStart).stream()
                .filter(r -> TYPE_MEMBER.equals(r.getReportType()))
                .toList();
        if (memberReports.isEmpty()) {
            throw BusinessException.of(ErrorCode.CONFLICT, "本周暂无成员提交周报,无法生成汇总");
        }
        String content = request.content();
        if (content == null || content.isBlank()) {
            content = buildSummary(memberReports);
        }
        ProjectWeeklyReport summary =
                weeklyReportRepository.findOne(projectId, userId, weekStart, TYPE_SUMMARY);
        if (summary != null) {
            summary.setContent(content.trim());
            weeklyReportRepository.updateSummary(summary);
        } else {
            summary = new ProjectWeeklyReport();
            summary.setProjectId(projectId);
            summary.setUserId(userId);
            summary.setReportType(TYPE_SUMMARY);
            summary.setWeekStart(weekStart);
            summary.setWeekEnd(weekStart.plusDays(6));
            summary.setContent(content.trim());
            summary.setStatus(STATUS_SUBMITTED);
            weeklyReportRepository.insert(summary);
        }

        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            if (team != null && team.getTeacherId() != null) {
                notificationService.send(team.getTeacherId(), NotificationType.PROJECT, "项目周报待批阅",
                        "项目「" + project.getName() + "」" + weekStart + " 当周汇总周报已提交,请及时批阅");
            }
        }
        operationLogService.record(userId, "WEEKLY_REPORT_SUMMARY", "PROJECT", projectId,
                "提交项目周报汇总:" + project.getName());
        return weeklyReportRepository.findViewById(summary.getId());
    }

    @Override
    @Transactional
    public WeeklyReportView review(Long userId, Long projectId, Long reportId,
                                   ReviewWeeklyReportRequest request) {
        Project project = requireProject(projectId);
        ProjectWeeklyReport report = weeklyReportRepository.findById(reportId);
        if (report == null || !report.getProjectId().equals(projectId)) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "周报不存在");
        }
        if (!TYPE_SUMMARY.equals(report.getReportType())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "仅可批阅队长汇总周报");
        }
        requireReviewer(project, userId);
        weeklyReportRepository.review(reportId, request.comment().trim(), request.score(), userId);

        notificationService.send(project.getCreatorId(), NotificationType.PROJECT, "项目周报已批阅",
                "指导教师已完成项目「" + project.getName() + "」" + report.getWeekStart() + " 当周周报批阅,评分 "
                        + request.score() + " 分");
        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            if (team != null && !team.getLeaderId().equals(project.getCreatorId())) {
                notificationService.send(team.getLeaderId(), NotificationType.PROJECT, "项目周报已批阅",
                        "项目「" + project.getName() + "」的周报已批阅,评分 " + request.score() + " 分");
            }
        }
        operationLogService.record(userId, "WEEKLY_REPORT_REVIEW", "PROJECT", projectId,
                "批阅项目周报:" + project.getName() + " 评分 " + request.score());
        return weeklyReportRepository.findViewById(reportId);
    }

    /** 按成员周报自动生成汇总文本 */
    private String buildSummary(List<WeeklyReportView> reports) {
        StringBuilder builder = new StringBuilder("本周成员进展汇总:");
        for (WeeklyReportView report : reports) {
            builder.append('\n').append("· ").append(report.getUserName()).append(":")
                    .append(oneLine(report.getContent()));
            if (report.getPlanNext() != null && !report.getPlanNext().isBlank()) {
                builder.append('\n').append("  下周计划:").append(oneLine(report.getPlanNext()));
            }
            if (report.getIssues() != null && !report.getIssues().isBlank()) {
                builder.append('\n').append("  问题与风险:").append(oneLine(report.getIssues()));
            }
        }
        return builder.toString();
    }

    private String oneLine(String text) {
        return text == null ? "" : text.replaceAll("\\s+", " ").trim();
    }

    private String trimToNull(String text) {
        if (text == null || text.isBlank()) {
            return null;
        }
        return text.trim();
    }

    private String displayName(Long userId) {
        User user = userRepository.findById(userId);
        return user == null ? "成员" : user.getRealName();
    }

    private Project requireProject(Long projectId) {
        Project project = projectRepository.findById(projectId);
        if (project == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "项目不存在");
        }
        return project;
    }

    /** 项目创建者或关联团队成员可提交周报 */
    private void requireMember(Project project, Long userId) {
        if (project.getCreatorId().equals(userId)) {
            return;
        }
        if (project.getTeamId() != null
                && teamMemberRepository.findByTeamAndUser(project.getTeamId(), userId) != null) {
            return;
        }
        throw BusinessException.of(ErrorCode.FORBIDDEN, "仅项目成员可提交周报");
    }

    /** 项目创建者或团队负责人可汇总周报 */
    private void requireLeader(Project project, Long userId) {
        if (project.getCreatorId().equals(userId)) {
            return;
        }
        if (project.getTeamId() != null) {
            Team team = teamRepository.findById(project.getTeamId());
            if (team != null && team.getLeaderId().equals(userId)) {
                return;
            }
        }
        throw BusinessException.of(ErrorCode.FORBIDDEN, "仅队长或项目创建者可汇总周报");
    }

    /** 管理员或项目所属团队的指导教师可批阅 */
    private void requireReviewer(Project project, Long userId) {
        if (roleGuard.isAdmin()) {
            return;
        }
        if (!roleGuard.isTeacher()) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅指导教师可批阅周报");
        }
        if (project.getTeamId() == null) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "该项目未关联团队,暂无法批阅");
        }
        Team team = teamRepository.findById(project.getTeamId());
        if (team == null || !userId.equals(team.getTeacherId())) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅该团队的指导教师可批阅周报");
        }
    }
}
