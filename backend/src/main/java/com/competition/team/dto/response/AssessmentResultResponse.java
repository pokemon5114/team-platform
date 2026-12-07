package com.competition.team.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** 测评结果与学生侧测评记录 */
@Data
public class AssessmentResultResponse {
    private Long id;
    private Long recruitmentId;
    private String teamName;
    private String positionName;
    private Integer totalQuestions;
    /** 参与自动判分的客观题数 */
    private Integer objectiveTotal;
    /** 文字/开放题数,只记录作答不参与自动分 */
    private Integer subjectiveCount;
    private Integer correctCount;
    private BigDecimal score;
    private String status;
    private LocalDateTime submitTime;
}
