package com.wdkj.plugs.dashboard.dao;

import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.to.TencentBigVersionReportResult;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.VDashboardVo;
import com.wdkj.plugs.utils.enu.PathDedicatedLineMatchRuleType;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface IDashboardDao {

    @Deprecated
    List<TencentBigVersionReportResult> getFaultList(@Param("orgIds") Integer[] orgIds, @Param("userId") Integer userId, @Param("limitNum") Integer limitNum);

    Integer getAlarmType(@Param("query") DashboardTargetQuery query);

    VDashboardVo getSpecialLinkId(DashboardTargetQuery query);

    VDashboardVo getSnmpLinkId(DashboardTargetQuery query);

    VDashboardVo getSnmpById(@Param("objectId") Integer taskId);

    VDashboardVo getPathLink(DashboardTargetQuery query);

    Integer getTaskType(@Param("taskId") Integer taskId);

    Integer findTaskIntervalById(@Param("taskId") Integer taskId);

    SpecialMatchFlow querySpecialMatchFlow(@Param("specialId") Integer specialId);

    SpecialData findSpacialData(@Param("specialId") Integer specialId);

    SpecialRepeatDialInterval getRepeatDialInterval(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    SpecialRepeatDialInterval getRepeatFlowDialInterval(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType,@Param("nodeIp") String nodeIp);

    SpecialRepeatDialInterval getDevicePortDialInterval(@Param("rateType") Integer rateType,@Param("portId") Integer portId);

    SpecialRepeatDialInterval getFlowDialIntervalByDevId(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    List<Integer> getObjIdsByCommentId(@Param("componentId") Integer id);

    List<EngineRoute> findEngineRouteByTaskId(@Param("taskId") Integer taskId, @Param("dataSource") Integer dataSource);


    SpecialRepeatDialInterval getSysDialConfigFlowInterval(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType,@Param("nodeIp") String nodeIp);

    RateVo queryRate(@Param("devId") Integer devId, @Param("rateType") Integer rateType);

    Integer getDevice(@Param("objectId") Integer devId);

    SnmpDevPortBandwidth queryPortBandwidth(@Param("id") Integer taskId);

    String getPathDedicatedLineMatchRules();

    List<SpecialData> getSpecialDataList(List<Integer> orgIds);

    SnmpRepeatMatchFlowPO querySnmpMatchFlow(Integer taskId);


    SysDialConfig querySysDialConfig(@Param("taskId") Integer taskId);

    Integer getRepeatDialIntervalToRping(@Param("taskId") Integer taskId);
}