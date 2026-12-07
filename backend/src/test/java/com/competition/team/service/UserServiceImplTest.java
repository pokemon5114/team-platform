package com.competition.team.service;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.dto.request.LoginRequest;
import com.competition.team.dto.request.RegisterRequest;
import com.competition.team.dto.response.LoginResponse;
import com.competition.team.dto.response.UserResponse;
import com.competition.team.service.interfaces.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class UserServiceImplTest {

    @Autowired
    private UserService userService;

    @Test
    void register_用户名重复时返回冲突() {
        RegisterRequest request = new RegisterRequest(
                "student001", "abc123", "测试", "9999001", "计算机学院", 1, null, null);
        BusinessException e = assertThrows(BusinessException.class, () -> userService.register(request));
        assertEquals(ErrorCode.CONFLICT.getCode(), e.getErrorCode().getCode());
    }

    @Test
    void register_成功后可登录() {
        RegisterRequest request = new RegisterRequest(
                "testuser01", "abc123", "测试用户", "9999002", "软件学院", 2, null, null);
        UserResponse registered = userService.register(request);
        assertEquals("STUDENT", registered.role());

        LoginResponse login = userService.login(new LoginRequest("testuser01", "abc123"));
        assertNotNull(login.token());
        assertEquals(registered.id(), login.user().id());
    }

    @Test
    void login_密码错误返回未授权() {
        BusinessException e = assertThrows(BusinessException.class,
                () -> userService.login(new LoginRequest("student001", "wrong-password")));
        assertEquals(ErrorCode.UNAUTHORIZED.getCode(), e.getErrorCode().getCode());
    }
}
