package com.competition.team.service.impl;

import com.competition.team.service.interfaces.AiConfigService;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/**
 * OpenAI 兼容协议客户端:对话与向量化。
 * 任何异常都返回 null,由上层自动降级为本地检索,避免演示环境因外部服务不可用而失败。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AiClient {

    private static final int EMBED_BATCH_SIZE = 10;

    private final AiConfigService aiConfigService;
    private final ObjectMapper objectMapper;

    private final HttpClient httpClient = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    public boolean chatConfigured() {
        return aiConfigService.enabled()
                && hasText(aiConfigService.apiBase())
                && hasText(aiConfigService.model());
    }

    public boolean embeddingConfigured() {
        return aiConfigService.enabled()
                && hasText(aiConfigService.apiBase())
                && hasText(aiConfigService.embeddingModel());
    }

    /** 对话历史片段 */
    public record ChatTurn(String role, String content) {
    }

    /** 生成回答;未配置或调用失败返回 null */
    public String chat(String systemPrompt, List<ChatTurn> history, String userPrompt) {
        if (!chatConfigured()) {
            return null;
        }
        try {
            ObjectNode body = buildChatBody(systemPrompt, history, userPrompt);
            HttpResponse<String> response = post("/chat/completions", body);
            if (response.statusCode() / 100 != 2) {
                log.warn("大模型调用失败, HTTP {}", response.statusCode());
                return null;
            }
            JsonNode content = objectMapper.readTree(response.body())
                    .path("choices").path(0).path("message").path("content");
            return content.isTextual() && !content.asText().isBlank() ? content.asText() : null;
        } catch (Exception e) {
            log.warn("大模型调用异常, 已降级为本地检索: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 流式生成回答:逐个增量回调 onDelta;cancelled 返回 true 时立即停止消费并关闭连接,
     * 用于客户端主动停止生成或 SSE 超时。未配置、HTTP 失败或网络异常时抛出,由上层降级。
     */
    public void chatStream(String systemPrompt, List<ChatTurn> history, String userPrompt,
                           Consumer<String> onDelta, BooleanSupplier cancelled) throws Exception {
        if (!chatConfigured()) {
            throw new IllegalStateException("大模型未配置");
        }
        ObjectNode body = buildChatBody(systemPrompt, history, userPrompt);
        body.put("stream", true);
        String base = aiConfigService.apiBase();
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + "/chat/completions"))
                .timeout(Duration.ofSeconds(60))
                .header("Content-Type", "application/json")
                .header("Accept", "text/event-stream")
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(body), StandardCharsets.UTF_8));
        String key = aiConfigService.apiKey();
        if (hasText(key)) {
            builder.header("Authorization", "Bearer " + key);
        }
        HttpResponse<java.util.stream.Stream<String>> response =
                httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofLines());
        if (response.statusCode() / 100 != 2) {
            response.body().close();
            throw new IllegalStateException("大模型流式调用失败, HTTP " + response.statusCode());
        }
        try (java.util.stream.Stream<String> lines = response.body()) {
            java.util.Iterator<String> iterator = lines.iterator();
            while (iterator.hasNext()) {
                if (cancelled.getAsBoolean()) {
                    break;
                }
                String line = iterator.next();
                if (!line.startsWith("data:")) {
                    continue;
                }
                String data = line.substring(5).trim();
                if (data.isEmpty() || "[DONE]".equals(data)) {
                    if ("[DONE]".equals(data)) {
                        break;
                    }
                    continue;
                }
                JsonNode delta = objectMapper.readTree(data)
                        .path("choices").path(0).path("delta").path("content");
                if (delta.isTextual() && !delta.asText().isEmpty()) {
                    onDelta.accept(delta.asText());
                }
            }
        }
    }

    private ObjectNode buildChatBody(String systemPrompt, List<ChatTurn> history, String userPrompt) {
        ObjectNode body = objectMapper.createObjectNode();
        body.put("model", aiConfigService.model());
        ArrayNode messages = body.putArray("messages");
        messages.addObject().put("role", "system").put("content", systemPrompt);
        if (history != null) {
            for (ChatTurn turn : history) {
                if (turn == null || !hasText(turn.content())) {
                    continue;
                }
                String role = "user".equals(turn.role()) ? "user" : "assistant";
                messages.addObject().put("role", role).put("content", turn.content());
            }
        }
        messages.addObject().put("role", "user").put("content", userPrompt);
        body.put("temperature", 0.1);
        body.put("max_tokens", 900);
        return body;
    }

    /** 批量向量化;未配置或失败返回 null */
    public List<float[]> embed(List<String> inputs) {
        if (!embeddingConfigured() || inputs == null || inputs.isEmpty()) {
            return null;
        }
        List<float[]> vectors = new ArrayList<>();
        for (int from = 0; from < inputs.size(); from += EMBED_BATCH_SIZE) {
            List<String> slice = inputs.subList(from, Math.min(inputs.size(), from + EMBED_BATCH_SIZE));
            try {
                ObjectNode body = objectMapper.createObjectNode();
                body.put("model", aiConfigService.embeddingModel());
                ArrayNode array = body.putArray("input");
                for (String text : slice) {
                    array.add(truncate(text, 1800));
                }
                HttpResponse<String> response = post("/embeddings", body);
                if (response.statusCode() / 100 != 2) {
                    log.warn("知识库向量化失败, HTTP {}", response.statusCode());
                    return null;
                }
                JsonNode data = objectMapper.readTree(response.body()).path("data");
                if (!data.isArray() || data.size() != slice.size()) {
                    log.warn("向量化响应格式不符合预期");
                    return null;
                }
                for (JsonNode item : data) {
                    JsonNode embedding = item.path("embedding");
                    if (!embedding.isArray() || embedding.isEmpty()) {
                        return null;
                    }
                    float[] vector = new float[embedding.size()];
                    for (int i = 0; i < embedding.size(); i++) {
                        vector[i] = (float) embedding.get(i).asDouble();
                    }
                    vectors.add(vector);
                }
            } catch (Exception e) {
                log.warn("知识库向量化异常, 已降级为关键词检索: {}", e.getMessage());
                return null;
            }
        }
        return vectors;
    }

    private HttpResponse<String> post(String path, ObjectNode body) throws Exception {
        String base = aiConfigService.apiBase();
        HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(base + path))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        objectMapper.writeValueAsString(body), StandardCharsets.UTF_8));
        String key = aiConfigService.apiKey();
        if (hasText(key)) {
            builder.header("Authorization", "Bearer " + key);
        }
        return httpClient.send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }

    private String truncate(String text, int max) {
        if (text == null) {
            return "";
        }
        return text.length() <= max ? text : text.substring(0, max);
    }
}
