package com.wdkj.plugs.dashboard.service;


import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.DashboardAggregation;
import com.wdkj.plugs.model.vo.VDashboardAggregation;

import java.util.List;


public interface IDashboardAggregationService {

    /**
     * 查询列表
     *
     * @param viewId
     * @return
     */
    List<VDashboardAggregation> list(Integer viewId);

    /**
     * 保存
     *
     * @param dashboardComponent
     */
    void save(DashboardAggregation dashboardComponent);

    /**
     * 查询实体
     *
     * @param id
     * @return
     */
    DashboardAggregation getById(String id);

    /**
     * 修改
     *
     * @param dashboardAggregation
     */
    void update(DashboardAggregation dashboardAggregation);

    /**
     * 删除
     *
     * @param id
     */
    void delete(String id);

    /**
     * 删除
     *
     * @param ids
     */
    void delete(List<String> ids);

    Result<?> save(User user, List<DashboardAggregation> dashboardAggregationArr, Integer viewId);

    Result<?> update(List<DashboardAggregation> dashboardAggregationArr);

    List<DashboardAggregation> findAggregationByComponentIds(List<Integer> componentIds);
}
