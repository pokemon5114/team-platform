package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 成果审核请求 */
public record ReviewAchievementRequest(
        @NotNull(message = "审核结果不能为空") Boolean approved,
        @Size(max = 500) String note) {
}
