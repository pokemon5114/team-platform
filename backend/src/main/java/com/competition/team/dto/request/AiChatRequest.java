package com.competition.team.dto.request;

/** AI 对话请求;sessionId 为空时自动创建新会话 */
public record AiChatRequest(String question, Long sessionId) {
}
