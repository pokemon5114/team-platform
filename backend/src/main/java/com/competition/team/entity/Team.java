package com.competition.team.entity;

import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.entity.enums.TeamType;
import lombok.Data;

import java.time.LocalDateTime;

/** 团队 */
@Data
public class Team {
    private Long id;
    private String name;
    private TeamType type;
    private Long leaderId;
    private Long competitionId;
    private Long projectId;
    /** 绑定的指导教师 */
    private Long teacherId;
    private Integer currentSize;
    private Integer maxSize;
    private TeamStatus status;
    private String description;
    private LocalDateTime createTime;
}
