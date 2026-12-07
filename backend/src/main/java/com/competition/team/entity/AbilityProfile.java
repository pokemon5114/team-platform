package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 能力档案 */
@Data
public class AbilityProfile {
    private Long id;
    private Long userId;
    private String selfIntro;
    private String projectExp;
    private String awardRecord;
    private Integer weeklyHours;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
