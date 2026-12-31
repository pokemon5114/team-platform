package com.competition.team.matching;

/**
 * 人岗匹配四维得分(总分 0-100)
 * 技能 50% / 方向(学院) 20% / 投入时间 15% / 竞赛类型 15%
 */
public record MatchScore(
        double total,
        double skill,
        double direction,
        double time,
        double competitionType) {
}
