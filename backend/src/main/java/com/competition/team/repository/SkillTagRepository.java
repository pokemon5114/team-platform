package com.competition.team.repository;

import com.competition.team.entity.SkillTag;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SkillTagRepository {

    @Select("SELECT * FROM skill_tag ORDER BY category, id")
    List<SkillTag> findAll();

    @Select("SELECT * FROM skill_tag WHERE category = #{category} ORDER BY id")
    List<SkillTag> findByCategory(String category);

    @Select("SELECT * FROM skill_tag WHERE id = #{id}")
    SkillTag findById(Long id);

    @Select("SELECT * FROM skill_tag WHERE tag_name = #{tagName}")
    SkillTag findByTagName(String tagName);

    @Insert("INSERT INTO skill_tag (tag_name, category, description) VALUES (#{tagName}, #{category}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SkillTag tag);

    @Update("UPDATE skill_tag SET tag_name = #{tagName}, category = #{category}, description = #{description} " +
            "WHERE id = #{id}")
    int update(SkillTag tag);

    @Delete("DELETE FROM skill_tag WHERE id = #{id}")
    int deleteById(Long id);
}
