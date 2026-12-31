package com.competition.team.dto.response;

import com.competition.team.entity.AbilityProfile;

import java.time.LocalDateTime;

/** 能力档案响应 */
public record AbilityProfileResponse(
        Long userId,
        String selfIntro,
        String projectExp,
        String awardRecord,
        Integer weeklyHours,
        LocalDateTime updateTime) {

    public static AbilityProfileResponse from(AbilityProfile profile) {
        if (profile == null) {
            return new AbilityProfileResponse(null, "", "", "", 0, null);
        }
        return new AbilityProfileResponse(profile.getUserId(), profile.getSelfIntro(), profile.getProjectExp(),
                profile.getAwardRecord(), profile.getWeeklyHours(), profile.getUpdateTime());
    }
}
