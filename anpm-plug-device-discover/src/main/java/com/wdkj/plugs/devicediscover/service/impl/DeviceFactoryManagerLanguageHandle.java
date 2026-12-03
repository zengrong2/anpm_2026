package com.wdkj.plugs.devicediscover.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：
 */
@Component
public class DeviceFactoryManagerLanguageHandle extends AbstractLanguageHandle<List<DeviceFactory>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.DEVICE_FACTORY;
    }

    @Override
    protected List<DeviceFactory> doHandle(List<DeviceFactory> data, LanguageEnum localeEnum) {
        if(CollectionUtils.isEmpty(data)){
            return data;
        }
        for (DeviceFactory datum : data) {
            String fnKey = datum.getFnKey();
            if(StringUtils.isBlank(fnKey)){
                continue;
            }
            String value = languageConfigService.getMessage(fnKey, localeEnum);
            if (StringUtils.isNotBlank(value)) {
                datum.setName(value);
            }
        }
        return data;
    }


}
