package com.competition.team.dto.response;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** 测评答题详情:题目、本人选择、正确答案与解析 */
@Data
public class AssessmentDetailResponse {

    private Long id;
    private Long recruitmentId;
    private String teamName;
    private String positionName;
    private Integer totalQuestions;
    private Integer correctCount;
    private BigDecimal score;
    private LocalDateTime submitTime;
    private List<Item> items;

    @Data
    public static class Item {
        private Long questionId;
        /** CHOICE=单项选择, TEXT=文字/开放题 */
        private String type;
        private String question;
        private List<String> options;
        private String chosenOption;
        private String correctOption;
        private Boolean correct;
        private String explanation;
        private Integer difficulty;
    }
}
