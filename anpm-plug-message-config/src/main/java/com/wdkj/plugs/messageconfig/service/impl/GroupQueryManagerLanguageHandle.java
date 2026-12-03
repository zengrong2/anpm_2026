package com.wdkj.plugs.messageconfig.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.vo.VMessageGroup;
import com.wdkj.plugs.utils.character.ChineseCharacterUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.Comparator;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：分组查询的处理
 */
@Component
public class GroupQueryManagerLanguageHandle extends AbstractLanguageHandle<PageList<VMessageGroup>> {

    @Resource
    private ILanguageConfigService languageConfigService;


    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.GROUP_QUERY_MANAGE;
    }

    @Override
    protected PageList<VMessageGroup> doHandle(PageList<VMessageGroup> data, LanguageEnum localeEnum) {
        if (Objects.isNull(data)) {
            return data;
        }
        for (VMessageGroup group : data) {
            String key = group.getFnKey();
            if (StringUtils.isBlank(key)) {
                group.setPinyin(ChineseCharacterUtil.convertHanzi2Pinyin(group.getName(), true));
                continue;
            }
            String message = languageConfigService.getMessage(key, localeEnum);
            if (StringUtils.isNotBlank(message)) {
                group.setName(message);
            }
            group.setPinyin(ChineseCharacterUtil.convertHanzi2Pinyin(group.getName(), true));
        }

        // 使用拼音排序
        Collections.sort(data, new Comparator<VMessageGroup>() {
            @Override
            public int compare(VMessageGroup o1, VMessageGroup o2) {
                try {
                    String pinyin1 = StringUtils.defaultIfBlank(o1.getPinyin(), "");
                    String pinyin2 = StringUtils.defaultIfBlank(o2.getPinyin(), "");
                    return pinyin1.compareTo(pinyin2);
                } catch (Exception e) {
                    return 0;
                }
            }
        });
        return data;
    }
}
