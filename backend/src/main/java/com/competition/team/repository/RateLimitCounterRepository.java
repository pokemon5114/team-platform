package com.competition.team.repository;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

import java.time.LocalDateTime;

/** 限流窗口计数:按「限流键 + 窗口起点」唯一,数据库原子累加,多实例共享 */
@Mapper
public interface RateLimitCounterRepository {

    @Update("UPDATE rate_limit_counter SET counter = counter + 1, update_time = CURRENT_TIMESTAMP " +
            "WHERE limit_key = #{key} AND window_start = #{windowStart}")
    int increment(@Param("key") String key, @Param("windowStart") LocalDateTime windowStart);

    @Insert("INSERT INTO rate_limit_counter (limit_key, window_start, counter) VALUES (#{key}, #{windowStart}, 1)")
    int insert(@Param("key") String key, @Param("windowStart") LocalDateTime windowStart);

    @Select("SELECT counter FROM rate_limit_counter WHERE limit_key = #{key} AND window_start = #{windowStart}")
    Integer findCounter(@Param("key") String key, @Param("windowStart") LocalDateTime windowStart);

    @Delete("DELETE FROM rate_limit_counter WHERE window_start < #{before}")
    int deleteBefore(@Param("before") LocalDateTime before);
}
