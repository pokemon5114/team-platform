package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 内容举报(管理员审核处理) */
@Data
public class ContentReport {
    private Long id;
    /** 举报对象类型:TEAM / PROJECT / ACHIEVEMENT / RECRUITMENT */
    private String targetType;
    private Long targetId;
    private String targetName;
    private String reason;
    private String detail;
    private Long reporterId;
    /** PENDING 待处理 / RESOLVED 已处理 / REJECTED 已驳回 */
    private String status;
    private String handleNote;
    private Long auditorId;
    private LocalDateTime handleTime;
    private LocalDateTime createTime;
}
