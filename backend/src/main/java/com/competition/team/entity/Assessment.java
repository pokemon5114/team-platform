package com.competition.team.entity;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 能力测评记录 */
@Data
public class Assessment {
    private Long id;
    private Long userId;
    private Long recruitmentId;
    /** 本次抽中的题目 ID,逗号分隔,保证重进试卷题目一致 */
    private String questionIds;
    private Integer totalQuestions;
    private Integer correctCount;
    private BigDecimal score;
    private String status;
    private LocalDateTime startTime;
    private LocalDateTime submitTime;
}
