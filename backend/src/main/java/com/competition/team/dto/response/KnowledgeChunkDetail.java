package com.competition.team.dto.response;

/** 知识库分块原文详情(供 AI 来源查看) */
public record KnowledgeChunkDetail(Long id,
                                   Long documentId,
                                   String title,
                                   Integer seqNo,
                                   String content,
                                   Integer chunkCount) {
}
