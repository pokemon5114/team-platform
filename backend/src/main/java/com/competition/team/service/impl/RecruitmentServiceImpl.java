package com.competition.team.service.impl;

import com.competition.team.common.PageResult;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.CompetitionRules;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.common.util.PageUtils;
import com.competition.team.dto.request.CreateRecruitmentRequest;
import com.competition.team.dto.request.RecruitmentQuestionRequest;
import com.competition.team.dto.request.UpdateRecruitmentRequest;
import com.competition.team.dto.response.RecruitmentDiagnostic;
import com.competition.team.dto.response.RecruitmentQuestionResponse;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.dto.response.RecruitmentView;
import com.competition.team.entity.Competition;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.SkillQuestion;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.SkillQuestionRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.service.interfaces.RecruitmentService;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RecruitmentServiceImpl implements RecruitmentService {

    /** 发布超过 N 天仍零申请则判定为「招募遇冷」 */
    private static final int STALE_DAYS = 3;

    private final RecruitmentRepository recruitmentRepository;
    private final SkillQuestionRepository skillQuestionRepository;
    private final TeamRepository teamRepository;
    private final CompetitionRepository competitionRepository;
    private final ApplicationRepository applicationRepository;
    private final WaitlistPromoter waitlistPromoter;
    private final SystemConfigService systemConfigService;

    /** 合法的测评门槛 */
    private static final List<String> ASSESSMENT_MODES = List.of("REQUIRED", "OPTIONAL", "AFTER_APPLY");

    /** 校验并归一化测评门槛,未指定时取平台默认配置 */
    private String resolveAssessmentMode(String mode) {
        if (!StringUtils.hasText(mode)) {
            String configured = systemConfigService.getString("assessment.mode.default");
            return ASSESSMENT_MODES.contains(configured) ? configured : "REQUIRED";
        }
        String normalized = mode.trim().toUpperCase();
        if (!ASSESSMENT_MODES.contains(normalized)) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "测评门槛不合法");
        }
        return normalized;
    }

    @Override
    public RecruitmentResponse create(Long userId, CreateRecruitmentRequest request) {
        Team team = requireTeam(request.teamId());
        requireLeader(team, userId);
        if (team.getStatus() != TeamStatus.RECRUITING) {
            throw BusinessException.of(ErrorCode.CONFLICT, "团队不在招募状态,无法发布招募");
        }
        if (request.competitionId() != null && team.getCompetitionId() != null
                && !request.competitionId().equals(team.getCompetitionId())) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联竞赛与团队所属竞赛不一致");
        }
        Long competitionId = request.competitionId() != null ? request.competitionId() : team.getCompetitionId();
        if (competitionId != null) {
            Competition competition = competitionRepository.findById(competitionId);
            if (competition == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "关联竞赛不存在");
            }
            CompetitionRules.requirePublished(competition);
        }
        Recruitment recruitment = new Recruitment();
        recruitment.setTeamId(request.teamId());
        recruitment.setCompetitionId(competitionId);
        recruitment.setPositionName(request.positionName());
        recruitment.setSkillRequirements(JsonUtils.write(
                request.skillRequirements() == null ? List.of() : request.skillRequirements()));
        recruitment.setJobDescription(request.jobDescription());
        recruitment.setNeededNumber(request.neededNumber() == null ? 1 : request.neededNumber());
        recruitment.setCurrentNumber(0);
        recruitment.setAssessmentMode(resolveAssessmentMode(request.assessmentMode()));
        recruitment.setStatus(RecruitmentStatus.OPEN);
        recruitment.setDeadline(request.deadline());
        recruitmentRepository.insert(recruitment);
        return RecruitmentResponse.from(recruitmentRepository.findViewById(recruitment.getId()));
    }

    @Override
    public PageResult<RecruitmentResponse> page(String keyword, RecruitmentStatus status, Boolean excludeClosed,
                                                Integer pageNum, Integer pageSize) {
        int num = PageUtils.normalizePageNum(pageNum);
        int size = PageUtils.normalizePageSize(pageSize);
        boolean skipClosed = Boolean.TRUE.equals(excludeClosed) && status == null;
        long total = recruitmentRepository.count(keyword, status, skipClosed);
        List<RecruitmentResponse> list = recruitmentRepository.page(keyword, status, skipClosed,
                        PageUtils.offset(num, size), size).stream()
                .map(RecruitmentResponse::from)
                .toList();
        return PageResult.of(total, num, size, list);
    }

    @Override
    public RecruitmentResponse detail(Long recruitmentId) {
        RecruitmentView view = recruitmentRepository.findViewById(recruitmentId);
        if (view == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募信息不存在");
        }
        return RecruitmentResponse.from(view);
    }

    @Override
    public RecruitmentResponse update(Long userId, Long recruitmentId, UpdateRecruitmentRequest request) {
        Recruitment recruitment = requireRecruitment(recruitmentId);
        Team team = requireTeam(recruitment.getTeamId());
        requireLeader(team, userId);
        if (StringUtils.hasText(request.positionName())) {
            recruitment.setPositionName(request.positionName());
        }
        if (request.skillRequirements() != null) {
            recruitment.setSkillRequirements(JsonUtils.write(request.skillRequirements()));
        }
        if (request.jobDescription() != null) {
            recruitment.setJobDescription(request.jobDescription());
        }
        if (request.neededNumber() != null) {
            recruitment.setNeededNumber(request.neededNumber());
        }
        if (StringUtils.hasText(request.assessmentMode())) {
            recruitment.setAssessmentMode(resolveAssessmentMode(request.assessmentMode()));
        }
        if (request.deadline() != null) {
            recruitment.setDeadline(request.deadline());
        }
        recruitmentRepository.update(recruitment);
        // 提高名额后,候补队列可立即递补
        waitlistPromoter.promote(team.getId());
        return RecruitmentResponse.from(recruitmentRepository.findViewById(recruitmentId));
    }

    @Override
    public void close(Long userId, Long recruitmentId) {
        Recruitment recruitment = requireRecruitment(recruitmentId);
        Team team = requireTeam(recruitment.getTeamId());
        requireLeader(team, userId);
        recruitmentRepository.updateStatus(recruitmentId, RecruitmentStatus.CLOSED);
    }

    @Override
    public List<RecruitmentResponse> listByTeam(Long teamId) {
        requireTeam(teamId);
        return recruitmentRepository.findByTeamId(teamId).stream()
                .map(RecruitmentResponse::from)
                .toList();
    }

    @Override
    public List<RecruitmentResponse> findByTeamForLeader(Long userId, Long teamId) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        return listByTeam(teamId);
    }

    @Override
    public List<RecruitmentDiagnostic> diagnostics(Long userId, Long teamId) {
        Team team = requireTeam(teamId);
        requireLeader(team, userId);
        LocalDateTime now = LocalDateTime.now();
        List<RecruitmentDiagnostic> result = new ArrayList<>();
        for (RecruitmentView view : recruitmentRepository.findByTeamId(teamId)) {
            RecruitmentDiagnostic diagnostic = new RecruitmentDiagnostic();
            diagnostic.setRecruitmentId(view.getId());
            diagnostic.setPositionName(view.getPositionName());
            diagnostic.setStatus(view.getStatus() == null ? null : view.getStatus().name());
            int publishDays = view.getPublishTime() == null ? 0
                    : (int) Math.max(0, ChronoUnit.DAYS.between(view.getPublishTime(), now));
            int needed = view.getNeededNumber() == null ? 0 : view.getNeededNumber();
            int approved = view.getApprovedNumber() == null ? 0 : view.getApprovedNumber();
            int pending = applicationRepository.countByRecruitmentAndStatus(view.getId(), "PENDING");
            int waitlist = applicationRepository.countByRecruitmentAndStatus(view.getId(), "WAITLIST");
            int total = applicationRepository.countByRecruitment(view.getId());
            diagnostic.setPublishDays(publishDays);
            diagnostic.setNeededNumber(needed);
            diagnostic.setApprovedNumber(approved);
            diagnostic.setPendingNumber(pending);
            diagnostic.setWaitlistNumber(waitlist);
            diagnostic.setApplicantTotal(total);
            boolean stale = view.getStatus() == RecruitmentStatus.OPEN && total == 0 && publishDays >= STALE_DAYS;
            diagnostic.setStale(stale);
            if (stale) {
                diagnostic.setSuggestion("已发布 " + publishDays
                        + " 天仍无人申请:建议降低技能门槛、补充岗位与项目描述,或使用「反向推荐」主动邀请候选人");
            } else if (waitlist > 0) {
                diagnostic.setSuggestion("名额已满且有 " + waitlist
                        + " 人候补:可提高招募名额,或待名额空出后系统按综合分自动递补");
            } else if (pending > 0) {
                diagnostic.setSuggestion("有 " + pending + " 份待审核申请:建议尽快审核,避免候选人流失到其他团队");
            } else if (approved < needed && total > 0) {
                diagnostic.setSuggestion("申请转化率偏低(已录用 " + approved + "/" + needed
                        + "):可适当放宽门槛或主动邀请高匹配候选人");
            } else {
                diagnostic.setSuggestion("招募进展正常");
            }
            result.add(diagnostic);
        }
        return result;
    }

    @Override
    public List<RecruitmentQuestionResponse> questions(Long userId, Long recruitmentId) {
        requireLeaderRecruitment(userId, recruitmentId);
        return skillQuestionRepository.findByRecruitmentId(recruitmentId).stream()
                .map(RecruitmentQuestionResponse::from)
                .toList();
    }

    @Override
    public RecruitmentQuestionResponse addQuestion(Long userId, Long recruitmentId,
                                                   RecruitmentQuestionRequest request) {
        requireLeaderRecruitment(userId, recruitmentId);
        SkillQuestion question = new SkillQuestion();
        question.setRecruitmentId(recruitmentId);
        applyQuestionRequest(question, request);
        skillQuestionRepository.insert(question);
        return RecruitmentQuestionResponse.from(skillQuestionRepository.findById(question.getId()));
    }

    @Override
    public RecruitmentQuestionResponse updateQuestion(Long userId, Long recruitmentId, Long questionId,
                                                      RecruitmentQuestionRequest request) {
        requireLeaderRecruitment(userId, recruitmentId);
        SkillQuestion question = skillQuestionRepository.findById(questionId);
        if (question == null || !recruitmentId.equals(question.getRecruitmentId())) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "题目不存在或不属于该岗位");
        }
        applyQuestionRequest(question, request);
        skillQuestionRepository.update(question);
        return RecruitmentQuestionResponse.from(skillQuestionRepository.findById(questionId));
    }

    /** 把表单内容写进题目实体,兼顾选择题与文字题 */
    private void applyQuestionRequest(SkillQuestion question, RecruitmentQuestionRequest request) {
        String type = request.type() == null || request.type().isBlank()
                ? "CHOICE" : request.type().trim().toUpperCase();
        question.setQuestionType(type);
        question.setQuestion(request.question().trim());
        question.setDifficulty(request.difficulty() == null ? 1 : request.difficulty());
        question.setExplanation(request.explanation());
        if ("TEXT".equals(type)) {
            // 文字/开放题没有选项和标准答案,解析作为评分参考
            question.setOptionA(null);
            question.setOptionB(null);
            question.setOptionC(null);
            question.setOptionD(null);
            question.setCorrectOption(null);
        } else {
            if (isBlank(request.optionA()) || isBlank(request.optionB())
                    || isBlank(request.optionC()) || isBlank(request.optionD())
                    || isBlank(request.correctOption())) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "选择题必须填写四个选项和正确答案");
            }
            question.setOptionA(request.optionA().trim());
            question.setOptionB(request.optionB().trim());
            question.setOptionC(request.optionC().trim());
            question.setOptionD(request.optionD().trim());
            question.setCorrectOption(request.correctOption().trim().toUpperCase());
        }
    }

    @Override
    public void deleteQuestion(Long userId, Long recruitmentId, Long questionId) {
        requireLeaderRecruitment(userId, recruitmentId);
        if (skillQuestionRepository.deleteByRecruitment(questionId, recruitmentId) == 0) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "题目不存在或不属于该岗位");
        }
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private void requireLeaderRecruitment(Long userId, Long recruitmentId) {
        Recruitment recruitment = requireRecruitment(recruitmentId);
        Team team = requireTeam(recruitment.getTeamId());
        requireLeader(team, userId);
    }

    private Recruitment requireRecruitment(Long recruitmentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募信息不存在");
        }
        return recruitment;
    }

    private Team requireTeam(Long teamId) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        return team;
    }

    private void requireLeader(Team team, Long userId) {
        if (!team.getLeaderId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可执行该操作");
        }
    }
}
