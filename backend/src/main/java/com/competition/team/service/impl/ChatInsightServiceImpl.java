package com.competition.team.service.impl;

import com.competition.team.dto.response.ChatInsightView;
import com.competition.team.dto.response.DirectChatMessageView;
import com.competition.team.dto.response.RecruitmentChatMessageView;
import com.competition.team.service.interfaces.AiConfigService;
import com.competition.team.service.interfaces.ChatInsightService;
import com.competition.team.service.interfaces.DirectChatService;
import com.competition.team.service.interfaces.RecruitmentChatService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 会话智能摘要实现。
 *
 * <p>摘要优先交给已配置的大模型(与 AI 助手共用 AiClient 与模型配置),
 * 未配置或调用失败时退回本地规则:提取高频词、统计双方发言量、给出下一步建议。
 * 两条路径返回同一种视图,前端无需区分。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ChatInsightServiceImpl implements ChatInsightService {

    private static final int MAX_MESSAGES = 40;
    private static final int MAX_CONTENT = 300;

    private static final String SYSTEM_PROMPT = """
            你是团队协作平台里的沟通助手。下面是一段两位用户的聊天记录,
            请用中文输出 JSON,字段固定为 summary(不超过 120 字的一段话)、
            keywords(3 到 5 个关键词)、suggestions(2 到 3 条下一步回复建议,每条不超过 30 字)。
            不要输出 JSON 以外的任何内容,不要暴露任何隐私信息。""";

    private final DirectChatService directChatService;
    private final RecruitmentChatService recruitmentChatService;
    private final AiClient aiClient;
    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;

    @Override
    public ChatInsightView insight(Long userId, String chatKind, Long chatId) {
        boolean direct = !"RECRUITMENT".equalsIgnoreCase(String.valueOf(chatKind));
        List<Message> messages = direct
                ? directMessages(userId, chatId)
                : recruitmentMessages(userId, chatId);
        ChatInsightView view = llmOrLocal(messages);
        view.setMessageCount(messages.size());
        return view;
    }

    private List<Message> directMessages(Long userId, Long chatId) {
        List<DirectChatMessageView> rows = directChatService.messages(userId, chatId);
        List<Message> list = new ArrayList<>();
        for (DirectChatMessageView row : rows) {
            list.add(new Message(row.getSenderName(), row.getContent()));
        }
        return tail(list);
    }

    private List<Message> recruitmentMessages(Long userId, Long chatId) {
        List<RecruitmentChatMessageView> rows = recruitmentChatService.messages(userId, chatId);
        List<Message> list = new ArrayList<>();
        for (RecruitmentChatMessageView row : rows) {
            list.add(new Message(row.getSenderName(), row.getContent()));
        }
        return tail(list);
    }

    private List<Message> tail(List<Message> list) {
        if (list.size() <= MAX_MESSAGES) {
            return list;
        }
        return new ArrayList<>(list.subList(list.size() - MAX_MESSAGES, list.size()));
    }

    private ChatInsightView llmOrLocal(List<Message> messages) {
        if (messages.isEmpty() || !aiClient.chatConfigured() || !aiConfigService.enabled()) {
            return localInsight(messages);
        }
        String reply = aiClient.chat(SYSTEM_PROMPT, List.of(), buildPrompt(messages));
        if (reply == null || reply.isBlank()) {
            return localInsight(messages);
        }
        ChatInsightView parsed = parse(reply);
        return parsed != null ? parsed : localInsight(messages);
    }

    private String buildPrompt(List<Message> messages) {
        StringBuilder sb = new StringBuilder("聊天记录:\n");
        for (Message m : messages) {
            String content = m.content() == null ? "" : m.content().replace('\n', ' ');
            if (content.length() > MAX_CONTENT) {
                content = content.substring(0, MAX_CONTENT) + "…";
            }
            sb.append(m.senderName() == null ? "对方" : m.senderName()).append(": ").append(content).append('\n');
        }
        return sb.toString();
    }

    /** 大模型返回的 JSON 可能带代码块包裹,这里宽松解析 */
    private ChatInsightView parse(String reply) {
        String text = reply.trim();
        int start = text.indexOf('{');
        int end = text.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return null;
        }
        try {
            JsonNode node = objectMapper.readTree(text.substring(start, end + 1));
            ChatInsightView view = new ChatInsightView();
            view.setMode("LLM");
            view.setSummary(node.path("summary").asText(""));
            view.setKeywords(texts(node.path("keywords")));
            view.setSuggestions(texts(node.path("suggestions")));
            if (view.getSummary() == null || view.getSummary().isBlank()) {
                return null;
            }
            return view;
        } catch (Exception e) {
            log.debug("会话摘要解析失败,回退本地规则: {}", e.getMessage());
            return null;
        }
    }

    private List<String> texts(JsonNode array) {
        List<String> list = new ArrayList<>();
        if (array != null && array.isArray()) {
            for (JsonNode item : array) {
                String value = item.asText("").trim();
                if (!value.isEmpty()) {
                    list.add(value);
                }
            }
        }
        return list;
    }

    /** 未接入大模型时的本地摘要:发言统计 + 高频词 + 建议 */
    private ChatInsightView localInsight(List<Message> messages) {
        ChatInsightView view = new ChatInsightView();
        view.setMode("LOCAL");
        if (messages.isEmpty()) {
            view.setSummary("当前还没有聊天记录,先发一条消息打个招呼吧。");
            view.setKeywords(List.of());
            view.setSuggestions(List.of("你好,方便聊聊项目情况吗?", "我这边想了解一下当前进展"));
            view.setMessageCount(0);
            return view;
        }
        int total = messages.size();
        Set<String> speakers = new LinkedHashSet<>();
        int questionCount = 0;
        for (Message m : messages) {
            if (m.senderName() != null && !m.senderName().isBlank()) {
                speakers.add(m.senderName());
            }
            if (m.content() != null && (m.content().contains("?") || m.content().contains("？"))) {
                questionCount++;
            }
        }
        view.setSummary(String.format("近 %d 条消息中,%s 参与了沟通,其中 %d 条是提问。",
                total, speakers.isEmpty() ? "双方" : String.join(" 与 ", speakers), questionCount));
        view.setKeywords(keywords(messages));
        view.setSuggestions(List.of(
                "我把项目进展整理一下发给你",
                questionCount > 0 ? "这个问题我确认后回复你" : "有需要补充的材料吗?"));
        return view;
    }

    /** 高频双字片段,取前 5 个作为本地关键词 */
    private List<String> keywords(List<Message> messages) {
        Map<String, Integer> freq = new HashMap<>();
        for (Message m : messages) {
            if (m.content() == null) {
                continue;
            }
            String text = m.content().replaceAll("[\\p{Punct}\\s\\d]", "");
            int limit = Math.min(text.length() - 1, 200);
            for (int i = 0; i < limit; i += 2) {
                freq.merge(text.substring(i, i + 2), 1, Integer::sum);
            }
        }
        return freq.entrySet().stream()
                .filter(e -> e.getValue() > 1)
                .sorted((a, b) -> b.getValue() - a.getValue())
                .limit(5)
                .map(Map.Entry::getKey)
                .toList();
    }

    private record Message(String senderName, String content) {
    }
}
