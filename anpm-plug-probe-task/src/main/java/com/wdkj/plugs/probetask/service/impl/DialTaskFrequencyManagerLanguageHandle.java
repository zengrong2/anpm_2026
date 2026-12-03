package com.wdkj.plugs.probetask.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：
 */
@Component
public class DialTaskFrequencyManagerLanguageHandle extends AbstractLanguageHandle<Object> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String label = "lable";
    private final String seconds = "秒";
    private final String minutes = "分钟";
    private final String hour = "小时";


    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY;
    }

    @Override
    protected Object doHandle(Object obj, LanguageEnum localeEnum) {
        if (Objects.isNull(obj)) {
            return obj;
        }

        List<JSONObject> jsonObjects = (List<JSONObject>) obj;
        for (JSONObject jsonObject : jsonObjects) {
            String key = jsonObject.getString(label);
            if (StringUtils.isBlank(key)) {
                continue;
            }
            String replaceStr = "";
            String unit = "";
            if (key.contains(seconds)) {
                unit = key.substring(key.length() - 1);
                replaceStr = EnumTypeHandleUtils.getMessage("common.seconds");

            } else if (key.contains(minutes)) {
                unit = key.substring(key.length() - 2);
                replaceStr = EnumTypeHandleUtils.getMessage("common.minutes");
            } else if (key.contains(hour)) {
                unit = key.substring(key.length() - 2);
                replaceStr = EnumTypeHandleUtils.getMessage("common.hour");
            }
            if (StringUtils.isNotBlank(replaceStr)) {
                key = key.replaceAll(unit, replaceStr);
            }
            jsonObject.put(label, key);
        }
        return obj;
    }
}
