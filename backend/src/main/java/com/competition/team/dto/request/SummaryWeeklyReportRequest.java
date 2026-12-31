package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** 队长汇总周报请求 */
public record SummaryWeeklyReportRequest(
        @NotNull(message = "请选择周起始日期") LocalDate weekStart,
        /** 汇总内容,留空时由系统按成员周报自动生成 */
        @Size(max = 4000) String content) {
}
