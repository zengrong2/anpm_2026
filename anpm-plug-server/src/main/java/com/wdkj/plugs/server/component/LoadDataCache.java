package com.wdkj.plugs.server.component;


import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Component
public class LoadDataCache implements ApplicationListener<ContextRefreshedEvent> {

    private static Logger logger = LoggerFactory.getLogger(LoadDataCache.class);

    @Resource
    private JdbcTemplate jdbcTemplate;

    @PostConstruct
    public void load() {
        //安全策略数据
        // 数据库配置表,根据你自己的配置表定义查询语句
        String auditLogConfigSql = "SELECT string_agg(a.name,',') name,a.type FROM sys_audit_log_config a WHERE a.is_check = 1 GROUP BY a.type";
        List<Map<String, Object>> mapsList = jdbcTemplate.queryForList(auditLogConfigSql);
        if (!CollectionUtils.isEmpty(mapsList)) {
            for (Map<String, Object> map : mapsList) {
                if (map.containsKey("type")) {
                    String type = map.get("type").toString();
                    if ("1".equals(type)) {
                        CacheUtil.put("system", map.containsKey("name") ? map.get("name").toString() : "");
                    } else if ("2".equals(type)) {
                        CacheUtil.put("business", map.containsKey("name") ? map.get("name").toString() : "");
                    }
                }
            }
        }

        //字典表系统日志和操作日志的操作类型
        // // 数据库配置表,根据你自己的配置表定义查询语句
        String dataTableSql = "SELECT a.lable,a.key,a.value,a.fn_key FROM sys_data_table a WHERE a.status = 1 and a.key in ('systemOperationType','businessOperationType') ";
        List<Map<String, Object>> dataTableList = jdbcTemplate.queryForList(dataTableSql);
        if (!CollectionUtils.isEmpty(dataTableList)) {
            for (Map<String, Object> map : dataTableList) {
                if (map.containsKey("key")) {
                    String key = map.get("key").toString();
                    if ("systemOperationType".equals(key)) {
                        CacheUtil.put(String.valueOf(map.get("lable")), String.valueOf(map.get("value")));
                        logger.info("systemOperationType:[ {}:{}]", map.get("lable"), map.get("value"));
                    } else if ("businessOperationType".equals(key)) {
                        CacheUtil.put(String.valueOf(map.get("lable")), String.valueOf(map.get("value")));
                        logger.info("businessOperationType:[ {}:{}]", map.get("lable"), map.get("value"));
                    }
                }
            }
        }

        logger.info("system:[ {}]", CacheUtil.get("system"));
        logger.info("business:[ {}]", CacheUtil.get("business"));
    }

    private String getEn(String name) {
        if (StringUtils.isNotBlank(name)) {
            List<String> nameStrs = new LinkedList<>();
            String[] names = StringUtils.split(name, ",");
            for (String ne : names) {
                nameStrs.add(EnumTypeHandleUtils.getMessage(ne));
            }
            return StringUtils.join(nameStrs, ",");
        }

        return "";
    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent contextRefreshedEvent) {

        // 加载英文的配置文件 ， 一定要在 MessageSource  对象初始化之后，才能运行。
        // 获取英文的数据记录
        // 数据库配置表,根据你自己的配置表定义查询语句
        String auditLogConfigSql = "SELECT string_agg(a.fn_key,',') name,a.type FROM sys_audit_log_config a WHERE a.is_check = 1 GROUP BY a.type";
        List<Map<String, Object>> mapsList = jdbcTemplate.queryForList(auditLogConfigSql);
        if (!CollectionUtils.isEmpty(mapsList)) {
            for (Map<String, Object> map : mapsList) {
                if (map.containsKey("type")) {
                    String type = map.get("type").toString();
                    Object name = map.getOrDefault("name", null);
                    if (Objects.isNull(name)) {
                        name = "";
                    }
                    if ("1".equals(type)) {
                        CacheUtil.put("system_en", name.toString());
                        CacheUtil.put("system_fun", getEn(name.toString()));
                    } else if ("2".equals(type)) {
                        CacheUtil.put("business_en", name.toString());
                        CacheUtil.put("business_fun", getEn(name.toString()));
                    }
                }
            }
        }
    }
}
