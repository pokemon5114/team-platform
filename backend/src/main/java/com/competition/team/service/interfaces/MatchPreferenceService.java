package com.competition.team.service.interfaces;

import com.competition.team.dto.response.MatchPreferenceView;

import java.util.List;

/** 双向志愿填报 */
public interface MatchPreferenceService {

    List<MatchPreferenceView> save(Long userId, List<Long> recruitmentIds);

    List<MatchPreferenceView> myPreferences(Long userId);
}
