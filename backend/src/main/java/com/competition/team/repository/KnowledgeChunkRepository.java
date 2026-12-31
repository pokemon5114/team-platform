package com.competition.team.repository;

import com.competition.team.dto.response.KnowledgeChunkDetail;
import com.competition.team.dto.response.KnowledgeChunkView;
import com.competition.team.entity.KnowledgeChunk;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface KnowledgeChunkRepository {

    @Insert("INSERT INTO knowledge_chunk (document_id, seq_no, content, embedding, keywords) " +
            "VALUES (#{documentId}, #{seqNo}, #{content}, #{embedding}, #{keywords})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KnowledgeChunk chunk);

    @Delete("DELETE FROM knowledge_chunk WHERE document_id = #{documentId}")
    int deleteByDocumentId(Long documentId);

    @Select("SELECT * FROM knowledge_chunk WHERE document_id = #{documentId} ORDER BY seq_no")
    List<KnowledgeChunk> findByDocumentId(Long documentId);

    @Select("SELECT c.id, c.document_id AS documentId, d.title, c.seq_no AS seqNo, c.content, c.embedding " +
            "FROM knowledge_chunk c JOIN knowledge_document d ON d.id = c.document_id " +
            "ORDER BY c.document_id, c.seq_no")
    List<KnowledgeChunkView> findAllWithDocument();

    @Select("SELECT c.id, c.document_id AS documentId, d.title, c.seq_no AS seqNo, c.content, " +
            "d.chunk_count AS chunkCount FROM knowledge_chunk c " +
            "JOIN knowledge_document d ON d.id = c.document_id WHERE c.id = #{id}")
    KnowledgeChunkDetail findDetailById(Long id);

    @Select("SELECT COUNT(*) FROM knowledge_chunk")
    long countAll();
}
