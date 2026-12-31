package com.competition.team.repository;

import com.competition.team.dto.response.DashboardPoint;
import com.competition.team.dto.response.TeacherWorkloadRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

/** 数据看板聚合查询 */
@Mapper
public interface AdminDashboardRepository {

    @Select("SELECT COUNT(*) FROM `user`")
    long countUsers();

    @Select("SELECT COUNT(*) FROM `user` WHERE role IN ('STUDENT', 'LEADER')")
    long countStudents();

    @Select("SELECT COUNT(*) FROM `user` WHERE role = 'TEACHER'")
    long countTeachers();

    @Select("SELECT COUNT(*) FROM team")
    long countTeams();

    @Select("SELECT COUNT(*) FROM project")
    long countProjects();

    @Select("SELECT COUNT(*) FROM application")
    long countApplications();

    @Select("SELECT COUNT(*) FROM achievement")
    long countAchievements();

    @Select("SELECT COUNT(*) FROM competition")
    long countCompetitions();

    @Select("SELECT COUNT(*) FROM task")
    long countTasks();

    @Select("SELECT COUNT(*) FROM task WHERE status = 'DONE'")
    long countDoneTasks();

    /**
     * 近 30 天的申请趋势。
     *
     * <p>起始日期由调用方以参数传入,日期取整用两种数据库都支持的 {@code DATE(...)} 表达,
     * 不依赖 MySQL 专有的 {@code DATE_FORMAT}/{@code DATE_SUB},内存库备选方案同样可用。
     */
    @Select("SELECT DATE(apply_time) AS label, COUNT(*) AS `value` " +
            "FROM application WHERE apply_time >= #{since} " +
            "GROUP BY DATE(apply_time)")
    List<DashboardPoint> applicationTrend(@Param("since") LocalDate since);

    @Select("SELECT status AS label, COUNT(*) AS `value` FROM team GROUP BY status ORDER BY `value` DESC")
    List<DashboardPoint> teamStatus();

    @Select("SELECT status AS label, COUNT(*) AS `value` FROM project GROUP BY status ORDER BY `value` DESC")
    List<DashboardPoint> projectStatus();

    @Select("SELECT category AS label, COUNT(*) AS `value` FROM achievement GROUP BY category ORDER BY `value` DESC")
    List<DashboardPoint> achievementCategory();

    @Select("SELECT status AS label, COUNT(*) AS `value` FROM achievement GROUP BY status ORDER BY `value` DESC")
    List<DashboardPoint> achievementStatus();

    @Select("SELECT status AS label, COUNT(*) AS `value` FROM task GROUP BY status ORDER BY `value` DESC")
    List<DashboardPoint> taskStatus();

    @Select("SELECT c.name AS label, COUNT(t.id) AS `value` FROM competition c " +
            "LEFT JOIN team t ON t.competition_id = c.id " +
            "GROUP BY c.id, c.name ORDER BY `value` DESC, c.id LIMIT 8")
    List<DashboardPoint> competitionTeams();

    @Select("""
            SELECT u.real_name AS name,
                   (SELECT COUNT(*) FROM team t WHERE t.teacher_id = u.id) AS teams,
                   (SELECT COUNT(*) FROM project p JOIN team t ON t.id = p.team_id
                    WHERE t.teacher_id = u.id) AS projects,
                   (SELECT COUNT(*) FROM teacher_feedback f WHERE f.teacher_id = u.id) AS feedbacks,
                   (SELECT COUNT(*) FROM achievement a WHERE a.reviewer_id = u.id AND a.status = 'APPROVED') AS reviews
            FROM `user` u
            WHERE u.role = 'TEACHER'
            ORDER BY teams DESC, projects DESC, feedbacks DESC
            LIMIT 8
            """)
    List<TeacherWorkloadRow> teacherWorkload();
}
