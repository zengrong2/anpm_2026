package com.wdkj.plugs.alarm.degradation.path.dao.mysql;

import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineEventPO;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.VDataPointInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by liupan ON 2021/4/1
 */
@Mapper
public interface ITrendAnalysisDataDao {

    /*@Deprecated
    Long getDataPointCount(TrendRequestQuery trendRequestQuery);

    @Deprecated
    List<VDataPointInfo> getDataPoints(TrendRequestQuery trendRequestQuery);*/

    List<Map<String, String>> getIpNamePort();

    List<Map<String, String>> getNodesName();

    @Deprecated
    Link getLinkById(@Param("linkId") Integer linkId);

    @Deprecated
    LogBrokenEvent getBroken(@Param("linkId") Integer linkId);

    List<SpecialData> getSpecialDataListByZip(@Param("zip") String zip);

    List<SpecialData> getSpecialDataListByAip(@Param("zip") String zip);


    String getLoseDeEventIp(@Param("linkId") Integer sysLinkId);

    String getDegradationIp(@Param("linkId") Integer sysLinkId);

    @Deprecated
    LinkInfo getLinkInfoByIds(@Param("linkIds") List<Integer> linkIdList);

    SnmpTask getSnmpTask(@Param("repeatId") Integer bizDataId, @Param("rateType") Integer rateType);

    String getDeviceName(@Param("sourceIp") String sourceIp, @Param("ip") String ip, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getDeviceName2(@Param("ip") String ip, @Param("getherCode") String getherCode, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getInterfaceName(@Param("ip") String ip, @Param("getherCode") String getherCode, @Param("orgIds") List<Integer> orgIds);


    String getDestName(@Param("ip") String ip, @Param("linkId") Integer linkId, @Param("orgIds") List<Integer> orgIds);

    Map<String, String> getDevInfo(@Param("nodeIp") String nodeIp, @Param("devIp") String devIp, @Param("orgId") Integer orgId);

    Map<String, String> getDevInfo2(@Param("nodeIp") String nodeIp, @Param("devIps") List<String> devIps, @Param("orgIds") List<Integer> orgIds);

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
    SpecialRepeatDialInterval getFlowDialIntervalByDevId(@Param("bizDataIds") List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(@Param("routeId") Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(@Param("linkIdAll") List<Integer> linkIdAll);

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(@Param("routeId") Integer routeId);

    SpecialMatchFlow querySpecialMatchFlow(@Param("specialId") Integer specialId);
}
