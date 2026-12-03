package com.wdkj.plugs.dashboard.service;

import java.util.List;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.DashboardMonitorQuery;
import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.model.to.TencentBigVersionReportResult;
import com.wdkj.plugs.model.vo.MonitorObjVo;

public interface IDashboardService {

	@Deprecated
	List<TencentBigVersionReportResult> getFaultList(User user, Integer limitNum);

	Integer getAlarmType(DashboardTargetQuery query);

	@Deprecated
    Integer getTaskType(Integer objectId);
}
