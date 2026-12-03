package com.wdkj.plugs.taskanalysis.service;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.TaskEventListQuery;
import com.wdkj.plugs.model.vo.VTaskEventInfo;

/***
 *   TaskAnalysis 处理扩张服务
 * @author zxq(956607644 @ qq.com)
 * @date 2024/4/12 10:00
 * @return
 */
public interface ITaskAnalysisHandleService {

    void durationOfTimeHandle(TaskEventListQuery taskEventListQuery, PageList<VTaskEventInfo> pages);

    PageList<VTaskEventInfo> getTaskEventList(TaskEventListQuery taskEventListQuery, Integer type);

    PageList<VTaskEventInfo> getTaskEventListTemp(TaskEventListQuery taskEventListQuery, Integer type);

    PageList<VTaskEventInfo> getTaskAlarmEventList(TaskEventListQuery taskEventListQuery, Integer type);

    PageList<VTaskEventInfo> getTaskAlarmEventListTemp(TaskEventListQuery taskEventListQuery, Integer type);

}
