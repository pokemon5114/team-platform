package com.competition.team.dto.response;

import java.time.LocalDateTime;

/** AI 会话列表项 */
public record AiSessionView(Long id, String title, Long messageCount, LocalDateTime updateTime) {
}
