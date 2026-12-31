package com.competition.team.dto.response;

import lombok.Data;

import java.util.List;

/** 负责人侧候选人推荐 */
@Data
public class CandidateResponse {
    private Long userId;
    private String username;
    private String realName;
    private String college;
    private Integer grade;
    private String email;
    private String selfIntro;
    private Integer weeklyHours;
    private List<String> tags;
    private List<String> matchedTags;
    /** 四维匹配度 0-100 */
    private Double score;
    private Double skillScore;
    private Double directionScore;
    private Double timeScore;
    private Double typeScore;
    /** 能力测评分(未测评为空) */
    private Double assessmentScore;
    private Boolean hasAssessment;
    /** 综合分 = 0.6*匹配度 + 0.4*测评分 */
    private Double compositeScore;
}
