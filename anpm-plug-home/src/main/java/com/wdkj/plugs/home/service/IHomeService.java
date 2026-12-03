package com.wdkj.plugs.home.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.bo.TaskFaultIndicatorsQuery;
import com.wdkj.plugs.model.po.DashboardFrameComponent;
import com.wdkj.plugs.model.po.PathTopoData;
import com.wdkj.plugs.model.vo.ComponentTaskGroupEnsureData;
import com.wdkj.plugs.model.vo.DashboardFrameComponentDetail;
import com.wdkj.plugs.model.vo.VNodeDegraInfo;
import com.wdkj.plugs.model.vo.VTaskEventInfo;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2020/9/8.
 */
public interface IHomeService {

	 /**
     * 查询链路或专线的故障占比
     * @param param
     * @Return java.util.Map<java.lang.String,java.lang.Long>
     * @date 2020/2/8
     */
    Map<String,Map<String, Long>> getLinkPercent(HomeQuery param) throws Exception;

    /**
     * 查询警告次数趋势
     * @param param
     * @Return java.util.List<java.util.Map<java.lang.String,java.lang.Object>>
     * @date 2020/2/10
     */
    List<Map<String,Object>> getLinkFaultTrend(HomeQuery param,Boolean saveCache) throws Exception;
    List<Map<String,Object>> getSpecialFaultTrend(HomeQuery param,Boolean saveCache) throws Exception;
    List<Map<String,Object>> getRelayFaultTrend(HomeQuery param,Boolean saveCache) throws Exception;

    /**
     　* @description: 获取节点质差信息
     　* @param
     　* @return
     　* @author zoujian
     　* @date 2020/8/26 19:24
     　*/
    List<VNodeDegraInfo> getNodeDegradationInfo(HomeQuery homePageParam) throws Exception;

    Map<String, Map<String, Long>> getSpecialPercent(HomeQuery homeQuery) throws Exception;

    Map<String, Map<String, Long>> getRelayPercent(HomeQuery homeQuery) throws Exception;

    List<ComponentTaskGroupEnsureData> getProbeTaskPercent(HomeQuery homeQuery,Boolean saveCache);

    Map<String, Object> getSnmpPercent(HomeQuery homeQuery,Boolean saveCache);

    Map<String, Object> getSpecialRealTimePercent(HomeQuery homeQuery,Boolean saveCache);

    Result<?> checkaFrameComponentParam(DashboardFrameComponent dashboardFrameComponent);

    void addDashboardFrameComponent(DashboardFrameComponent dashboardFrameComponent);

    void updateDashboardFrameComponent(DashboardFrameComponent dashboardFrameComponent);

    DashboardFrameComponent getDashboardFrameComponent(Integer type);

    List<DashboardFrameComponentDetail> getDashboardFrameComponentDetails(List<Integer> orgIds,Integer cachedMaxAlarmId);

    Map<String, Object> findTaskFaultIndicatorsPage(TaskFaultIndicatorsQuery query);
}
