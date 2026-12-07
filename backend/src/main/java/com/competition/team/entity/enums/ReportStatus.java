package com.competition.team.entity.enums;

/** 内容举报处理状态 */
public enum ReportStatus {
    /** 待处理 */
    PENDING,
    /** 已处理(内容违规/已下架) */
    RESOLVED,
    /** 已驳回(举报不成立) */
    REJECTED
}
