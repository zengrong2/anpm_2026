package com.wdkj.plugs.dashboard.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.DashboardMonitorQuery;
import com.wdkj.plugs.model.po.DashboardComponentRealAlarmConfig;
import com.wdkj.plugs.model.po.DashboardMonitorObj;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import com.wdkj.plugs.model.vo.dashboard.DashboardMonitorObjVo;

import java.util.List;

public interface IDashboardMonitorService {

    PageList<MonitorObjVo> queryMonitorObjList(User user, DashboardMonitorQuery query);

    List<DashboardMonitorObj> getMonitorObjListByComponentId(List<Integer> componentIds);
}
