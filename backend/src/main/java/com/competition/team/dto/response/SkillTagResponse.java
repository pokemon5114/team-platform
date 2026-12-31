package com.competition.team.dto.response;

import com.competition.team.entity.SkillTag;

/**
 * 技能标签响应
 *
 * @param proficiency 用户对该技能的熟练度 1-5(用户技能视角有值,标签库视角为空)
 */
public record SkillTagResponse(Long id, String tagName, String category, String description,
                               Integer proficiency) {

    public static SkillTagResponse from(SkillTag tag) {
        return new SkillTagResponse(tag.getId(), tag.getTagName(), tag.getCategory(),
                tag.getDescription(), tag.getProficiency());
    }
}
