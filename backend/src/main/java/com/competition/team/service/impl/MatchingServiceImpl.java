package com.competition.team.service.impl;

import com.competition.team.common.Constants;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.dto.response.CandidateResponse;
import com.competition.team.dto.response.RecommendationResponse;
import com.competition.team.dto.response.RecruitmentResponse;
import com.competition.team.entity.AbilityProfile;
import com.competition.team.entity.Competition;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.Team;
import com.competition.team.entity.User;
import com.competition.team.matching.ApplicantScore;
import com.competition.team.matching.MatchScore;
import com.competition.team.matching.MatchingEngine;
import com.competition.team.matching.TagMatcher;
import com.competition.team.repository.AbilityProfileRepository;
import com.competition.team.repository.CompetitionRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.TeamRepository;
import com.competition.team.repository.UserRepository;
import com.competition.team.repository.UserSkillTagRepository;
import com.competition.team.service.interfaces.AssessmentService;
import com.competition.team.service.interfaces.MatchingService;
import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MatchingServiceImpl implements MatchingService {

    private final RecruitmentRepository recruitmentRepository;
    private final UserSkillTagRepository userSkillTagRepository;
    private final AbilityProfileRepository abilityProfileRepository;
    private final UserRepository userRepository;
    private final TeamRepository teamRepository;
    private final CompetitionRepository competitionRepository;
    private final MatchingEngine matchingEngine;
    private final AssessmentService assessmentService;
    private final SystemConfigService systemConfigService;

    @Override
    public List<RecommendationResponse> recommendForUser(Long userId) {
        User user = userRepository.findById(userId);
        if (user == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "用户不存在");
        }
        Set<String> userTags = userSkillTagRepository.findTagsByUserId(userId).stream()
                .map(tag -> tag.getTagName())
                .collect(Collectors.toSet());
        AbilityProfile profile = abilityProfileRepository.findByUserId(userId);
        int weeklyHours = profile == null || profile.getWeeklyHours() == null ? 0 : profile.getWeeklyHours();
        Set<String> userCategories = new LinkedHashSet<>(teamRepository.findCompetitionCategoriesByUser(userId));

        return recruitmentRepository.findCandidatesForUser(userId).stream()
                .map(candidate -> {
                    List<String> required = JsonUtils.parseList(candidate.getSkillRequirements());
                    Team team = teamRepository.findById(candidate.getTeamId());
                    User leader = team == null ? null : userRepository.findById(team.getLeaderId());
                    boolean sameCollege = leader != null && StringUtils.hasText(user.getCollege())
                            && user.getCollege().equals(leader.getCollege());
                    boolean sameType = isSameCompetitionType(team, userCategories);
                    MatchScore score = matchingEngine.score(required, userTags, sameCollege, weeklyHours, sameType);
                    List<String> matched = TagMatcher.matchedTags(required, userTags);
                    RecruitmentResponse view = RecruitmentResponse.from(candidate);
                    return new RecommendationResponse(view, score.total(), matched);
                })
                .sorted(Comparator.comparingDouble(RecommendationResponse::score).reversed())
                .limit(Constants.RECOMMENDATION_LIMIT)
                .toList();
    }

    @Override
    public List<CandidateResponse> recommendCandidates(Long leaderId, Long teamId, Long recruitmentId) {
        Team team = teamRepository.findById(teamId);
        if (team == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "团队不存在");
        }
        if (!team.getLeaderId().equals(leaderId)) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅团队负责人可查看候选人推荐");
        }
        User leader = userRepository.findById(leaderId);
        List<String> required = resolveRequiredTags(teamId, recruitmentId);
        Set<String> teamCategories = new LinkedHashSet<>();
        if (team.getCompetitionId() != null) {
            Competition competition = competitionRepository.findById(team.getCompetitionId());
            if (competition != null && StringUtils.hasText(competition.getCategory())) {
                teamCategories.add(competition.getCategory());
            }
        }

        List<CandidateResponse> result = new ArrayList<>();
        for (User candidate : userRepository.findCandidatesForTeam(teamId, leaderId)) {
            if (candidate.getRole() == com.competition.team.entity.enums.UserRole.ADMIN
                    || candidate.getRole() == com.competition.team.entity.enums.UserRole.TEACHER) {
                continue;
            }
            Set<String> tags = userSkillTagRepository.findTagsByUserId(candidate.getId()).stream()
                    .map(tag -> tag.getTagName())
                    .collect(Collectors.toSet());
            // 没有任何技能标签的空白档案不进入推荐榜,避免出现“全 0 分但综合分虚高”的误导
            if (tags.isEmpty()) {
                continue;
            }
            AbilityProfile profile = abilityProfileRepository.findByUserId(candidate.getId());
            int weeklyHours = profile == null || profile.getWeeklyHours() == null ? 0 : profile.getWeeklyHours();
            boolean sameCollege = leader != null && StringUtils.hasText(leader.getCollege())
                    && leader.getCollege().equals(candidate.getCollege());
            Set<String> ownCategories = new LinkedHashSet<>(
                    teamRepository.findCompetitionCategoriesByUser(candidate.getId()));
            boolean sameType = !teamCategories.isEmpty() && ownCategories.stream().anyMatch(teamCategories::contains);
            MatchScore score = matchingEngine.score(required, tags, sameCollege, weeklyHours, sameType);
            Double assessment = recruitmentId == null
                    ? assessmentService.maxScore(candidate.getId())
                    : assessmentService.scoreFor(candidate.getId(), recruitmentId);

            CandidateResponse response = new CandidateResponse();
            response.setUserId(candidate.getId());
            response.setUsername(candidate.getUsername());
            response.setRealName(candidate.getRealName());
            response.setCollege(candidate.getCollege());
            response.setGrade(candidate.getGrade());
            response.setEmail(candidate.getEmail());
            response.setSelfIntro(profile == null ? null : profile.getSelfIntro());
            response.setWeeklyHours(weeklyHours);
            response.setTags(new ArrayList<>(tags));
            response.setMatchedTags(TagMatcher.matchedTags(required, tags));
            response.setScore(score.total());
            response.setSkillScore(score.skill());
            response.setDirectionScore(score.direction());
            response.setTimeScore(score.time());
            response.setTypeScore(score.competitionType());
            response.setAssessmentScore(assessment);
            response.setHasAssessment(assessment != null);
            response.setCompositeScore(composite(score.total(), assessment));
            result.add(response);
        }
        return result.stream()
                .sorted(Comparator.comparingDouble(CandidateResponse::getCompositeScore).reversed())
                .limit(Constants.RECOMMENDATION_LIMIT)
                .toList();
    }

    @Override
    public double scoreApplicant(Long applicantId, Long recruitmentId) {
        return evaluateApplicant(applicantId, recruitmentId).match();
    }

    @Override
    public ApplicantScore evaluateApplicant(Long applicantId, Long recruitmentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        User applicant = userRepository.findById(applicantId);
        if (recruitment == null || applicant == null) {
            return new ApplicantScore(0d, null, false, 0d);
        }
        Team team = teamRepository.findById(recruitment.getTeamId());
        User leader = team == null ? null : userRepository.findById(team.getLeaderId());
        Set<String> tags = userSkillTagRepository.findTagsByUserId(applicantId).stream()
                .map(tag -> tag.getTagName())
                .collect(Collectors.toSet());
        AbilityProfile profile = abilityProfileRepository.findByUserId(applicantId);
        int weeklyHours = profile == null || profile.getWeeklyHours() == null ? 0 : profile.getWeeklyHours();
        boolean sameCollege = leader != null && StringUtils.hasText(leader.getCollege())
                && leader.getCollege().equals(applicant.getCollege());
        Set<String> ownCategories = new LinkedHashSet<>(
                teamRepository.findCompetitionCategoriesByUser(applicantId));
        boolean sameType = isSameCompetitionType(team, ownCategories);
        double match = matchingEngine.score(JsonUtils.parseList(recruitment.getSkillRequirements()),
                tags, sameCollege, weeklyHours, sameType).total();
        Double assessment = assessmentService.scoreFor(applicantId, recruitmentId);
        return new ApplicantScore(match, assessment, assessment != null, composite(match, assessment));
    }

    /** 综合分:匹配度与测评分按平台配置的权重加权 */
    private double composite(double match, Double assessment) {
        double matchWeight = systemConfigService.getDouble("composite.weight.match");
        double assessmentWeight = systemConfigService.getDouble("composite.weight.assessment");
        if (matchWeight <= 0 && assessmentWeight <= 0) {
            matchWeight = 0.6;
            assessmentWeight = 0.4;
        }
        double total = match * matchWeight + (assessment == null ? 0 : assessment) * assessmentWeight;
        return Math.round(total * 10) / 10.0;
    }

    private List<String> resolveRequiredTags(Long teamId, Long recruitmentId) {
        if (recruitmentId != null) {
            Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
            if (recruitment == null || !recruitment.getTeamId().equals(teamId)) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "关联招募岗位不属于该团队");
            }
            return JsonUtils.parseList(recruitment.getSkillRequirements());
        }
        Set<String> merged = new LinkedHashSet<>();
        recruitmentRepository.findByTeamId(teamId).stream()
                .filter(view -> "OPEN".equals(String.valueOf(view.getStatus())))
                .forEach(view -> merged.addAll(JsonUtils.parseList(view.getSkillRequirements())));
        return new ArrayList<>(merged);
    }

    private boolean isSameCompetitionType(Team team, Set<String> userCategories) {
        if (team == null || team.getCompetitionId() == null || userCategories.isEmpty()) {
            return false;
        }
        Competition competition = competitionRepository.findById(team.getCompetitionId());
        return competition != null && StringUtils.hasText(competition.getCategory())
                && userCategories.contains(competition.getCategory());
    }
}
