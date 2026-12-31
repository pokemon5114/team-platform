package com.competition.team.dto.request;

import jakarta.validation.constraints.*;

/** 新增教师反馈请求 */
public record CreateFeedbackRequest(
        @NotBlank(message = "评价内容不能为空") @Size(max = 2000) String content,
        @Size(max = 2000) String suggestion,
        @NotNull(message = "评分不能为空") @Min(1) @Max(5) Integer score) {
}
