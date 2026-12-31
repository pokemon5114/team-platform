package com.competition.team.repository;

import com.competition.team.dto.response.MetricItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 平台统计聚合查询
 */
@Mapper
public interface StatisticsRepository {

    @Select("SELECT COUNT(*) FROM `user` WHERE create_time >= #{since}")
    long countUsers(@Param("since") LocalDateTime since);

    @Select("SELECT COUNT(*) FROM `user` WHERE role = #{role} AND create_time >= #{since}")
    long countUsersByRole(@Param("role") String role, @Param("since") LocalDateTime since);

    @Select("SELECT COUNT(*) FROM team WHERE create_time >= #{since}")
    long countTeams(@Param("since") LocalDateTime since);

    @Select("SELECT COUNT(*) FROM project WHERE create_time >= #{since}")
    long countProjects(@Param("since") LocalDateTime since);

    @Select("SELECT COUNT(*) FROM achievement WHERE create_time >= #{since}")
    long countAchievements(@Param("since") LocalDateTime since);

    @Select("SELECT COUNT(*) FROM achievement WHERE status = 'PENDING' AND create_time >= #{since}")
    long countPendingAchievements(@Param("since") LocalDateTime since);

    @Select("SELECT COUNT(*) FROM competition WHERE status = 'PUBLISHED'")
    long countPublishedCompetitions();

    @Select("""
            SELECT college AS name, COUNT(*) AS cnt FROM `user`
            WHERE create_time >= #{since} AND college IS NOT NULL AND college <> ''
            GROUP BY college ORDER BY cnt DESC
            """)
    List<MetricItem> countByCollege(@Param("since") LocalDateTime since);

    @Select("""
            SELECT st.tag_name AS name, COUNT(*) AS cnt
            FROM skill_tag st
            JOIN user_skill_tag ust ON ust.tag_id = st.id
            JOIN `user` u ON u.id = ust.user_id
            WHERE u.create_time >= #{since}
            GROUP BY st.tag_name ORDER BY cnt DESC LIMIT 10
            """)
    List<MetricItem> topTags(@Param("since") LocalDateTime since);

    @Select("""
            SELECT COALESCE(c.name, '自主组队') AS name, COUNT(*) AS cnt
            FROM team t LEFT JOIN competition c ON c.id = t.competition_id
            WHERE t.create_time >= #{since}
            GROUP BY COALESCE(c.name, '自主组队') ORDER BY cnt DESC
            """)
    List<MetricItem> teamsByCompetition(@Param("since") LocalDateTime since);

    @Select("""
            SELECT status AS name, COUNT(*) AS cnt FROM team
            WHERE create_time >= #{since} GROUP BY status ORDER BY cnt DESC
            """)
    List<MetricItem> teamsByStatus(@Param("since") LocalDateTime since);
}
