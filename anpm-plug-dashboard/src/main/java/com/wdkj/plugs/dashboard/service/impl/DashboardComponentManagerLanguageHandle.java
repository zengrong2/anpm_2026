package com.wdkj.plugs.dashboard.service.impl;


import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.dashboard.dao.IDashboardComponentDao;
import com.wdkj.plugs.model.vo.VDashboardComponent;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author Quan
 */
@Component
public class DashboardComponentManagerLanguageHandle extends AbstractLanguageHandle<List<VDashboardComponent>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    @Resource
    private IDashboardComponentDao dashboardComponentDao;

    private final Integer defaultView = 1;

    @Override
    protected List<VDashboardComponent> doHandle(List<VDashboardComponent> data, LanguageEnum localeEnum) {
        if (CollectionUtils.isEmpty(data)) {
            return data;
        }

        VDashboardComponent dashboardComponent = data.stream().filter(component -> Objects.equals(component.getViewId(), defaultView)).findFirst().orElse(null);
        if (Objects.isNull(dashboardComponent)) {
            return data;
        }
        List<Map<String, String>> resTypeList = dashboardComponentDao.typeList();
        // "code","name",url,fn_key as "fnKey"

        if (CollectionUtils.isEmpty(resTypeList)) {
            return data;
        }
        Map<String, String> dataMap = new HashMap<>(resTypeList.size());
        for (Map<String, String> map : resTypeList) {
            dataMap.put(map.get("code"), map.get("fnKey"));
        }

        if (CollectionUtils.isEmpty(dataMap)) {
            return data;
        }
        for (VDashboardComponent datum : data) {
            String typeCode = datum.getTypeCode();
            if (StringUtils.isBlank(typeCode)) {
                continue;
            }
            String fnKeyStr = dataMap.get(typeCode);
            String message = languageConfigService.getMessage(fnKeyStr, localeEnum);
            if (StringUtils.isNotBlank(message)) {
                datum.setName(message);
            }
        }
        return data;
    }

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.DASHBOARD_COMPONENT;
    }
}
