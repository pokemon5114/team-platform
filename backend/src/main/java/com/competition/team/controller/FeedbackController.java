package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.CreateFeedbackRequest;
import com.competition.team.dto.response.FeedbackView;
import com.competition.team.dto.response.TeacherWorkload;
import com.competition.team.security.AuthenticationFacade;
import com.competition.team.security.RoleGuard;
import com.competition.team.service.interfaces.FeedbackService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** 指导教师反馈接口 */
@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;
    private final AuthenticationFacade authenticationFacade;
    private final RoleGuard roleGuard;

    /** 提交反馈(指导教师) */
    @PostMapping("/projects/{projectId}/feedbacks")
    public Result<FeedbackView> create(@PathVariable Long projectId,
                                       @Valid @RequestBody CreateFeedbackRequest request) {
        roleGuard.requireTeacher();
        return Result.success("反馈已提交",
                feedbackService.create(authenticationFacade.getCurrentUserId(), projectId, request));
    }

    /** 项目的反馈列表 */
    @GetMapping("/projects/{projectId}/feedbacks")
    public Result<List<FeedbackView>> listByProject(@PathVariable Long projectId) {
        return Result.success(feedbackService.listByProject(projectId));
    }

    /** 我给出的反馈 */
    @GetMapping("/feedbacks/mine")
    public Result<List<FeedbackView>> mine() {
        return Result.success(feedbackService.listByTeacher(authenticationFacade.getCurrentUserId()));
    }

    /** 教师工作量统计(指导教师) */
    @GetMapping("/teachers/workload")
    public Result<TeacherWorkload> workload() {
        roleGuard.requireTeacher();
        return Result.success(feedbackService.workload(authenticationFacade.getCurrentUserId()));
    }

    /** 删除反馈 */
    @DeleteMapping("/feedbacks/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        feedbackService.delete(authenticationFacade.getCurrentUserId(), id);
        return Result.success("反馈已删除", null);
    }
}
