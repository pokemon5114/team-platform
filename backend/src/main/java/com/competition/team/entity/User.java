package com.competition.team.entity;

import com.competition.team.entity.enums.UserRole;
import lombok.Data;

import java.time.LocalDateTime;

/** 系统用户 */
@Data
public class User {
    private Long id;
    private String username;
    private String password;
    private String realName;
    private String studentNo;
    private String college;
    private Integer grade;
    private UserRole role;
    private String email;
    private String phone;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
