package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 知识库分块 */
@Data
public class KnowledgeChunk {
    private Long id;
    private Long documentId;
    private Integer seqNo;
    private String content;
    /** 向量 JSON 数组,未配置大模型时为空 */
    private String embedding;
    private String keywords;
    private LocalDateTime createTime;
}
