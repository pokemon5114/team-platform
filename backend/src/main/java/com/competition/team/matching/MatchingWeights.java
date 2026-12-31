package com.competition.team.matching;

/**
 * 匹配算法四维权重(报告 5.6:w1=0.5、w2=0.2、w3=0.15、w4=0.15)
 *
 * <p>权重以百分制表示,便于在管理后台「规则配置」中直接调整;
 * 合计不必为 100,匹配总分仍会被截断到 100。
 *
 * @param skill           技能匹配度权重(默认 50)
 * @param direction       方向一致(同学院)权重(默认 20)
 * @param hours           每周可投入时间权重(默认 15)
 * @param competitionType 同类竞赛经历权重(默认 15)
 */
public record MatchingWeights(double skill, double direction, double hours, double competitionType) {

    /** 报告默认权重 */
    public static MatchingWeights defaults() {
        return new MatchingWeights(MatchingRule.W_SKILL, MatchingRule.W_DIRECTION,
                MatchingRule.W_HOURS, MatchingRule.W_COMPETITION_TYPE);
    }
}
