package com.competition.team.dto.response;

/** 知识库概览,含自动同步状态与最近一次同步结果 */
public record KnowledgeStats(long totalDocuments, long totalChunks, long platformDocuments,
                             boolean syncEnabled, String syncCron,
                             String lastSyncTime, String lastSyncStatus, String lastSyncResult) {
}
