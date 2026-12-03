package com.wdkj.plugs.inspection.config;

import com.wdkj.plugs.inspection.factory.YamlPropertySourceFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.PropertySource;

import java.util.List;
import java.util.Map;

/**
 * @author wangzx
 * @date 2025/3/18 10:10
 * @desciption: 数据库系统配置
 */
@Configuration
@ConfigurationProperties(prefix = "db-system")
@PropertySource(value = "classpath:inspection-config.yml", factory = YamlPropertySourceFactory.class)
public class DbSystemConfig {
    private List<Map<String,Object>> db;

    public List<Map<String, Object>> getDb() {
        return db;
    }

    public void setDb(List<Map<String, Object>> db) {
        this.db = db;
    }
}
