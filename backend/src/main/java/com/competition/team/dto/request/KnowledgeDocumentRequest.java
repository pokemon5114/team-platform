package com.competition.team.dto.request;

/** 知识库文档新增/编辑请求 */
public record KnowledgeDocumentRequest(String title,
                                       String category,
                                       String content,
                                       String sourceType,
                                       Long sourceId) {
}
