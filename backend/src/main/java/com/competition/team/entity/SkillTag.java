package com.competition.team.entity;

import lombok.Data;

/** 技能标签 */
@Data
public class SkillTag {
    private Long id;
    private String tagName;
    private String category;
    private String description;

    /**
     * 用户对该技能的熟练度 1-5(仅在联表查询用户技能时填充,不写入 skill_tag 表)
     */
    private Integer proficiency;
}
