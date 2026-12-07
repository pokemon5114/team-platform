package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** 知识库文档详情(含正文) */
@Data
public class KnowledgeDocumentDetail {
    private Long id;
    private String title;
    private String category;
    private String content;
    private String sourceType;
    private Long sourceId;
    private Long uploaderId;
    private String uploaderName;
    private Integer chunkCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
