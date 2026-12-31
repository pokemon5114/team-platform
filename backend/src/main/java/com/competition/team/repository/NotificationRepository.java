package com.competition.team.repository;

import com.competition.team.entity.Notification;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface NotificationRepository {

    @Insert("INSERT INTO notification (user_id, type, title, content, is_read) VALUES (#{userId}, #{type}, #{title}, #{content}, 0)")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(Notification notification);

    @Select("<script>SELECT * FROM notification WHERE user_id = #{userId} " +
            "<if test='unreadOnly'>AND is_read = 0 </if>" +
            "ORDER BY create_time DESC LIMIT #{offset}, #{size}</script>")
    List<Notification> pageByUserId(@Param("userId") Long userId,
                                    @Param("unreadOnly") boolean unreadOnly,
                                    @Param("offset") int offset, @Param("size") int size);

    @Select("<script>SELECT COUNT(*) FROM notification WHERE user_id = #{userId} " +
            "<if test='unreadOnly'>AND is_read = 0 </if></script>")
    long countByUserId(@Param("userId") Long userId, @Param("unreadOnly") boolean unreadOnly);

    @Select("SELECT COUNT(*) FROM notification WHERE user_id = #{userId} AND is_read = 0")
    int countUnread(Long userId);

    @Update("UPDATE notification SET is_read = 1 WHERE id = #{id} AND user_id = #{userId}")
    int markRead(@Param("id") Long id, @Param("userId") Long userId);

    @Update("UPDATE notification SET is_read = 1 WHERE user_id = #{userId}")
    int markAllRead(Long userId);
}
