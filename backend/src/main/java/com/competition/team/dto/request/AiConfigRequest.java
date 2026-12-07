package com.competition.team.dto.request;

/** AI 配置保存请求;apiKey 留空表示保持原密钥不变 */
public record AiConfigRequest(Boolean enabled,
                              String apiBase,
                              String apiKey,
                              String model,
                              String embeddingModel,
                              Integer maxContextChunks,
                              Integer chunkSize,
                              Integer chunkOverlap,
                              Double keywordThreshold,
                              Double hybridThreshold,
                              Integer maxChunksPerDocument) {
}
