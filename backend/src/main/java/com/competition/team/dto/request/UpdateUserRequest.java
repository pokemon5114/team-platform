package com.competition.team.dto.request;

import jakarta.validation.constraints.*;

/** 更新用户基本信息请求 */
public record UpdateUserRequest(
        @NotBlank(message = "真实姓名不能为空") @Size(max = 50) String realName,
        @Size(max = 100) String college,
        @Min(1) @Max(6) Integer grade,
        @Email(message = "邮箱格式不正确") @Size(max = 100) String email,
        @Size(max = 20) String phone) {
}
