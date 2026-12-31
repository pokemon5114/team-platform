package com.competition.team.repository;

import com.competition.team.entity.LeadershipTransfer;
import com.competition.team.entity.enums.TransferStatus;
import org.apache.ibatis.annotations.*;

@Mapper
public interface LeadershipTransferRepository {

    @Insert("INSERT INTO leadership_transfer (team_id, from_user_id, to_user_id, status) " +
            "VALUES (#{teamId}, #{fromUserId}, #{toUserId}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(LeadershipTransfer transfer);

    @Select("SELECT * FROM leadership_transfer WHERE id = #{id}")
    LeadershipTransfer findById(Long id);

    /** 团队当前待确认的转让请求(同一时间最多一条) */
    @Select("SELECT * FROM leadership_transfer WHERE team_id = #{teamId} AND status = 'PENDING' " +
            "ORDER BY id DESC LIMIT 1")
    LeadershipTransfer findPendingByTeam(Long teamId);

    /** 当前用户相关的待确认转让请求(发起人或接任人均可查看) */
    @Select("SELECT * FROM leadership_transfer WHERE team_id = #{teamId} AND status = 'PENDING' " +
            "AND (from_user_id = #{userId} OR to_user_id = #{userId}) ORDER BY id DESC LIMIT 1")
    LeadershipTransfer findPendingForUser(@Param("teamId") Long teamId, @Param("userId") Long userId);

    @Update("UPDATE leadership_transfer SET status = #{status}, handle_time = NOW() WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") TransferStatus status);
}
