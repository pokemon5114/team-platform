package com.competition.team.repository;

import com.competition.team.dto.response.InvitationView;
import com.competition.team.entity.Invitation;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface InvitationRepository {

    String SELECT_VIEW = """
            SELECT i.id, i.team_id AS teamId, t.name AS teamName, t.leader_id AS leaderId,
                   u.real_name AS leaderName, i.user_id AS userId, i.recruitment_id AS recruitmentId,
                   i.message, i.status, i.expire_time AS expireTime, i.invite_time AS inviteTime,
                   i.response_time AS responseTime
            FROM invitation i
            JOIN team t ON t.id = i.team_id
            JOIN `user` u ON u.id = t.leader_id
            """;

    @Insert("INSERT INTO invitation (team_id, user_id, recruitment_id, message, status, expire_time) " +
            "VALUES (#{teamId}, #{userId}, #{recruitmentId}, #{message}, #{status}, #{expireTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Invitation invitation);

    @Select("SELECT * FROM invitation WHERE id = #{id}")
    Invitation findById(Long id);

    @Update("UPDATE invitation SET status = #{status}, response_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    @Select(SELECT_VIEW + " WHERE i.id = #{id}")
    InvitationView findViewById(Long id);

    @Select(SELECT_VIEW + " WHERE i.user_id = #{userId} ORDER BY i.invite_time DESC LIMIT #{offset}, #{size}")
    List<InvitationView> pageByUserId(@Param("userId") Long userId, @Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM invitation WHERE user_id = #{userId}")
    long countByUserId(Long userId);

    @Select("SELECT * FROM invitation WHERE team_id = #{teamId} AND user_id = #{userId} AND status = 'PENDING' " +
            "AND (expire_time IS NULL OR expire_time > CURRENT_TIMESTAMP)")
    Invitation findPendingByTeamAndUser(@Param("teamId") Long teamId, @Param("userId") Long userId);

    /** 将所有已超过有效期仍待处理的邀请标记为过期 */
    @Update("UPDATE invitation SET status = 'EXPIRED' WHERE status = 'PENDING' " +
            "AND expire_time IS NOT NULL AND expire_time < CURRENT_TIMESTAMP")
    int expireOverdue();
}
