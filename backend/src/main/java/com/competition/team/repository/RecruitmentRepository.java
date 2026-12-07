package com.competition.team.repository;

import com.competition.team.dto.response.RecruitmentView;
import com.competition.team.entity.Recruitment;
import com.competition.team.entity.enums.RecruitmentStatus;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface RecruitmentRepository {

    String SELECT_VIEW = """
            SELECT r.id, r.team_id AS teamId, t.name AS teamName, t.status AS teamStatus,
                   r.competition_id AS competitionId, c.name AS competitionName,
                   r.position_name AS positionName, r.skill_requirements AS skillRequirements,
                   r.job_description AS jobDescription, r.needed_number AS neededNumber,
                   r.assessment_mode AS assessmentMode,
                   r.current_number AS currentNumber,
                   (SELECT COUNT(*) FROM application ap WHERE ap.recruitment_id = r.id AND ap.status = 'APPROVED') AS approvedNumber,
                   (SELECT COUNT(*) FROM application ap WHERE ap.recruitment_id = r.id AND ap.status = 'WAITLIST') AS waitlistNumber,
                   (SELECT COUNT(*) FROM skill_question sq WHERE sq.recruitment_id = r.id) AS questionCount,
                   r.status, r.publish_time AS publishTime, r.deadline, r.notify_time AS notifyTime
            FROM recruitment r JOIN team t ON t.id = r.team_id
            LEFT JOIN competition c ON c.id = r.competition_id
            """;

    @Insert("INSERT INTO recruitment (team_id, competition_id, position_name, skill_requirements, job_description, " +
            "needed_number, current_number, status, assessment_mode, deadline) " +
            "VALUES (#{teamId}, #{competitionId}, #{positionName}, #{skillRequirements}, #{jobDescription}, " +
            "#{neededNumber}, #{currentNumber}, #{status}, #{assessmentMode}, #{deadline})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Recruitment recruitment);

    @Select("SELECT * FROM recruitment WHERE id = #{id}")
    Recruitment findById(Long id);

    @Select(SELECT_VIEW + " WHERE r.id = #{id}")
    RecruitmentView findViewById(Long id);

    @Update("<script>UPDATE recruitment SET " +
            "<if test='positionName != null'>position_name = #{positionName},</if>" +
            "<if test='skillRequirements != null'>skill_requirements = #{skillRequirements},</if>" +
            "<if test='jobDescription != null'>job_description = #{jobDescription},</if>" +
            "<if test='neededNumber != null'>needed_number = #{neededNumber},</if>" +
            "<if test='assessmentMode != null'>assessment_mode = #{assessmentMode},</if>" +
            "<if test='deadline != null'>deadline = #{deadline},</if>" +
            "id = id WHERE id = #{id}</script>")
    int update(Recruitment recruitment);

    @Update("UPDATE recruitment SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") RecruitmentStatus status);

    @Update("UPDATE recruitment SET status = 'CLOSED' WHERE team_id = #{teamId} AND status = 'OPEN'")
    int closeOpenByTeamId(Long teamId);

    @Update("UPDATE recruitment SET current_number = current_number + #{delta} WHERE id = #{id}")
    int adjustCurrentNumber(@Param("id") Long id, @Param("delta") int delta);

    @Select(SELECT_VIEW + " WHERE r.team_id = #{teamId} ORDER BY r.publish_time DESC")
    List<RecruitmentView> findByTeamId(Long teamId);

    @Select("<script>" + SELECT_VIEW +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (r.position_name LIKE CONCAT('%',#{keyword},'%') OR r.job_description LIKE CONCAT('%',#{keyword},'%') OR r.skill_requirements LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='status != null'>AND r.status = #{status}</if>" +
            "<if test='excludeClosed'>AND r.status != 'CLOSED'</if>" +
            "AND EXISTS (SELECT 1 FROM skill_question sq WHERE sq.recruitment_id = r.id)" +
            "AND (r.competition_id IS NULL OR EXISTS (SELECT 1 FROM competition c2 WHERE c2.id = r.competition_id AND c2.status = 'PUBLISHED'))" +
            "</where> ORDER BY r.publish_time DESC LIMIT #{offset}, #{size}</script>")
    List<RecruitmentView> page(@Param("keyword") String keyword,
                               @Param("status") RecruitmentStatus status,
                               @Param("excludeClosed") boolean excludeClosed,
                               @Param("offset") int offset,
                               @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM recruitment r " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (r.position_name LIKE CONCAT('%',#{keyword},'%') OR r.job_description LIKE CONCAT('%',#{keyword},'%') OR r.skill_requirements LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='status != null'>AND r.status = #{status}</if>" +
            "<if test='excludeClosed'>AND r.status != 'CLOSED'</if>" +
            "AND EXISTS (SELECT 1 FROM skill_question sq WHERE sq.recruitment_id = r.id)" +
            "AND (r.competition_id IS NULL OR EXISTS (SELECT 1 FROM competition c2 WHERE c2.id = r.competition_id AND c2.status = 'PUBLISHED'))" +
            "</where></script>")
    long count(@Param("keyword") String keyword, @Param("status") RecruitmentStatus status,
               @Param("excludeClosed") boolean excludeClosed);

    @Select("SELECT COUNT(*) FROM recruitment WHERE status = #{status}")
    long countByStatus(RecruitmentStatus status);

    /** 匹配候选:开放中、团队招募中、非本人创建、未加入的团队、竞赛未下架 */
    @Select(SELECT_VIEW + """
            WHERE r.status = 'OPEN' AND t.status = 'RECRUITING'
              AND t.leader_id != #{userId}
              AND EXISTS (SELECT 1 FROM skill_question sq WHERE sq.recruitment_id = r.id)
              AND (r.deadline IS NULL OR r.deadline > CURRENT_TIMESTAMP)
              AND (r.competition_id IS NULL OR EXISTS (SELECT 1 FROM competition c2 WHERE c2.id = r.competition_id AND c2.status = 'PUBLISHED'))
              AND t.id NOT IN (SELECT team_id FROM team_member WHERE user_id = #{userId})
            ORDER BY r.publish_time DESC
            """)
    List<RecruitmentView> findCandidatesForUser(Long userId);

    @Select("SELECT COUNT(*) FROM application WHERE recruitment_id = #{recruitmentId} AND status = 'APPROVED'")
    int countApproved(Long recruitmentId);

    @Update("UPDATE recruitment SET notify_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int updateNotifyTime(Long id);

    /** 开放但零申请的岗位(时间条件在服务层用 Java 判断,避免数据库方言差异) */
    @Select("""
            SELECT r.* FROM recruitment r
            WHERE r.status = 'OPEN'
              AND NOT EXISTS (SELECT 1 FROM application a WHERE a.recruitment_id = r.id)
            ORDER BY r.publish_time
            """)
    List<Recruitment> findOpenWithoutApplication();
}
