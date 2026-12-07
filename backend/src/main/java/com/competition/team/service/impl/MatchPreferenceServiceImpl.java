package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.response.MatchPreferenceView;
import com.competition.team.entity.MatchPreference;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.repository.MatchPreferenceRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.service.interfaces.MatchPreferenceService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class MatchPreferenceServiceImpl implements MatchPreferenceService {

    /** 最多填报志愿数 */
    private static final int MAX_PREFERENCES = 5;

    private final MatchPreferenceRepository matchPreferenceRepository;
    private final RecruitmentRepository recruitmentRepository;

    @Override
    @Transactional
    public List<MatchPreferenceView> save(Long userId, List<Long> recruitmentIds) {
        List<Long> ordered = new ArrayList<>(new LinkedHashSet<>(
                recruitmentIds.stream().filter(id -> id != null).toList()));
        if (ordered.isEmpty()) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "请至少选择一个志愿岗位");
        }
        if (ordered.size() > MAX_PREFERENCES) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "最多填报 " + MAX_PREFERENCES + " 个志愿");
        }
        for (Long recruitmentId : ordered) {
            Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
            if (recruitment == null) {
                throw BusinessException.of(ErrorCode.NOT_FOUND, "志愿岗位不存在: " + recruitmentId);
            }
            if (recruitment.getStatus() != RecruitmentStatus.OPEN) {
                throw BusinessException.of(ErrorCode.CONFLICT,
                        "岗位「" + recruitment.getPositionName() + "」已关闭,无法填报志愿");
            }
        }
        matchPreferenceRepository.deleteByUserId(userId);
        for (int i = 0; i < ordered.size(); i++) {
            MatchPreference preference = new MatchPreference();
            preference.setUserId(userId);
            preference.setRecruitmentId(ordered.get(i));
            preference.setRankNo(i + 1);
            matchPreferenceRepository.insert(preference);
        }
        return myPreferences(userId);
    }

    @Override
    public List<MatchPreferenceView> myPreferences(Long userId) {
        return matchPreferenceRepository.findByUserId(userId).stream().map(preference -> {
            MatchPreferenceView view = new MatchPreferenceView();
            view.setRecruitmentId(preference.getRecruitmentId());
            view.setRankNo(preference.getRankNo());
            view.setPositionName(preference.getPositionName());
            view.setTeamName(preference.getTeamName());
            view.setStatus(preference.getStatus());
            return view;
        }).toList();
    }
}
