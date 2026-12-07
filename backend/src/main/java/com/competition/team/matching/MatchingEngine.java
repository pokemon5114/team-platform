package com.competition.team.matching;

import java.util.List;
import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * 匹配引擎:按设计报告的四维权重计算人岗匹配分(0-100)
 */
@Component
public class MatchingEngine {

    /**
     * @param requiredTags          岗位技能要求
     * @param userTags              用户技能标签
     * @param sameCollege           是否与团队负责人同学院(方向一致)
     * @param weeklyHours           每周可投入时间
     * @param sameCompetitionType   是否有同类竞赛经历
     */
    public MatchScore score(List<String> requiredTags, Set<String> userTags,
                            boolean sameCollege, int weeklyHours, boolean sameCompetitionType) {
        double skill = TagMatcher.matchRatio(requiredTags, userTags) * MatchingRule.W_SKILL;
        double direction = sameCollege ? MatchingRule.W_DIRECTION : 0;
        double time = Math.min(Math.max(weeklyHours, 0), MatchingRule.FULL_HOURS)
                / (double) MatchingRule.FULL_HOURS * MatchingRule.W_HOURS;
        double competitionType = sameCompetitionType ? MatchingRule.W_COMPETITION_TYPE : 0;
        double total = Math.min(100, skill + direction + time + competitionType);
        return new MatchScore(Math.round(total * 10) / 10.0,
                Math.round(skill * 10) / 10.0,
                Math.round(direction * 10) / 10.0,
                Math.round(time * 10) / 10.0,
                Math.round(competitionType * 10) / 10.0);
    }
}
