package com.competition.team.dto.response;

import lombok.Data;

import java.util.ArrayList;
import java.util.List;

/**
 * 匹配原因说明(报告接口 40:GET /recruitments/{id}/explanation)
 *
 * <p>面向学生:解释「为什么推荐这个岗位给我」,把四维得分拆开,
 * 列出命中的技能标签与尚缺少的技能标签,并给出可执行的改进建议。
 */
@Data
public class MatchExplanationResponse {

    private Long recruitmentId;
    private String positionName;
    private String teamName;
    /** 人岗匹配度总分 0-100 */
    private Double matchScore;
    /** 综合分 = 匹配度权重 × 匹配度 + 测评权重 × 测评分 */
    private Double compositeScore;
    /** 岗位能力测评分(未测评为 null) */
    private Double assessmentScore;
    private Boolean hasAssessment;

    /** 四维得分明细 */
    private Double skillScore;
    private Double directionScore;
    private Double timeScore;
    private Double typeScore;

    /** 命中的技能标签 */
    private List<String> matchedTags = new ArrayList<>();
    /** 尚缺少的技能标签 */
    private List<String> missingTags = new ArrayList<>();
    /** 命中技能的熟练度明细(标签名 → 熟练度 1-5) */
    private List<TagProficiency> tagProficiencies = new ArrayList<>();

    /** 各维度的一句话解读 */
    private List<DimensionNote> dimensionNotes = new ArrayList<>();
    /** 面向学生的改进建议 */
    private List<String> suggestions = new ArrayList<>();

    /** 标签熟练度明细 */
    @Data
    public static class TagProficiency {
        private String tagName;
        private Integer proficiency;
        private String proficiencyLabel;
    }

    /** 单维度解读 */
    @Data
    public static class DimensionNote {
        /** 维度键:skill / direction / time / type */
        private String key;
        private String label;
        private Double score;
        /** 该维度满分 */
        private Double maxScore;
        private String description;
    }
}
