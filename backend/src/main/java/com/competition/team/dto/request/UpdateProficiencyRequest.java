package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** 更新技能熟练度请求 */
public record UpdateProficiencyRequest(
        @Min(value = 1, message = "熟练度最低为 1")
        @Max(value = 5, message = "熟练度最高为 5") int proficiency) {
}
