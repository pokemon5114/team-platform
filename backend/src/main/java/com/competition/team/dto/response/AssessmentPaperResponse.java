package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/** 测评试卷(不包含正确答案) */
@Data
public class AssessmentPaperResponse {
    private Long assessmentId;
    private Long recruitmentId;
    private String positionName;
    private int durationMinutes;
    private LocalDateTime startTime;
    /** 交卷截止时间(超时自动判为过期) */
    private LocalDateTime expiresAt;
    private List<Question> questions;

    @Data
    public static class Question {
        private Long id;
        /** CHOICE=单项选择, TEXT=文字/开放题 */
        private String type;
        private String question;
        private List<String> options;
    }
}
