package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 后台操作审计日志:记录敏感操作的操作人、对象与详情 */
@Data
public class OperationLog {
    private Long id;
    private Long operatorId;
    private String operatorName;
    private String action;
    private String targetType;
    private Long targetId;
    private String detail;
    private LocalDateTime createTime;
}
