package com.competition.team.dto.response;

import com.competition.team.entity.enums.RecruitmentStatus;
import com.competition.team.entity.enums.TeamStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 招募列表视图(联表:团队) */
@Data
public class RecruitmentView {
    private Long id;
    private Long teamId;
    private String teamName;
    private TeamStatus teamStatus;
    private Long competitionId;
    private String competitionName;
    private String positionName;
    private String skillRequirements;
    private String jobDescription;
    private Integer neededNumber;
    /** 测评门槛: REQUIRED / OPTIONAL / AFTER_APPLY */
    private String assessmentMode;
    /** 待处理申请数(待审核 + 候补) */
    private Integer currentNumber;
    /** 已录用人数 */
    private Integer approvedNumber;
    /** 候补人数 */
    private Integer waitlistNumber;
    private RecruitmentStatus status;
    private LocalDateTime publishTime;
    private LocalDateTime deadline;
    /** 该岗位已配置的测评题目数 */
    private Integer questionCount;
}
