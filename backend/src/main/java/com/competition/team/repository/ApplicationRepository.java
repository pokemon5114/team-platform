package com.competition.team.repository;

import com.competition.team.dto.response.ApplicationView;
import com.competition.team.entity.Application;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ApplicationRepository {

    String SELECT_VIEW = """
            SELECT a.id, a.recruitment_id AS recruitmentId, a.user_id AS userId, u.username, u.real_name AS realName,
                   u.college, u.grade, a.team_id AS teamId, t.name AS teamName, r.position_name AS positionName,
                   a.self_intro AS selfIntro, a.portfolio_url AS portfolioUrl, a.attachment_name AS attachmentName,
                   a.attachment_path AS attachmentPath, a.status, a.reject_reason AS rejectReason,
                   a.apply_time AS applyTime, a.handle_time AS handleTime
            FROM application a
            JOIN `user` u ON u.id = a.user_id
            JOIN team t ON t.id = a.team_id
            JOIN recruitment r ON r.id = a.recruitment_id
            """;

    @Insert("INSERT INTO application (recruitment_id, user_id, team_id, self_intro, portfolio_url, " +
            "attachment_name, attachment_path, status) " +
            "VALUES (#{recruitmentId}, #{userId}, #{teamId}, #{selfIntro}, #{portfolioUrl}, " +
            "#{attachmentName}, #{attachmentPath}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Application application);

    @Select("SELECT * FROM application WHERE id = #{id}")
    Application findById(Long id);

    /** 行锁读取申请,避免并发审核/重复审核 */
    @Select("SELECT * FROM application WHERE id = #{id} FOR UPDATE")
    Application findByIdForUpdate(Long id);

    /** 团队下仍待处理的申请(待审核/候补) */
    @Select("SELECT * FROM application WHERE team_id = #{teamId} AND status IN ('PENDING', 'WAITLIST')")
    List<Application> findActiveByTeam(Long teamId);

    /** 团队关闭时批量失效待处理申请,返回受影响条数 */
    @Update("UPDATE application SET status = 'REJECTED', reject_reason = #{reason}, " +
            "handle_time = CURRENT_TIMESTAMP WHERE team_id = #{teamId} AND status IN ('PENDING', 'WAITLIST')")
    int rejectActiveByTeam(@Param("teamId") Long teamId, @Param("reason") String reason);

    @Select(SELECT_VIEW + " WHERE a.id = #{id}")
    ApplicationView findViewById(Long id);

    @Update("UPDATE application SET status = #{status}, reject_reason = #{rejectReason}, " +
            "handle_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int review(@Param("id") Long id, @Param("status") String status, @Param("rejectReason") String rejectReason);

    /** 状态流转但不写处理时间(用于候补递补为待审核) */
    @Update("UPDATE application SET status = #{status} WHERE id = #{id}")
    int updateStatus(@Param("id") Long id, @Param("status") String status);

    @Delete("DELETE FROM application WHERE id = #{id}")
    int deleteById(Long id);

    @Select("SELECT * FROM application WHERE recruitment_id = #{recruitmentId} AND user_id = #{userId} AND status = 'PENDING'")
    Application findPendingByRecruitmentAndUser(@Param("recruitmentId") Long recruitmentId, @Param("userId") Long userId);

    /** 同一团队下仍有效的申请(待审核/候补/已通过),用于阻止重复申请 */
    @Select("SELECT * FROM application WHERE user_id = #{userId} AND team_id = #{teamId} " +
            "AND status IN ('PENDING', 'WAITLIST', 'APPROVED') ORDER BY id DESC LIMIT 1")
    Application findActiveByUserAndTeam(@Param("userId") Long userId, @Param("teamId") Long teamId);

    @Select(SELECT_VIEW + " WHERE a.user_id = #{userId} ORDER BY a.apply_time DESC LIMIT #{offset}, #{size}")
    List<ApplicationView> pageByUserId(@Param("userId") Long userId, @Param("offset") int offset, @Param("size") int size);

    @Select("SELECT COUNT(*) FROM application WHERE user_id = #{userId}")
    long countByUserId(Long userId);

    @Select("SELECT COUNT(*) FROM application WHERE user_id = #{userId} AND status IN ('PENDING', 'WAITLIST')")
    long countPendingByUserId(Long userId);

    @Select(SELECT_VIEW + " WHERE a.team_id = #{teamId} ORDER BY a.apply_time DESC")
    List<ApplicationView> findAllByTeamId(Long teamId);

    @Select("SELECT COUNT(*) FROM application WHERE team_id = #{teamId}")
    long countByTeamId(Long teamId);

    @Select("SELECT COUNT(*) FROM application WHERE recruitment_id = #{recruitmentId} AND status = #{status}")
    int countByRecruitmentAndStatus(@Param("recruitmentId") Long recruitmentId, @Param("status") String status);

    @Select("SELECT COUNT(*) FROM application WHERE recruitment_id = #{recruitmentId}")
    int countByRecruitment(Long recruitmentId);

    @Select("SELECT * FROM application WHERE user_id = #{userId} AND team_id = #{teamId} " +
            "AND status = 'APPROVED' ORDER BY id DESC LIMIT 1")
    Application findApprovedByUserAndTeam(@Param("userId") Long userId, @Param("teamId") Long teamId);

    @Select("SELECT * FROM application WHERE recruitment_id = #{recruitmentId} AND status = 'WAITLIST' ORDER BY apply_time, id")
    List<Application> findWaitlistByRecruitment(Long recruitmentId);

    /** 某用户在某岗位最近一次被拒绝的申请,用于申请冷却判断 */
    @Select("SELECT * FROM application WHERE recruitment_id = #{recruitmentId} AND user_id = #{userId} " +
            "AND status = 'REJECTED' ORDER BY handle_time DESC, id DESC LIMIT 1")
    Application findLatestRejected(@Param("recruitmentId") Long recruitmentId, @Param("userId") Long userId);

    /** 超过指定时间仍待审核的申请,用于超时自动关闭 */
    @Select("SELECT * FROM application WHERE status = 'PENDING' AND apply_time < #{cutoff}")
    List<Application> findPendingBefore(@Param("cutoff") java.time.LocalDateTime cutoff);

    /** 超过有效期仍处于候补队列的申请 */
    @Select("SELECT * FROM application WHERE status = 'WAITLIST' AND apply_time < #{cutoff}")
    List<Application> findWaitlistBefore(@Param("cutoff") java.time.LocalDateTime cutoff);
}
