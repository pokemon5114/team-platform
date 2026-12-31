package com.competition.team.service.interfaces;

import com.competition.team.common.PageResult;
import com.competition.team.dto.request.KnowledgeDocumentRequest;
import com.competition.team.dto.response.KnowledgeDocumentDetail;
import com.competition.team.dto.response.KnowledgeDocumentView;
import com.competition.team.dto.response.KnowledgeChunkDetail;
import com.competition.team.dto.response.KnowledgeStats;
import com.competition.team.dto.response.KnowledgeSyncResult;
import org.springframework.web.multipart.MultipartFile;

/** 知识库:文档维护、分块索引与平台数据同步 */
public interface KnowledgeService {

    PageResult<KnowledgeDocumentView> page(String keyword, String category, Integer pageNum, Integer pageSize);

    KnowledgeDocumentDetail detail(Long id);

    KnowledgeChunkDetail chunkDetail(Long id);

    KnowledgeDocumentView create(Long userId, KnowledgeDocumentRequest request);

    KnowledgeDocumentView update(Long id, KnowledgeDocumentRequest request);

    void delete(Long id);

    KnowledgeDocumentView reindex(Long id);

    int reindexAll();

    KnowledgeDocumentView upload(Long userId, MultipartFile file, String title, String category);

    KnowledgeSyncResult syncPlatform();

    KnowledgeStats stats();
}
