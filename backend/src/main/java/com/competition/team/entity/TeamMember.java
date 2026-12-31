package com.competition.team.entity;

import com.competition.team.entity.enums.MemberRole;
import lombok.Data;

import java.time.LocalDateTime;

/** 团队成员 */
@Data
public class TeamMember {
    private Long id;
    private Long teamId;
    private Long userId;
    private MemberRole role;
    private LocalDateTime joinTime;
}
