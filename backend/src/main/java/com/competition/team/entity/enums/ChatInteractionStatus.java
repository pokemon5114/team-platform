package com.competition.team.entity.enums;

/** 聊天互动请求状态 */
public enum ChatInteractionStatus {
    /** 待对方处理 */
    PENDING,
    /** 已接受 */
    ACCEPTED,
    /** 已拒绝 */
    REJECTED,
    /** 已取消(发起方撤回) */
    CANCELLED,
    /** 已过期 */
    EXPIRED
}
