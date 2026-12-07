package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 项目周报视图(联表:提交人、项目、批阅人) */
@Data
public class WeeklyReportView {
    private Long id;
    private Long projectId;
    private String projectName;
    private Long userId;
    private String userName;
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
    private String reviewerName;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
