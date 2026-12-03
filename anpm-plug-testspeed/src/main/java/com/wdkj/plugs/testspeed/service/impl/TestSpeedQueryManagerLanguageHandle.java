package com.wdkj.plugs.testspeed.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.po.TestspeedRecord;
import com.wdkj.plugs.model.po.TestspeedServer;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：测速服务器查询的处理
 */
@Component
public class TestSpeedQueryManagerLanguageHandle extends AbstractLanguageHandle<Object> {

    @Resource
    private ILanguageConfigService languageConfigService;


    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.SPEED_TEST;
    }

    @Override
    protected Object doHandle(Object data, LanguageEnum localeEnum) {
        if (Objects.isNull(data)) {
            return data;
        }

        if (data instanceof List) {
            List<TestspeedServer> servers = (List) data;
            for (TestspeedServer server : servers) {
                String key = server.getFnKey();
                if (StringUtils.isBlank(key)) {
                    continue;
                }
                String message = languageConfigService.getMessage(key, localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    server.setName(message);
                }
            }
        } else if (data instanceof MyPage) {
            MyPage<TestspeedRecord> serverMyPage = (MyPage<TestspeedRecord>) data;
            Object records = serverMyPage.getRecords();
            if (Objects.isNull(records)) {
                return data;
            }
            List<TestspeedRecord> servers = (List) records;
            for (TestspeedRecord server : servers) {
                String key = server.getFnKey();
                if (StringUtils.isBlank(key)) {
                    continue;
                }
                String message = languageConfigService.getMessage(key, localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    server.setServerName(message);
                }
            }
        }
        return data;
    }
}
