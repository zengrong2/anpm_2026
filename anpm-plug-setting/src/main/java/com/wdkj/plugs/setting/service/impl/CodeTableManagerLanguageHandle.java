package com.wdkj.plugs.setting.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：
 */
@Component
public class CodeTableManagerLanguageHandle extends AbstractLanguageHandle<Object> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String label = "lable";
    private final String unitDef = "unitDef";
    private final String description = "description";

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.CODE_TABLE_MANAGE;
    }

    @Override
    protected Object doHandle(Object obj, LanguageEnum localeEnum) {
        if (Objects.isNull(obj)) {
            return obj;
        }

        if (obj instanceof List) {
            return initList(obj, localeEnum);
        }
        return obj;
    }


    private Object initList(Object obj, LanguageEnum localeEnum) {
        List<CodeTable> data = (List<CodeTable>) obj;
        if (CollectionUtils.isEmpty(data)) {
            return obj;
        }
        for (CodeTable datum : data) {
            init(datum, localeEnum);
        }
        return data;
    }

    private Object init(CodeTable datum, LanguageEnum localeEnum) {
        String fnKey = datum.getFnKey();
        if (StringUtils.isBlank(fnKey)) {
            return datum;
        }

        String message = languageConfigService.getMessage(fnKey, localeEnum);
        if (StringUtils.isNotBlank(message)) {
            datum.setLable(message);
        } else {
            Map<String, String> dataList = languageConfigService.getMessageRegExp(fnKey + ".*", localeEnum);
            if (CollectionUtils.isEmpty(dataList)) {
                return datum;
            }

            String value = dataList.getOrDefault(fnKey + "." + getFnKey(label), null);
            if (StringUtils.isNotBlank(value)) {
                datum.setLable(value);
            } else {
                value = dataList.getOrDefault(fnKey, null);
                if (StringUtils.isNotBlank(value)) {
                    datum.setLable(value);
                }
            }

            value = dataList.getOrDefault(fnKey + "." + getFnKey(unitDef), null);
            if (StringUtils.isNotEmpty(value)) {
                datum.setUnitDef(replaceEscapeAll(value));
            }


            value = dataList.getOrDefault(fnKey + "." + getFnKey(description), null);
            if (StringUtils.isNotBlank(value)) {
                datum.setDescription(replaceEscapeAll(value));
            }
        }
        return datum;
    }
}
