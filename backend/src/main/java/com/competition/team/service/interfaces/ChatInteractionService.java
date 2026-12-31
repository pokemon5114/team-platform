package com.competition.team.service.interfaces;

import com.competition.team.dto.request.ChatInteractionRequest;
import com.competition.team.dto.response.ChatInteractionCapabilityView;
import com.competition.team.dto.response.ChatInteractionView;

import java.util.List;

/**
 * 聊天互动服务:视频面试 / 语音通话 / 屏幕共享 / 预约面试。
 *
 * <p>互动请求以「会话 + 类型」为单位,同一对用户在同一个会话里
 * 对同一种互动类型只保留一条待处理请求,避免重复弹窗。
 */
public interface ChatInteractionService {

    /** 在私聊中发起互动请求 */
    ChatInteractionView startDirect(Long userId, Long chatId, ChatInteractionRequest request);

    /** 在岗位会话中发起互动请求 */
    ChatInteractionView startRecruitment(Long userId, Long chatId, ChatInteractionRequest request);

    /** 响应互动请求(接受 / 拒绝) */
    ChatInteractionView respond(Long userId, Long interactionId, boolean accept);

    /** 取消我发起的互动请求 */
    ChatInteractionView cancel(Long userId, Long interactionId);

    /** 会话内的互动记录 */
    List<ChatInteractionView> listByChat(Long userId, Long chatId, String chatKind);

    /** 与我相关的待处理互动请求 */
    List<ChatInteractionView> listPending(Long userId);

    /** 当前用户在该会话能否发起音视频互动(仅负责人与指导教师可发起) */
    ChatInteractionCapabilityView capability(Long userId, Long chatId, String chatKind);
}
