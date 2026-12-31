package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 私聊消息 */
@Data
public class DirectChatMessage {
    private Long id;
    private Long chatId;
    private Long senderId;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
}
