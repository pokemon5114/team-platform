package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** AI 点踩回答查询行(含提问人与问题原文) */
@Data
public class AiFeedbackRow {
    private Long id;
    private String userName;
    private String question;
    private String answer;
    private String mode;
    private String sources;
    private LocalDateTime createTime;
}
