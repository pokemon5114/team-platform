package com.competition.team.matching;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Component;

/**
 * 匹配引擎:按设计报告的四维权重计算人岗匹配分(0-100)
 *
 * <p>权重可由 {@link MatchingWeights} 覆盖(管理后台「规则配置」可调),
 * 默认权重取自报告 5.6:技能 50% / 方向 20% / 时间 15% / 竞赛类型 15%。
 */
@Component
public class MatchingEngine {

    /**
     * 按默认权重计算人岗匹配分。
     *
     * @param requiredTags          岗位技能要求
     * @param userTags              用户技能标签
     * @param sameCollege           是否与团队负责人同学院(方向一致)
     * @param weeklyHours           每周可投入时间
     * @param sameCompetitionType   是否有同类竞赛经历
     */
    public MatchScore score(List<String> requiredTags, Set<String> userTags,
                            boolean sameCollege, int weeklyHours, boolean sameCompetitionType) {
        return score(requiredTags, userTags, Map.of(), sameCollege, weeklyHours, sameCompetitionType,
                MatchingWeights.defaults());
    }

    /**
     * 按默认权重、计入技能熟练度计算人岗匹配分。
     *
     * @param proficiency 标签名 → 熟练度 1-5;为空时等价于未声明熟练度
     */
    public MatchScore score(List<String> requiredTags, Set<String> userTags,
                            Map<String, Integer> proficiency,
                            boolean sameCollege, int weeklyHours, boolean sameCompetitionType) {
        return score(requiredTags, userTags, proficiency, sameCollege, weeklyHours, sameCompetitionType,
                MatchingWeights.defaults());
    }

    /**
     * 完整计算:权重可配置,技能命中按熟练度加权。
     *
     * <p>熟练度加权以「一般熟练(3 级)」为基准 1.0,因此未声明熟练度的历史数据
     * 计算结果与原「命中比例」完全一致,不会影响既有功能与演示数据。
     */
    public MatchScore score(List<String> requiredTags, Set<String> userTags,
                            Map<String, Integer> proficiency,
                            boolean sameCollege, int weeklyHours, boolean sameCompetitionType,
                            MatchingWeights weights) {
        MatchingWeights w = weights == null ? MatchingWeights.defaults() : weights;
        double skill = TagMatcher.weightedMatchRatio(requiredTags, userTags, proficiency) * w.skill();
        double direction = sameCollege ? w.direction() : 0;
        double time = Math.min(Math.max(weeklyHours, 0), MatchingRule.FULL_HOURS)
                / (double) MatchingRule.FULL_HOURS * w.hours();
        double competitionType = sameCompetitionType ? w.competitionType() : 0;
        double total = Math.min(100, skill + direction + time + competitionType);
        return new MatchScore(Math.round(total * 10) / 10.0,
                Math.round(skill * 10) / 10.0,
                Math.round(direction * 10) / 10.0,
                Math.round(time * 10) / 10.0,
                Math.round(competitionType * 10) / 10.0);
    }
}
