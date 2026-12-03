package com.wdkj.plugs.dashboard.service.impl;


import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.po.DashboardView;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * @author Quan
 */
@Component
public class DashboardViewManagerLanguageHandle extends AbstractLanguageHandle<List<DashboardView>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private String remarksColName = "remarks";

    @Override
    protected List<DashboardView> doHandle(List<DashboardView> data, LanguageEnum localeEnum) {
        if (CollectionUtils.isEmpty(data)) {
            return data;
        }

        for (DashboardView datum : data) {
            String fnKeyStr = datum.getFnKey();
            if (StringUtils.isBlank(fnKeyStr)) {
                continue;
            }
            String message = languageConfigService.getMessage(fnKeyStr, localeEnum);
            if (StringUtils.isNotBlank(message)) {
                datum.setName(message);
            }
            // 翻译备注信息
            if (LanguageEnum.ENGLISH.equals(localeEnum)) {
                fnKeyStr = fnKeyStr + "." + remarksColName;
                message = languageConfigService.getMessage(fnKeyStr, localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    datum.setRemarks(message);
                }
            }
        }
        return data;
    }

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.DASHBOARD_VIEW;
    }
}
