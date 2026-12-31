package com.competition.team.dto.response;

import lombok.Data;

import java.time.LocalDateTime;

/** 内容举报视图 */
@Data
public class ReportView {
    private Long id;
    private String targetType;
    private Long targetId;
    private String targetName;
    private String reason;
    private String detail;
    private Long reporterId;
    private String reporterName;
    private String status;
    private String handleNote;
    private Long auditorId;
    private LocalDateTime handleTime;
    private LocalDateTime createTime;
}
