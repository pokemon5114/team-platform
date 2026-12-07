package com.competition.team.dto.response;

import com.competition.team.entity.User;

import java.time.LocalDateTime;

/** 用户信息响应(不含密码) */
public record UserResponse(
        Long id,
        String username,
        String realName,
        String studentNo,
        String college,
        Integer grade,
        String role,
        String email,
        String phone,
        LocalDateTime createTime) {

    public static UserResponse from(User user) {
        return new UserResponse(user.getId(), user.getUsername(), user.getRealName(), user.getStudentNo(),
                user.getCollege(), user.getGrade(), user.getRole() == null ? null : user.getRole().name(),
                user.getEmail(), user.getPhone(), user.getCreateTime());
    }
}
