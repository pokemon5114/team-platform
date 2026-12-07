package com.competition.team.dto.request;

import jakarta.validation.constraints.*;

/** 注册请求 */
public record RegisterRequest(
        @NotBlank(message = "用户名不能为空") @Size(max = 50, message = "用户名长度不能超过50") String username,
        @NotBlank(message = "密码不能为空") @Size(min = 6, max = 64, message = "密码长度须为6-64位") String password,
        @NotBlank(message = "真实姓名不能为空") @Size(max = 50) String realName,
        @Size(max = 20) String studentNo,
        @Size(max = 100) String college,
        @Min(value = 1, message = "年级不合法") @Max(value = 6, message = "年级不合法") Integer grade,
        @Email(message = "邮箱格式不正确") @Size(max = 100) String email,
        @Size(max = 20) String phone) {
}
