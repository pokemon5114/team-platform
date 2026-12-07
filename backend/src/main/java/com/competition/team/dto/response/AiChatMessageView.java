package com.competition.team.dto.response;

import java.time.LocalDateTime;
import java.util.List;

/** AI 历史对话消息 */
public record AiChatMessageView(Long id,
                                String role,
                                String content,
                                String mode,
                                Integer feedback,
                                List<AiSourceView> sources,
                                LocalDateTime createTime) {
}
