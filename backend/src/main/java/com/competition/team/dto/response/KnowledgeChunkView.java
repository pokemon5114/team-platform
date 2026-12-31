package com.competition.team.dto.response;

import lombok.Data;

/** 知识库分块检索行(带文档标题) */
@Data
public class KnowledgeChunkView {
    private Long id;
    private Long documentId;
    private String title;
    private Integer seqNo;
    private String content;
    private String embedding;
}
