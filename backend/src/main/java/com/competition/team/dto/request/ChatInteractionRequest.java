package com.competition.team.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

/**
 * 发起聊天互动请求(视频面试 / 语音通话 / 屏幕共享 / 预约面试)。
 *
 * @param type       互动类型 VIDEO / VOICE / SCREEN / INTERVIEW
 * @param title      互动主题,可选
 * @param scheduleAt 预约面试的约定时间,仅 INTERVIEW 需要
 */
public record ChatInteractionRequest(
        @NotBlank(message = "互动类型不能为空") String type,
        @Size(max = 120, message = "主题最多120字") String title,
        LocalDateTime scheduleAt) {
}
