package com.competition.team.entity;

import com.competition.team.entity.enums.MilestoneStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 里程碑 */
@Data
public class Milestone {
    private Long id;
    private Long projectId;
    private String name;
    private String description;
    private LocalDateTime deadline;
    private MilestoneStatus status;
    private Integer orderNum;
}
