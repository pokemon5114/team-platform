package com.competition.team.config;

import com.competition.team.service.interfaces.AiConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 启动时补齐 AI 配置默认项 */
@Slf4j
@Component
@Order(-1)
@RequiredArgsConstructor
public class AiConfigInitializer implements ApplicationRunner {

    private final AiConfigService aiConfigService;

    @Override
    public void run(ApplicationArguments args) {
        aiConfigService.ensureDefaults();
        log.info("AI 配置已加载，当前模式：{}", aiConfigService.enabled() ? "大模型优先" : "本地检索");
    }
}
