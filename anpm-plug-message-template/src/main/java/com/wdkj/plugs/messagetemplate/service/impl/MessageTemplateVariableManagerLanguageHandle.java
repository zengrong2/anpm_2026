package com.wdkj.plugs.messagetemplate.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.vo.MessageTemplateVarliableVO;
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
public class MessageTemplateVariableManagerLanguageHandle extends AbstractLanguageHandle<List<MessageTemplateVarliableVO>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.MESSAGE_TEMPLATE_VARIABLE;
    }

    @Override
    protected List<MessageTemplateVarliableVO> doHandle(List<MessageTemplateVarliableVO> data, LanguageEnum localeEnum) {
        if (CollectionUtils.isEmpty(data)) {
            return data;
        }

        for (MessageTemplateVarliableVO templateVO : data) {
            String fnKey = templateVO.getFnKey();
            if (StringUtils.isBlank(fnKey)) {
                continue;
            }

            String value = languageConfigService.getMessage(fnKey, localeEnum);
            if (StringUtils.isNotBlank(value)) {
                templateVO.setName(value);
            }
        }

        return data;
    }

}
