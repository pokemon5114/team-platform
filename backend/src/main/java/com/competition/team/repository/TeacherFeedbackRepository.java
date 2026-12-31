package com.competition.team.repository;

import com.competition.team.dto.response.FeedbackView;
import com.competition.team.entity.TeacherFeedback;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface TeacherFeedbackRepository {

    String SELECT_VIEW = """
            SELECT f.id, f.project_id AS projectId, p.name AS projectName, t.name AS teamName,
                   f.teacher_id AS teacherId, u.real_name AS teacherName,
                   f.score, f.content, f.suggestion, f.create_time AS createTime
            FROM teacher_feedback f
            JOIN project p ON p.id = f.project_id
            LEFT JOIN team t ON t.id = p.team_id
            JOIN `user` u ON u.id = f.teacher_id
            """;

    @Insert("INSERT INTO teacher_feedback (project_id, teacher_id, score, content, suggestion) " +
            "VALUES (#{projectId}, #{teacherId}, #{score}, #{content}, #{suggestion})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(TeacherFeedback feedback);

    @Select(SELECT_VIEW + " WHERE f.project_id = #{projectId} ORDER BY f.create_time DESC")
    List<FeedbackView> findByProjectId(Long projectId);

    @Select(SELECT_VIEW + " WHERE f.teacher_id = #{teacherId} ORDER BY f.create_time DESC")
    List<FeedbackView> findByTeacherId(Long teacherId);

    @Select(SELECT_VIEW + " WHERE f.id = #{id}")
    FeedbackView findById(Long id);

    @Select("SELECT COUNT(*) FROM teacher_feedback f WHERE f.teacher_id = #{teacherId}")
    long countByTeacher(Long teacherId);

    @Select("SELECT COUNT(*) FROM teacher_feedback")
    long countAll();

    @Delete("DELETE FROM teacher_feedback WHERE id = #{id}")
    int deleteById(Long id);
}
