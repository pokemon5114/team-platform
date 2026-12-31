package com.competition.team.dto.response;

import com.competition.team.entity.enums.AchievementStatus;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** 成果视图 */
@Data
public class AchievementView {
    private Long id;
    private Long projectId;
    private String projectName;
    private Long teamId;
    private String teamName;
    private Long competitionId;
    private String competitionName;
    private Long milestoneId;
    private String milestoneName;
    private Long uploaderId;
    private String uploaderName;
    private String name;
    private String category;
    private String description;
    private String awardLevel;
    private String awardName;
    private String certificateNo;
    private LocalDate awardDate;
    private String fileName;
    private String filePath;
    private Long fileSize;
    private Integer downloadCount;
    private AchievementStatus status;
    private String reviewNote;
    private Long reviewerId;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
    /** 贡献人列表 */
    private List<AchievementContributorView> contributors;
}
