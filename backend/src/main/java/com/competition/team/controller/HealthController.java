package com.competition.team.controller;

import com.competition.team.common.Result;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.Map;

/** 健康检查接口:供容器 HEALTHCHECK 与部署探针使用 */
@RestController
@RequestMapping("/api/v1/health")
public class HealthController {

    @GetMapping
    public Result<Map<String, Object>> health() {
        return Result.success("服务运行正常", Map.of(
                "status", "UP",
                "service", "team-platform",
                "time", LocalDateTime.now().toString()));
    }
}
