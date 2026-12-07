package com.competition.team.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** AI 对话回答 */
public record AiChatResponse(Long messageId,
                             String answer,
                             String mode,
                             List<AiSourceView> sources,
                             LocalDateTime createTime,
                             Long sessionId) {
}
