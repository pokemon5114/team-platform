package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 教师批阅周报请求 */
public record ReviewWeeklyReportRequest(
        @NotNull(message = "请填写评分") @Min(1) @Max(5) Integer score,
        @NotBlank(message = "请填写批阅意见") @Size(max = 2000) String comment) {
}
