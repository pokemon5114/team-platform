package com.competition.team.service.impl;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.common.util.SecretCipher;
import com.competition.team.dto.request.AiConfigRequest;
import com.competition.team.dto.response.AiConfigView;
import com.competition.team.entity.SystemConfig;
import com.competition.team.repository.SystemConfigRepository;
import com.competition.team.service.interfaces.AiConfigService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.spec.SecretKeySpec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * AI 配置:兼容 OpenAI 协议的服务地址、密钥、对话与向量模型。
 * API Key 使用 AES-256/GCM 加密落库,兼容历史明文并在启动时自动迁移。
 * 未配置时 AI 助手自动降级为本地检索,保证离线演示可用。
 */
@Slf4j
@Service
public class AiConfigServiceImpl implements AiConfigService {

    private record Definition(String key, String label, String defaultValue, String description) {
    }

    private static final List<Definition> DEFINITIONS = List.of(
            new Definition("ai.enabled", "启用大模型", "false",
                    "关闭时 AI 助手使用本地知识库检索回答,开启后优先调用大模型"),
            new Definition("ai.api_base", "接口地址", "",
                    "OpenAI 兼容协议的服务地址,如 https://api.openai.com/v1"),
            new Definition("ai.api_key", "API Key", "",
                    "调用大模型服务的密钥,加密存储、仅管理员可见;本地网关无需密钥可留空"),
            new Definition("ai.model", "对话模型", "gpt-4o-mini",
                    "用于生成回答的模型名称"),
            new Definition("ai.embedding_model", "向量模型", "text-embedding-3-small",
                    "用于知识库向量化的模型;留空时仅使用关键词检索"),
            new Definition("ai.max_context_chunks", "检索片段数", "4",
                    "每次回答最多引用的知识片段数量(1-10)"),
            new Definition("ai.chunk_size", "分块大小", "480",
                    "知识文档分块字符数(200-2000),修改后对新入库或重建索引的文档生效"),
            new Definition("ai.chunk_overlap", "分块重叠", "80",
                    "相邻分块的重叠字符数(0-500),减少跨块语义丢失"),
            new Definition("ai.retrieval_keyword_threshold", "关键词阈值", "0.08",
                    "关键词检索的最低得分(0-1),越低召回越多"),
            new Definition("ai.retrieval_hybrid_threshold", "混合检索阈值", "0.2",
                    "向量与关键词混合检索的最低得分(0-1),仅在启用向量模型时生效"),
            new Definition("ai.retrieval_max_chunks_per_document", "每文档片段上限", "2",
                    "同一文档最多贡献的知识片段数(1-5),避免单个文档占满上下文")
    );

    private static final Map<String, Definition> DEFINITION_MAP = new LinkedHashMap<>();

    static {
        for (Definition definition : DEFINITIONS) {
            DEFINITION_MAP.put(definition.key(), definition);
        }
    }

    private final SystemConfigRepository repository;
    private final Map<String, String> cache = new ConcurrentHashMap<>();
    private final SecretKeySpec cipherKey;

    public AiConfigServiceImpl(SystemConfigRepository repository,
                               @Value("${app.ai.secret-key:}") String secretKey,
                               @Value("${app.jwt.secret:}") String jwtSecret) {
        this.repository = repository;
        String seed = secretKey == null || secretKey.isBlank() ? jwtSecret : secretKey;
        this.cipherKey = SecretCipher.keyFrom(seed == null ? "" : seed);
    }

    @Override
    public void ensureDefaults() {
        for (Definition definition : DEFINITIONS) {
            SystemConfig existing = repository.findByKey(definition.key());
            if (existing == null) {
                SystemConfig config = new SystemConfig();
                config.setConfigKey(definition.key());
                config.setConfigValue(definition.defaultValue());
                config.setDescription(definition.description());
                repository.insert(config);
                cache.put(definition.key(), definition.defaultValue());
            } else {
                cache.put(definition.key(), "ai.api_key".equals(definition.key())
                        ? protectApiKey(existing.getConfigValue())
                        : existing.getConfigValue());
            }
        }
    }

    @Override
    public AiConfigView view() {
        String key = apiKey();
        boolean keyConfigured = key != null && !key.isBlank();
        String masked = keyConfigured ? mask(key) : "";
        return new AiConfigView(enabled(), apiBase(), masked, keyConfigured, model(), embeddingModel(),
                maxContextChunks(), chunkSize(), chunkOverlap(), keywordThreshold(), hybridThreshold(),
                maxChunksPerDocument());
    }

    @Override
    public AiConfigView update(AiConfigRequest request) {
        if (request == null) {
            throw BusinessException.of(ErrorCode.PARAM_ERROR, "配置内容不能为空");
        }
        if (request.enabled() != null) {
            save("ai.enabled", request.enabled() ? "true" : "false");
        }
        if (request.apiBase() != null) {
            String base = request.apiBase().trim();
            if (!base.isEmpty() && !base.startsWith("http://") && !base.startsWith("https://")) {
                throw BusinessException.of(ErrorCode.PARAM_ERROR, "接口地址需以 http:// 或 https:// 开头");
            }
            save("ai.api_base", trimTrailingSlash(base));
        }
        if (request.apiKey() != null && !request.apiKey().isBlank()) {
            save("ai.api_key", SecretCipher.encrypt(request.apiKey().trim(), cipherKey));
        }
        if (request.model() != null) {
            save("ai.model", request.model().trim());
        }
        if (request.embeddingModel() != null) {
            save("ai.embedding_model", request.embeddingModel().trim());
        }
        if (request.maxContextChunks() != null) {
            int chunks = Math.max(1, Math.min(10, request.maxContextChunks()));
            save("ai.max_context_chunks", String.valueOf(chunks));
        }
        if (request.chunkSize() != null) {
            int size = Math.max(200, Math.min(2000, request.chunkSize()));
            save("ai.chunk_size", String.valueOf(size));
        }
        if (request.chunkOverlap() != null) {
            int overlap = Math.max(0, Math.min(500, request.chunkOverlap()));
            save("ai.chunk_overlap", String.valueOf(overlap));
        }
        if (request.keywordThreshold() != null) {
            save("ai.retrieval_keyword_threshold", String.valueOf(roundThreshold(request.keywordThreshold())));
        }
        if (request.hybridThreshold() != null) {
            save("ai.retrieval_hybrid_threshold", String.valueOf(roundThreshold(request.hybridThreshold())));
        }
        if (request.maxChunksPerDocument() != null) {
            int perDocument = Math.max(1, Math.min(5, request.maxChunksPerDocument()));
            save("ai.retrieval_max_chunks_per_document", String.valueOf(perDocument));
        }
        return view();
    }

    @Override
    public boolean enabled() {
        return Boolean.parseBoolean(getString("ai.enabled"));
    }

    @Override
    public String apiBase() {
        return trimTrailingSlash(getString("ai.api_base"));
    }

    @Override
    public String apiKey() {
        String value = getString("ai.api_key");
        if (value == null || value.isBlank() || !SecretCipher.isEncrypted(value)) {
            return value == null ? "" : value;
        }
        try {
            return SecretCipher.decrypt(value, cipherKey);
        } catch (Exception e) {
            log.warn("AI API Key 解密失败,请在管理后台重新填写: {}", e.getMessage());
            return "";
        }
    }

    @Override
    public String model() {
        return getString("ai.model");
    }

    @Override
    public String embeddingModel() {
        return getString("ai.embedding_model");
    }

    @Override
    public int maxContextChunks() {
        try {
            return Math.max(1, Math.min(10, Integer.parseInt(getString("ai.max_context_chunks"))));
        } catch (NumberFormatException e) {
            return 4;
        }
    }

    @Override
    public int chunkSize() {
        return getInt("ai.chunk_size", 200, 2000, 480);
    }

    @Override
    public int chunkOverlap() {
        return getInt("ai.chunk_overlap", 0, 500, 80);
    }

    @Override
    public double keywordThreshold() {
        return getThreshold("ai.retrieval_keyword_threshold", 0.08);
    }

    @Override
    public double hybridThreshold() {
        return getThreshold("ai.retrieval_hybrid_threshold", 0.2);
    }

    @Override
    public int maxChunksPerDocument() {
        return getInt("ai.retrieval_max_chunks_per_document", 1, 5, 2);
    }

    private int getInt(String key, int min, int max, int fallback) {
        try {
            return Math.max(min, Math.min(max, Integer.parseInt(getString(key))));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private double getThreshold(String key, double fallback) {
        try {
            double value = Double.parseDouble(getString(key));
            return Math.max(0, Math.min(1, value));
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private double roundThreshold(double value) {
        return Math.round(Math.max(0, Math.min(1, value)) * 1000) / 1000.0;
    }

    /** 启动时将历史明文 Key 迁移为密文;已是密文则原样返回 */
    private String protectApiKey(String value) {
        if (value == null || value.isBlank() || SecretCipher.isEncrypted(value)) {
            return value;
        }
        String encrypted = SecretCipher.encrypt(value.trim(), cipherKey);
        repository.update("ai.api_key", encrypted);
        log.info("AI API Key 已由明文迁移为加密存储");
        return encrypted;
    }

    private void save(String key, String value) {
        repository.update(key, value);
        cache.put(key, value);
    }

    private String getString(String key) {
        String value = cache.get(key);
        if (value != null) {
            return value;
        }
        Definition definition = DEFINITION_MAP.get(key);
        return definition == null ? "" : definition.defaultValue();
    }

    private String mask(String key) {
        String trimmed = key.trim();
        if (trimmed.length() <= 4) {
            return "****";
        }
        return "****" + trimmed.substring(trimmed.length() - 4);
    }

    private String trimTrailingSlash(String value) {
        if (value == null) {
            return "";
        }
        String result = value.trim();
        while (result.endsWith("/")) {
            result = result.substring(0, result.length() - 1);
        }
        return result;
    }
}
