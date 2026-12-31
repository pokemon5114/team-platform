package com.competition.team.entity;

import com.competition.team.entity.enums.TaskStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 任务 */
@Data
public class Task {
    private Long id;
    private Long projectId;
    private Long milestoneId;
    private Long assigneeId;
    /** 前置任务(依赖任务),前序任务完成后才可完成本任务 */
    private Long dependOnId;
    private String title;
    private String description;
    /** 任务成果说明 */
    private String outcome;
    private TaskStatus status;
    /** 优先级:1 高 / 2 中 / 3 低 */
    private Integer priority;
    private LocalDateTime deadline;
    private LocalDateTime startTime;
    private LocalDateTime completeTime;
}
