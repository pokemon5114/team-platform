package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 候选人沟通消息视图
 */
@Data
public class RecruitmentChatMessageView {
    private Long id;
    private Long chatId;
    private Long senderId;
    private String senderName;
    private String content;
    private Boolean isRead;
    private LocalDateTime createTime;
    /** 对端用户 id(用于实时推送给对方),仅发送时回填 */
    private Long peerId;
}
