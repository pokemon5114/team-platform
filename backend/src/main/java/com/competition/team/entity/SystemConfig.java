package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 平台业务规则配置(键值对) */
@Data
public class SystemConfig {
    private Long id;
    private String configKey;
    private String configValue;
    private String description;
    private LocalDateTime updateTime;
}
