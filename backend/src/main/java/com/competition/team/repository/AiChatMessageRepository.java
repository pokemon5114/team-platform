package com.competition.team.repository;

import com.competition.team.dto.response.AiFeedbackRow;
import com.competition.team.entity.AiChatMessage;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AiChatMessageRepository {

    @Insert("INSERT INTO ai_chat_message (user_id, session_id, role, content, mode, sources, " +
            "latency_ms, token_count, status) " +
            "VALUES (#{userId}, #{sessionId}, #{role}, #{content}, #{mode}, #{sources}, " +
            "#{latencyMs}, #{tokenCount}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiChatMessage message);

    @Select("SELECT * FROM ai_chat_message WHERE user_id = #{userId} ORDER BY id DESC LIMIT #{limit}")
    List<AiChatMessage> findRecent(@Param("userId") Long userId, @Param("limit") int limit);

    @Select("SELECT * FROM ai_chat_message WHERE user_id = #{userId} AND session_id = #{sessionId} " +
            "ORDER BY id DESC LIMIT #{limit}")
    List<AiChatMessage> findRecentBySession(@Param("userId") Long userId,
                                            @Param("sessionId") Long sessionId,
                                            @Param("limit") int limit);

    @Delete("DELETE FROM ai_chat_message WHERE user_id = #{userId} AND session_id = #{sessionId}")
    int deleteBySession(@Param("userId") Long userId, @Param("sessionId") Long sessionId);

    @Select("SELECT * FROM ai_chat_message WHERE id = #{id} AND user_id = #{userId}")
    AiChatMessage findByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE ai_chat_message SET feedback = #{feedback} WHERE id = #{id} AND user_id = #{userId}")
    int updateFeedback(@Param("id") Long id, @Param("userId") Long userId,
                       @Param("feedback") Integer feedback);

    @Delete("DELETE FROM ai_chat_message WHERE user_id = #{userId}")
    int deleteByUser(Long userId);

    @Delete("DELETE FROM ai_chat_message WHERE id = #{id} AND user_id = #{userId}")
    int deleteByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    @Select("SELECT COUNT(*) FROM ai_chat_message WHERE role = 'ASSISTANT'")
    long countAnswers();

    @Select("SELECT COUNT(*) FROM ai_chat_message WHERE role = 'ASSISTANT' AND feedback IN (1, -1)")
    long countRated();

    @Select("SELECT COUNT(*) FROM ai_chat_message WHERE role = 'ASSISTANT' AND feedback = 1")
    long countPositive();

    @Select("SELECT COUNT(*) FROM ai_chat_message WHERE role = 'ASSISTANT' AND feedback = -1")
    long countNegative();

    /** 最近点踩的回答,并取同用户上一条提问作为问题原文 */
    @Select("SELECT m.id, u.real_name AS userName, m.mode, m.sources, m.content AS answer, " +
            "m.create_time AS createTime, " +
            "(SELECT p.content FROM ai_chat_message p WHERE p.user_id = m.user_id AND p.role = 'USER' " +
            "AND p.id < m.id ORDER BY p.id DESC LIMIT 1) AS question " +
            "FROM ai_chat_message m JOIN `user` u ON u.id = m.user_id " +
            "WHERE m.role = 'ASSISTANT' AND m.feedback = -1 ORDER BY m.id DESC LIMIT 20")
    List<AiFeedbackRow> findNegativeFeedback();
}
