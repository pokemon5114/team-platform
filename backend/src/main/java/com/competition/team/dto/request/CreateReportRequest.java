package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** 内容举报请求 */
public record CreateReportRequest(
        @NotBlank(message = "举报对象类型不能为空") String targetType,
        @NotBlank(message = "举报对象不能为空") String targetId,
        @Size(max = 200) String targetName,
        @NotBlank(message = "举报原因不能为空") @Size(max = 50) String reason,
        @Size(max = 1000) String detail) {
}
