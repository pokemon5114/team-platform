package com.competition.team.dto.response;

import com.competition.team.entity.enums.TaskStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 任务视图(联表:负责人、里程碑) */
@Data
public class TaskView {
    private Long id;
    private Long projectId;
    private String projectName;
    private Long milestoneId;
    private String milestoneName;
    private Long assigneeId;
    private String assigneeName;
    /** 前置任务 */
    private Long dependOnId;
    private String dependOnTitle;
    /** 前置任务未完成时为 true,此时本任务不可完成 */
    private Boolean dependBlocked;
    private String title;
    private String description;
    /** 任务成果说明 */
    private String outcome;
    private TaskStatus status;
    /** 是否已逾期(未完成且已过截止时间) */
    private Boolean overdue;
    private Integer priority;
    private LocalDateTime deadline;
    private LocalDateTime startTime;
    private LocalDateTime completeTime;
}
