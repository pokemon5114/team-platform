package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 平台统计报表快照 */
@Data
public class PlatformReport {
    private Long id;
    private String dimension;
    private String period;
    /** 指标 JSON 快照 */
    private String content;
    private Long creatorId;
    private LocalDateTime createTime;
}
