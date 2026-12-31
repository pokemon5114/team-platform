package com.competition.team.repository;

import com.competition.team.entity.Competition;
import com.competition.team.entity.enums.CompetitionStatus;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.util.List;

@Mapper
public interface CompetitionRepository {

    @Select("SELECT * FROM competition ORDER BY id")
    List<Competition> findAll();

    @Select("SELECT * FROM competition WHERE status = #{status} ORDER BY id")
    List<Competition> findByStatus(CompetitionStatus status);

    @Select("SELECT * FROM competition WHERE id = #{id}")
    Competition findById(Long id);

    /** 报名时间已截止的竞赛 */
    @Select("SELECT * FROM competition WHERE sign_up_end IS NOT NULL AND sign_up_end < CURRENT_TIMESTAMP")
    List<Competition> findExpired();

    @Insert("INSERT INTO competition (name, season, description, category, sign_up_start, sign_up_end, max_team_size, status) " +
            "VALUES (#{name}, #{season}, #{description}, #{category}, #{signUpStart}, #{signUpEnd}, #{maxTeamSize}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Competition competition);

    @Update("UPDATE competition SET name = #{name}, season = #{season}, description = #{description}, category = #{category}, " +
            "sign_up_start = #{signUpStart}, sign_up_end = #{signUpEnd}, max_team_size = #{maxTeamSize}, " +
            "status = #{status} WHERE id = #{id}")
    int update(Competition competition);

    @Update("UPDATE competition SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") CompetitionStatus status);

    @Select("SELECT COUNT(*) FROM competition")
    long countAll();

    @Delete("DELETE FROM competition WHERE id = #{id}")
    int deleteById(Long id);
}
