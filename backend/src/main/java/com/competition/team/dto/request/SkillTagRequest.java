package com.competition.team.dto.request;

import jakarta.validation.constraints.Size;

/** 添加技能标签请求:tagId 选择已有标签,或 tagName+category 新建标签 */
public record SkillTagRequest(
        Long tagId,
        @Size(max = 50, message = "标签名长度不能超过50") String tagName,
        @Size(max = 50) String category) {
}
