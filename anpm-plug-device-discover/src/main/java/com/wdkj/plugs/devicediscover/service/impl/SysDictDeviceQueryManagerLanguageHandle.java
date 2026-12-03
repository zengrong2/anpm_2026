package com.wdkj.plugs.devicediscover.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：测速服务器时间查询的处理
 */
@Component
public class SysDictDeviceQueryManagerLanguageHandle extends AbstractLanguageHandle<List<JSONObject>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String label = "label";
    private final String fnKey = "fnKey";


    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.SYS_DICT_DEVICE_QUERY;
    }

    @Override
    protected List<JSONObject> doHandle(List<JSONObject> data, LanguageEnum localeEnum) {
        if (Objects.isNull(data)) {
            return data;
        }
        for (JSONObject dataMap : data) {
            String key = dataMap.getString(fnKey);
            if (StringUtils.isBlank(key)) {
                continue;
            }
            String message = languageConfigService.getMessage(key, localeEnum);
            if (StringUtils.isNotBlank(message)) {
                dataMap.put(label, message);
            }
            dataMap.put(fnKey, "");
        }
        return data;
    }
}
