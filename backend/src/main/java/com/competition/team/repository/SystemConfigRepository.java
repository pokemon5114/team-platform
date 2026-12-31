package com.competition.team.repository;

import com.competition.team.entity.SystemConfig;
import org.apache.ibatis.annotations.*;

import java.util.List;

@Mapper
public interface SystemConfigRepository {

    @Select("SELECT * FROM system_config")
    List<SystemConfig> findAll();

    @Select("SELECT * FROM system_config WHERE config_key = #{key}")
    SystemConfig findByKey(String key);

    @Insert("INSERT INTO system_config (config_key, config_value, description) " +
            "VALUES (#{configKey}, #{configValue}, #{description})")
    @Options(useGeneratedKeys = true, keyProperty = "id")
    int insert(SystemConfig config);

    @Update("UPDATE system_config SET config_value = #{value}, update_time = CURRENT_TIMESTAMP " +
            "WHERE config_key = #{key}")
    int update(@Param("key") String key, @Param("value") String value);
}
