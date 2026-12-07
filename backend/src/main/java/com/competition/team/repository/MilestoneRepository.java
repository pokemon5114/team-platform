package com.competition.team.repository;

import com.competition.team.entity.Milestone;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface MilestoneRepository {

    @Insert("INSERT INTO milestone (project_id, name, description, deadline, status, order_num) " +
            "VALUES (#{projectId}, #{name}, #{description}, #{deadline}, #{status}, #{orderNum})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Milestone milestone);

    @Select("SELECT * FROM milestone WHERE id = #{id}")
    Milestone findById(Long id);

    @Select("SELECT * FROM milestone WHERE project_id = #{projectId} ORDER BY order_num, id")
    List<Milestone> findByProjectId(Long projectId);

    @Update("<script>UPDATE milestone SET " +
            "<if test='name != null'>name = #{name},</if>" +
            "<if test='description != null'>description = #{description},</if>" +
            "<if test='deadline != null'>deadline = #{deadline},</if>" +
            "<if test='status != null'>status = #{status},</if>" +
            "<if test='orderNum != null'>order_num = #{orderNum},</if>" +
            "id = id WHERE id = #{id}</script>")
    int update(Milestone milestone);

    @Delete("DELETE FROM milestone WHERE id = #{id}")
    int deleteById(Long id);

    @Delete("DELETE FROM milestone WHERE project_id = #{projectId}")
    int deleteByProjectId(Long projectId);
}
