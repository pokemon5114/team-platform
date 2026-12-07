package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 项目团队群聊消息 */
@Data
public class TeamChatMessage {
    private Long id;
    private Long teamId;
    private Long userId;
    private String content;
    private LocalDateTime createTime;
}
