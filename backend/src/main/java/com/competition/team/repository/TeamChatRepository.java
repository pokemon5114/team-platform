package com.competition.team.repository;

import com.competition.team.dto.response.TeamChatMessageView;
import com.competition.team.entity.TeamChatMessage;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface TeamChatRepository {

    @Insert("INSERT INTO team_chat_message (team_id, user_id, content) VALUES (#{teamId}, #{userId}, #{content})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TeamChatMessage message);

    @Select("""
            SELECT c.id, c.team_id AS teamId, c.user_id AS userId, u.real_name AS userName,
                   c.content, c.create_time AS createTime
            FROM team_chat_message c
            JOIN `user` u ON u.id = c.user_id
            WHERE c.team_id = #{teamId}
            ORDER BY c.id DESC
            LIMIT #{limit}
            """)
    List<TeamChatMessageView> findRecent(@Param("teamId") Long teamId, @Param("limit") int limit);
}
