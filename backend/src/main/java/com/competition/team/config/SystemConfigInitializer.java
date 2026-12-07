package com.competition.team.config;

import com.competition.team.service.interfaces.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 启动时补齐业务规则默认配置 */
@Slf4j
@Component
@Order(-1)
@RequiredArgsConstructor
public class SystemConfigInitializer implements ApplicationRunner {

    private final SystemConfigService systemConfigService;

    @Override
    public void run(ApplicationArguments args) {
        systemConfigService.ensureDefaults();
        log.info("业务规则配置已加载");
    }
}
