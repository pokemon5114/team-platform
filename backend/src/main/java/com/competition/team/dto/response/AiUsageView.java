package com.competition.team.dto.response;

import java.util.List;

/** AI 用量统计:调用规模、成功率、耗时、Token 估算与近期趋势 */
public record AiUsageView(long totalQuestions, long totalAnswers, long successAnswers, long fallbackAnswers,
                          long localAnswers, double successRate, long totalTokens, double avgLatencyMs,
                          long activeUsers, long todayQuestions, List<AiUsageTrendPoint> trend,
                          List<AiUsageUserRow> topUsers) {

    /** 单日用量趋势 */
    public record AiUsageTrendPoint(String date, long questions, long answers, long tokens, double avgLatencyMs) {
    }

    /** 用户提问排行 */
    public record AiUsageUserRow(String userName, long questions, long answers, long tokens) {
    }
}
