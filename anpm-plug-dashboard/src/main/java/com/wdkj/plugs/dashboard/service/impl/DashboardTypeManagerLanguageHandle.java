package com.wdkj.plugs.dashboard.service.impl;


import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * @author Quan
 */
@Component
public class DashboardTypeManagerLanguageHandle extends AbstractLanguageHandle<List<Map<String, String>>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String fnKey = "fnKey";
    private final String name = "name";

    @Override
    protected List<Map<String, String>> doHandle(List<Map<String, String>> data, LanguageEnum localeEnum) {
        if (CollectionUtils.isEmpty(data)) {
            return data;
        }

        for (Map<String, String> datum : data) {
            String fnKeyStr = datum.getOrDefault(this.fnKey, null);
            if (StringUtils.isBlank(fnKeyStr)) {
                continue;
            }
            String message = languageConfigService.getMessage(fnKeyStr, localeEnum);
            if (StringUtils.isNotBlank(message)) {
                datum.put(name, message);
            }
            datum.put("fnKey","");
        }
        return data;
    }

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.DASHBOARD_TYPE;
    }
}
