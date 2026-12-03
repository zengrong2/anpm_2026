package com.wdkj.plugs.messagetemplate.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.vo.MessageTemplateVO;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：
 */
@Component
public class MessageTemplateManagerLanguageHandle extends AbstractLanguageHandle<PageList<MessageTemplateVO>> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String name = "name";
    private final String title = "title";
    private final String content = "content";
    private final String remark = "remark";

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.MESSAGE_TEMPLATE;
    }

    @Override
    protected PageList<MessageTemplateVO> doHandle(PageList<MessageTemplateVO> data, LanguageEnum localeEnum) {
        if (CollectionUtils.isEmpty(data)) {
            return data;
        }


        for (MessageTemplateVO templateVO : data) {
            String fnKey = templateVO.getFnKey();
            if (StringUtils.isBlank(fnKey)) {
                continue;
            }
            Map<String, String> dataList = languageConfigService.getMessageRegExp(fnKey + ".*", localeEnum);
            if (CollectionUtils.isEmpty(dataList)) {
                continue;
            }

            String value = dataList.getOrDefault(fnKey + "." + getFnKey(name), null);
            if (StringUtils.isNotBlank(value)) {
                templateVO.setName(value);
            }

            value = dataList.getOrDefault(fnKey + "." + getFnKey(title), null);
            if (StringUtils.isNotBlank(value)) {
                templateVO.setTitle(value);
            }

            value = dataList.getOrDefault(fnKey + "." + getFnKey(content), null);
            if (StringUtils.isNotBlank(value)) {
                templateVO.setContent(value);
            }

            value = dataList.getOrDefault(fnKey + "." + getFnKey(remark), null);
            if (StringUtils.isNotBlank(value)) {
                templateVO.setRemark(value);
            }
        }

        return data;
    }


}
