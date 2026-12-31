package com.competition.team.repository;

import com.competition.team.dto.response.AiSessionView;
import com.competition.team.entity.AiChatSession;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AiChatSessionRepository {

    @Insert("INSERT INTO ai_chat_session (user_id, title) VALUES (#{userId}, #{title})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AiChatSession session);

    @Select("SELECT * FROM ai_chat_session WHERE id = #{id} AND user_id = #{userId}")
    AiChatSession findByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    @Select("SELECT s.id, s.title, " +
            "(SELECT COUNT(*) FROM ai_chat_message m WHERE m.session_id = s.id) AS messageCount, " +
            "s.update_time AS updateTime " +
            "FROM ai_chat_session s WHERE s.user_id = #{userId} " +
            "ORDER BY s.update_time DESC, s.id DESC LIMIT 50")
    List<AiSessionView> listByUser(Long userId);

    @Update("UPDATE ai_chat_session SET update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int touch(Long id);

    @Delete("DELETE FROM ai_chat_session WHERE id = #{id} AND user_id = #{userId}")
    int deleteByIdAndUser(@Param("id") Long id, @Param("userId") Long userId);

    @Delete("DELETE FROM ai_chat_session WHERE user_id = #{userId}")
    int deleteByUser(Long userId);
}
