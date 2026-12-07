package com.competition.team.repository;

import com.competition.team.entity.SkillTag;
import org.apache.ibatis.annotations.*;

@Mapper
public interface UserSkillTagRepository {

    @Select("SELECT COUNT(*) FROM user_skill_tag WHERE user_id = #{userId} AND tag_id = #{tagId}")
    int countByUserIdAndTagId(@Param("userId") Long userId, @Param("tagId") Long tagId);

    @Insert("INSERT INTO user_skill_tag (user_id, tag_id) VALUES (#{userId}, #{tagId})")
    int insert(@Param("userId") Long userId, @Param("tagId") Long tagId);

    @Delete("DELETE FROM user_skill_tag WHERE user_id = #{userId} AND tag_id = #{tagId}")
    int deleteByUserIdAndTagId(@Param("userId") Long userId, @Param("tagId") Long tagId);

    @Select("SELECT st.* FROM skill_tag st JOIN user_skill_tag ust ON ust.tag_id = st.id " +
            "WHERE ust.user_id = #{userId} ORDER BY st.id")
    java.util.List<SkillTag> findTagsByUserId(Long userId);

    @Select("SELECT COUNT(*) FROM user_skill_tag WHERE tag_id = #{tagId}")
    int countByTagId(@Param("tagId") Long tagId);
}
