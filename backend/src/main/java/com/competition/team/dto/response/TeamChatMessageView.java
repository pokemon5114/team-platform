package com.competition.team.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 项目团队群聊消息视图 */
@Data
@AllArgsConstructor
public class TeamChatMessageView {
    private Long id;
    private Long teamId;
    private Long userId;
    private String userName;
    private String content;
    private LocalDateTime createTime;
}
