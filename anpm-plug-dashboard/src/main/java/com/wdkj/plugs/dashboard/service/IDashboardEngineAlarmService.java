package com.wdkj.plugs.dashboard.service;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.ComponentRealAlarmQuery;
import com.wdkj.plugs.model.bo.dashboard.DashboardEngineAlarmQuery;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import com.wdkj.plugs.model.vo.dashboard.DashboardEngineAlarmVo;

import java.util.List;
import java.util.Map;

public interface IDashboardEngineAlarmService {

    List<DashboardEngineAlarmVo> getAlarmList(DashboardEngineAlarmQuery query,Integer showRecentlyAlarmNum);

    PageList<MonitorObjVo> queryTaskAlarm(List<Integer> taskIds, Integer objType, Integer pageNo ,Integer pageSize);

    Map<String, Object> getFaultListByQuery(ComponentRealAlarmQuery query, List<Integer> orgIds);


    Map<String, Object> getFaultListByQueryTemp(ComponentRealAlarmQuery query, List<Integer> orgIds,Boolean saveCache);
}
