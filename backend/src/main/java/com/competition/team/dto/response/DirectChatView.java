package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 私聊会话视图。
 *
 * <p>对端信息在服务层根据当前登录用户回填:peerId / peerName / peerRole / peerTitle。
 */
@Data
public class DirectChatView {
    private Long chatId;
    /** 对端用户 id */
    private Long peerId;
    /** 对端姓名 */
    private String peerName;
    /** 对端角色 */
    private String peerRole;
    /** 对端身份说明,如「XX 团队负责人」「XX 指导教师」 */
    private String peerTitle;
    /** 会话场景 */
    private String scope;
    private String lastMessage;
    private LocalDateTime lastTime;
    private Integer unreadCount;
}
