package com.competition.team.entity;

import com.competition.team.entity.enums.CompetitionStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 竞赛信息 */
@Data
public class Competition {
    private Long id;
    private String name;

    /** 赛季,如 2026 或 2026-2027 */
    private String season;
    private String description;
    /** 竞赛类别(如 学科竞赛/创新创业/程序设计) */
    private String category;
    private LocalDateTime signUpStart;
    private LocalDateTime signUpEnd;
    private Integer maxTeamSize;
    private CompetitionStatus status;
    private LocalDateTime createTime;
}
