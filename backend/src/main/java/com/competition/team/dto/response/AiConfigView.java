package com.competition.team.dto.response;

/** AI 配置(密钥脱敏展示) */
public record AiConfigView(boolean enabled,
                           String apiBase,
                           String apiKeyMasked,
                           boolean keyConfigured,
                           String model,
                           String embeddingModel,
                           int maxContextChunks,
                           int chunkSize,
                           int chunkOverlap,
                           double keywordThreshold,
                           double hybridThreshold,
                           int maxChunksPerDocument) {
}
