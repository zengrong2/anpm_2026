package com.wdkj.plugs.group.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.handle.AbstractLanguageHandle;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.utils.character.ChineseCharacterUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/9/21
 * 描述：机构的处理
 */
@Component
public class GroupManagerLanguageHandle extends AbstractLanguageHandle<Object> {

    @Resource
    private ILanguageConfigService languageConfigService;

    private final String fnKey = "fn_key";
    private final String name = "name";
    private final String pinyin = "pinyin";

    @Override
    public BusinessFunctionsLanguageType getType() {
        return BusinessFunctionsLanguageType.GROUP;
    }

    @Override
    protected Object doHandle(Object data, LanguageEnum localeEnum) {
        if (Objects.isNull(data)) {
            return data;
        }

        if (data instanceof PageList) {

            PageList<Map<String, Object>> page = (PageList<Map<String, Object>>) data;
            for (Map<String, Object> org : page) {
                Object key = org.get(fnKey);
                if (Objects.isNull(key) || StringUtils.isBlank(key.toString())) {
//                    String nameStr = StringUtils.defaultIfBlank(org.getOrDefault(name, "").toString(), "");
//                    org.put(pinyin, ChineseCharacterUtil.convertHanzi2Pinyin(nameStr, true));
                    continue;
                }
                String message = languageConfigService.getMessage(key.toString(), localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    org.put(name, message);
                }
                org.put(fnKey, "");
//                org.put(pinyin, ChineseCharacterUtil.convertHanzi2Pinyin(message, true));
            }

            // 使用拼音排序
//            Collections.sort(page, new Comparator<Map<String, Object>>() {
//                @Override
//                public int compare(Map<String, Object> o1, Map<String, Object> o2) {
//                    try {
//                        String pinyin1 = StringUtils.defaultIfBlank(o1.getOrDefault(pinyin, "").toString(), "");
//                        String pinyin2 = StringUtils.defaultIfBlank(o2.getOrDefault(pinyin, "").toString(), "");
//                        return pinyin1.compareTo(pinyin2);
//                    } catch (Exception e) {
//                        return 0;
//                    }
//                }
//            });

        } else if (data instanceof List) {
            List<Group> page = (List<Group>) data;
            for (Group org : page) {
                String key = org.getFnKey();
                if (StringUtils.isBlank(key)) {
//                    org.setPinyin(ChineseCharacterUtil.convertHanzi2Pinyin(org.getName(), true));
                    continue;
                }
                String message = languageConfigService.getMessage(key, localeEnum);
                if (StringUtils.isNotBlank(message)) {
                    org.setName(message);
                }
//                org.setPinyin(ChineseCharacterUtil.convertHanzi2Pinyin(org.getName(), true));
            }

//            // 使用拼音排序
//            Collections.sort(page, new Comparator<Group>() {
//                @Override
//                public int compare(Group o1, Group o2) {
//                    try {
//                        String pinyin1 = StringUtils.defaultIfBlank(o1.getPinyin(), "");
//                        String pinyin2 = StringUtils.defaultIfBlank(o2.getPinyin(), "");
//                        return pinyin1.compareTo(pinyin2);
//                    } catch (Exception e) {
//                        return 0;
//                    }
//                }
//            });
        }

        return data;
    }

    private class GroupSort {

        private final String pinyin;

        private final Object data;

        public GroupSort(String pinyin, Object data) {
            this.pinyin = pinyin;
            this.data = data;
        }

        public String getPinyin() {
            return pinyin;
        }

        public Object getData() {
            return data;
        }
    }
}
