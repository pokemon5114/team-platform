package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.FileStorage;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.ApplicationRequest;
import com.competition.team.dto.request.ReviewRequest;
import com.competition.team.dto.response.ApplicationView;
import com.competition.team.dto.response.EligibilityResponse;
import com.competition.team.entity.Application;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.Team;
import com.competition.team.entity.TeamMember;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.ApplicationStatus;
import com.competition.team.entity.enums.MemberRole;
import com.competition.team.entity.enums.NotificationType;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.entity.enums.UserRole;
import com.competition.team.matching.ApplicantScore;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.SkillQuestionRepository;
import com.competition.team.repository.TeamMemberRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.ApplicationService;
import com.competition.team.service.interfaces.AssessmentService;
import com.competition.team.service.interfaces.EligibilityService;
import com.competition.team.service.interfaces.MatchingService;
import com.competition.team.service.interfaces.NotificationService;
import com.competition.team.service.interfaces.OperationLogService;
import com.competition.team.service.interfaces.SystemConfigService;
import com.competition.team.service.interfaces.TeamService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ApplicationServiceImpl implements ApplicationService {

    private final ApplicationRepository applicationRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final TeamService teamService;
    private final NotificationService notificationService;
    private final MatchingService matchingService;
    private final EligibilityService eligibilityService;
    private final AssessmentService assessmentService;
    private final FileStorage fileStorage;
    private final SkillQuestionRepository skillQuestionRepository;
    private final SystemConfigService systemConfigService;
    private final OperationLogService operationLogService;

    /** 测评门槛:岗位未设置时按必测处理 */
    private String assessmentMode(Recruitment recruitment) {
        return recruitment.getAssessmentMode() == null ? "REQUIRED" : recruitment.getAssessmentMode();
    }

    @Override
    @Transactional
    public ApplicationView submit(Long userId, ApplicationRequest request) {
        Recruitment recruitment = recruitmentRepository.findById(request.recruitmentId());
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募信息不存在");
        }
        if (recruitment.getStatus() != RecruitmentStatus.OPEN) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该招募已关闭");
        }
        if (recruitment.getDeadline() != null && recruitment.getDeadline().isBefore(LocalDateTime.now())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该招募已过截止时间");
        }
        if (skillQuestionRepository.countByRecruitmentId(recruitment.getId()) == 0) {
            throw BusinessException.of(ErrorCode.CONFLICT, "队长还在准备该岗位的测评题,暂时无法申请");
        }
        // 锁定团队行,串行化同一团队的申请,避免并发重复提交
        Team team = teamRepository.findByIdForUpdate(recruitment.getTeamId());
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (team.getStatus() == TeamStatus.CLOSED || team.getStatus() == TeamStatus.FULL) {
            throw BusinessException.of(ErrorCode.CONFLICT, "团队已关闭或已满员,无法申请");
        }
        if (team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.CONFLICT, "不能申请加入自己负责的团队");
        }
        if (teamMemberRepository.findByTeamAndUser(team.getId(), userId) != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "你已是该团队成员,无需申请");
        }
        // 占坑限制:同时可加入的有效团队数受平台规则控制
        int maxActiveTeams = Math.max(1, systemConfigService.getInt("team.max.active"));
        if (teamMemberRepository.countActiveTeamsByUser(userId) >= maxActiveTeams) {
            throw BusinessException.of(ErrorCode.CONFLICT,
                    maxActiveTeams <= 1 ? "你已加入其他团队,不能再申请新团队"
                            : "你已加入 " + maxActiveTeams + " 个团队,已达同时在队上限");
        }
        // 冷却限制:被拒绝后需等待冷却时长才能再次申请同一岗位
        int cooldownHours = systemConfigService.getInt("application.cooldown.hours");
        if (cooldownHours > 0) {
            Application rejected = applicationRepository.findLatestRejected(recruitment.getId(), userId);
            if (rejected != null && rejected.getHandleTime() != null) {
                LocalDateTime availableAt = rejected.getHandleTime().plusHours(cooldownHours);
                if (availableAt.isAfter(LocalDateTime.now())) {
                    long remainMinutes = Math.max(1,
                            java.time.Duration.between(LocalDateTime.now(), availableAt).toMinutes());
                    throw BusinessException.of(ErrorCode.CONFLICT,
                            "你在该岗位的申请被拒绝后需冷却 " + cooldownHours + " 小时,约 "
                                    + ((remainMinutes + 59) / 60) + " 小时后可再次申请");
                }
            }
        }
        Application active = applicationRepository.findActiveByUserAndTeam(userId, team.getId());
        if (active != null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "你在该团队已有有效申请,请勿重复提交");
        }
        User applicant = userRepository.findById(userId);
        if (applicant == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "用户不存在");
        }
        // 只有学生(含学生负责人)可以申请加入团队,教师/管理员通过绑定指导教师加入
        if (applicant.getRole() != UserRole.STUDENT && applicant.getRole() != UserRole.LEADER) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅学生可申请加入团队");
        }

        // P1:能力门槛校验(档案完整度 + 岗位技能覆盖率),不达标直接拒绝并提示缺什么
        EligibilityResponse eligibility = eligibilityService.check(userId, recruitment.getId());
        if (!eligibility.isEligible()) {
            throw BusinessException.of(ErrorCode.CONFLICT, String.join(";", eligibility.getBlockers()));
        }
        // 测评门槛:仅「必测」岗位要求申请前完成测评;选测/先申请后测不拦截
        String mode = assessmentMode(recruitment);
        if ("REQUIRED".equals(mode) && assessmentService.scoreFor(userId, recruitment.getId()) == null) {
            throw BusinessException.of(ErrorCode.CONFLICT, "请先完成该岗位的能力测评后再提交申请");
        }
        // 名额已满则进入候补队列,由系统在名额空出时自动递补
        boolean waitlist = eligibility.isWaitlistOnly();

        Application application = new Application();
        application.setRecruitmentId(recruitment.getId());
        application.setUserId(userId);
        application.setTeamId(team.getId());
        application.setSelfIntro(request.selfIntro());
        application.setPortfolioUrl(request.portfolioUrl());
        application.setAttachmentName(request.attachmentName());
        application.setAttachmentPath(request.attachmentPath());
        application.setStatus(waitlist ? ApplicationStatus.WAITLIST : ApplicationStatus.PENDING);
        applicationRepository.insert(application);
        recruitmentRepository.adjustCurrentNumber(recruitment.getId(), 1);

        notificationService.send(team.getLeaderId(), NotificationType.APPLICATION,
                waitlist ? "收到新的候补申请" : "收到新的入队申请",
                applicant.getRealName() + " 申请加入「" + team.getName() + "」- " + recruitment.getPositionName()
                        + (waitlist ? "(名额已满,进入候补队列)" : ""));
        return enrich(applicationRepository.findViewById(application.getId()));
    }

    @Override
    public PageResult<ApplicationView> myApplications(Long userId, Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        long total = applicationRepository.countByUserId(userId);
        List<ApplicationView> list = applicationRepository.pageByUserId(userId, PageUtils.offset(num, size), size);
        list.forEach(this::enrich);
        return PageResult.of(total, num, size, list);
    }

    @Override
    public long myPendingCount(Long userId) {
        return applicationRepository.countPendingByUserId(userId);
    }

    @Override
    @Transactional
    public void cancel(Long userId, Long applicationId) {
        Application application = requireApplication(applicationId);
        if (!application.getUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能取消自己提交的申请");
        }
        if (application.getStatus() != ApplicationStatus.PENDING
                && application.getStatus() != ApplicationStatus.WAITLIST) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该申请已处理,无法取消");
        }
        applicationRepository.deleteById(applicationId);
        recruitmentRepository.adjustCurrentNumber(application.getRecruitmentId(), -1);
    }

    @Override
    public PageResult<ApplicationView> teamApplications(Long userId, Long teamId, Integer pageNum, Integer pageSize) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!isManager(team, userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人或副队长可查看团队申请");
        }
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        // P1:候选人按综合分(0.6*匹配度 + 0.4*测评分)从高到低排序,便于队长择优
        List<ApplicationView> all = applicationRepository.findAllByTeamId(teamId);
        all.forEach(this::enrich);
        all.sort(Comparator.comparingDouble(
                (ApplicationView view) -> view.getCompositeScore() == null ? 0 : view.getCompositeScore())
                .reversed());
        long total = all.size();
        int from = Math.min(PageUtils.offset(num, size), all.size());
        int to = Math.min(from + size, all.size());
        return PageResult.of(total, num, size, all.subList(from, to));
    }

    @Override
    @Transactional
    public ApplicationView review(Long userId, Long applicationId, ReviewRequest request) {
        Application application = requireApplicationForUpdate(applicationId);
        if (application.getStatus() == ApplicationStatus.WAITLIST) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该申请处于候补队列,名额空出后将自动递补为待审核");
        }
        if (application.getStatus() != ApplicationStatus.PENDING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该申请已被处理");
        }
        // 锁定团队行,避免并发审核导致超招
        Team team = teamRepository.findByIdForUpdate(application.getTeamId());
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!isManager(team, userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人或副队长可审核申请");
        }
        Recruitment recruitment = recruitmentRepository.findById(application.getRecruitmentId());

        if (Boolean.TRUE.equals(request.approved())) {
            // 先申请后测:审核通过前必须已完成该岗位测评
            if ("AFTER_APPLY".equals(assessmentMode(recruitment))
                    && assessmentService.scoreFor(application.getUserId(), recruitment.getId()) == null) {
                throw BusinessException.of(ErrorCode.CONFLICT,
                        "该岗位为「先申请后测评」,候选人尚未完成测评,请提醒其先完成测评再通过");
            }
            if (team.getCurrentSize() >= team.getMaxSize()) {
                throw BusinessException.of(ErrorCode.CONFLICT, "团队人数已满,无法通过该申请");
            }
            if (recruitmentRepository.countApproved(recruitment.getId()) >= recruitment.getNeededNumber()) {
                throw BusinessException.of(ErrorCode.CONFLICT, "该岗位录用人数已达需求,无法通过该申请");
            }
            teamService.addMember(team.getId(), application.getUserId());
            applicationRepository.review(applicationId, ApplicationStatus.APPROVED.name(), null);
            recruitmentRepository.adjustCurrentNumber(recruitment.getId(), -1);
            notificationService.send(application.getUserId(), NotificationType.APPLICATION, "入队申请已通过",
                    "恭喜!你已通过「" + team.getName() + "」-" + recruitment.getPositionName() + " 的申请,正式成为团队成员");
        } else {
            String reason = request.rejectReason();
            applicationRepository.review(applicationId, ApplicationStatus.REJECTED.name(), reason);
            recruitmentRepository.adjustCurrentNumber(recruitment.getId(), -1);
            notificationService.send(application.getUserId(), NotificationType.APPLICATION, "入队申请被拒绝",
                    "很遗憾,你在「" + team.getName() + "」-" + recruitment.getPositionName()
                            + " 的申请未通过" + (reason == null || reason.isBlank() ? "" : "。原因:" + reason));
        }
        User applicant = userRepository.findById(application.getUserId());
        boolean approved = Boolean.TRUE.equals(request.approved());
        operationLogService.record(userId, approved ? "APPLICATION_APPROVE" : "APPLICATION_REJECT",
                "APPLICATION", applicationId,
                "审核 " + (applicant == null ? "#" + application.getUserId() : applicant.getRealName())
                        + " 申请「" + recruitment.getPositionName() + "」");
        return enrich(applicationRepository.findViewById(applicationId));
    }

    @Override
    public Evidence downloadEvidence(Long userId, Long applicationId) {
        Application application = requireApplication(applicationId);
        Team team = teamRepository.findById(application.getTeamId());
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!isManager(team, userId) && !application.getUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "无权查看该申请附件");
        }
        if (application.getAttachmentPath() == null || application.getAttachmentPath().isBlank()) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "该申请未上传佐证附件");
        }
        String fileName = application.getAttachmentName() == null ? "attachment" : application.getAttachmentName();
        return new Evidence(fileStorage.load(application.getAttachmentPath()), fileName);
    }

    /** 负责人或副队长可管理团队申请 */
    private boolean isManager(Team team, Long userId) {
        if (team.getLeaderId().equals(userId)) {
            return true;
        }
        TeamMember member = teamMemberRepository.findByTeamAndUser(team.getId(), userId);
        return member != null && member.getRole() == MemberRole.VICE_LEADER;
    }

    private ApplicationView enrich(ApplicationView view) {
        if (view == null) {
            return null;
        }
        ApplicantScore score = matchingService.evaluateApplicant(view.getUserId(), view.getRecruitmentId());
        view.setScore(score.match());
        view.setAssessmentScore(score.assessment());
        view.setHasAssessment(score.hasAssessment());
        view.setCompositeScore(score.composite());
        return view;
    }

    private Application requireApplication(Long applicationId) {
        Application application = applicationRepository.findById(applicationId);
        if (application == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "申请不存在");
        }
        return application;
    }

    private Application requireApplicationForUpdate(Long applicationId) {
        Application application = applicationRepository.findByIdForUpdate(applicationId);
        if (application == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "申请不存在");
        }
        return application;
    }
}
