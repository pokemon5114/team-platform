package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.AssessmentSubmitRequest;
import com.competition.team.dto.response.AssessmentDetailResponse;
import com.competition.team.dto.response.AssessmentPaperResponse;
import com.competition.team.dto.response.AssessmentResultResponse;
import com.competition.team.dto.response.CandidateAnswerResponse;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.AssessmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 能力测评接口:限时答题 + 自动判分 */
@RestController
@RequestMapping("/api/v1/assessments")
@RequiredArgsConstructor
public class AssessmentController {

    private final AssessmentService assessmentService;
    private final AuthenticationFacade authenticationFacade;

    /** 生成/继续某岗位的测评试卷 */
    @GetMapping("/paper")
    public Result<AssessmentPaperResponse> paper(@RequestParam(required = false) Long recruitmentId) {
        if (recruitmentId == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "缺少招募岗位,无法生成测评试卷");
        }
        return Result.success(assessmentService.start(
                authenticationFacade.getCurrentUserId(), recruitmentId));
    }

    /** 交卷并自动判分 */
    @PostMapping("/{id}/submit")
    public Result<AssessmentResultResponse> submit(@PathVariable Long id,
                                                   @Valid @RequestBody AssessmentSubmitRequest request) {
        Map<Long, String> answers = new LinkedHashMap<>();
        request.answers().forEach(answer -> answers.put(answer.questionId(), answer.chosen()));
        return Result.success("测评已提交",
                assessmentService.submit(authenticationFacade.getCurrentUserId(), id, answers));
    }

    @GetMapping("/my")
    public Result<List<AssessmentResultResponse>> my() {
        return Result.success(assessmentService.myAssessments(authenticationFacade.getCurrentUserId()));
    }

    /** 查看本人测评的答题详情:题目、本人选择、正确答案与解析 */
    @GetMapping("/{id}")
    public Result<AssessmentDetailResponse> detail(@PathVariable Long id) {
        return Result.success(assessmentService.detail(authenticationFacade.getCurrentUserId(), id));
    }

    /** 团队负责人查看候选人的文字/开放题作答 */
    @GetMapping("/candidate-answers")
    public Result<List<CandidateAnswerResponse>> candidateAnswers(@RequestParam Long recruitmentId,
                                                                  @RequestParam Long candidateId) {
        return Result.success(assessmentService.candidateTextAnswers(
                authenticationFacade.getCurrentUserId(), recruitmentId, candidateId));
    }
}
