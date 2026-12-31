package com.competition.team.dto.response;

import lombok.Data;

import java.util.List;

/**
 * 会话智能摘要视图。
 *
 * <p>由「大模型优先、本地检索兜底」的策略生成,与 AI 助手共用同一套模型配置,
 * 未配置大模型时仍能给出基于消息统计的本地摘要,不会因外部服务不可用而空白。
 */
@Data
public class ChatInsightView {
    /** 生成方式:LLM 大模型 / LOCAL 本地兜底 */
    private String mode;
    /** 一段话的会话摘要 */
    private String summary;
    /** 关键词 */
    private List<String> keywords;
    /** 建议的快捷回复 */
    private List<String> suggestions;
    /** 参与统计的消息条数 */
    private Integer messageCount;
}
