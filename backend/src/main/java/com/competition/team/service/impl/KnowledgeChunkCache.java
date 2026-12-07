package com.competition.team.service.impl;

import com.competition.team.common.util.VectorUtils;
import com.competition.team.dto.response.KnowledgeChunkView;
import com.competition.team.repository.KnowledgeChunkRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * 知识分块内存快照:避免每次问答都全表读取并重复反序列化向量。
 * 文档新增/修改/删除/重建索引/平台同步后调用 invalidate 失效;
 * 另设 10 分钟 TTL 兜底绕过服务层的外部数据修改。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class KnowledgeChunkCache {

    private static final long TTL_MILLIS = TimeUnit.MINUTES.toMillis(10);

    private final KnowledgeChunkRepository chunkRepository;

    private volatile Snapshot snapshot;

    /** 取当前分块快照,首次或过期时加载 */
    public List<CachedChunk> chunks() {
        Snapshot current = snapshot;
        if (current == null || current.expired()) {
            synchronized (this) {
                current = snapshot;
                if (current == null || current.expired()) {
                    current = new Snapshot(load(), System.currentTimeMillis());
                    snapshot = current;
                }
            }
        }
        return current.chunks();
    }

    /** 知识数据发生变化时清空快照,下次检索重新加载 */
    public void invalidate() {
        snapshot = null;
    }

    private List<CachedChunk> load() {
        List<KnowledgeChunkView> rows = chunkRepository.findAllWithDocument();
        List<CachedChunk> chunks = new ArrayList<>(rows.size());
        for (KnowledgeChunkView row : rows) {
            chunks.add(new CachedChunk(row.getId(), row.getDocumentId(), row.getTitle(), row.getSeqNo(),
                    row.getContent(), VectorUtils.fromJson(row.getEmbedding())));
        }
        log.info("知识分块快照已加载: {} 条", chunks.size());
        return List.copyOf(chunks);
    }

    private record Snapshot(List<CachedChunk> chunks, long loadedAt) {
        boolean expired() {
            return System.currentTimeMillis() - loadedAt > TTL_MILLIS;
        }
    }

    /** 内存分块:向量已提前解析,检索阶段不再重复反序列化 */
    public record CachedChunk(Long id, Long documentId, String title, Integer seqNo, String content, float[] vector) {
    }
}
