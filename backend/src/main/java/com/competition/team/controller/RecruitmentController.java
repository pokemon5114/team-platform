package com.competition.team.controller;

import com.competition.team.common.PageResult;
import com.competition.team.common.Result;
import com.competition.team.dto.request.CreateRecruitmentRequest;
import com.competition.team.dto.request.RecruitmentQuestionRequest;
import com.competition.team.dto.request.UpdateRecruitmentRequest;
import com.competition.team.dto.response.CandidateResponse;
import com.competition.team.dto.response.MatchExplanationResponse;
import com.competition.team.dto.response.RecruitmentQuestionResponse;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.dto.response.RecommendationResponse;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.service.interfaces.MatchingService;
import com.competition.team.service.interfaces.RecruitmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 招募管理接口 */
@RestController
@RequestMapping("/api/v1/recruitments")
@RequiredArgsConstructor
public class RecruitmentController {

    private final RecruitmentService recruitmentService;
    private final MatchingService matchingService;
    private final AuthenticationFacade authenticationFacade;

    @PostMapping
    public Result<RecruitmentResponse> create(@Valid @RequestBody CreateRecruitmentRequest request) {
        return Result.success("发布成功",
                recruitmentService.create(authenticationFacade.getCurrentUserId(), request));
    }

    @GetMapping
    public Result<PageResult<RecruitmentResponse>> list(@RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) RecruitmentStatus status,
                                                        @RequestParam(required = false) Boolean excludeClosed,
                                                        @RequestParam(required = false) Integer pageNum,
                                                        @RequestParam(required = false) Integer pageSize) {
        return Result.success(recruitmentService.page(keyword, status, excludeClosed, pageNum, pageSize));
    }

    @GetMapping("/recommendations")
    public Result<List<RecommendationResponse>> recommendations() {
        return Result.success(matchingService.recommendForUser(authenticationFacade.getCurrentUserId()));
    }

    /** 负责人侧:团队/岗位候选人推荐 */
    @GetMapping("/candidates")
    public Result<List<CandidateResponse>> candidates(@RequestParam Long teamId,
                                                      @RequestParam(required = false) Long recruitmentId) {
        return Result.success(matchingService.recommendCandidates(
                authenticationFacade.getCurrentUserId(), teamId, recruitmentId));
    }

    @GetMapping("/{id}")
    public Result<RecruitmentResponse> detail(@PathVariable Long id) {
        return Result.success(recruitmentService.detail(id));
    }

    /** 匹配原因说明(报告接口 40):解释为什么这个岗位适合我 */
    @GetMapping("/{id}/explanation")
    public Result<MatchExplanationResponse> explanation(@PathVariable Long id) {
        return Result.success(matchingService.explain(authenticationFacade.getCurrentUserId(), id));
    }

    @PutMapping("/{id}")
    public Result<RecruitmentResponse> update(@PathVariable Long id,
                                              @Valid @RequestBody UpdateRecruitmentRequest request) {
        return Result.success("更新成功",
                recruitmentService.update(authenticationFacade.getCurrentUserId(), id, request));
    }

    @DeleteMapping("/{id}")
    public Result<Void> close(@PathVariable Long id) {
        recruitmentService.close(authenticationFacade.getCurrentUserId(), id);
        return Result.success("招募已关闭", null);
    }

    /** 负责人查看岗位测评题库 */
    @GetMapping("/{id}/questions")
    public Result<List<RecruitmentQuestionResponse>> questions(@PathVariable Long id) {
        return Result.success(recruitmentService.questions(authenticationFacade.getCurrentUserId(), id));
    }

    /** 负责人为岗位新增测评题目 */
    @PostMapping("/{id}/questions")
    public Result<RecruitmentQuestionResponse> addQuestion(@PathVariable Long id,
                                                           @Valid @RequestBody RecruitmentQuestionRequest request) {
        return Result.success("题目已添加",
                recruitmentService.addQuestion(authenticationFacade.getCurrentUserId(), id, request));
    }

    /** 负责人修改岗位测评题目 */
    @PutMapping("/{id}/questions/{questionId}")
    public Result<RecruitmentQuestionResponse> updateQuestion(@PathVariable Long id, @PathVariable Long questionId,
                                                              @Valid @RequestBody RecruitmentQuestionRequest request) {
        return Result.success("题目已更新",
                recruitmentService.updateQuestion(authenticationFacade.getCurrentUserId(), id, questionId, request));
    }

    /** 负责人删除岗位测评题目 */
    @DeleteMapping("/{id}/questions/{questionId}")
    public Result<Void> deleteQuestion(@PathVariable Long id, @PathVariable Long questionId) {
        recruitmentService.deleteQuestion(authenticationFacade.getCurrentUserId(), id, questionId);
        return Result.success("题目已删除", null);
    }
}
