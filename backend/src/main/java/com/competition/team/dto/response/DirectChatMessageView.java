package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** 私聊消息视图 */
@Data
public class DirectChatMessageView {
    private Long id;
    private Long chatId;
    private Long senderId;
    private String senderName;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
    /** 对端用户 id(仅发送时回填,供实时推送) */
    private Long peerId;
}
