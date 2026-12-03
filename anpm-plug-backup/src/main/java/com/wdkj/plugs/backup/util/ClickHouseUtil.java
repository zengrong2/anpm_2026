package com.wdkj.plugs.backup.util;

import com.wdkj.plugs.model.po.DBConfigPo;
import org.apache.commons.lang3.StringUtils;
import ru.yandex.clickhouse.ClickHouseConnection;
import ru.yandex.clickhouse.ClickHouseDataSource;
import ru.yandex.clickhouse.settings.ClickHouseProperties;

import java.util.Objects;

public class ClickHouseUtil {


    public static ClickHouseConnection connect(String user, String pwd, String dbName, String dbUrl) {
        DBConfigPo dbConfig = new DBConfigPo();
        dbConfig.setUser(user);
        dbConfig.setPassword(pwd);
        dbConfig.setDbUrl(dbUrl);
        dbConfig.setDataBase(dbName);
        return connect(dbConfig);
    }

    public static ClickHouseConnection connect(DBConfigPo dbConfig) {
        String user = dbConfig.getUser();
        String pwd = dbConfig.getPassword();
        String dbName = dbConfig.getDataBase();
        String dbUrl = dbConfig.getDbUrl();

        ClickHouseConnection clickHouseDataSource = null;
        while (true) {
            try {
                Thread.sleep(2000);
                if (Objects.nonNull(clickHouseDataSource)) {
                    break;
                }
                synchronized (ClickHouseUtil.class) {
                    if (Objects.nonNull(clickHouseDataSource)) {
                        return clickHouseDataSource;
                    }
                    ClickHouseProperties properties = new ClickHouseProperties();
                    properties.setUser(user);
                    properties.setDatabase(dbName);
                    if (StringUtils.isNotEmpty(pwd)) {
                        properties.setPassword(pwd);
                    }
                    properties.setKeepAliveTimeout(6000000);
                    properties.setSocketTimeout(dbConfig.getSocketTimeout());
                    //default表示数据表 ,port原来为8123
                    ClickHouseDataSource dataSource = new ClickHouseDataSource(dbUrl, properties);
                    clickHouseDataSource = dataSource.getConnection();
                    return clickHouseDataSource;
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return clickHouseDataSource;
    }
}