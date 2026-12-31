package com.competition.team.controller;

import com.competition.team.common.Result;
import com.competition.team.dto.request.LoginRequest;
import com.competition.team.dto.request.RegisterRequest;
import com.competition.team.dto.response.LoginResponse;
import com.competition.team.dto.response.UserResponse;
import com.competition.team.service.interfaces.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

/** 认证接口:注册/登录/登出 */
@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserService userService;

    @PostMapping("/register")
    public Result<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        return Result.success("注册成功", userService.register(request));
    }

    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return Result.success("登录成功", userService.login(request));
    }

    /** 无状态 JWT:登出由前端丢弃 Token 实现 */
    @PostMapping("/logout")
    public Result<Void> logout() {
        return Result.success("登出成功", null);
    }
}
