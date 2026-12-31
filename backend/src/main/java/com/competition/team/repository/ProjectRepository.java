package com.competition.team.repository;

import com.competition.team.entity.Project;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ProjectRepository {

    @Insert("INSERT INTO project (name, type, competition_id, description, start_date, end_date, status, creator_id, team_id) " +
            "VALUES (#{name}, #{type}, #{competitionId}, #{description}, #{startDate}, #{endDate}, #{status}, #{creatorId}, #{teamId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Project project);

    @Select("SELECT * FROM project WHERE id = #{id}")
    Project findById(Long id);

    @Update("<script>UPDATE project SET " +
            "<if test='name != null'>name = #{name},</if>" +
            "<if test='competitionId != null'>competition_id = #{competitionId},</if>" +
            "<if test='description != null'>description = #{description},</if>" +
            "<if test='startDate != null'>start_date = #{startDate},</if>" +
            "<if test='endDate != null'>end_date = #{endDate},</if>" +
            "<if test='status != null'>status = #{status},</if>" +
            "<if test='teamId != null'>team_id = #{teamId},</if>" +
            "id = id WHERE id = #{id}</script>")
    int update(Project project);

    @Delete("DELETE FROM project WHERE id = #{id}")
    int deleteById(Long id);

    @Select("<script>SELECT * FROM project " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND name LIKE CONCAT('%',#{keyword},'%')</if>" +
            "<if test='status != null'>AND status = #{status}</if>" +
            "</where> ORDER BY create_time DESC LIMIT #{offset}, #{size}</script>")
    List<Project> page(@Param("keyword") String keyword,
                       @Param("status") String status,
                       @Param("offset") int offset,
                       @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM project " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND name LIKE CONCAT('%',#{keyword},'%')</if>" +
            "<if test='status != null'>AND status = #{status}</if>" +
            "</where></script>")
    long count(@Param("keyword") String keyword, @Param("status") String status);

    @Select("SELECT COUNT(*) FROM project")
    long countAll();

    /** 未完成项目(用于风险巡检) */
    @Select("SELECT * FROM project WHERE status <> 'COMPLETED'")
    List<Project> findActive();

    /** 教师绑定团队下的项目 */
    @Select("SELECT * FROM project WHERE team_id IN (SELECT id FROM team WHERE teacher_id = #{teacherId}) " +
            "ORDER BY create_time DESC")
    List<Project> findByTeacherId(Long teacherId);

    /** 教师绑定团队下的项目数 */
    @Select("SELECT COUNT(*) FROM project WHERE team_id IN (SELECT id FROM team WHERE teacher_id = #{teacherId})")
    long countByTeacherId(Long teacherId);

    /** 学生视角:本人加入团队的项目或本人创建的项目 */
    @Select("<script>SELECT * FROM project p WHERE (p.team_id IN " +
            "(SELECT tm.team_id FROM team_member tm WHERE tm.user_id = #{userId}) OR p.creator_id = #{userId}) " +
            "<if test='keyword != null and keyword != \"\"'>AND p.name LIKE CONCAT('%',#{keyword},'%')</if>" +
            "<if test='status != null'>AND p.status = #{status}</if>" +
            " ORDER BY p.create_time DESC LIMIT #{offset}, #{size}</script>")
    List<Project> pageForMember(@Param("userId") Long userId,
                                @Param("keyword") String keyword,
                                @Param("status") String status,
                                @Param("offset") int offset,
                                @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM project p WHERE (p.team_id IN " +
            "(SELECT tm.team_id FROM team_member tm WHERE tm.user_id = #{userId}) OR p.creator_id = #{userId}) " +
            "<if test='keyword != null and keyword != \"\"'>AND p.name LIKE CONCAT('%',#{keyword},'%')</if>" +
            "<if test='status != null'>AND p.status = #{status}</if></script>")
    long countForMember(@Param("userId") Long userId,
                        @Param("keyword") String keyword,
                        @Param("status") String status);
}
