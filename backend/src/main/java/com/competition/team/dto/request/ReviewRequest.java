package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;

/** 审核申请请求 */
public record ReviewRequest(
        @NotNull(message = "审核结果不能为空") Boolean approved,
        String rejectReason) {
}
