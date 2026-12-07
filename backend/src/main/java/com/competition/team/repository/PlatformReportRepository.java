package com.competition.team.repository;

import com.competition.team.entity.PlatformReport;
import org.apache.ibatis.annotations.*;

import java.util.List;

/** 报表快照仓储 */
@Mapper
public interface PlatformReportRepository {

    @Insert("INSERT INTO platform_report (dimension, period, content, creator_id) " +
            "VALUES (#{dimension}, #{period}, #{content}, #{creatorId})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(PlatformReport report);

    @Select("SELECT * FROM platform_report ORDER BY create_time DESC, id DESC LIMIT #{limit}")
    List<PlatformReport> findLatest(@Param("limit") int limit);

    @Select("SELECT * FROM platform_report WHERE id = #{id}")
    PlatformReport findById(Long id);

    @Delete("DELETE FROM platform_report WHERE id = #{id}")
    int deleteById(Long id);
}
