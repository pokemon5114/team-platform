package com.competition.team.repository;

import com.competition.team.dto.response.AchievementContributorView;
import com.competition.team.dto.response.AchievementView;
import com.competition.team.entity.Achievement;
import com.competition.team.entity.AchievementContributor;
import com.competition.team.entity.enums.AchievementStatus;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface AchievementRepository {

    String SELECT_VIEW = """
            SELECT a.id, a.project_id AS projectId, p.name AS projectName,
                   a.team_id AS teamId, t.name AS teamName,
                   a.competition_id AS competitionId, c.name AS competitionName,
                   a.milestone_id AS milestoneId, m.name AS milestoneName,
                   a.uploader_id AS uploaderId, u.real_name AS uploaderName,
                   a.name, a.category, a.description,
                   a.award_level AS awardLevel, a.award_name AS awardName,
                   a.certificate_no AS certificateNo, a.award_date AS awardDate,
                   a.file_name AS fileName, a.file_path AS filePath, a.file_size AS fileSize,
                   a.download_count AS downloadCount, a.status, a.review_note AS reviewNote,
                   a.reviewer_id AS reviewerId, a.review_time AS reviewTime, a.create_time AS createTime
            FROM achievement a
            LEFT JOIN project p ON p.id = a.project_id
            LEFT JOIN team t ON t.id = a.team_id
            LEFT JOIN competition c ON c.id = a.competition_id
            LEFT JOIN milestone m ON m.id = a.milestone_id
            JOIN `user` u ON u.id = a.uploader_id
            """;

    @Insert("INSERT INTO achievement (project_id, team_id, competition_id, milestone_id, uploader_id, name, " +
            "category, description, award_level, award_name, certificate_no, award_date, " +
            "file_name, file_path, file_size, status) " +
            "VALUES (#{projectId}, #{teamId}, #{competitionId}, #{milestoneId}, #{uploaderId}, #{name}, " +
            "#{category}, #{description}, #{awardLevel}, #{awardName}, #{certificateNo}, #{awardDate}, " +
            "#{fileName}, #{filePath}, #{fileSize}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Achievement achievement);

    @Select(SELECT_VIEW + " WHERE a.project_id = #{projectId} ORDER BY a.create_time DESC")
    List<AchievementView> findByProjectId(Long projectId);

    @Select(SELECT_VIEW + " WHERE a.uploader_id = #{uploaderId} ORDER BY a.create_time DESC")
    List<AchievementView> findByUploaderId(Long uploaderId);

    @Select(SELECT_VIEW + " WHERE a.id = #{id}")
    AchievementView findById(Long id);

    @Select("<script>" + SELECT_VIEW +
            "<where><if test='status != null'>a.status = #{status}</if></where>" +
            " ORDER BY a.create_time DESC LIMIT #{offset}, #{size}</script>")
    List<AchievementView> page(@Param("status") AchievementStatus status,
                               @Param("offset") int offset,
                               @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM achievement a " +
            "<where><if test='status != null'>a.status = #{status}</if></where></script>")
    long count(@Param("status") AchievementStatus status);

    /** 教师绑定团队下的成果 + 本人上传的示例模板 */
    @Select(SELECT_VIEW + " WHERE (a.team_id IN (SELECT id FROM team WHERE teacher_id = #{teacherId}) " +
            "OR (a.uploader_id = #{teacherId} AND a.category = 'TEMPLATE')) " +
            "ORDER BY a.create_time DESC")
    List<AchievementView> findByTeacherId(Long teacherId);

    /** 学生视角:本人上传、所在团队或本人创建项目的成果,以及指导教师的示例模板 */
    @Select("<script>" + SELECT_VIEW +
            " WHERE (a.uploader_id = #{userId} OR a.team_id IN " +
            "(SELECT tm.team_id FROM team_member tm WHERE tm.user_id = #{userId}) OR a.project_id IN " +
            "(SELECT p.id FROM project p WHERE p.creator_id = #{userId}) OR (a.category = 'TEMPLATE' AND a.uploader_id IN " +
            "(SELECT t.teacher_id FROM team t WHERE t.teacher_id IS NOT NULL AND t.id IN " +
            "(SELECT tm2.team_id FROM team_member tm2 WHERE tm2.user_id = #{userId}))))" +
            "<if test='projectId != null'> AND a.project_id = #{projectId}</if>" +
            "<if test='status != null'> AND a.status = #{status}</if>" +
            " ORDER BY a.create_time DESC LIMIT #{offset}, #{size}</script>")
    List<AchievementView> pageForMember(@Param("userId") Long userId,
                                        @Param("projectId") Long projectId,
                                        @Param("status") AchievementStatus status,
                                        @Param("offset") int offset,
                                        @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM achievement a WHERE (a.uploader_id = #{userId} OR a.team_id IN " +
            "(SELECT tm.team_id FROM team_member tm WHERE tm.user_id = #{userId}) OR a.project_id IN " +
            "(SELECT p.id FROM project p WHERE p.creator_id = #{userId}) OR (a.category = 'TEMPLATE' AND a.uploader_id IN " +
            "(SELECT t.teacher_id FROM team t WHERE t.teacher_id IS NOT NULL AND t.id IN " +
            "(SELECT tm2.team_id FROM team_member tm2 WHERE tm2.user_id = #{userId}))))" +
            "<if test='projectId != null'> AND a.project_id = #{projectId}</if>" +
            "<if test='status != null'> AND a.status = #{status}</if></script>")
    long countForMember(@Param("userId") Long userId,
                        @Param("projectId") Long projectId,
                        @Param("status") AchievementStatus status);

    /** 教师已完成审核的成果数 */
    @Select("SELECT COUNT(*) FROM achievement WHERE reviewer_id = #{teacherId}")
    long countReviewedByTeacher(Long teacherId);

    @Update("UPDATE achievement SET status = #{status}, review_note = #{note}, reviewer_id = #{reviewerId}, " +
            "review_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int review(@Param("id") Long id,
               @Param("status") AchievementStatus status,
               @Param("note") String note,
               @Param("reviewerId") Long reviewerId);

    @Update("UPDATE achievement SET download_count = download_count + 1 WHERE id = #{id}")
    int increaseDownload(Long id);

    @Update("UPDATE achievement SET file_name = #{fileName}, file_path = #{filePath}, file_size = #{fileSize} " +
            "WHERE id = #{id}")
    int updateFile(Achievement achievement);

    // ---------- 成果贡献人 ----------
    @Insert("INSERT INTO achievement_contributor (achievement_id, user_id, contribution) " +
            "VALUES (#{achievementId}, #{userId}, #{contribution})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insertContributor(AchievementContributor contributor);

    @Select("SELECT ac.id, ac.achievement_id AS achievementId, ac.user_id AS userId, " +
            "u.real_name AS userName, ac.contribution " +
            "FROM achievement_contributor ac JOIN `user` u ON u.id = ac.user_id " +
            "WHERE ac.achievement_id = #{achievementId} ORDER BY ac.id")
    List<AchievementContributorView> findContributors(Long achievementId);

    @Select("<script>SELECT ac.id, ac.achievement_id AS achievementId, ac.user_id AS userId, " +
            "u.real_name AS userName, ac.contribution " +
            "FROM achievement_contributor ac JOIN `user` u ON u.id = ac.user_id " +
            "WHERE ac.achievement_id IN " +
            "<foreach collection='ids' item='id' open='(' separator=',' close=')'>#{id}</foreach>" +
            " ORDER BY ac.id</script>")
    List<AchievementContributorView> findContributorsByIds(@Param("ids") List<Long> ids);

    @Delete("DELETE FROM achievement_contributor WHERE achievement_id = #{achievementId}")
    int deleteContributors(Long achievementId);

    @Delete("DELETE FROM achievement WHERE id = #{id}")
    int deleteById(Long id);
}
