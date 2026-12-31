package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 候选人沟通消息
 */
@Data
public class RecruitmentChatMessage {
    private Long id;
    private Long chatId;
    private Long senderId;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
}
