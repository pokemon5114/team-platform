package com.competition.team.repository;

import com.competition.team.dto.response.AssessmentResultResponse;
import com.competition.team.entity.Assessment;
import org.apache.ibatis.annotations.*;

import java.math.BigDecimal;
import java.util.List;

@Mapper
public interface AssessmentRepository {

    @Insert("INSERT INTO assessment (user_id, recruitment_id, question_ids, total_questions, status) " +
            "VALUES (#{userId}, #{recruitmentId}, #{questionIds}, #{totalQuestions}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Assessment assessment);

    @Select("SELECT * FROM assessment WHERE id = #{id}")
    Assessment findById(Long id);

    @Update("UPDATE assessment SET correct_count = #{correctCount}, score = #{score}, status = 'SUBMITTED', " +
            "submit_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int submit(@Param("id") Long id, @Param("correctCount") int correctCount, @Param("score") BigDecimal score);

    @Update("UPDATE assessment SET status = 'EXPIRED', submit_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int expire(Long id);

    @Select("SELECT * FROM assessment WHERE user_id = #{userId} AND recruitment_id = #{recruitmentId} " +
            "AND status = 'IN_PROGRESS' ORDER BY id DESC LIMIT 1")
    Assessment findInProgress(@Param("userId") Long userId, @Param("recruitmentId") Long recruitmentId);

    @Select("SELECT * FROM assessment WHERE user_id = #{userId} AND recruitment_id = #{recruitmentId} " +
            "AND status = 'SUBMITTED' ORDER BY submit_time DESC, id DESC LIMIT 1")
    Assessment findLatestSubmitted(@Param("userId") Long userId, @Param("recruitmentId") Long recruitmentId);

    @Select("SELECT MAX(score) FROM assessment WHERE user_id = #{userId} AND status = 'SUBMITTED'")
    BigDecimal maxScore(Long userId);

    @Select("""
            SELECT a.id, a.recruitment_id AS recruitmentId, t.name AS teamName, r.position_name AS positionName,
                   a.total_questions AS totalQuestions, a.correct_count AS correctCount, a.score,
                   a.status, a.submit_time AS submitTime
            FROM assessment a
            JOIN recruitment r ON r.id = a.recruitment_id
            JOIN team t ON t.id = r.team_id
            WHERE a.user_id = #{userId} AND a.status = 'SUBMITTED'
            ORDER BY a.submit_time DESC, a.id DESC
            """)
    List<AssessmentResultResponse> listSubmittedByUser(Long userId);

    @Select("SELECT COUNT(*) FROM assessment")
    long count();
}
