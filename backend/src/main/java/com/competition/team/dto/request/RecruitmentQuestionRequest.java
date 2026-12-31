package com.competition.team.dto.request;

import jakarta.validation.constraints.*;

/** 团队负责人为招募岗位新增测评题目 */
public record RecruitmentQuestionRequest(
        @Pattern(regexp = "CHOICE|TEXT", message = "题型只能是 CHOICE 或 TEXT")
        String type,
        @NotBlank(message = "题干不能为空") @Size(max = 500) String question,
        @Size(max = 255) String optionA,
        @Size(max = 255) String optionB,
        @Size(max = 255) String optionC,
        @Size(max = 255) String optionD,
        @Pattern(regexp = "[ABCD]?", message = "正确答案只能是 A/B/C/D")
        String correctOption,
        @Min(value = 1, message = "难度最低为1") @Max(value = 5, message = "难度最高为5")
        Integer difficulty,
        @Size(max = 500) String explanation) {
}
