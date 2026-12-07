package com.competition.team.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** AI 回答质量看板:反馈汇总与最近点踩回答 */
public record AiQualityView(long answeredTotal, long ratedTotal, long positiveTotal, long negativeTotal,
                            double positiveRate, List<AiFeedbackItem> negativeMessages) {

    /** 点踩回答明细,来源用于跳转知识原文 */
    public record AiFeedbackItem(Long id, String question, String answer, String userName, String mode,
                                 List<AiSourceView> sources, LocalDateTime createTime) {
    }
}
