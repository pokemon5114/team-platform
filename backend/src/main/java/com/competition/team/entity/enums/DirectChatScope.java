package com.competition.team.entity.enums;

/**
 * 私聊的来源场景,用于会话列表分组展示与权限校验。
 */
public enum DirectChatScope {
    /** 成员/负责人与指导教师之间的沟通 */
    TEACHER,
    /** 管理员发起的运营/答疑沟通 */
    ADMIN,
    /** 团队成员之间的私聊(群聊中点名字发起) */
    TEAM,
    /** 候选人与团队负责人的私聊 */
    RECRUITMENT,
    /** 其他 */
    OTHER
}
