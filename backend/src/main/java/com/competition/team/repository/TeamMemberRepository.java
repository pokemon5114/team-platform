package com.competition.team.repository;

import com.competition.team.dto.response.MemberView;
import com.competition.team.entity.TeamMember;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface TeamMemberRepository {

    @Insert("INSERT INTO team_member (team_id, user_id, role) VALUES (#{teamId}, #{userId}, #{role})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TeamMember member);

    @Select("""
            SELECT tm.id, tm.user_id AS userId, u.username, u.real_name AS realName, u.college, u.email,
                   tm.role, tm.join_time AS joinTime
            FROM team_member tm JOIN `user` u ON u.id = tm.user_id
            WHERE tm.team_id = #{teamId} ORDER BY tm.join_time
            """)
    List<MemberView> findByTeamId(Long teamId);

    @Select("SELECT * FROM team_member WHERE id = #{id}")
    TeamMember findById(Long id);

    @Select("SELECT * FROM team_member WHERE team_id = #{teamId} AND user_id = #{userId}")
    TeamMember findByTeamAndUser(@Param("teamId") Long teamId, @Param("userId") Long userId);

    @Delete("DELETE FROM team_member WHERE id = #{id}")
    int deleteById(Long id);

    /** 调整成员在团队内的角色(负责人/副队长/成员) */
    @Update("UPDATE team_member SET role = #{role} WHERE team_id = #{teamId} AND user_id = #{userId}")
    int updateRole(@Param("teamId") Long teamId,
                   @Param("userId") Long userId,
                   @Param("role") com.competition.team.entity.enums.MemberRole role);

    @Select("SELECT team_id FROM team_member WHERE user_id = #{userId}")
    List<Long> findTeamIdsByUser(Long userId);

    /** 用户当前加入的有效团队数(已解散的团队不算) */
    @Select("""
            SELECT COUNT(*) FROM team_member tm
            JOIN team t ON t.id = tm.team_id
            WHERE tm.user_id = #{userId} AND t.status <> 'CLOSED'
            """)
    int countActiveTeamsByUser(Long userId);
}
