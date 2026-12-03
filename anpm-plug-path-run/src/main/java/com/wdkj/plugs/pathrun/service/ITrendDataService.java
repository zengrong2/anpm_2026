package com.wdkj.plugs.pathrun.service;


import com.wdkj.plugs.model.bo.GongHangIndexBo;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineEventPO;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.VData;
import com.wdkj.plugs.model.vo.VTrendEntity;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.enu.PathDedicatedLineMatchRuleType;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by liupan ON 2021/4/1.
 */
public interface ITrendDataService {

    /*VTrendEntity<?> getDataTrend(TrendRequestQuery trendRequestQuery);*/

    List<Map<String, String>> getIpNamePort();

    Map<String, String> getNodesNameMap(String srcIp, String destIp);

    VTrendEntity<?> getDelayAndLostTrend(TrendRequestQuery trendRequestQuery);

    /*@Deprecated
    VTrendEntity<?> getHealthyDataTrend(TrendRequestQuery trendRequestQuery);*/

    Link getLinkById(Integer sysLinkId);

    LogBrokenEvent getBroken(Integer sysLinkId);

    List<LogBrokenEvent> getEventByLinkId(Integer sysLinkId);

    List<SpecialData> getSpecialDataListByZip(String zip);

    List<SpecialData> getSpecialDataList(List<Integer> orgIds);

    List<SpecialData> getSpecialDataListByAip(String zip);

    VData selectIndexLink(GongHangIndexBo queryParam);

    List<VData> selectIndexLinkByLinkId(GongHangIndexBo queryParam);


    @Deprecated
    String getDegradationIp(Integer sysLinkId);

    LogBrokenEvent getDegradationEvent(Integer sysLinkId);

    @Deprecated
    String getLoseDeEventIp(Integer sysLinkId);

    LogBrokenEvent getLoseDeEvent(Integer sysLinkId);

    @Deprecated
    String getDeviceName(String sourceIp, String ip, Integer linkId, List<Integer> orgIds, String getherCode);

    String getDeviceName(Integer linkId, String ip, List<Integer> orgIds);

    List<NodeIpDeviceName> getDeviceName(Integer linkId, List<String> ipAll, List<Integer> orgIds);

    NodeIpDeviceName getVirtualNode(Integer linkId, String ip, List<Integer> orgIds);

    VTrendEntity<?> getSpecialFlowTrend(TrendRequestQuery trendRequestQuery);

    LogEventRoute getRouteEventLog(Integer logTracertId);

    String getSysDialConfigGetherCode(Integer sysLinkId, List<Integer> orgIds);

    EngineEventPO getEngineEventPOByrRouteId(Integer sysLinkId);

    Device getDeviceByDevId(Integer devId);

    List<Device> findDevicesByIds(List<Integer> devIds);

    SnmpLinkCompletionData getSnmpLinkCompletionDataById(Integer routeId);


    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(Integer routeId);


    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(List<Integer> linkIdAll);

    LogEventRoute getLogEventRouteByEngineRouteId(Integer sysLinkId);

    List<Device> finAllDeviceByOrgIds(List<Integer> orgIds,List<String> ips);

    List<Device> finAllDeviceByDevIds(List<Integer> devIds,List<String> ips);

    Link getLinkByTaskDestIp(String destIp, String sourceIp, Integer configType);

    SysGether getGetherBySourceIp(String sourceIp);

    SysDialConfig getTaskByDestIp(String sourceIp, String destIp, Integer configType);

    PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules();


}
