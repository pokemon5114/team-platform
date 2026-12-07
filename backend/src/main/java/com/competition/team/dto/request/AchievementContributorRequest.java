package com.competition.team.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** 成果贡献人 */
public record AchievementContributorRequest(
        @NotNull(message = "贡献人不能为空") Long userId,
        @Size(max = 200, message = "贡献说明不超过 200 字") String contribution) {
}
