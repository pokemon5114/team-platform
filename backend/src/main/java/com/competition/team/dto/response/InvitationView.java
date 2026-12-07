package com.competition.team.dto.response;

import com.competition.team.entity.enums.InvitationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 邀请列表视图(联表:团队) */
@Data
public class InvitationView {
    private Long id;
    private Long teamId;
    private String teamName;
    private Long leaderId;
    private String leaderName;
    private Long userId;
    private Long recruitmentId;
    private String message;
    private InvitationStatus status;
    private LocalDateTime expireTime;
    private LocalDateTime inviteTime;
    private LocalDateTime responseTime;
}
