package com.competition.team.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/** 能力档案请求 */
public record AbilityProfileRequest(
        String selfIntro,
        String projectExp,
        String awardRecord,
        @Min(value = 0, message = "每周投入时间不能为负") @Max(value = 168, message = "每周投入时间不能超过168小时")
        Integer weeklyHours) {
}
