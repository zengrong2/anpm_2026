package com.wdkj.plugs.setting.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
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
public class DefaultValueManagerLanguageHandle extends AbstractLanguageHandle<Object> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String label = "lable";
    private final String unitDef = "unitDef";
    private final String groupName = "groupName";
    private final String description = "description";
    private final String valueDef = "valueDef";
    private final String remarks = "remarks";


    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.DEFAULT_VALUE_MANAGE;
    }

    @Override
    protected Object doHandle(Object obj, LanguageEnum localeEnum) {
        if (Objects.isNull(obj)) {
            return obj;
        }

        if (obj instanceof List) {
            return initList(obj, localeEnum);
        } else if (obj instanceof CodeTable) {
            return initObject((CodeTable) obj, localeEnum);
        } else if (obj instanceof Map) {
            return initMap((Map<String, Object>) obj, localeEnum);
        }
        return obj;
    }


    private CodeTable initObject(CodeTable obj, LanguageEnum localeEnum) {
        String fnKey = obj.getFnKey();
        if (StringUtils.isBlank(fnKey)) {
            return obj;
        }
        Map<String, String> dataList = languageConfigService.getMessageRegExp(fnKey + ".*", localeEnum);
        if (CollectionUtils.isEmpty(dataList)) {
            return obj;
        }

        String value = dataList.getOrDefault(fnKey + "." + getFnKey(label), null);
        if (StringUtils.isNotBlank(value)) {
            obj.setLable(value);
        } else {
            value = dataList.getOrDefault(fnKey, null);
            if (StringUtils.isNotBlank(value)) {
                obj.setLable(value);
            }
        }

        value = dataList.getOrDefault(fnKey + "." + getFnKey(unitDef), null);
        if (StringUtils.isNotBlank(value)) {
            obj.setUnitDef(value);
        }

        value = dataList.getOrDefault(fnKey + "." + getFnKey(description), null);
        if (StringUtils.isNotBlank(value)) {
            obj.setDescription(value);
        }
        return obj;
    }

    private Object initList(Object obj, LanguageEnum localeEnum) {
        List<Map<String, Object>> data = (List<Map<String, Object>>) obj;
        if (CollectionUtils.isEmpty(data)) {
            return obj;
        }
        for (Map<String, Object> datum : data) {
            initMap(datum, localeEnum);
        }
        return data;
    }

    private Object initMap(Map<String, Object> datum, LanguageEnum localeEnum) {
        Object fnKey = datum.getOrDefault("fnKey", null);
        if (Objects.isNull(fnKey) || StringUtils.isBlank(fnKey.toString())) {
            return datum;
        }
        Object remarksObj = datum.getOrDefault(remarks, null);
        if (Objects.nonNull(remarksObj) && StringUtils.isNotBlank(remarksObj.toString())) {
            if (LanguageUnits.getDefaultLocaleEnum().equals(LanguageEnum.ENGLISH)) {
                datum.put(remarks, remarksObj.toString().replaceAll("最小字节", EnumTypeHandleUtils.getMessage("probeTask.MinimumBytes")));
            }

        }
        Map<String, String> dataList = languageConfigService.getMessageRegExp(getFnKey(fnKey.toString()) + ".*", localeEnum);
        if (CollectionUtils.isEmpty(dataList)) {
            return datum;
        }

        String value = dataList.getOrDefault(getFnKey(fnKey.toString() + "." + label), null);
        if (StringUtils.isNotBlank(value)) {
            datum.put(label, value);
        } else {
            value = dataList.getOrDefault(fnKey.toString(), null);
            if (StringUtils.isNotBlank(value)) {
                datum.put(label, value);
            }
        }

        value = dataList.getOrDefault(fnKey.toString() + "." + getFnKey(unitDef), null);
        if (StringUtils.isNotBlank(value)) {
            datum.put(unitDef, replaceEscapeAll(value));
        } else {
            if ("codetable.defaultmanager.systemconfig.systemconfigsessionone".equals(fnKey.toString())) {
                if(LanguageUnits.getDefaultLocaleEnum().equals(LanguageEnum.ENGLISH)){
                    datum.put(unitDef, null);
                }
            }
        }

        value = dataList.getOrDefault(fnKey.toString() + "." + getFnKey(groupName), null);
        if (StringUtils.isNotBlank(value)) {
            datum.put(groupName, replaceEscapeAll(value));
        }

        value = dataList.getOrDefault(fnKey.toString() + "." + getFnKey(description), null);
        if (StringUtils.isNotBlank(value)) {
            datum.put(description, replaceEscapeAll(value));
        }

        value = dataList.getOrDefault(fnKey.toString() + "." + getFnKey(valueDef), null);
        if (StringUtils.isNotBlank(value)) {
            datum.put(valueDef, replaceEscapeAll(value));
        }

        datum.put("fnKey", null);
        return datum;
    }
}
