package com.competition.team.dto.response;

import com.competition.team.entity.enums.TeamStatus;
import com.competition.team.entity.enums.TeamType;
import lombok.Data;

import java.time.LocalDateTime;

/** 团队列表/详情视图(联表:负责人、竞赛) */
@Data
public class TeamView {
    private Long id;
    private String name;
    private TeamType type;
    private Long leaderId;
    private String leaderName;
    private Long competitionId;
    private String competitionName;
    private Long teacherId;
    private String teacherName;
    private Integer currentSize;
    private Integer maxSize;
    private TeamStatus status;
    private String description;
    private LocalDateTime createTime;
}
