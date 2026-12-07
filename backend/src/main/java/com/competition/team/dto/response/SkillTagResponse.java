package com.competition.team.dto.response;

import com.competition.team.entity.SkillTag;

/** 技能标签响应 */
public record SkillTagResponse(Long id, String tagName, String category, String description) {

    public static SkillTagResponse from(SkillTag tag) {
        return new SkillTagResponse(tag.getId(), tag.getTagName(), tag.getCategory(), tag.getDescription());
    }
}
