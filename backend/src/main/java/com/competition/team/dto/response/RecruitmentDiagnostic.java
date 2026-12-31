package com.competition.team.dto.response;

import lombok.Data;

/** 招募岗位诊断:申请量、转化率与优化建议 */
@Data
public class RecruitmentDiagnostic {
    private Long recruitmentId;
    private String positionName;
    private String status;
    private int publishDays;
    private int neededNumber;
    private int approvedNumber;
    private int pendingNumber;
    private int waitlistNumber;
    private int applicantTotal;
    /** 是否处于「长时间无人申请」告警状态 */
    private boolean stale;
    private String suggestion;
}
