package com.competition.team.entity;

import com.competition.team.entity.enums.RecruitmentStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 招募岗位(skill_requirements 以 JSON 数组字符串存储) */
@Data
public class Recruitment {
    private Long id;
    private Long teamId;
    private Long competitionId;
    private String positionName;
    private String skillRequirements;
    private String jobDescription;
    private Integer neededNumber;
    private Integer currentNumber;
    /** 测评门槛: REQUIRED 必测 / OPTIONAL 选测 / AFTER_APPLY 先申请后测 */
    private String assessmentMode = "REQUIRED";
    private RecruitmentStatus status;
    private LocalDateTime publishTime;
    private LocalDateTime deadline;
    /** 最近一次「无人申请」预警通知时间 */
    private LocalDateTime notifyTime;
}
