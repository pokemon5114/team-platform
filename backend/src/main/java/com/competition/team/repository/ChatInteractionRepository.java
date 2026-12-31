package com.competition.team.repository;

import com.competition.team.dto.response.ChatInteractionView;
import com.competition.team.entity.ChatInteraction;
import org.apache.ibatis.annotations.*;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface ChatInteractionRepository {

    String SELECT_VIEW = """
            SELECT i.id, i.chat_id AS chatId, i.chat_kind AS chatKind, i.initiator_id AS initiatorId,
                   ui.real_name AS initiatorName, i.peer_id AS peerId, up.real_name AS peerName,
                   i.type, i.title, i.status, i.schedule_at AS scheduleAt, i.create_time AS createTime
            FROM chat_interaction i
            JOIN `user` ui ON ui.id = i.initiator_id
            JOIN `user` up ON up.id = i.peer_id
            """;

    @Insert("INSERT INTO chat_interaction (chat_id, chat_kind, initiator_id, peer_id, type, title, status, schedule_at) " +
            "VALUES (#{chatId}, #{chatKind}, #{initiatorId}, #{peerId}, #{type}, #{title}, #{status}, #{scheduleAt})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ChatInteraction interaction);

    @Select("SELECT * FROM chat_interaction WHERE id = #{id}")
    ChatInteraction findById(Long id);

    @Update("UPDATE chat_interaction SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    @Select(SELECT_VIEW + " WHERE i.id = #{id}")
    ChatInteractionView findViewById(Long id);

    /** 会话内的互动请求 */
    @Select(SELECT_VIEW + " WHERE i.chat_id = #{chatId} AND i.chat_kind = #{chatKind} ORDER BY i.id DESC LIMIT #{limit}")
    List<ChatInteractionView> findByChat(@Param("chatId") Long chatId,
                                         @Param("chatKind") String chatKind,
                                         @Param("limit") int limit);

    /** 与我相关的待处理互动请求 */
    @Select(SELECT_VIEW + " WHERE i.peer_id = #{userId} AND i.status = 'PENDING' ORDER BY i.id DESC LIMIT #{limit}")
    List<ChatInteractionView> findPendingForUser(@Param("userId") Long userId, @Param("limit") int limit);

    /** 将超时的待处理互动请求标记为过期 */
    @Update("UPDATE chat_interaction SET status = 'EXPIRED' WHERE status = 'PENDING' " +
            "AND schedule_at IS NOT NULL AND schedule_at < CURRENT_TIMESTAMP")
    int expireOverdue();

    /** 会话内是否已有同类型的待处理请求,避免重复发起 */
    @Select("SELECT * FROM chat_interaction WHERE chat_id = #{chatId} AND chat_kind = #{chatKind} " +
            "AND initiator_id = #{initiatorId} AND peer_id = #{peerId} AND type = #{type} AND status = 'PENDING' " +
            "ORDER BY id DESC LIMIT 1")
    ChatInteraction findPending(@Param("chatId") Long chatId,
                                @Param("chatKind") String chatKind,
                                @Param("initiatorId") Long initiatorId,
                                @Param("peerId") Long peerId,
                                @Param("type") String type);
}
