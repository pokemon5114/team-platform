package com.competition.team.entity;

import lombok.Data;

import java.time.LocalDateTime;

/** 用户技能标签关联 */
@Data
public class UserSkillTag {
    private Long id;
    private Long userId;
    private Long tagId;
    private LocalDateTime createTime;
}
