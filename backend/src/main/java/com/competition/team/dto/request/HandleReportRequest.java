package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 审核处理举报请求 */
public record HandleReportRequest(
        @NotBlank(message = "处理结果不能为空") String status,
        @Size(max = 500) String handleNote) {
}
