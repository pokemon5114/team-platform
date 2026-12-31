package com.competition.team.repository;

import com.competition.team.dto.response.KnowledgeDocumentDetail;
import com.competition.team.dto.response.KnowledgeDocumentView;
import com.competition.team.entity.KnowledgeDocument;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface KnowledgeDocumentRepository {

    String SELECT_VIEW = """
            SELECT d.id, d.title, d.category, d.source_type AS sourceType, d.source_id AS sourceId,
                   d.uploader_id AS uploaderId, u.real_name AS uploaderName, d.chunk_count AS chunkCount,
                   CHAR_LENGTH(d.content) AS contentLength, d.create_time AS createTime,
                   d.update_time AS updateTime
            FROM knowledge_document d
            LEFT JOIN `user` u ON u.id = d.uploader_id
            """;

    String DETAIL_VIEW = """
            SELECT d.id, d.title, d.category, d.content, d.source_type AS sourceType,
                   d.source_id AS sourceId, d.uploader_id AS uploaderId, u.real_name AS uploaderName,
                   d.chunk_count AS chunkCount, d.create_time AS createTime, d.update_time AS updateTime
            FROM knowledge_document d
            LEFT JOIN `user` u ON u.id = d.uploader_id
            """;

    @Insert("INSERT INTO knowledge_document (title, category, content, source_type, source_id, uploader_id, chunk_count) " +
            "VALUES (#{title}, #{category}, #{content}, #{sourceType}, #{sourceId}, #{uploaderId}, #{chunkCount})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(KnowledgeDocument document);

    @Update("UPDATE knowledge_document SET title = #{title}, category = #{category}, content = #{content}, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int update(KnowledgeDocument document);

    @Update("UPDATE knowledge_document SET chunk_count = #{chunkCount}, update_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id}")
    int updateChunkCount(@Param("id") Long id, @Param("chunkCount") int chunkCount);

    @Select("SELECT * FROM knowledge_document WHERE id = #{id}")
    KnowledgeDocument findById(Long id);

    @Select("SELECT * FROM knowledge_document ORDER BY id")
    List<KnowledgeDocument> findAll();

    @Select("SELECT * FROM knowledge_document WHERE source_type = #{sourceType} AND source_id = #{sourceId} LIMIT 1")
    KnowledgeDocument findBySource(@Param("sourceType") String sourceType, @Param("sourceId") Long sourceId);

    @Select("SELECT * FROM knowledge_document WHERE source_type = #{sourceType} ORDER BY id")
    List<KnowledgeDocument> findBySourceType(String sourceType);

    @Select(DETAIL_VIEW + " WHERE d.id = #{id}")
    KnowledgeDocumentDetail findDetailById(Long id);

    @Select(SELECT_VIEW + " WHERE d.id = #{id}")
    KnowledgeDocumentView findViewById(Long id);

    @Select("<script>" + SELECT_VIEW +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (d.title LIKE CONCAT('%',#{keyword},'%') " +
            "OR d.content LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='category != null and category != \"\"'>AND d.category = #{category}</if>" +
            "</where> ORDER BY d.id DESC LIMIT #{offset}, #{size}</script>")
    List<KnowledgeDocumentView> page(@Param("keyword") String keyword,
                                     @Param("category") String category,
                                     @Param("offset") int offset,
                                     @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM knowledge_document d " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (d.title LIKE CONCAT('%',#{keyword},'%') " +
            "OR d.content LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='category != null and category != \"\"'>AND d.category = #{category}</if>" +
            "</where></script>")
    long count(@Param("keyword") String keyword, @Param("category") String category);

    @Select("SELECT COUNT(*) FROM knowledge_document")
    long countAll();

    @Select("SELECT COUNT(*) FROM knowledge_document WHERE source_type IN ('COMPETITION', 'ACHIEVEMENT')")
    long countPlatformDocuments();

    @Delete("DELETE FROM knowledge_document WHERE id = #{id}")
    int deleteById(Long id);
}
