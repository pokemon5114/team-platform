package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 知识库文档(AI 助手的检索来源) */
@Data
public class KnowledgeDocument {
    private Long id;
    private String title;
    private String category;
    private String content;
    /** 来源:MANUAL 手工录入 / FILE 上传文件 / COMPETITION 竞赛同步 / ACHIEVEMENT 成果同步 */
    private String sourceType;
    private Long sourceId;
    private Long uploaderId;
    private Integer chunkCount;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
