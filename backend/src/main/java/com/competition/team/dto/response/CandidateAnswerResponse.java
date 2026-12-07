package com.competition.team.dto.response;

import lombok.Data;

/** 候选人在某岗位测评中的文字/开放题作答 */
@Data
public class CandidateAnswerResponse {
    private Long questionId;
    private String question;
    private String answer;
    /** 负责人填写的评分参考/解析 */
    private String reference;
}
