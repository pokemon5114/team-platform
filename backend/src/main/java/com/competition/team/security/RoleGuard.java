package com.competition.team.security;

import com.competition.team.common.exception.BusinessException;
import com.competition.team.common.exception.ErrorCode;
import com.competition.team.entity.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * 角色校验:集中处理管理员/教师专属操作的权限判断
 */
@Component
@RequiredArgsConstructor
public class RoleGuard {

    private final AuthenticationFacade authenticationFacade;

    /** 当前登录用户角色;无认证上下文(如系统内部任务)时按学生处理 */
    public UserRole currentRole() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof LoginUser loginUser)) {
            return UserRole.STUDENT;
        }
        try {
            return UserRole.valueOf(loginUser.role());
        } catch (IllegalArgumentException e) {
            return UserRole.STUDENT;
        }
    }

    public boolean isAdmin() {
        return currentRole() == UserRole.ADMIN;
    }

    public boolean isTeacher() {
        return currentRole() == UserRole.TEACHER;
    }

    /** 要求管理员角色 */
    public void requireAdmin() {
        if (!isAdmin()) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅管理员可执行该操作");
        }
    }

    /** 要求教师角色(管理员同样具备指导视角权限) */
    public void requireTeacher() {
        UserRole role = currentRole();
        if (role != UserRole.TEACHER && role != UserRole.ADMIN) {
            throw BusinessException.of(ErrorCode.FORBIDDEN, "仅指导教师可执行该操作");
        }
    }
}
