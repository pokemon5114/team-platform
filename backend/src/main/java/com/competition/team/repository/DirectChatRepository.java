package com.competition.team.repository;

import com.competition.team.dto.response.DirectChatMessageView;
import com.competition.team.dto.response.DirectChatView;
import com.competition.team.entity.DirectChat;
import com.competition.team.entity.DirectChatMessage;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface DirectChatRepository {

    @Insert("INSERT INTO direct_chat (user_a_id, user_b_id, scope, last_message, last_time) " +
            "VALUES (#{userAId}, #{userBId}, #{scope}, #{lastMessage}, CURRENT_TIMESTAMP)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(DirectChat chat);

    @Select("SELECT * FROM direct_chat WHERE id = #{id}")
    DirectChat findById(Long id);

    /** 按规范化后的用户对查找会话 */
    @Select("SELECT * FROM direct_chat WHERE user_a_id = #{userAId} AND user_b_id = #{userBId}")
    DirectChat findByPair(@Param("userAId") Long userAId, @Param("userBId") Long userBId);

    @Update("UPDATE direct_chat SET last_message = #{lastMessage}, last_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int touch(@Param("id") Long id, @Param("lastMessage") String lastMessage);

    /** 我参与的全部私聊会话(按最后一条消息倒序) */
    @Select("""
            SELECT c.id AS chatId, c.scope, c.last_message AS lastMessage, c.last_time AS lastTime,
                   (SELECT COUNT(*) FROM direct_chat_message m
                     WHERE m.chat_id = c.id AND m.sender_id <> #{userId} AND m.is_read = 0) AS unreadCount
            FROM direct_chat c
            WHERE c.user_a_id = #{userId} OR c.user_b_id = #{userId}
            ORDER BY c.last_time DESC, c.id DESC
            """)
    List<DirectChatView> findChatsByUser(@Param("userId") Long userId);

    @Insert("INSERT INTO direct_chat_message (chat_id, sender_id, content) " +
            "VALUES (#{chatId}, #{senderId}, #{content})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMessage(DirectChatMessage message);

    @Select("""
            SELECT m.id, m.chat_id AS chatId, m.sender_id AS senderId, u.real_name AS senderName,
                   m.content, m.is_read AS isRead, m.create_time AS createTime
            FROM direct_chat_message m
            JOIN `user` u ON u.id = m.sender_id
            WHERE m.chat_id = #{chatId}
            ORDER BY m.id DESC
            LIMIT #{limit}
            """)
    List<DirectChatMessageView> findRecentMessages(@Param("chatId") Long chatId, @Param("limit") int limit);

    /** 把对端发给我的消息标记为已读 */
    @Update("UPDATE direct_chat_message SET is_read = 1 WHERE chat_id = #{chatId} AND sender_id <> #{userId} AND is_read = 0")
    int markReadByPeer(@Param("chatId") Long chatId, @Param("userId") Long userId);
}
