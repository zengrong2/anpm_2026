package com.wdkj.plugs.trend.dao.mysql;

import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2020/6/23.
 */
@Mapper
public interface ITrendDao {

    //获取节点对时延丢包总点数
    Long getNodesDelayAndLosePointCount(TrendQuery trendQuery);

    //获取节点趋势图
    List<VTrendDelayAndLosePointInfo> getNodesDelayAndLosePoints(TrendQuery trendQuery);

    //获取链路时延总点数
    Long getLinkDelayPointCount(TrendQuery trendQuery);

    //获取链路时延信息
    List<VTrendPointInfo> getLinkDelayPoints(TrendQuery trendQuery);

    //获取链路丢包总点数
    Long getLinkLosePointCount(TrendQuery trendQuery);

    //获取链路丢包信息
    List<VTrendPointInfo> getLinkLosePoints(TrendQuery trendQuery);

    //获取可用率优良率总点数
    Long getGoodUsablePointCount(TrendQuery trendQuery);

    //获取可用率优良率信息
    List<VTrendGoodAndUsablePointInfo> getGoodUsablePointsDay(TrendQuery trendQuery);

    List<Map<String, String>> getGoodUsablePointsHour(TrendQuery trendQuery);

    List<BizIpRPort> getIpNamePort();

    //根据ip获取专线资料
    List<SpecialData> getSpecialDataByNodeIp(@Param("nodeIp") String nodeIp);

    //根据链路id获取最新链路信息
    LinkInfo getLinkInfoByIds(@Param("linkIds") List<Integer> linkIds);

    //获取中继任务信息
    SnmpTask getSnmpTask(@Param("repeatId") Integer repeatId, @Param("rateType") Integer rateType);

    //获取拨测任务信息
    SysDialConfig getDialConfig(@Param("dialId") Integer dialId);

    //获取小时运行时长
    List<VRunTime> getRunTime(@Param("trendQuery") TrendQuery trendQuery, @Param("queryType") Integer queryType);

    VSysDialConfigVo getPathType(@Param("linkId") Integer linkId);

    Map<String, String> getDevInfo(@Param("nodeIp") String nodeIp, @Param("devIp") String devIp, @Param("orgId") Integer orgId);

    Map<String, String> getDevInfo2(@Param("nodeIp") String nodeIp, @Param("devIps") List<String> devIps, @Param("orgIds") List<Integer> orgIds);


    LinkInfo getLinkInfoByIp(@Param("linkId") Integer linkId, @Param("ip") String ip);

    String getDeviceName(@Param("sourceIp") String sourceIp, @Param("ip") String ip);

    String getDevName(@Param("ip") String ip);

    Map<String, String> getDevNameAndPort(@Param("srcIp") String srcIp, @Param("destIp") String destIp, @Param("devIp") String devIp);

    String getSysDialConfigGetherCode(@Param("linkId") Integer linkId, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getDeviceName2(@Param("ip") String ip, @Param("getherCode") String getherCode, @Param("orgIds") List<Integer> orgIds);

    List<EngineRoute> findEngineRouteByLinkIds(@Param("routeIds") List<Integer> routeIds);

    Integer getDialConfigMaxDialIntervalByIds(@Param("bizDataIds") List<Integer> bizDataIds);

    Integer getRouteBeanById(@Param("routeId") Integer routeId);

    Integer getRepeatMaxDialIntervalByIds(@Param("bizDataIds") List<Integer> bizDataIds);

    List<Integer> getRouteIdsByTaskId(@Param("taskId") Integer taskId, @Param("startTime") String startTime, @Param("dataSource") Integer dataSource);

    SpecialRepeatDialInterval getRepeatDialInterval(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    Integer getRepeatDialIntervalToRping(@Param("bizDataIds") List<Integer> bizDataIds);

    RateVo queryRate(String ip, int rateType);

    SpecialRepeatDialInterval getSysDialConfigFlowInterval(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType, @Param("nodeIp") String nodeIp);

    SpecialRepeatDialInterval getDialTaskFlowIntervalByProbeIds(@Param("probeIds") List<Integer> probeIds, @Param("rateType") Integer rateType, @Param("nodeIp") String nodeIp);

    SnmpRepeat getSnmpRepeatDevIdOrInterfaceId(@Param("snmpRepeatId") Integer snmpRepeatId);

    List<DevPort> getSnmpDevPort(@Param("devId") Integer devId, @Param("nodeIp") String nodeIp);


    Map<String, String> getDevInfo3(@Param("devId") Integer devId, @Param("interfaceId") Integer interfaceId, @Param("orgIds") List<Integer> orgIds);

    EngineRoute getEngineRoutes(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    SysDialConfig selectBySelective(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    SysGether getGetherBySourceIp(@Param("sourceIp") String sourceIp);

    SysDialConfig getTaskByDestIp(@Param("sourceIp") String sourceIp, @Param("destIp") String destIp, @Param("configType") Integer configType);

    SpecialRepeatDialInterval getFlowDialIntervalByDevId(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    SpecialMatchFlow querySpecialMatchFlow(@Param("specialId") Integer specialId);

    SpecialData querySpecialDataById(@Param("id") Integer specialId);

    SnmpDevPortBandwidth querySnmpDevPortBandwidth(@Param("id") Integer queryInterfaceId);

    String getPathDedicatedLineMatchRules();

    List<SpecialData> getSpecialDataList(@Param("orgIds") List<Integer> orgIds);

    SpecialData findSpacialData(@Param("specialId") Integer specialId);

    SnmpRepeatMatchFlowPO queryMatchFlow(@Param("snmpRepeatId") Integer snmpRepeatId);

    RateVo queryDeviceRate(@Param("devId") Integer devId,@Param("rateType")  Integer rateType);

    Date getDevInfoCreateTime(@Param("taskCode") String taskCode);
//    Long querySnmpDevPortBandwidth(@Param("id") Integer queryInterfaceId);

    Integer getMinInterfaceIdByDevId(@Param("devId")Integer devId, @Param("nodeIp") String nodeIp);
}
