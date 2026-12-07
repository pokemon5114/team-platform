package com.competition.team.repository;

import com.competition.team.dto.response.TeamView;
import com.competition.team.entity.Team;
import com.competition.team.entity.enums.TeamStatus;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface TeamRepository {

    String SELECT_VIEW = """
            SELECT t.id, t.name, t.type, t.leader_id AS leaderId, u.real_name AS leaderName,
                   t.competition_id AS competitionId, c.name AS competitionName,
                   t.teacher_id AS teacherId, tu.real_name AS teacherName,
                   t.current_size AS currentSize, t.max_size AS maxSize, t.status, t.description, t.create_time AS createTime
            FROM team t
            JOIN `user` u ON u.id = t.leader_id
            LEFT JOIN competition c ON c.id = t.competition_id
            LEFT JOIN `user` tu ON tu.id = t.teacher_id
            """;

    @Insert("INSERT INTO team (name, type, leader_id, competition_id, teacher_id, current_size, max_size, status, description) " +
            "VALUES (#{name}, #{type}, #{leaderId}, #{competitionId}, #{teacherId}, #{currentSize}, #{maxSize}, #{status}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Team team);

    @Select(SELECT_VIEW + " WHERE t.id = #{id}")
    TeamView findViewById(Long id);

    @Select("SELECT * FROM team WHERE id = #{id}")
    Team findById(Long id);

    /** 行锁读取团队,用于并发的入队/录用/人数变更 */
    @Select("SELECT * FROM team WHERE id = #{id} FOR UPDATE")
    Team findByIdForUpdate(Long id);

    @Select("SELECT * FROM team WHERE competition_id = #{competitionId}")
    List<Team> findByCompetitionId(Long competitionId);

    /** 竞赛截止后仍需处理的团队:仍在招募,或仍有开放岗位 */
    @Select("SELECT t.* FROM team t WHERE t.competition_id = #{competitionId} " +
            "AND (t.status = 'RECRUITING' OR EXISTS (SELECT 1 FROM recruitment r WHERE r.team_id = t.id AND r.status = 'OPEN'))")
    List<Team> findTeamsToClose(Long competitionId);

    @Update("<script>UPDATE team SET " +
            "<if test='name != null'>name = #{name},</if>" +
            "<if test='maxSize != null'>max_size = #{maxSize},</if>" +
            "<if test='status != null'>status = #{status},</if>" +
            "<if test='description != null'>description = #{description},</if>" +
            "id = id WHERE id = #{id}</script>")
    int update(Team team);

    @Update("UPDATE team SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") TeamStatus status);

    @Update("UPDATE team SET current_size = current_size + #{delta} WHERE id = #{id}")
    int adjustSize(@Param("id") Long id, @Param("delta") int delta);

    @Update("UPDATE team SET project_id = #{projectId} WHERE id = #{id}")
    int updateProjectId(@Param("id") Long id, @Param("projectId") Long projectId);

    @Update("UPDATE team SET teacher_id = #{teacherId} WHERE id = #{id}")
    int updateTeacher(@Param("id") Long id, @Param("teacherId") Long teacherId);

    @Update("UPDATE team SET teacher_id = NULL WHERE id = #{id}")
    int clearTeacher(Long id);

    @Update("UPDATE team SET leader_id = #{leaderId} WHERE id = #{id}")
    int updateLeader(@Param("id") Long id, @Param("leaderId") Long leaderId);

    @Select(SELECT_VIEW + " WHERE t.teacher_id = #{teacherId} ORDER BY t.create_time DESC")
    List<TeamView> findByTeacherId(Long teacherId);

    @Select("SELECT COUNT(*) FROM team WHERE teacher_id = #{teacherId}")
    long countByTeacherId(Long teacherId);

    /** 用户参与过的竞赛类别(用于竞赛类型维度匹配) */
    @Select("""
            SELECT DISTINCT c.category FROM team t
            JOIN competition c ON c.id = t.competition_id
            WHERE c.category IS NOT NULL AND c.category <> ''
              AND (t.leader_id = #{userId} OR t.id IN (SELECT team_id FROM team_member WHERE user_id = #{userId}))
            """)
    List<String> findCompetitionCategoriesByUser(Long userId);

    @Select(SELECT_VIEW + " WHERE t.leader_id = #{userId} ORDER BY t.create_time DESC")
    List<TeamView> findByLeaderId(Long userId);

    @Select(SELECT_VIEW + " WHERE t.id IN (SELECT tm.team_id FROM team_member tm WHERE tm.user_id = #{userId}) " +
            "ORDER BY t.create_time DESC")
    List<TeamView> findJoinedTeams(Long userId);

    @Select("<script>" + SELECT_VIEW +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (t.name LIKE CONCAT('%',#{keyword},'%') OR t.description LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='status != null'>AND t.status = #{status}</if>" +
            "<if test='type != null'>AND t.type = #{type}</if>" +
            "<if test='competitionId != null'>AND t.competition_id = #{competitionId}</if>" +
            "<if test='category != null and category != \"\"'>AND c.category = #{category}</if>" +
            "</where> ORDER BY t.create_time DESC LIMIT #{offset}, #{size}</script>")
    List<TeamView> page(@Param("keyword") String keyword,
                        @Param("status") TeamStatus status,
                        @Param("type") String type,
                        @Param("competitionId") Long competitionId,
                        @Param("category") String category,
                        @Param("offset") int offset,
                        @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM team t " +
            "LEFT JOIN competition c ON c.id = t.competition_id " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (t.name LIKE CONCAT('%',#{keyword},'%') OR t.description LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='status != null'>AND t.status = #{status}</if>" +
            "<if test='type != null'>AND t.type = #{type}</if>" +
            "<if test='competitionId != null'>AND t.competition_id = #{competitionId}</if>" +
            "<if test='category != null and category != \"\"'>AND c.category = #{category}</if>" +
            "</where></script>")
    long count(@Param("keyword") String keyword,
               @Param("status") TeamStatus status,
               @Param("type") String type,
               @Param("competitionId") Long competitionId,
               @Param("category") String category);

    @Select("SELECT COUNT(*) FROM team")
    long countAll();

    @Select("SELECT COUNT(*) FROM team WHERE status = #{status}")
    long countByStatus(TeamStatus status);
}
