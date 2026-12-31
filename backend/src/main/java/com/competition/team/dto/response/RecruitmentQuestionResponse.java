package com.competition.team.dto.response;

import com.competition.team.entity.SkillQuestion;
import lombok.Data;

/** 负责人维护的岗位测评题目 */
@Data
public class RecruitmentQuestionResponse {
    private Long id;
    private String type;
    private String question;
    private String optionA;
    private String optionB;
    private String optionC;
    private String optionD;
    private String correctOption;
    private Integer difficulty;
    private String explanation;

    public static RecruitmentQuestionResponse from(SkillQuestion question) {
        RecruitmentQuestionResponse response = new RecruitmentQuestionResponse();
        response.setId(question.getId());
        response.setType(question.getQuestionType() == null ? "CHOICE" : question.getQuestionType());
        response.setQuestion(question.getQuestion());
        response.setOptionA(question.getOptionA());
        response.setOptionB(question.getOptionB());
        response.setOptionC(question.getOptionC());
        response.setOptionD(question.getOptionD());
        response.setCorrectOption(question.getCorrectOption());
        response.setDifficulty(question.getDifficulty());
        response.setExplanation(question.getExplanation());
        return response;
    }
}
