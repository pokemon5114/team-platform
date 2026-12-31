package com.competition.team.service.impl;

import com.competition.team.common.Constants;
import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.dto.response.CandidateResponse;
import com.competition.team.dto.response.MatchExplanationResponse;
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
import com.competition.team.matching.MatchingRule;
import com.competition.team.matching.MatchingWeights;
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
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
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
        Map<String, Integer> proficiency = proficiencyOf(userId);
        AbilityProfile profile = abilityProfileRepository.findByUserId(userId);
        int weeklyHours = profile == null || profile.getWeeklyHours() == null ? 0 : profile.getWeeklyHours();
        Set<String> userCategories = new LinkedHashSet<>(teamRepository.findCompetitionCategoriesByUser(userId));
        MatchingWeights weights = currentWeights();

        return recruitmentRepository.findCandidatesForUser(userId).stream()
                .map(candidate -> {
                    List<String> required = JsonUtils.parseList(candidate.getSkillRequirements());
                    Team team = teamRepository.findById(candidate.getTeamId());
                    User leader = team == null ? null : userRepository.findById(team.getLeaderId());
                    boolean sameCollege = leader != null && StringUtils.hasText(user.getCollege())
                            && user.getCollege().equals(leader.getCollege());
                    boolean sameType = isSameCompetitionType(team, userCategories);
                    MatchScore score = matchingEngine.score(required, userTags, proficiency,
                            sameCollege, weeklyHours, sameType, weights);
                    List<String> matched = TagMatcher.matchedTags(required, userTags);
                    List<String> missing = TagMatcher.missingTags(required, userTags);
                    RecruitmentResponse view = RecruitmentResponse.from(candidate);
                    return new RecommendationResponse(view, score.total(), matched, missing,
                            RecommendationResponse.levelOf(score.total()),
                            RecommendationResponse.reasonOf(matched, score.total()));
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
        MatchingWeights weights = currentWeights();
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
            Map<String, Integer> proficiency = proficiencyOf(candidate.getId());
            AbilityProfile profile = abilityProfileRepository.findByUserId(candidate.getId());
            int weeklyHours = profile == null || profile.getWeeklyHours() == null ? 0 : profile.getWeeklyHours();
            boolean sameCollege = leader != null && StringUtils.hasText(leader.getCollege())
                    && leader.getCollege().equals(candidate.getCollege());
            Set<String> ownCategories = new LinkedHashSet<>(
                    teamRepository.findCompetitionCategoriesByUser(candidate.getId()));
            boolean sameType = !teamCategories.isEmpty() && ownCategories.stream().anyMatch(teamCategories::contains);
            MatchScore score = matchingEngine.score(required, tags, proficiency,
                    sameCollege, weeklyHours, sameType, weights);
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
                tags, proficiencyOf(applicantId), sameCollege, weeklyHours, sameType,
                currentWeights()).total();
        Double assessment = assessmentService.scoreFor(applicantId, recruitmentId);
        return new ApplicantScore(match, assessment, assessment != null, composite(match, assessment));
    }

    @Override
    public MatchExplanationResponse explain(Long userId, Long recruitmentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募岗位不存在");
        }
        Team team = teamRepository.findById(recruitment.getTeamId());
        User leader = team == null ? null : userRepository.findById(team.getLeaderId());
        User applicant = userRepository.findById(userId);

        List<String> required = JsonUtils.parseList(recruitment.getSkillRequirements());
        List<com.competition.team.entity.SkillTag> tagViews =
                userSkillTagRepository.findTagsWithProficiencyByUserId(userId);
        Set<String> tags = tagViews.stream()
                .map(com.competition.team.entity.SkillTag::getTagName)
                .collect(Collectors.toCollection(LinkedHashSet::new));
        Map<String, Integer> proficiency = proficiencyOf(userId);

        AbilityProfile profile = abilityProfileRepository.findByUserId(userId);
        int weeklyHours = profile == null || profile.getWeeklyHours() == null ? 0 : profile.getWeeklyHours();
        boolean sameCollege = leader != null && applicant != null && StringUtils.hasText(applicant.getCollege())
                && applicant.getCollege().equals(leader.getCollege());
        Set<String> ownCategories = new LinkedHashSet<>(teamRepository.findCompetitionCategoriesByUser(userId));
        boolean sameType = isSameCompetitionType(team, ownCategories);

        MatchingWeights weights = currentWeights();
        MatchScore score = matchingEngine.score(required, tags, proficiency,
                sameCollege, weeklyHours, sameType, weights);
        Double assessment = assessmentService.scoreFor(userId, recruitmentId);

        MatchExplanationResponse response = new MatchExplanationResponse();
        response.setRecruitmentId(recruitmentId);
        response.setPositionName(recruitment.getPositionName());
        response.setTeamName(team == null ? null : team.getName());
        response.setMatchScore(score.total());
        response.setCompositeScore(composite(score.total(), assessment));
        response.setAssessmentScore(assessment);
        response.setHasAssessment(assessment != null);
        response.setSkillScore(score.skill());
        response.setDirectionScore(score.direction());
        response.setTimeScore(score.time());
        response.setTypeScore(score.competitionType());
        response.setMatchedTags(TagMatcher.matchedTags(required, tags));
        response.setMissingTags(TagMatcher.missingTags(required, tags));

        // 命中技能的熟练度明细
        for (com.competition.team.entity.SkillTag tag : tagViews) {
            if (!response.getMatchedTags().contains(tag.getTagName())) {
                continue;
            }
            MatchExplanationResponse.TagProficiency item = new MatchExplanationResponse.TagProficiency();
            item.setTagName(tag.getTagName());
            int value = tag.getProficiency() == null ? TagMatcher.DEFAULT_PROFICIENCY : tag.getProficiency();
            item.setProficiency(value);
            item.setProficiencyLabel(proficiencyLabel(value));
            response.getTagProficiencies().add(item);
        }

        // 四维解读
        response.getDimensionNotes().add(dimensionNote("skill", "技能匹配", score.skill(),
                weights.skill(), buildSkillNote(required, response.getMatchedTags(), response.getMissingTags())));
        response.getDimensionNotes().add(dimensionNote("direction", "方向一致", score.direction(),
                weights.direction(), sameCollege
                        ? "你与团队负责人同属" + (applicant == null ? "同一" : applicant.getCollege())
                          + ",研究方向一致,协作成本低"
                        : "你与团队负责人不在同一学院,方向契合度未得分,可关注对方团队的技术路线"));
        response.getDimensionNotes().add(dimensionNote("time", "时间投入", score.time(),
                weights.hours(), weeklyHours > 0
                        ? "你每周可投入 " + weeklyHours + " 小时,占满额 " + MatchingRule.FULL_HOURS
                          + " 小时的 " + Math.round(weeklyHours * 100.0 / MatchingRule.FULL_HOURS) + "%"
                        : "你还没填写每周可投入时间,该维度暂未得分,请到个人中心补充"));
        response.getDimensionNotes().add(dimensionNote("type", "竞赛类型", score.competitionType(),
                weights.competitionType(), sameType
                        ? "你参与过同类型竞赛,有相关经验可直接复用"
                        : "你暂无同类竞赛经历,加入后可从零积累该方向经验"));

        // 改进建议
        if (!response.getMissingTags().isEmpty()) {
            response.getSuggestions().add("补齐岗位要求的「"
                    + String.join("、", response.getMissingTags()) + "」,可显著提升技能匹配度");
        }
        if (weeklyHours <= 0) {
            response.getSuggestions().add("在个人中心填写每周可投入时间,时间维度即可开始计分");
        }
        if (!sameCollege) {
            response.getSuggestions().add("了解该团队的技术方向与你的兴趣点是否一致,必要时先与负责人沟通");
        }
        if (assessment == null) {
            response.getSuggestions().add("完成该岗位的能力测评,综合分将额外计入 40% 的测评权重");
        }
        if (response.getSuggestions().isEmpty()) {
            response.getSuggestions().add("你的能力画像与该岗位高度契合,可直接提交申请");
        }
        return response;
    }

    private MatchExplanationResponse.DimensionNote dimensionNote(String key, String label,
                                                                  double score, double maxScore, String description) {
        MatchExplanationResponse.DimensionNote note = new MatchExplanationResponse.DimensionNote();
        note.setKey(key);
        note.setLabel(label);
        note.setScore(Math.round(score * 10) / 10.0);
        note.setMaxScore(Math.round(maxScore * 10) / 10.0);
        note.setDescription(description);
        return note;
    }

    private String buildSkillNote(List<String> required, List<String> matched, List<String> missing) {
        if (required.isEmpty()) {
            return "该岗位未设置技能要求,技能维度按满分计";
        }
        if (matched.isEmpty()) {
            return "你尚未具备该岗位要求的任何技能,技能维度为 0 分";
        }
        return "已命中 " + matched.size() + "/" + required.size() + " 项技能要求"
                + (missing.isEmpty() ? ",技能完全覆盖" : ",还缺 " + missing.size() + " 项");
    }

    private String proficiencyLabel(int proficiency) {
        return switch (proficiency) {
            case 1 -> "了解";
            case 2 -> "熟悉";
            case 3 -> "一般熟练";
            case 4 -> "熟练";
            case 5 -> "精通";
            default -> "一般熟练";
        };
    }

    /** 读取用户的技能熟练度(标签名 → 熟练度 1-5);功能关闭时返回空表,等价于不参与加权 */
    private Map<String, Integer> proficiencyOf(Long userId) {
        if (!"ON".equalsIgnoreCase(systemConfigService.getString("match.proficiency.enabled"))) {
            return Map.of();
        }
        Map<String, Integer> proficiency = new HashMap<>();
        for (com.competition.team.entity.SkillTag tag
                : userSkillTagRepository.findTagsWithProficiencyByUserId(userId)) {
            if (tag.getTagName() != null && tag.getProficiency() != null) {
                proficiency.put(tag.getTagName(), tag.getProficiency());
            }
        }
        return proficiency;
    }

    /** 读取当前生效的四维权重(管理员可在「规则配置」中调整) */
    private MatchingWeights currentWeights() {
        return new MatchingWeights(
                weight("match.weight.skill", MatchingRule.W_SKILL),
                weight("match.weight.direction", MatchingRule.W_DIRECTION),
                weight("match.weight.hours", MatchingRule.W_HOURS),
                weight("match.weight.competition", MatchingRule.W_COMPETITION_TYPE));
    }

    private double weight(String key, double fallback) {
        double value = systemConfigService.getDouble(key);
        return value <= 0 ? fallback : value;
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
