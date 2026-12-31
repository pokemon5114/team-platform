package com.competition.team.repository;

import com.competition.team.entity.MatchPreference;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface MatchPreferenceRepository {

    @Delete("DELETE FROM match_preference WHERE user_id = #{userId}")
    int deleteByUserId(Long userId);

    @Insert("INSERT INTO match_preference (user_id, recruitment_id, rank_no) " +
            "VALUES (#{userId}, #{recruitmentId}, #{rankNo})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(MatchPreference preference);

    @Select("""
            SELECT mp.id, mp.user_id AS userId, mp.recruitment_id AS recruitmentId, mp.rank_no AS rankNo,
                   mp.create_time AS createTime, r.position_name AS positionName, t.name AS teamName,
                   r.status AS status
            FROM match_preference mp
            JOIN recruitment r ON r.id = mp.recruitment_id
            JOIN team t ON t.id = r.team_id
            WHERE mp.user_id = #{userId}
            ORDER BY mp.rank_no
            """)
    List<MatchPreference> findByUserId(Long userId);

    @Select("""
            SELECT mp.id, mp.user_id AS userId, mp.recruitment_id AS recruitmentId,
                   mp.rank_no AS rankNo, mp.create_time AS createTime
            FROM match_preference mp
            JOIN recruitment r ON r.id = mp.recruitment_id
            WHERE r.team_id = #{teamId}
            ORDER BY mp.user_id, mp.rank_no
            """)
    List<MatchPreference> findByTeamId(Long teamId);

    @Select("SELECT COUNT(*) FROM match_preference")
    long count();
}
