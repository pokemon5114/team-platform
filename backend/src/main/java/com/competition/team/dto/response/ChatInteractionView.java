package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** 聊天互动请求视图 */
@Data
public class ChatInteractionView {
    private Long id;
    private Long chatId;
    /** 会话类型:DIRECT 私聊 / RECRUITMENT 岗位会话 */
    private String chatKind;
    private Long initiatorId;
    private String initiatorName;
    private Long peerId;
    private String peerName;
    /** 互动类型:VIDEO / VOICE / SCREEN / INTERVIEW */
    private String type;
    /** 互动类型的中文名称 */
    private String typeLabel;
    private String title;
    /** 状态:PENDING / ACCEPTED / REJECTED / CANCELLED / EXPIRED */
    private String status;
    private LocalDateTime scheduleAt;
    private LocalDateTime createTime;
}
