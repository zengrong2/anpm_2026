package com.wdkj.plugs.sysgether.service.impl;

import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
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
public class SysGetherManagerLanguageHandle extends AbstractLanguageHandle<Object> {

    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.SYS_GETHER_QUERY;
    }

    @Override
    protected Object doHandle(Object data, LanguageEnum localeEnum) {
        if (Objects.isNull(data)) {
            return data;
        }
        if (data instanceof MyPage) {

            MyPage<VSysGetherVo> myPage = (MyPage<VSysGetherVo>) data;
            Object records = myPage.getRecords();
            if (Objects.isNull(data)) {
                return data;
            }

            List<VSysGetherVo> getherVos = (List<VSysGetherVo>) records;
            for (VSysGetherVo datum : getherVos) {
                String fnKey = datum.getFnKey();
                if (StringUtils.isBlank(fnKey)) {
                    continue;
                }
                String message = languageConfigService.getMessage(fnKey, localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    datum.setName(message);
                }
                datum.setLabelName(datum.toLabelName());
            }
        } else if (data instanceof List) {
            List<VSysGetherVo> getherVos = (List<VSysGetherVo>) data;
            for (VSysGetherVo datum : getherVos) {
                String fnKey = datum.getFnKey();
                if (StringUtils.isBlank(fnKey)) {
                    continue;
                }
                String message = languageConfigService.getMessage(fnKey, localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    datum.setName(message);
                }
                datum.setLabelName(datum.toLabelName());
            }
        }

        return data;
    }
}
