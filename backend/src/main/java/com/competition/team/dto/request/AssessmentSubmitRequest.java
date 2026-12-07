package com.competition.team.dto.request;

import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;

import java.util.List;

/** 提交测评答案 */
public record AssessmentSubmitRequest(
        @NotEmpty(message = "请至少作答一题") List<Answer> answers) {

    public record Answer(
            @NotNull(message = "题目ID不能为空") Long questionId,
            String chosen) {
    }
}
