package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** 知识库文档列表项 */
@Data
public class KnowledgeDocumentView {
    private Long id;
    private String title;
    private String category;
    private String sourceType;
    private Long sourceId;
    private Long uploaderId;
    private String uploaderName;
    private Integer chunkCount;
    private Integer contentLength;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
