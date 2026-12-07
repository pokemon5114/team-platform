package com.competition.team.entity;

import com.competition.team.entity.enums.AchievementStatus;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** 项目成果 */
@Data
public class Achievement {
    private Long id;
    private Long projectId;
    private Long teamId;
    /** 关联竞赛 */
    private Long competitionId;
    /** 关联里程碑 */
    private Long milestoneId;
    private Long uploaderId;
    private String name;
    /** 分类:DOCUMENT 文档 / CODE 源码 / DATA 数据集 / AWARD 获奖证明 / OTHER 其他 */
    private String category;
    private String description;
    /** 获奖级别:国家级 / 省级 / 市级 / 校级 / 其他 */
    private String awardLevel;
    /** 奖项名称 */
    private String awardName;
    /** 证书编号 */
    private String certificateNo;
    /** 获奖日期 */
    private LocalDate awardDate;
    private String fileName;
    private String filePath;
    private Long fileSize;
    private Integer downloadCount;
    /** 审核状态:PENDING 待审核 / APPROVED 已通过 / REJECTED 已驳回 */
    private AchievementStatus status;
    private String reviewNote;
    private Long reviewerId;
    private LocalDateTime reviewTime;
    private LocalDateTime createTime;
}
