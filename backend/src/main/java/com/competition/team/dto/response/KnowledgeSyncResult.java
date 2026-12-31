package com.competition.team.dto.response;

/** 知识库与平台数据同步结果 */
public record KnowledgeSyncResult(int competitionDocuments,
                                  int achievementDocuments,
                                  long totalDocuments,
                                  long totalChunks) {
}
