package com.competition.team.entity;

import com.competition.team.entity.enums.InvitationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 入队邀请 */
@Data
public class Invitation {
    private Long id;
    private Long teamId;
    private Long userId;
    private Long recruitmentId;
    private String message;
    private InvitationStatus status;
    /** 过期时间(默认发送后 7 天) */
    private LocalDateTime expireTime;
    private LocalDateTime inviteTime;
    private LocalDateTime responseTime;
}
