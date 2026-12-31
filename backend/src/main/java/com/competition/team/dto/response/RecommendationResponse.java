package com.competition.team.dto.response;

import java.util.List;

/**
 * 个性化推荐响应
 *
 * <p>按《系统分析与设计报告》接口 44 的约定输出匹配结果与可解释信息:
 * 命中标签、缺失标签、匹配等级与一句话推荐理由。
 *
 * @param recruitment 推荐岗位详情
 * @param score       人岗匹配度总分 0-100
 * @param matchedTags 命中的技能标签
 * @param missingTags 尚缺少的技能标签
 * @param matchLevel  匹配等级 HIGH / MEDIUM / LOW
 * @param reason      一句话推荐理由
 */
public record RecommendationResponse(
        RecruitmentResponse recruitment,
        double score,
        List<String> matchedTags,
        List<String> missingTags,
        String matchLevel,
        String reason) {

    /** 兼容旧的三字段构造(测试与内部调用) */
    public RecommendationResponse(RecruitmentResponse recruitment, double score, List<String> matchedTags) {
        this(recruitment, score, matchedTags, List.of(), levelOf(score), reasonOf(matchedTags, score));
    }

    /** 按匹配度给出等级 */
    public static String levelOf(double score) {
        if (score >= 75) {
            return "HIGH";
        }
        return score >= 50 ? "MEDIUM" : "LOW";
    }

    /** 生成一句话推荐理由 */
    public static String reasonOf(List<String> matchedTags, double score) {
        int hit = matchedTags == null ? 0 : matchedTags.size();
        if (hit == 0) {
            return "该岗位暂未命中你的技能标签,可作为跨方向尝试";
        }
        return "你掌握了该岗位要求的 " + hit + " 项技能,命中标签熟练度较高,匹配度 "
                + Math.round(score * 10) / 10.0;
    }
}
