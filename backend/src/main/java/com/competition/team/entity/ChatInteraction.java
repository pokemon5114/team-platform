package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/**
 * 聊天互动请求:视频面试 / 语音通话 / 屏幕共享 / 预约面试。
 *
 * <p>发起方创建一条 PENDING 记录并实时通知对端,对端接受后状态转为 ACCEPTED,
 * 拒绝后转为 REJECTED,超时未处理由服务层按过期处理。
 */
@Data
public class ChatInteraction {
    private Long id;
    private Long chatId;
    /** 会话类型:DIRECT 私聊 / RECRUITMENT 岗位会话 */
    private String chatKind;
    private Long initiatorId;
    private Long peerId;
    /** 互动类型:VIDEO 视频面试 / VOICE 语音通话 / SCREEN 屏幕共享 / INTERVIEW 预约面试 */
    private String type;
    private String title;
    private String status;
    /** 预约面试的约定时间 */
    private LocalDateTime scheduleAt;
    private LocalDateTime createTime;
}
