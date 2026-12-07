package com.competition.team.repository;

import com.competition.team.dto.response.WeeklyReportView;
import com.competition.team.entity.ProjectWeeklyReport;
import org.apache.ibatis.annotations.*;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface WeeklyReportRepository {

    String SELECT_VIEW = """
            SELECT w.id, w.project_id AS projectId, p.name AS projectName,
                   w.user_id AS userId, u.real_name AS userName,
                   w.report_type AS reportType, w.week_start AS weekStart, w.week_end AS weekEnd,
                   w.content, w.plan_next AS planNext, w.issues, w.status,
                   w.review_comment AS reviewComment, w.review_score AS reviewScore,
                   r.real_name AS reviewerName, w.review_time AS reviewTime,
                   w.create_time AS createTime, w.update_time AS updateTime
            FROM project_weekly_report w
            LEFT JOIN `user` u ON u.id = w.user_id
            LEFT JOIN `user` r ON r.id = w.reviewer_id
            LEFT JOIN project p ON p.id = w.project_id
            """;

    @Select(SELECT_VIEW + " WHERE w.project_id = #{projectId} ORDER BY w.week_start DESC, w.report_type DESC, w.id")
    List<WeeklyReportView> findByProject(Long projectId);

    @Select(SELECT_VIEW + " WHERE w.project_id = #{projectId} AND w.week_start = #{weekStart} " +
            "ORDER BY w.report_type DESC, w.id")
    List<WeeklyReportView> findByProjectAndWeek(@Param("projectId") Long projectId,
                                                @Param("weekStart") LocalDate weekStart);

    @Select(SELECT_VIEW + " WHERE w.id = #{id}")
    WeeklyReportView findViewById(Long id);

    @Select("SELECT * FROM project_weekly_report WHERE id = #{id}")
    ProjectWeeklyReport findById(Long id);

    @Select("SELECT * FROM project_weekly_report WHERE project_id = #{projectId} AND user_id = #{userId} " +
            "AND week_start = #{weekStart} AND report_type = #{reportType}")
    ProjectWeeklyReport findOne(@Param("projectId") Long projectId,
                                @Param("userId") Long userId,
                                @Param("weekStart") LocalDate weekStart,
                                @Param("reportType") String reportType);

    @Insert("INSERT INTO project_weekly_report (project_id, user_id, report_type, week_start, week_end, " +
            "content, plan_next, issues, status) VALUES (#{projectId}, #{userId}, #{reportType}, #{weekStart}, " +
            "#{weekEnd}, #{content}, #{planNext}, #{issues}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ProjectWeeklyReport report);

    @Update("UPDATE project_weekly_report SET content = #{content}, plan_next = #{planNext}, issues = #{issues}, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateContent(ProjectWeeklyReport report);

    /** 队长重新汇总:内容更新并回到待批阅状态 */
    @Update("UPDATE project_weekly_report SET content = #{content}, status = 'SUBMITTED', " +
            "review_comment = NULL, review_score = NULL, reviewer_id = NULL, review_time = NULL, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateSummary(ProjectWeeklyReport report);

    @Update("UPDATE project_weekly_report SET status = 'REVIEWED', review_comment = #{comment}, " +
            "review_score = #{score}, reviewer_id = #{reviewerId}, review_time = CURRENT_TIMESTAMP, " +
            "update_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int review(@Param("id") Long id,
               @Param("comment") String comment,
               @Param("score") Integer score,
               @Param("reviewerId") Long reviewerId);
}
