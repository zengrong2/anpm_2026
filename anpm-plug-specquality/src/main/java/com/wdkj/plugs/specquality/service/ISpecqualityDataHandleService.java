package com.wdkj.plugs.specquality.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.vo.VSpecqualityEventInfo;

/***
 *   TaskAnalysis 处理扩张服务
 * @author zxq(956607644 @ qq.com)
 * @date 2024/4/12 10:00
 * @return
 */
public interface ISpecqualityDataHandleService {

    void durationOfTimeHandle(SpecqualityEventListQuery snmpQualityQuery, PageList<VSpecqualityEventInfo> pages);
}
