package com.competition.team.matching;

/**
 * 匹配规则:四维权重(依据《系统分析与设计报告》)
 */
public final class MatchingRule {

    private MatchingRule() {
    }

    /** 技能标签匹配度权重 */
    public static final double W_SKILL = 50;
    /** 方向一致(同学院)权重 */
    public static final double W_DIRECTION = 20;
    /** 每周可投入时间权重(满 20 小时得满分) */
    public static final double W_HOURS = 15;
    /** 同类竞赛经历权重 */
    public static final double W_COMPETITION_TYPE = 15;
    /** 满分投入小时数 */
    public static final int FULL_HOURS = 20;
}
