package com.wdkj.plugs.pathtopo.service.impl;

import com.wdkj.plugs.core.resttemplate.AbstractCustomRestTemplate;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.utils.enu.TrendUrlEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/11
 * 描述：
 */
@Component
public class PathTopoSpecialDataRestTemplateAware extends AbstractCustomRestTemplate<SpecialDataOperatorCache> {

    protected static final Logger logger = LoggerFactory.getLogger(PathTopoSpecialDataRestTemplateAware.class);

    public List<SpecialDataOperatorCache> findSpecialDataOperator(Object queryParam) {
        return batchPost(queryParam, TrendUrlEnum.QUERY_SPECIAL_DATA_OPERATOR_URL.getUrl());
    }

}
