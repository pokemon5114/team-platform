package com.competition.team.service.interfaces;

import com.competition.team.dto.request.AiChatRequest;
import com.competition.team.dto.response.AiChatMessageView;
import com.competition.team.dto.response.AiChatResponse;
import com.competition.team.dto.response.AiQualityView;
import com.competition.team.dto.response.AiSessionView;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.List;

/** AI 助手:基于知识库的双模式问答(大模型 / 本地检索) */
public interface AiChatService {

    AiChatResponse chat(Long userId, AiChatRequest request);

    /** 流式问答:通过 SSE 依次推送 sources / delta / done / error 事件 */
    void chatStream(Long userId, AiChatRequest request, SseEmitter emitter);

    /** 查询会话消息;sessionId 为空时返回最近的全部消息(兼容旧数据) */
    List<AiChatMessageView> messages(Long userId, Long sessionId, Integer limit);

    /** 当前用户的会话列表(按最近更新时间倒序) */
    List<AiSessionView> sessions(Long userId);

    /** 删除会话及其全部消息 */
    void deleteSession(Long userId, Long sessionId);

    /** 记录回答反馈:1 有帮助 / -1 不准确 / 0 取消 */
    void feedback(Long userId, Long messageId, Integer feedback);

    void clear(Long userId);

    /** 删除当前用户的一条对话消息 */
    void deleteMessage(Long userId, Long messageId);

    /** 管理后台 AI 质量看板:好评率与最近点踩回答 */
    AiQualityView quality();
}
