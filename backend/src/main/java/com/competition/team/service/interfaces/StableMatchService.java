package com.competition.team.service.interfaces;

import com.competition.team.dto.response.StableMatchView;

/** 双向志愿稳定匹配(Gale-Shapley) */
public interface StableMatchService {

    StableMatchView run(Long leaderId, Long teamId);
}
