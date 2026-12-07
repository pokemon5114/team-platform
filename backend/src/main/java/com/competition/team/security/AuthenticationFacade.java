package com.competition.team.security;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 认证信息门面:获取当前登录用户
 */
@Component
public class AuthenticationFacade {

    /** 获取当前登录用户,未登录抛出 401 */
    public LoginUser getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof LoginUser loginUser) {
            return loginUser;
        }
        throw BusinessException.of(ErrorCode.UNAUTHORIZED, "未登录或登录已过期");
    }

    public Long getCurrentUserId() {
        return getCurrentUser().userId();
    }
}
