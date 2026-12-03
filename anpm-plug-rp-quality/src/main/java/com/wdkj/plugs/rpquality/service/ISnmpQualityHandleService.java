package com.wdkj.plugs.rpquality.service;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.bo.TaskEventListQuery;
import com.wdkj.plugs.model.vo.VSnmpEventInfo;
import com.wdkj.plugs.model.vo.VTaskEventInfo;

/***
 *   TaskAnalysis 处理扩张服务
 * @author zxq(956607644 @ qq.com)
 * @date 2024/4/12 10:00
 * @return
 */
public interface ISnmpQualityHandleService {

    void durationOfTimeHandle(SnmpQualityQuery snmpQualityQuery, PageList<VSnmpEventInfo> pages);

    PageList<VSnmpEventInfo> getEventInfos(PageBounds pageBounds, String taskId, String startTimeStr, String endTimeStr, Integer userId, SnmpQualityQuery snmpQualityQuery);

    PageList<VSnmpEventInfo> getEventInfosFault(PageBounds pageBounds, String taskId, String startTimeStr, String endTimeStr, Integer userId, SnmpQualityQuery snmpQualityQuery);
}
