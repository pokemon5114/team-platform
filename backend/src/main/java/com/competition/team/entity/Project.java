package com.competition.team.entity;

import com.competition.team.entity.enums.ProjectStatus;
import com.competition.team.entity.enums.TeamType;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 项目 */
@Data
public class Project {
    private Long id;
    private String name;
    private TeamType type;
    private Long competitionId;
    private String description;
    private LocalDate startDate;
    private LocalDate endDate;
    private ProjectStatus status;
    private Long creatorId;
    private Long teamId;
    private LocalDateTime createTime;
}
