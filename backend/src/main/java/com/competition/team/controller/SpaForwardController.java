package com.competition.team.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * SPA 路由转发:前端打包产物由后端托管时,深度链接统一转发到 index.html
 */
@Controller
public class SpaForwardController {

    @GetMapping({
            "/", "/login", "/register", "/dashboard",
            "/teams", "/teams/**",
            "/recruitments", "/my-applications",
            "/projects", "/projects/**",
            "/profile",
    })
    public String forward() {
        return "forward:/index.html";
    }
}

