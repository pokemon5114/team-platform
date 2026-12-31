package com.competition.team.service.interfaces;

import com.competition.team.dto.response.ChatInsightView;

/**
 * 会话智能摘要:为当前会话生成摘要、关键词与快捷回复。
 *
 * <p>属于对外部模型能力的接入点之一:配置了大模型时走大模型,
 * 未配置或调用失败时自动降级为本地规则,接口形态不变。
 */
public interface ChatInsightService {

    /**
     * @param chatKind DIRECT 私聊 / RECRUITMENT 岗位会话
     * @param chatId   会话 id
     */
    ChatInsightView insight(Long userId, String chatKind, Long chatId);
}
