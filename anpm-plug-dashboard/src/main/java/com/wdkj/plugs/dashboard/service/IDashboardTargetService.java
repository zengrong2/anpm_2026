package com.wdkj.plugs.dashboard.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.utils.enu.PathDedicatedLineMatchRuleType;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public interface IDashboardTargetService {


    List<Map<String, Object>> getData(DashboardTargetQuery query, List<Integer> orgIds);

    void dialInterval(DashboardTargetQuery query);

    void querySpecialMatchFlow(DashboardTargetQuery query);

    /*@Deprecated
    Map<String, Object> getTarget(DashboardTargetQuery query, User user);*/

    BigDecimal queryWarningBandwidth(DashboardTargetQuery query);

    PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules();
    List<Integer> queryDevicePortVlanTypeConfig();
}
