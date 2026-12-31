package com.competition.team.dto.request;

import com.competition.team.entity.enums.CompetitionStatus;
import jakarta.validation.constraints.NotNull;

/** 竞赛上下架请求 */
public record CompetitionStatusRequest(
        @NotNull(message = "竞赛状态不能为空") CompetitionStatus status) {
}
