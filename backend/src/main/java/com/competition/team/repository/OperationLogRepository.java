package com.competition.team.repository;

import com.competition.team.entity.OperationLog;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface OperationLogRepository {

    @Insert("INSERT INTO operation_log (operator_id, operator_name, action, target_type, target_id, detail) " +
            "VALUES (#{operatorId}, #{operatorName}, #{action}, #{targetType}, #{targetId}, #{detail})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(OperationLog log);

    @Select("<script>SELECT * FROM operation_log " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (operator_name LIKE CONCAT('%',#{keyword},'%') " +
            "OR detail LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='action != null and action != \"\"'>AND action = #{action}</if>" +
            "<if test='targetType != null and targetType != \"\"'>AND target_type = #{targetType}</if>" +
            "</where> ORDER BY id DESC LIMIT #{offset}, #{size}</script>")
    List<OperationLog> page(@Param("keyword") String keyword,
                            @Param("action") String action,
                            @Param("targetType") String targetType,
                            @Param("offset") int offset,
                            @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM operation_log " +
            "<where>" +
            "<if test='keyword != null and keyword != \"\"'>AND (operator_name LIKE CONCAT('%',#{keyword},'%') " +
            "OR detail LIKE CONCAT('%',#{keyword},'%'))</if>" +
            "<if test='action != null and action != \"\"'>AND action = #{action}</if>" +
            "<if test='targetType != null and targetType != \"\"'>AND target_type = #{targetType}</if>" +
            "</where></script>")
    long count(@Param("keyword") String keyword,
               @Param("action") String action,
               @Param("targetType") String targetType);
}
