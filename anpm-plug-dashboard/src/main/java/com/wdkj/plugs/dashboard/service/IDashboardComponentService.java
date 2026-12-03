package com.wdkj.plugs.dashboard.service;


import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.VDashboardComponent;

import java.util.List;
import java.util.Map;


public interface IDashboardComponentService {

    /**
     * 查询列表
     *
     * @param viewId
     * @param orgIds
     * @return
     */
    List<VDashboardComponent> list(Integer viewId, List<Integer> orgIds);

    /**
     * 保存
     *
     * @param dashboardComponent
     */
    void save(DashboardComponent dashboardComponent);

    /**
     * 查询实体
     *
     * @param id
     * @return
     */
    DashboardComponent getById(Integer id);

    List<DashboardComponent> findComponentByViewId(Integer viewId);

    /**
     * 修改
     *
     * @param dashboardComponent
     */
    void update(DashboardComponent dashboardComponent);

    /**
     * 删除
     *
     * @param id
     */
    void delete(Integer id);

    /**
     * 查询类型列表
     *
     * @return
     */
    List<Map<String, String>> typeList();

    /**
     * 删除
     *
     * @param ids
     */
    void delete(String ids,User user);

    Result<?> save(User user, List<DashboardComponent> dashboardComponentArr, Integer viewId);

    Result<?> update(List<DashboardComponent> dashboardComponentArr);

    List<Map<String, String>> provinceList();

    // 替换模板生成的视图控件
    void replaceTemplateDashboardAggregation2(List<DashboardAggregation> dashboardAggregationList, List<Integer> orgIds);

    void getDashboardAggregationTopologyList2(List<DashboardComponent> componentList, List<Integer> orgIds);

    void saveDashboardComponentCoordinates(List<DashboardComponentCoordinate> dashboardComponentCoordinates,Integer userId);

    DashboardMonitorTargetSpreadTaskResult getDashboardComponentCoordinates(List<Integer> orgIds, Integer dashboardComponentId, Boolean flag, User user, Double width, Double height);

    DashboardMonitorTargetSpreadTaskResult showDashboardComponentCoordinates(List<Integer> orgIds, MonitorTargetSpreadTaskQuery monitorTargetSpreadTaskQuery, User user);

}
