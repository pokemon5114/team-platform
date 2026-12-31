package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.response.RecruitmentView;
import com.competition.team.dto.response.StableMatchView;
import com.competition.team.entity.MatchPreference;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.matching.ApplicantScore;
import com.competition.team.repository.MatchPreferenceRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.service.interfaces.MatchingService;
import com.competition.team.service.interfaces.StableMatchService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Gale-Shapley 延迟接受算法:
 * 学生按志愿顺序向岗位「申请」,岗位按综合分保留最优秀且不超过剩余名额的候选人;
 * 被淘汰的学生继续向下一志愿申请,直到没有学生可再申请,结果稳定且不会被单方破坏。
 */
@Service
@RequiredArgsConstructor
public class StableMatchServiceImpl implements StableMatchService {

    private final TeamRepository teamRepository;
    private final RecruitmentRepository recruitmentRepository;
    private final MatchPreferenceRepository matchPreferenceRepository;
    private final UserRepository userRepository;
    private final MatchingService matchingService;

    @Override
    public StableMatchView run(Long leaderId, Long teamId) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!team.getLeaderId().equals(leaderId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可执行稳定匹配");
        }
        StableMatchView result = new StableMatchView();
        result.setTeamId(teamId);
        result.setRunTime(LocalDateTime.now());

        Map<Long, Integer> capacity = new LinkedHashMap<>();
        for (RecruitmentView view : recruitmentRepository.findByTeamId(teamId)) {
            if (view.getStatus() != RecruitmentStatus.OPEN) {
                continue;
            }
            int needed = view.getNeededNumber() == null ? 0 : view.getNeededNumber();
            int approved = view.getApprovedNumber() == null ? 0 : view.getApprovedNumber();
            int slots = needed - approved;
            if (slots > 0) {
                capacity.put(view.getId(), slots);
            }
        }
        if (capacity.isEmpty()) {
            return result;
        }

        Map<Long, List<Long>> preferences = new LinkedHashMap<>();
        for (MatchPreference preference : matchPreferenceRepository.findByTeamId(teamId)) {
            if (!capacity.containsKey(preference.getRecruitmentId())) {
                continue;
            }
            preferences.computeIfAbsent(preference.getUserId(), key -> new ArrayList<>())
                    .add(preference.getRecruitmentId());
        }
        result.setCandidateCount(preferences.size());
        if (preferences.isEmpty()) {
            return result;
        }

        Map<Long, Integer> nextIndex = new HashMap<>();
        Map<Long, List<Long>> holders = new HashMap<>();
        Map<String, ApplicantScore> scoreCache = new HashMap<>();
        Deque<Long> free = new ArrayDeque<>(preferences.keySet());

        while (!free.isEmpty()) {
            Long studentId = free.poll();
            List<Long> choices = preferences.get(studentId);
            int index = nextIndex.getOrDefault(studentId, 0);
            while (index < choices.size()) {
                Long recruitmentId = choices.get(index);
                index++;
                Integer slots = capacity.get(recruitmentId);
                if (slots == null) {
                    continue;
                }
                List<Long> current = holders.computeIfAbsent(recruitmentId, key -> new ArrayList<>());
                if (current.size() < slots) {
                    current.add(studentId);
                    break;
                }
                Long worst = current.stream()
                        .min(Comparator.comparingDouble(id -> score(scoreCache, id, recruitmentId).composite()))
                        .orElse(null);
                if (worst != null && score(scoreCache, studentId, recruitmentId).composite()
                        > score(scoreCache, worst, recruitmentId).composite()) {
                    current.remove(worst);
                    current.add(studentId);
                    free.add(worst);
                    break;
                }
            }
            nextIndex.put(studentId, index);
        }

        for (Map.Entry<Long, List<Long>> entry : holders.entrySet()) {
            RecruitmentView recruitment = recruitmentRepository.findViewById(entry.getKey());
            for (Long studentId : entry.getValue()) {
                ApplicantScore score = score(scoreCache, studentId, entry.getKey());
                User user = userRepository.findById(studentId);
                StableMatchView.Pair pair = new StableMatchView.Pair();
                pair.setUserId(studentId);
                pair.setRealName(user == null ? "未知学生" : user.getRealName());
                pair.setCollege(user == null ? null : user.getCollege());
                pair.setRecruitmentId(entry.getKey());
                pair.setPositionName(recruitment == null ? null : recruitment.getPositionName());
                pair.setMatchScore(Math.round(score.match() * 10) / 10.0);
                pair.setAssessmentScore(score.assessment());
                pair.setHasAssessment(score.hasAssessment());
                pair.setScore(score.composite());
                result.getPairs().add(pair);
            }
        }
        result.getPairs().sort(Comparator.comparingDouble(StableMatchView.Pair::getScore).reversed());
        result.setMatchedCount(result.getPairs().size());
        return result;
    }

    private ApplicantScore score(Map<String, ApplicantScore> cache, Long userId, Long recruitmentId) {
        return cache.computeIfAbsent(userId + ":" + recruitmentId,
                key -> matchingService.evaluateApplicant(userId, recruitmentId));
    }
}
