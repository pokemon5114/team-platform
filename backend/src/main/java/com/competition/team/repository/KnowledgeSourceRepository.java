package com.competition.team.repository;

import com.competition.team.entity.Achievement;
import com.competition.team.entity.Competition;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/** 知识库同步平台数据时的只读查询 */
@Mapper
public interface KnowledgeSourceRepository {

    @Select("SELECT * FROM competition ORDER BY id")
    List<Competition> listCompetitions();

    @Select("SELECT * FROM achievement WHERE status = 'APPROVED' ORDER BY id")
    List<Achievement> listApprovedAchievements();
}
