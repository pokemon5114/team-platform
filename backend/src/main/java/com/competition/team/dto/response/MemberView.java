package com.competition.team.dto.response;

import com.competition.team.entity.enums.MemberRole;
import lombok.Data;

import java.time.LocalDateTime;

/** 团队成员视图(联表:用户) */
@Data
public class MemberView {
    private Long id;
    private Long userId;
    private String username;
    private String realName;
    private String college;
    private String email;
    private MemberRole role;
    private LocalDateTime joinTime;
}
