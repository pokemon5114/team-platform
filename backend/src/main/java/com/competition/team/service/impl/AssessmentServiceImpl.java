package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.response.AssessmentAnswerView;
import com.competition.team.dto.response.AssessmentDetailResponse;
import com.competition.team.dto.response.AssessmentPaperResponse;
import com.competition.team.dto.response.AssessmentResultResponse;
import com.competition.team.dto.response.CandidateAnswerResponse;
import com.competition.team.entity.Assessment;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.SkillQuestion;
import com.competition.team.entity.Team;
import com.competition.team.repository.AssessmentAnswerRepository;
import com.competition.team.repository.AssessmentRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.SkillQuestionRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.service.interfaces.AssessmentService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class AssessmentServiceImpl implements AssessmentService {

    /** 每份试卷题目数 */
    private static final int QUESTION_COUNT = 5;
    /** 限时(分钟) */
    private static final int DURATION_MINUTES = 10;

    private final AssessmentRepository assessmentRepository;
    private final AssessmentAnswerRepository answerRepository;
    private final SkillQuestionRepository skillQuestionRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final TeamRepository teamRepository;

    @Override
    @Transactional
    public AssessmentPaperResponse start(Long userId, Long recruitmentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募岗位不存在");
        }
        Assessment existing = assessmentRepository.findInProgress(userId, recruitmentId);
        if (existing != null) {
            if (existing.getStartTime() != null
                    && existing.getStartTime().plusMinutes(DURATION_MINUTES).isBefore(LocalDateTime.now())) {
                assessmentRepository.expire(existing.getId());
            } else {
                return buildPaper(existing, recruitment);
            }
        }
        List<SkillQuestion> selected = pickQuestions(recruitment);
        if (selected.isEmpty()) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该岗位的队长尚未出题,请联系队长补充岗位测评题");
        }
        Assessment assessment = new Assessment();
        assessment.setUserId(userId);
        assessment.setRecruitmentId(recruitmentId);
        assessment.setQuestionIds(selected.stream().map(q -> String.valueOf(q.getId())).collect(Collectors.joining(",")));
        assessment.setTotalQuestions(selected.size());
        assessment.setStatus("IN_PROGRESS");
        assessmentRepository.insert(assessment);
        Assessment saved = assessmentRepository.findById(assessment.getId());
        return buildPaper(saved, recruitment);
    }

    @Override
    @Transactional
    public AssessmentResultResponse submit(Long userId, Long assessmentId, Map<Long, String> answers) {
        Assessment assessment = assessmentRepository.findById(assessmentId);
        if (assessment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "测评记录不存在");
        }
        if (!assessment.getUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能提交自己的测评");
        }
        if (!"IN_PROGRESS".equals(assessment.getStatus())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "该测评已提交或已过期");
        }
        if (assessment.getStartTime() != null
                && assessment.getStartTime().plusMinutes(DURATION_MINUTES + 1).isBefore(LocalDateTime.now())) {
            assessmentRepository.expire(assessmentId);
            throw BusinessException.of(ErrorCode.CONFLICT, "测评已超时,本次成绩无效,请重新开始");
        }
        List<Long> questionIds = parseIds(assessment.getQuestionIds());
        Map<Long, SkillQuestion> questionMap = skillQuestionRepository.findByIds(questionIds).stream()
                .collect(Collectors.toMap(SkillQuestion::getId, Function.identity()));
        int correct = 0;
        int objectiveTotal = 0;
        for (Long questionId : questionIds) {
            SkillQuestion question = questionMap.get(questionId);
            if (question == null) {
                continue;
            }
            boolean text = "TEXT".equalsIgnoreCase(question.getQuestionType());
            String chosen = answers == null ? null
                    : (text ? normalizeText(answers.get(questionId)) : normalize(answers.get(questionId)));
            boolean isCorrect = !text && chosen != null && chosen.equalsIgnoreCase(question.getCorrectOption());
            if (!text) {
                objectiveTotal++;
                if (isCorrect) {
                    correct++;
                }
            }
            answerRepository.insert(assessmentId, questionId, chosen, isCorrect);
        }
        // 文字/开放题只记录作答供负责人查看,不参与自动分计算
        BigDecimal score = objectiveTotal == 0 ? BigDecimal.ZERO
                : BigDecimal.valueOf(correct * 100.0 / objectiveTotal).setScale(1, RoundingMode.HALF_UP);
        assessmentRepository.submit(assessmentId, correct, score);
        return toResult(assessmentRepository.findById(assessmentId));
    }

    @Override
    public List<AssessmentResultResponse> myAssessments(Long userId) {
        return assessmentRepository.listSubmittedByUser(userId);
    }

    @Override
    public AssessmentDetailResponse detail(Long userId, Long assessmentId) {
        Assessment assessment = assessmentRepository.findById(assessmentId);
        if (assessment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "测评记录不存在");
        }
        if (!assessment.getUserId().equals(userId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只能查看自己的测评记录");
        }
        if (!"SUBMITTED".equals(assessment.getStatus())) {
            throw BusinessException.of(ErrorCode.CONFLICT, "测评尚未完成,暂时没有答题结果");
        }
        AssessmentDetailResponse detail = new AssessmentDetailResponse();
        detail.setId(assessment.getId());
        detail.setRecruitmentId(assessment.getRecruitmentId());
        detail.setTotalQuestions(assessment.getTotalQuestions());
        detail.setCorrectCount(assessment.getCorrectCount());
        detail.setScore(assessment.getScore());
        detail.setSubmitTime(assessment.getSubmitTime());
        Recruitment recruitment = recruitmentRepository.findById(assessment.getRecruitmentId());
        if (recruitment != null) {
            detail.setPositionName(recruitment.getPositionName());
            Team team = teamRepository.findById(recruitment.getTeamId());
            if (team != null) {
                detail.setTeamName(team.getName());
            }
        }
        List<Long> ids = parseIds(assessment.getQuestionIds());
        Map<Long, SkillQuestion> questionMap = skillQuestionRepository.findByIds(ids).stream()
                .collect(Collectors.toMap(SkillQuestion::getId, Function.identity()));
        Map<Long, AssessmentAnswerView> answerMap = answerRepository.findByAssessmentId(assessmentId).stream()
                .collect(Collectors.toMap(AssessmentAnswerView::getQuestionId, Function.identity(), (a, b) -> a));
        List<AssessmentDetailResponse.Item> items = new ArrayList<>();
        for (Long questionId : ids) {
            SkillQuestion q = questionMap.get(questionId);
            if (q == null) {
                continue;
            }
            AssessmentDetailResponse.Item item = new AssessmentDetailResponse.Item();
            item.setQuestionId(q.getId());
            item.setType(q.getQuestionType() == null ? "CHOICE" : q.getQuestionType());
            item.setQuestion(q.getQuestion());
            List<String> options = new ArrayList<>();
            options.add(q.getOptionA());
            options.add(q.getOptionB());
            options.add(q.getOptionC());
            options.add(q.getOptionD());
            item.setOptions(options.stream().filter(StringUtils::hasText).toList());
            AssessmentAnswerView answer = answerMap.get(questionId);
            item.setChosenOption(answer == null ? null : answer.getChosen());
            item.setCorrect("TEXT".equalsIgnoreCase(item.getType()) ? null
                    : answer != null && Boolean.TRUE.equals(answer.getCorrect()));
            item.setCorrectOption(q.getCorrectOption());
            item.setExplanation(q.getExplanation());
            item.setDifficulty(q.getDifficulty());
            items.add(item);
        }
        detail.setItems(items);
        return detail;
    }

    @Override
    public Double scoreFor(Long userId, Long recruitmentId) {
        Assessment assessment = assessmentRepository.findLatestSubmitted(userId, recruitmentId);
        return assessment == null || assessment.getScore() == null ? null : assessment.getScore().doubleValue();
    }

    @Override
    public Double maxScore(Long userId) {
        BigDecimal max = assessmentRepository.maxScore(userId);
        return max == null ? null : max.doubleValue();
    }

    @Override
    public List<CandidateAnswerResponse> candidateTextAnswers(Long leaderId, Long recruitmentId, Long candidateId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募岗位不存在");
        }
        Team team = teamRepository.findById(recruitment.getTeamId());
        if (team == null || !team.getLeaderId().equals(leaderId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "只有团队负责人可以查看候选人答卷");
        }
        Assessment assessment = assessmentRepository.findLatestSubmitted(candidateId, recruitmentId);
        if (assessment == null) {
            return List.of();
        }
        List<Long> ids = parseIds(assessment.getQuestionIds());
        Map<Long, SkillQuestion> questionMap = skillQuestionRepository.findByIds(ids).stream()
                .collect(Collectors.toMap(SkillQuestion::getId, Function.identity()));
        Map<Long, AssessmentAnswerView> answerMap = answerRepository.findByAssessmentId(assessment.getId()).stream()
                .collect(Collectors.toMap(AssessmentAnswerView::getQuestionId, Function.identity(), (a, b) -> a));
        List<CandidateAnswerResponse> result = new ArrayList<>();
        for (Long id : ids) {
            SkillQuestion question = questionMap.get(id);
            if (question == null || !"TEXT".equalsIgnoreCase(question.getQuestionType())) {
                continue;
            }
            CandidateAnswerResponse item = new CandidateAnswerResponse();
            item.setQuestionId(id);
            item.setQuestion(question.getQuestion());
            AssessmentAnswerView answer = answerMap.get(id);
            item.setAnswer(answer == null ? null : answer.getChosen());
            item.setReference(question.getExplanation());
            result.add(item);
        }
        return result;
    }

    private List<SkillQuestion> pickQuestions(Recruitment recruitment) {
        // 只使用团队负责人为这个岗位亲自出的题,不再回退系统公共题库
        List<SkillQuestion> custom = skillQuestionRepository.findByRecruitmentId(recruitment.getId());
        if (custom.isEmpty()) {
            return List.of();
        }
        Collections.shuffle(custom);
        return new ArrayList<>(custom.stream().limit(QUESTION_COUNT).toList());
    }

    private AssessmentPaperResponse buildPaper(Assessment assessment, Recruitment recruitment) {
        List<Long> ids = parseIds(assessment.getQuestionIds());
        Map<Long, SkillQuestion> map = skillQuestionRepository.findByIds(ids).stream()
                .collect(Collectors.toMap(SkillQuestion::getId, Function.identity()));
        List<AssessmentPaperResponse.Question> questions = new ArrayList<>();
        for (Long id : ids) {
            SkillQuestion q = map.get(id);
            if (q == null) {
                continue;
            }
            AssessmentPaperResponse.Question item = new AssessmentPaperResponse.Question();
            item.setId(q.getId());
            item.setType(q.getQuestionType() == null ? "CHOICE" : q.getQuestionType());
            item.setQuestion(q.getQuestion());
            List<String> options = new ArrayList<>();
            options.add(q.getOptionA());
            options.add(q.getOptionB());
            options.add(q.getOptionC());
            options.add(q.getOptionD());
            item.setOptions(options.stream().filter(StringUtils::hasText).toList());
            questions.add(item);
        }
        AssessmentPaperResponse paper = new AssessmentPaperResponse();
        paper.setAssessmentId(assessment.getId());
        paper.setRecruitmentId(recruitment.getId());
        paper.setPositionName(recruitment.getPositionName());
        paper.setDurationMinutes(DURATION_MINUTES);
        paper.setStartTime(assessment.getStartTime());
        paper.setExpiresAt(assessment.getStartTime() == null ? null
                : assessment.getStartTime().plusMinutes(DURATION_MINUTES));
        paper.setQuestions(questions);
        return paper;
    }

    private AssessmentResultResponse toResult(Assessment assessment) {
        AssessmentResultResponse result = new AssessmentResultResponse();
        result.setId(assessment.getId());
        result.setRecruitmentId(assessment.getRecruitmentId());
        result.setTotalQuestions(assessment.getTotalQuestions());
        result.setCorrectCount(assessment.getCorrectCount());
        result.setScore(assessment.getScore());
        result.setStatus(assessment.getStatus());
        List<SkillQuestion> paperQuestions = skillQuestionRepository.findByIds(parseIds(assessment.getQuestionIds()));
        int subjective = (int) paperQuestions.stream()
                .filter(q -> "TEXT".equalsIgnoreCase(q.getQuestionType())).count();
        result.setSubjectiveCount(subjective);
        result.setObjectiveTotal(paperQuestions.size() - subjective);
        result.setSubmitTime(assessment.getSubmitTime());
        Recruitment recruitment = recruitmentRepository.findById(assessment.getRecruitmentId());
        if (recruitment != null) {
            result.setPositionName(recruitment.getPositionName());
            Team team = teamRepository.findById(recruitment.getTeamId());
            if (team != null) {
                result.setTeamName(team.getName());
            }
        }
        return result;
    }

    private List<Long> parseIds(String text) {
        List<Long> ids = new ArrayList<>();
        if (!StringUtils.hasText(text)) {
            return ids;
        }
        for (String part : text.split(",")) {
            try {
                ids.add(Long.parseLong(part.trim()));
            } catch (NumberFormatException ignored) {
                // 忽略非法历史数据
            }
        }
        return ids;
    }

    private String normalize(String chosen) {
        if (!StringUtils.hasText(chosen)) {
            return null;
        }
        return chosen.trim().substring(0, 1).toUpperCase();
    }

    private String normalizeText(String chosen) {
        if (!StringUtils.hasText(chosen)) {
            return null;
        }
        String text = chosen.trim();
        return text.length() > 1000 ? text.substring(0, 1000) : text;
    }
}
