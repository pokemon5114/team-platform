package com.competition.team.service.interfaces;

import com.competition.team.dto.response.EligibilityResponse;

/** 入队申请资格预检:能力门槛 + 名额余量 */
public interface EligibilityService {

    EligibilityResponse check(Long userId, Long recruitmentId);
}
