package com.wdkj.plugs.interfacemanager.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.interfacemanager.service.IInterfaceManagerService;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：
 */
@Component
public class InterfaceManagerLanguageHandle extends AbstractLanguageHandle<List<InterfaceManager>> {

    @Resource
    private ILanguageConfigService languageConfigService;
    @Resource
    private IInterfaceManagerService interfaceManagerService;

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.INTERFACE_GETHER_MANAGER_QUERY;
    }

    @Override
    protected List<InterfaceManager> doHandle(List<InterfaceManager> data, LanguageEnum localeEnum) {
        if (CollectionUtils.isEmpty(data)) {
            return data;
        }
        List<SysGether> sysGether = interfaceManagerService.findSysGether();
        Map<String, String> sysGetherMap = new HashMap<>(20);
        if (!CollectionUtils.isEmpty(sysGether)) {
            String name = "";
            for (SysGether gether : sysGether) {
                name = gether.getName();
                String message = languageConfigService.getMessage(gether.getFnKey(), localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    name = message;
                }
                sysGetherMap.put(gether.getCode(), name);
            }
        }
        for (InterfaceManager manager : data) {
            String probeId = manager.getProbeId();
            if (StringUtils.isBlank(probeId)) {
                continue;
            }
            manager.setProbeNames(sysGetherMap.getOrDefault(probeId, manager.getProbeNames()));
        }

        return data;
    }

}
