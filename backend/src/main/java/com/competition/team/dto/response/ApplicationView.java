package com.competition.team.dto.response;

import com.competition.team.entity.enums.ApplicationStatus;
import lombok.Data;

import java.time.LocalDateTime;

/** 申请列表视图(联表:用户、招募、团队) */
@Data
public class ApplicationView {
    private Long id;
    private Long recruitmentId;
    private Long userId;
    private String username;
    private String realName;
    private String college;
    private Integer grade;
    private Long teamId;
    private String teamName;
    private String positionName;
    private String selfIntro;
    /** 佐证材料:作品/项目链接 */
    private String portfolioUrl;
    private String attachmentName;
    private String attachmentPath;
    /** 人岗匹配度(0~100) */
    private Double score;
    /** 能力测评分(0~100),未测评时为空 */
    private Double assessmentScore;
    private Boolean hasAssessment;
    /** 综合分 = 0.6*匹配度 + 0.4*测评分 */
    private Double compositeScore;
    private ApplicationStatus status;
    private String rejectReason;
    private LocalDateTime applyTime;
    private LocalDateTime handleTime;
}
