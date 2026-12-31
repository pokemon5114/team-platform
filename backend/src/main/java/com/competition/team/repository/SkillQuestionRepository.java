package com.competition.team.repository;

import com.competition.team.entity.SkillQuestion;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SkillQuestionRepository {

    @Select("SELECT * FROM skill_question ORDER BY id")
    List<SkillQuestion> findAll();

    @Select("SELECT * FROM skill_question WHERE recruitment_id IS NULL ORDER BY id")
    List<SkillQuestion> findGlobal();

    @Select("SELECT COUNT(*) FROM skill_question")
    long count();

    @Insert("INSERT INTO skill_question (tag_id, recruitment_id, question_type, question, option_a, option_b, " +
            "option_c, option_d, correct_option, difficulty, explanation) VALUES (#{tagId}, #{recruitmentId}, " +
            "#{questionType}, #{question}, #{optionA}, #{optionB}, #{optionC}, #{optionD}, #{correctOption}, " +
            "#{difficulty}, #{explanation})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SkillQuestion question);

    @Select("<script>SELECT * FROM skill_question WHERE recruitment_id IS NULL AND tag_id IN " +
            "<foreach collection='tagIds' item='id' open='(' separator=',' close=')'>#{id}</foreach> " +
            "ORDER BY tag_id, id</script>")
    List<SkillQuestion> findByTagIds(@Param("tagIds") List<Long> tagIds);

    /** 负责人为某个招募岗位定制的测评题目 */
    @Select("SELECT * FROM skill_question WHERE recruitment_id = #{recruitmentId} ORDER BY id")
    List<SkillQuestion> findByRecruitmentId(Long recruitmentId);

    @Select("SELECT COUNT(*) FROM skill_question WHERE recruitment_id = #{recruitmentId}")
    int countByRecruitmentId(Long recruitmentId);

    @Select("<script>SELECT * FROM skill_question WHERE id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach></script>")
    List<SkillQuestion> findByIds(@Param("ids") List<Long> ids);

    @Select("SELECT * FROM skill_question WHERE id = #{id}")
    SkillQuestion findById(Long id);

    @Delete("DELETE FROM skill_question WHERE id = #{id} AND recruitment_id = #{recruitmentId}")
    int deleteByRecruitment(@Param("id") Long id, @Param("recruitmentId") Long recruitmentId);

    @Update("UPDATE skill_question SET question_type = #{questionType}, question = #{question}, " +
            "option_a = #{optionA,jdbcType=VARCHAR}, option_b = #{optionB,jdbcType=VARCHAR}, " +
            "option_c = #{optionC,jdbcType=VARCHAR}, option_d = #{optionD,jdbcType=VARCHAR}, " +
            "correct_option = #{correctOption,jdbcType=VARCHAR}, difficulty = #{difficulty}, " +
            "explanation = #{explanation,jdbcType=VARCHAR} " +
            "WHERE id = #{id} AND recruitment_id = #{recruitmentId}")
    int update(SkillQuestion question);
}
