package com.competition.team.repository;

import com.competition.team.dto.response.ReportView;
import com.competition.team.entity.ContentReport;
import com.competition.team.entity.enums.ReportStatus;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface ContentReportRepository {

    String SELECT_VIEW = """
            SELECT r.id, r.target_type AS targetType, r.target_id AS targetId, r.target_name AS targetName,
                   r.reason, r.detail, r.reporter_id AS reporterId, u.real_name AS reporterName,
                   r.status, r.handle_note AS handleNote, r.auditor_id AS auditorId,
                   r.handle_time AS handleTime, r.create_time AS createTime
            FROM content_report r
            JOIN `user` u ON u.id = r.reporter_id
            """;

    @Insert("INSERT INTO content_report (target_type, target_id, target_name, reason, detail, reporter_id, status) " +
            "VALUES (#{targetType}, #{targetId}, #{targetName}, #{reason}, #{detail}, #{reporterId}, #{status})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(ContentReport report);

    @Select(SELECT_VIEW + " WHERE r.id = #{id}")
    ReportView findById(Long id);

    @Select("<script>" + SELECT_VIEW +
            "<where>" +
            "<if test='status != null'>AND r.status = #{status}</if>" +
            "<if test='targetType != null and targetType != \"\"'>AND r.target_type = #{targetType}</if>" +
            "</where> ORDER BY r.create_time DESC LIMIT #{offset}, #{size}</script>")
    List<ReportView> page(@Param("status") ReportStatus status,
                           @Param("targetType") String targetType,
                           @Param("offset") int offset,
                           @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM content_report r " +
            "<where>" +
            "<if test='status != null'>AND r.status = #{status}</if>" +
            "<if test='targetType != null and targetType != \"\"'>AND r.target_type = #{targetType}</if>" +
            "</where></script>")
    long count(@Param("status") ReportStatus status, @Param("targetType") String targetType);

    @Select("SELECT COUNT(*) FROM content_report WHERE status = 'PENDING'")
    long countPending();

    @Select(SELECT_VIEW + " WHERE r.reporter_id = #{userId} ORDER BY r.create_time DESC")
    List<ReportView> findByReporter(Long userId);

    @Update("UPDATE content_report SET status = #{status}, handle_note = #{handleNote}, " +
            "auditor_id = #{auditorId}, handle_time = CURRENT_TIMESTAMP WHERE id = #{id}")
    int handle(@Param("id") Long id,
               @Param("status") ReportStatus status,
               @Param("handleNote") String handleNote,
               @Param("auditorId") Long auditorId);
}
