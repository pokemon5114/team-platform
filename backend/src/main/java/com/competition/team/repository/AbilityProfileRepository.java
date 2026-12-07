package com.competition.team.repository;

import com.competition.team.entity.AbilityProfile;
import org.apache.ibatis.annotations.*;

@Mapper
public interface AbilityProfileRepository {

    @Select("SELECT * FROM ability_profile WHERE user_id = #{userId}")
    AbilityProfile findByUserId(Long userId);

    @Insert("INSERT INTO ability_profile (user_id, self_intro, project_exp, award_record, weekly_hours) " +
            "VALUES (#{userId}, #{selfIntro}, #{projectExp}, #{awardRecord}, #{weeklyHours})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(AbilityProfile profile);

    @Update("UPDATE ability_profile SET self_intro = #{selfIntro}, project_exp = #{projectExp}, " +
            "award_record = #{awardRecord}, weekly_hours = #{weeklyHours}, update_time = CURRENT_TIMESTAMP " +
            "WHERE user_id = #{userId}")
    int updateByUserId(AbilityProfile profile);
}
