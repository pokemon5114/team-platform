package com.competition.team.dto.response;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.LocalDateTime;

/** 报表快照视图 */
@Data
@AllArgsConstructor
public class PlatformReportView {
    private Long id;
    private String dimension;
    private String period;
    private PlatformStatistics statistics;
    private Long creatorId;
    private LocalDateTime createTime;
}
