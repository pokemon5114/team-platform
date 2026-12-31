package com.competition.team.repository;

import com.competition.team.entity.SkillTag;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface UserSkillTagRepository {

    @Select("SELECT COUNT(*) FROM user_skill_tag WHERE user_id = #{userId} AND tag_id = #{tagId}")
    int countByUserIdAndTagId(@Param("userId") Long userId, @Param("tagId") Long tagId);

    @Insert("INSERT INTO user_skill_tag (user_id, tag_id, proficiency) VALUES (#{userId}, #{tagId}, #{proficiency})")
    int insert(@Param("userId") Long userId, @Param("tagId") Long tagId,
               @Param("proficiency") Integer proficiency);

    @Delete("DELETE FROM user_skill_tag WHERE user_id = #{userId} AND tag_id = #{tagId}")
    int deleteByUserIdAndTagId(@Param("userId") Long userId, @Param("tagId") Long tagId);

    /** 更新某项技能的熟练度(1-5) */
    @Update("UPDATE user_skill_tag SET proficiency = #{proficiency} WHERE user_id = #{userId} AND tag_id = #{tagId}")
    int updateProficiency(@Param("userId") Long userId, @Param("tagId") Long tagId,
                           @Param("proficiency") int proficiency);

    @Select("SELECT st.* FROM skill_tag st JOIN user_skill_tag ust ON ust.tag_id = st.id " +
            "WHERE ust.user_id = #{userId} ORDER BY st.id")
    java.util.List<SkillTag> findTagsByUserId(Long userId);

    /** 用户技能标签(联表带熟练度),用于匹配算法计算 */
    @Select("SELECT st.id AS id, st.tag_name AS tagName, st.category AS category, " +
            "st.description AS description, ust.proficiency AS proficiency " +
            "FROM skill_tag st JOIN user_skill_tag ust ON ust.tag_id = st.id " +
            "WHERE ust.user_id = #{userId} ORDER BY st.id")
    java.util.List<SkillTag> findTagsWithProficiencyByUserId(Long userId);

    @Select("SELECT COUNT(*) FROM user_skill_tag WHERE tag_id = #{tagId}")
    int countByTagId(@Param("tagId") Long tagId);
}
