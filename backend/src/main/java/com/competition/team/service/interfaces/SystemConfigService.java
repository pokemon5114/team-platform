package com.competition.team.service.interfaces;

import com.competition.team.dto.response.SystemConfigItem;

import java.util.List;

/** 平台业务规则配置服务 */
public interface SystemConfigService {

    /** 补齐默认配置并加载缓存(应用启动时执行) */
    void ensureDefaults();

    List<SystemConfigItem> list();

    SystemConfigItem update(String key, String value);

    String getString(String key);

    int getInt(String key);

    double getDouble(String key);

    /** 写入运行时状态(如最近同步时间),不做业务规则校验 */
    void setValue(String key, String value);
}
