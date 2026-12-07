package com.competition.team.entity;

import lombok.Data;

/** 技能标签 */
@Data
public class SkillTag {
    private Long id;
    private String tagName;
    private String category;
    private String description;
}
