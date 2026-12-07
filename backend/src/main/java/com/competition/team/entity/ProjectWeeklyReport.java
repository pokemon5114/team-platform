package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 项目周报:成员按周提交 → 队长汇总 → 教师批阅 */
@Data
public class ProjectWeeklyReport {
    private Long id;
    private Long projectId;
    private Long userId;
    /** MEMBER 成员周报 / SUMMARY 队长汇总 */
    private String reportType;
    private LocalDate weekStart;
    private LocalDate weekEnd;
    private String content;
    private String planNext;
    private String issues;
    /** SUBMITTED 已提交 / REVIEWED 已批阅 */
    private String status;
    private String reviewComment;
    private Integer reviewScore;
    private Long reviewerId;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
