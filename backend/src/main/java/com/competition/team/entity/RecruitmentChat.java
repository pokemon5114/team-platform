package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 候选人沟通会话:学生与团队负责人就某个招募岗位的沟通
 */
@Data
public class RecruitmentChat {
    private Long id;
    private Long recruitmentId;
    private Long teamId;
    private Long studentId;
    private Long leaderId;
    private String lastMessage;
    private LocalDateTime lastTime;
}
