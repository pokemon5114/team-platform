package com.competition.team.repository;

import com.competition.team.dto.response.AssessmentAnswerView;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface AssessmentAnswerRepository {

    @Select("SELECT question_id AS questionId, chosen_option AS chosen, correct " +
            "FROM assessment_answer WHERE assessment_id = #{assessmentId} ORDER BY id")
    List<AssessmentAnswerView> findByAssessmentId(Long assessmentId);

    @Insert("INSERT INTO assessment_answer (assessment_id, question_id, chosen_option, correct) " +
            "VALUES (#{assessmentId}, #{questionId}, #{chosen}, #{correct})")
    int insert(@Param("assessmentId") Long assessmentId,
               @Param("questionId") Long questionId,
               @Param("chosen") String chosen,
               @Param("correct") boolean correct);
}
