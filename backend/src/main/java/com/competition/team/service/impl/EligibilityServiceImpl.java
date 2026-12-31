package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.JsonUtils;
import com.competition.team.dto.response.EligibilityResponse;
import com.competition.team.entity.AbilityProfile;
import com.competition.team.entity.Application;
import com.competition.team.entity.Recruitment;
import com.competition.team.matching.ApplicantScore;
import com.competition.team.matching.TagMatcher;
import com.competition.team.repository.AbilityProfileRepository;
import com.competition.team.repository.ApplicationRepository;
import com.competition.team.repository.RecruitmentRepository;
import com.competition.team.repository.UserSkillTagRepository;
import com.competition.team.service.interfaces.EligibilityService;
import com.competition.team.service.interfaces.MatchingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class EligibilityServiceImpl implements EligibilityService {

    /** 岗位技能覆盖率门槛 */
    public static final double MIN_SKILL_COVERAGE = 0.3;
    /** 能力档案完整度门槛 */
    public static final int MIN_PROFILE_COMPLETENESS = 60;

    private final RecruitmentRepository recruitmentRepository;
    private final ApplicationRepository applicationRepository;
    private final UserSkillTagRepository userSkillTagRepository;
    private final AbilityProfileRepository abilityProfileRepository;
    private final MatchingService matchingService;

    @Override
    public EligibilityResponse check(Long userId, Long recruitmentId) {
        Recruitment recruitment = recruitmentRepository.findById(recruitmentId);
        if (recruitment == null) {
            throw BusinessException.of(ErrorCode.NOT_FOUND, "招募岗位不存在");
        }
        Set<String> userTags = userSkillTagRepository.findTagsByUserId(userId).stream()
                .map(tag -> tag.getTagName())
                .collect(Collectors.toCollection(LinkedHashSet::new));
        List<String> required = JsonUtils.parseList(recruitment.getSkillRequirements());
        int approved = applicationRepository.countByRecruitmentAndStatus(recruitmentId, "APPROVED");
        int waitlist = applicationRepository.countByRecruitmentAndStatus(recruitmentId, "WAITLIST");
        int needed = recruitment.getNeededNumber() == null ? 0 : recruitment.getNeededNumber();
        int remaining = Math.max(0, needed - approved);

        EligibilityResponse response = new EligibilityResponse();
        response.setMatchedTags(TagMatcher.matchedTags(required, userTags));
        response.setMissingTags(TagMatcher.missingTags(required, userTags));
        response.setSkillCoverage(required.isEmpty() ? 1.0 : round(
                response.getMatchedTags().size() * 1.0 / required.size()));
        response.setProfileCompleteness(profileCompleteness(userId));
        response.setApprovedNumber(approved);
        response.setNeededNumber(needed);
        response.setWaitlistCount(waitlist);
        response.setRemainingSlots(remaining);
        response.setWaitlistOnly(remaining <= 0);

        if (!required.isEmpty() && response.getSkillCoverage() < MIN_SKILL_COVERAGE) {
            response.getBlockers().add("岗位技能覆盖不足:你已具备 " + response.getMatchedTags().size() + "/"
                    + required.size() + " 项,还缺少「" + String.join("、", response.getMissingTags())
                    + "」;请先在个人能力档案中补充对应技能标签");
        }
        if (response.getProfileCompleteness() < MIN_PROFILE_COMPLETENESS) {
            response.getBlockers().add("能力档案完整度仅 " + response.getProfileCompleteness()
                    + "%(需 ≥" + MIN_PROFILE_COMPLETENESS
                    + "%):请补充自我简介、项目经历、获奖经历、每周可投入时间与技能标签");
        }
        Application active = applicationRepository.findActiveByUserAndTeam(userId, recruitment.getTeamId());
        if (active != null) {
            response.getBlockers().add("你在该团队已有有效申请(" + statusText(active.getStatus().name())
                    + "),请勿重复提交");
        }

        ApplicantScore score = matchingService.evaluateApplicant(userId, recruitmentId);
        response.setMatchScore(round(score.match()));
        response.setHasAssessment(score.hasAssessment());
        response.setAssessmentScore(score.assessment());
        response.setCompositeScore(score.composite());
        String mode = recruitment.getAssessmentMode() == null ? "REQUIRED" : recruitment.getAssessmentMode();
        response.setAssessmentMode(mode);
        response.setAssessmentRequired("REQUIRED".equals(mode));
        if ("REQUIRED".equals(mode) && !score.hasAssessment()) {
            response.getBlockers().add("该岗位要求先完成能力测评:请先在「能力测评」中完成并提交该岗位试卷");
        }
        response.setEligible(response.getBlockers().isEmpty());
        return response;
    }

    private int profileCompleteness(Long userId) {
        AbilityProfile profile = abilityProfileRepository.findByUserId(userId);
        int score = 0;
        if (profile != null) {
            if (StringUtils.hasText(profile.getSelfIntro())) {
                score += 20;
            }
            if (StringUtils.hasText(profile.getProjectExp())) {
                score += 20;
            }
            if (StringUtils.hasText(profile.getAwardRecord())) {
                score += 15;
            }
            if (profile.getWeeklyHours() != null && profile.getWeeklyHours() > 0) {
                score += 15;
            }
        }
        int tags = userSkillTagRepository.findTagsByUserId(userId).size();
        if (tags >= 2) {
            score += 30;
        } else if (tags == 1) {
            score += 15;
        }
        return score;
    }

    private String statusText(String status) {
        return switch (status) {
            case "PENDING" -> "待审核";
            case "WAITLIST" -> "候补中";
            case "APPROVED" -> "已通过";
            default -> "处理中";
        };
    }

    private double round(double value) {
        return Math.round(value * 100) / 100.0;
    }
}
