package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 私聊会话:两名用户之间的一对一沟通。
 *
 * <p>与招募岗位会话(recruitment_chat)相互独立:
 * 本会话不绑定岗位,用于教师/管理员与团队负责人、团队成员之间的直接沟通,
 * 也用于群聊中点击对方姓名发起的私聊。
 *
 * <p>会话按「较小的用户 id 在前」规范化存储,保证同一对用户只有一条会话。
 */
@Data
public class DirectChat {
    private Long id;
    /** 规范化后较小的用户 id */
    private Long userAId;
    /** 规范化后较大的用户 id */
    private Long userBId;
    /** 会话来源:TEACHER / ADMIN / TEAM / RECRUITMENT / OTHER */
    private String scope;
    private String lastMessage;
    private LocalDateTime lastTime;
}
