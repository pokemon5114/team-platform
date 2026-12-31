package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 候选人沟通会话摘要(用于悬浮窗会话列表)
 */
@Data
public class RecruitmentChatView {
    private Long chatId;
    private Long recruitmentId;
    private String positionName;
    private String teamName;
    /** 学生侧参与者 */
    private Long studentId;
    /** 团队负责人 */
    private Long leaderId;
    /** 对端用户 id(学生侧为负责人,队长侧为候选人) */
    private Long peerId;
    private String peerName;
    private String lastMessage;
    private LocalDateTime lastTime;
    /** 未读消息数 */
    private Integer unreadCount;
}
