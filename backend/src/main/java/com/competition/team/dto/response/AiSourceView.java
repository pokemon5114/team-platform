package com.competition.team.dto.response;

/** AI 回答引用的知识来源片段(带分块 id,便于查看原文) */
public record AiSourceView(Long chunkId,
                           Long documentId,
                           String title,
                           Integer seqNo,
                           String snippet,
                           double score) {
}
