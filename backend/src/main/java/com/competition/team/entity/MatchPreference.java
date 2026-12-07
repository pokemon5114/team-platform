package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 学生双向志愿 */
@Data
public class MatchPreference {
    private Long id;
    private Long userId;
    private Long recruitmentId;
    private Integer rankNo;
    private LocalDateTime createTime;
    /** 展示用联表字段 */
    private String positionName;
    private String teamName;
    private String status;
}
