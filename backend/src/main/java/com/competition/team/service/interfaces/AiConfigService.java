package com.competition.team.service.interfaces;

import com.competition.team.dto.request.AiConfigRequest;
import com.competition.team.dto.response.AiConfigView;

/** AI 大模型配置服务(配置存 system_config,密钥脱敏展示) */
public interface AiConfigService {

    void ensureDefaults();

    AiConfigView view();

    AiConfigView update(AiConfigRequest request);

    boolean enabled();

    String apiBase();

    String apiKey();

    String model();

    String embeddingModel();

    int maxContextChunks();

    /** 知识分块大小(字符数) */
    int chunkSize();

    /** 相邻分块的重叠字符数 */
    int chunkOverlap();

    /** 关键词检索最低得分 */
    double keywordThreshold();

    /** 向量+关键词混合检索最低得分 */
    double hybridThreshold();

    /** 同一文档最多贡献的片段数 */
    int maxChunksPerDocument();
}
