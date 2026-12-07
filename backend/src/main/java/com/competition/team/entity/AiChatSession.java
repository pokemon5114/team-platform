package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** AI 对话会话,一条会话包含多轮提问与回答 */
@Data
public class AiChatSession {
    private Long id;
    private Long userId;
    /** 会话标题,取首条提问的截断文本 */
    private String title;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
