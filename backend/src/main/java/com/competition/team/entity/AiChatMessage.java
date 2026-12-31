package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** AI 对话记录 */
@Data
public class AiChatMessage {
    private Long id;
    private Long userId;
    /** 所属会话 id,历史数据可能为空 */
    private Long sessionId;
    /** USER 提问 / ASSISTANT 回答 */
    private String role;
    private String content;
    /** LLM 大模型生成 / LOCAL 本地检索 */
    private String mode;
    /** 来源片段 JSON */
    private String sources;
    /** 用户反馈:1 有帮助 / -1 不准确 / 0 未评价 */
    private Integer feedback;
    /** 本次回答耗时(毫秒),仅回答消息记录 */
    private Integer latencyMs;
    /** 本次回答的 Token 估算(提问+回答) */
    private Integer tokenCount;
    /** 回答状态:SUCCESS 大模型成功 / FALLBACK 降级本地 / LOCAL 本地检索 */
    private String status;
    private LocalDateTime createTime;
}
