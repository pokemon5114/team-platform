package com.competition.team.repository;

import com.competition.team.dto.response.RecruitmentChatMessageView;
import com.competition.team.dto.response.RecruitmentChatView;
import com.competition.team.entity.RecruitmentChat;
import com.competition.team.entity.RecruitmentChatMessage;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface RecruitmentChatRepository {

    @Insert("INSERT INTO recruitment_chat (recruitment_id, team_id, student_id, leader_id, last_message, last_time) " +
            "VALUES (#{recruitmentId}, #{teamId}, #{studentId}, #{leaderId}, #{lastMessage}, CURRENT_TIMESTAMP)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(RecruitmentChat chat);

    @Select("SELECT * FROM recruitment_chat WHERE recruitment_id = #{recruitmentId} AND student_id = #{studentId}")
    RecruitmentChat findByRecruitmentAndStudent(@Param("recruitmentId") Long recruitmentId,
                                                @Param("studentId") Long studentId);

    @Select("SELECT * FROM recruitment_chat WHERE id = #{id}")
    RecruitmentChat findById(Long id);

    @Update("UPDATE recruitment_chat SET last_message = #{lastMessage}, last_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int touch(@Param("id") Long id, @Param("lastMessage") String lastMessage);

    /** 我参与的全部会话(学生侧或队长侧) */
    @Select("""
            SELECT c.id AS chatId, c.recruitment_id AS recruitmentId, r.position_name AS positionName,
                   t.name AS teamName, c.student_id AS studentId, c.leader_id AS leaderId,
                   c.last_message AS lastMessage, c.last_time AS lastTime,
                   (SELECT COUNT(*) FROM recruitment_chat_message m
                     WHERE m.chat_id = c.id AND m.sender_id <> #{userId} AND m.is_read = 0) AS unreadCount
            FROM recruitment_chat c
            JOIN recruitment r ON r.id = c.recruitment_id
            JOIN team t ON t.id = c.team_id
            WHERE c.student_id = #{userId} OR c.leader_id = #{userId}
            ORDER BY c.last_time DESC, c.id DESC
            """)
    List<RecruitmentChatView> findChatsByUser(@Param("userId") Long userId);

    @Insert("INSERT INTO recruitment_chat_message (chat_id, sender_id, content) " +
            "VALUES (#{chatId}, #{senderId}, #{content})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertMessage(RecruitmentChatMessage message);

    @Select("""
            SELECT m.id, m.chat_id AS chatId, m.sender_id AS senderId, u.real_name AS senderName,
                   m.content, m.is_read AS isRead, m.create_time AS createTime
            FROM recruitment_chat_message m
            JOIN `user` u ON u.id = m.sender_id
            WHERE m.chat_id = #{chatId}
            ORDER BY m.id DESC
            LIMIT #{limit}
            """)
    List<RecruitmentChatMessageView> findRecentMessages(@Param("chatId") Long chatId, @Param("limit") int limit);

    /** 把对端发给我的消息标记为已读 */
    @Update("UPDATE recruitment_chat_message SET is_read = 1 WHERE chat_id = #{chatId} AND sender_id <> #{userId} AND is_read = 0")
    int markReadByPeer(@Param("chatId") Long chatId, @Param("userId") Long userId);
}
