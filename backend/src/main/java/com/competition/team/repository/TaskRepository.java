package com.competition.team.repository;

import com.competition.team.dto.response.TaskView;
import com.competition.team.entity.Task;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface TaskRepository {

    String SELECT_VIEW = """
            SELECT t.id, t.project_id AS projectId, pr.name AS projectName,
                   t.milestone_id AS milestoneId, m.name AS milestoneName,
                   t.assignee_id AS assigneeId, u.real_name AS assigneeName, t.title, t.description,
                   t.outcome, t.status, t.priority, t.deadline, t.start_time AS startTime, t.complete_time AS completeTime,
                   t.depend_on_id AS dependOnId, dep.title AS dependOnTitle,
                   CASE WHEN dep.id IS NOT NULL AND dep.status != 'DONE' THEN TRUE ELSE FALSE END AS dependBlocked,
                   CASE WHEN t.deadline IS NOT NULL AND CURRENT_TIMESTAMP > t.deadline AND t.status != 'DONE'
                        THEN TRUE ELSE FALSE END AS overdue
            FROM task t
            LEFT JOIN milestone m ON m.id = t.milestone_id
            LEFT JOIN `user` u ON u.id = t.assignee_id
            LEFT JOIN project pr ON pr.id = t.project_id
            LEFT JOIN task dep ON dep.id = t.depend_on_id
            """;

    @Insert("INSERT INTO task (project_id, milestone_id, assignee_id, depend_on_id, title, description, outcome, status, priority, deadline, start_time) " +
            "VALUES (#{projectId}, #{milestoneId}, #{assigneeId}, #{dependOnId}, #{title}, #{description}, #{outcome}, #{status}, #{priority}, #{deadline}, #{startTime})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Task task);

    @Select("SELECT * FROM task WHERE id = #{id}")
    Task findById(Long id);

    @Select(SELECT_VIEW + " WHERE t.id = #{id}")
    TaskView findViewById(Long id);

    @Update("<script>UPDATE task SET " +
            "<if test='title != null'>title = #{title},</if>" +
            "<if test='description != null'>description = #{description},</if>" +
            "<if test='outcome != null'>outcome = #{outcome},</if>" +
            "<if test='milestoneId != null'>milestone_id = #{milestoneId},</if>" +
            "<if test='priority != null'>priority = #{priority},</if>" +
            "<if test='deadline != null'>deadline = #{deadline},</if>" +
            "<if test='status != null'>status = #{status},</if>" +
            "id = id WHERE id = #{id}</script>")
    int update(Task task);

    @Update("UPDATE task SET assignee_id = #{assigneeId}, start_time = CURRENT_TIMESTAMP " +
            "WHERE id = #{id} AND assignee_id IS NULL")
    int claim(@Param("id") Long id, @Param("assigneeId") Long assigneeId);

    @Update("UPDATE task SET assignee_id = #{assigneeId} WHERE id = #{id}")
    int assign(@Param("id") Long id, @Param("assigneeId") Long assigneeId);

    /** 设置/清除前置任务(dependOnId 为 null 表示无依赖) */
    @Update("UPDATE task SET depend_on_id = #{dependOnId} WHERE id = #{id}")
    int updateDependency(@Param("id") Long id, @Param("dependOnId") Long dependOnId);

    @Update("UPDATE task SET status = 'IN_PROGRESS', start_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int markInProgress(Long id);

    @Update("UPDATE task SET status = 'DONE', complete_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int markDone(Long id);

    @Update("UPDATE task SET status = 'DONE', outcome = #{outcome}, complete_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int completeWithOutcome(@Param("id") Long id, @Param("outcome") String outcome);

    @Update("UPDATE task SET milestone_id = NULL WHERE milestone_id = #{milestoneId}")
    int clearMilestone(Long milestoneId);

    @Delete("DELETE FROM task WHERE project_id = #{projectId}")
    int deleteByProjectId(Long projectId);

    @Select("<script>" + SELECT_VIEW +
            " WHERE t.project_id = #{projectId} " +
            "<if test='assigneeId != null'>AND t.assignee_id = #{assigneeId}</if>" +
            "<if test='status != null'>AND t.status = #{status}</if>" +
            " ORDER BY t.priority, t.deadline, t.id</script>")
    List<TaskView> findByProjectId(@Param("projectId") Long projectId,
                                   @Param("assigneeId") Long assigneeId,
                                   @Param("status") String status);

    /** 我的待办:分配给我自己的任务(跨项目) */
    @Select("<script>" + SELECT_VIEW +
            " WHERE t.assignee_id = #{userId} " +
            "<if test='status != null and status != \"\"'>AND t.status = #{status}</if>" +
            " ORDER BY CASE WHEN t.status = 'DONE' THEN 1 ELSE 0 END, t.priority, t.deadline, t.id</script>")
    List<TaskView> findMine(@Param("userId") Long userId, @Param("status") String status);
}
