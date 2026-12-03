package com.wdkj.plugs.pathrun.dao.mysql;

import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineEventPO;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by liupan ON 2021/4/1
 */
@Mapper
public interface ITrendDataDao {

    /*@Deprecated
    Long getDataPointCount(TrendRequestQuery trendRequestQuery);*/

    /*@Deprecated
    List<VDataPointInfo> getDataPoints(TrendRequestQuery trendRequestQuery);*/

    List<Map<String, String>> getIpNamePort();

    List<Map<String, String>> getNodesName(@Param("ips") List<String> ips);

    Link getLinkById(@Param("linkId") Integer linkId);

    LogBrokenEvent getBroken(@Param("linkId") Integer linkId);

    List<LogBrokenEvent> getEventByLinkId(@Param("linkId") Integer linkId);

    List<SpecialData> getSpecialDataListByZip(@Param("zip") String zip);

    List<SpecialData> getSpecialDataListByAip(@Param("zip") String zip);

    List<SpecialData> getSpecialDataList(@Param("orgIds") List<Integer> orgIds);


    @Deprecated
    LinkInfo getLinkInfoByIds(@Param("linkIds") List<Integer> linkIdList);

    SnmpTask getSnmpTask(@Param("repeatId") Integer bizDataId, @Param("rateType") Integer rateType);

    String getDeviceName(@Param("sourceIp") String sourceIp, @Param("ip") String ip, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getDeviceName2(@Param("ip") String ip, @Param("getherCode") String getherCode, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getInterfaceName(@Param("ip") String ip, @Param("getherCode") String getherCode, @Param("orgIds") List<Integer> orgIds);


    String getDestName(@Param("ip") String ip, @Param("linkId") Integer linkId, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getDevInfo(@Param("nodeIp") String nodeIp, @Param("devIp") String devIp, @Param("orgId") Integer orgId);

    String getSpacialIp(@Param("id") Integer id);

    String getDevName(@Param("ip") String ip, @Param("orgIds") List<Integer> orgIds);

    LogEventRoute getRouteEventLog(@Param("logTracertId") Integer logTracertId);

    String getSysDialConfigGetherCode(@Param("linkId") Integer linkId, @Param("orgIds") List<Integer> orgIds);

    Device getDeviceByDevId(@Param("devId") Integer devId);

    EngineEventPO getEngineEventPOByrRouteId(@Param("linkId") Integer linkId);

    List<Device> findDevicesByIds(@Param("devIds") List<Integer> devIds);

    List<EngineRoute> findEngineRouteByLinkIds(@Param("routeIds") List<Integer> routeIds);

    List<EngineRoute> findEngineRouteBySpacialId(@Param("spacialId") Integer spacialId);

    Integer getDialConfigMaxDialIntervalByIds(@Param("bizDataIds") List<Integer> bizDataIds);

    Integer getDialConfigMaxDialIntervalByDialConfigIds(@Param("taskIds") List<Integer> taskIds);

    SnmpLinkCompletionData getSnmpLinkCompletionDataById(@Param("routeId") Integer routeId);

    Integer getSpacialDialConfigIdBySpecialId(@Param("specialId") Integer specialId);

    SpecialData findSpacialData(@Param("specialId") Integer specialId);

    SpecialRepeatDialInterval getRepeatDialInterval(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    Integer getRepeatDialIntervalToRping(@Param("bizDataIds") List<Integer> bizDataIds);

    SpecialRepeatDialInterval getFlowDialIntervalByDevId(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(@Param("routeId") Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(@Param("linkIdAll") List<Integer> linkIdAll);

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(@Param("routeId") Integer routeId);


    LogEventRoute getLogEventRouteByEngineRouteId(@Param("engineRouteId")Integer engineRouteId);

    List<Device> finAllDeviceByOrgIds(@Param("orgIds")List<Integer> orgIds,@Param("ips")List<String> ips);

    List<Device> finAllDeviceByDevIds(@Param("devIds")List<Integer> devIds,@Param("ips")List<String> ips);

    Link getLinkByTaskDestIp(@Param("destIp")String destIp, @Param("sourceIp")String sourceIp,@Param("configType") Integer configType);

    SysGether getGetherBySourceIp(@Param("sourceIp") String sourceIp);

    SysDialConfig getTaskByDestIp(@Param("sourceIp") String sourceIp, @Param("destIp") String destIp, @Param("configType") Integer configType);

    String getPathDedicatedLineMatchRules();



    String getLoseDeEventIp(@Param("linkId") Integer sysLinkId);

    String getDegradationIp(@Param("linkId") Integer sysLinkId);

    LogBrokenEvent getDegradationEvent(Integer sysLinkId);

    LogBrokenEvent getLoseDeEvent(Integer sysLinkId);
}
