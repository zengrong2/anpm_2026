package com.wdkj.plugs.dashboard.service;

import com.wdkj.plugs.model.po.DashboardAggregation;

import java.util.List;

public interface IDashboardIndicatorService {

	List<DashboardAggregation> getIndicatorData(String componentId);
}
