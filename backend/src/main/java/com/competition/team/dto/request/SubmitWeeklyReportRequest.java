package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 成员提交周报请求 */
public record SubmitWeeklyReportRequest(
        @NotNull(message = "请选择周起始日期") LocalDate weekStart,
        @NotBlank(message = "请填写本周工作内容") @Size(max = 4000) String content,
        @Size(max = 4000) String planNext,
        @Size(max = 4000) String issues) {
}
