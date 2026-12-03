package com.wdkj.plugs.rppath.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpQuery;
import com.wdkj.plugs.model.po.EngineRoute;
import com.wdkj.plugs.model.po.SnmpDevPortBandwidth;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.VRateUnit;
import com.wdkj.plugs.model.vo.VSnmpIpPairVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * description: snmp监测类
 * author: liupan
 * date: 2021-03-25 12:55
 **/
@Mapper
@Component
public interface IRpPathDao {

	List<String> getDevIpList(@Param("factory") Integer factory,@Param("orgId") Integer orgId, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

	List<VSnmpIpPairVo> getIpList(@Param("snmpQuery") SnmpQuery snmpQuery, PageBounds pageBounds);

	List<VSnmpIpPairVo> getIpList2(@Param("snmpQuery") SnmpQuery snmpQuery, PageBounds pageBounds);

    List<VSnmpIpPairVo> getIpByRpingIdsList2(@Param("snmpQuery")  SnmpQuery snmpQueryTemp, PageBounds pageBounds);

    String getOrgNameById(@Param("orgId") Integer orgId);

    Integer getDialInterval(@Param("routeId") Integer routeId);

    Integer getActiveDial(@Param("routeId") Integer routeId);

    List<VSnmpIpPairVo> getSnmpLinkId(@Param("list") PageList<VSnmpIpPairVo> ipVoList);

    List<VSnmpIpPairVo> getSnmpLinkId2(@Param("routeId") Integer routeId);

    List<VRateUnit> getSnmpTaskRateList(@Param("devIds") List<Integer> devIds);

    VSnmpIpPairVo getRepeatInfoByLinkId(@Param("linkId") Integer linkId);

    VSnmpIpPairVo getRepeatInfoById(@Param("id") Integer id);


    Map<String, Object> getSysLinkById(@Param("linkId")Integer linkId);

    EngineRoute getEngineRouteById(@Param("id")Integer id);

	RateVo queryRate(Integer routeId);

	RateVo queryRate2(Integer portId,Integer rateType);

    List<Map<Integer, String>> getDevIdsByGroupId();

    List<DevPort> getSnmpDevPort(@Param("devIds")List<Integer> devIds);


    DevPort getSnmpDevPortByPortId(@Param("portId")Integer portId);

    SnmpRepeat getSnmpRepeatByLinkId(@Param("linkId") Integer linkId);

    SnmpRepeat getSnmpRepeatById(@Param("id") Integer id);

    SnmpDevPortBandwidth querySnmpDevPortBandwidth(@Param("id") Integer queryInterfaceId);

    List<SnmpRepeatMatchFlowPO> queryMatchFlowBySnmpRepeatIds(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

    List<Map<String, String>> getDevPortInfo(@Param("devIds") List<Integer> devIds);

    List<Map<String, Object>> queryDialIntervalRpingIds(@Param("rpingIds") List<Integer> rpingIds);

    Integer queryRepingIdBySnmpRepeatId(@Param("snmpId") Long id);
}
