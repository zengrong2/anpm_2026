package com.wdkj.plugs.phystopo.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.PathTopologyCoordinateQuery;
import com.wdkj.plugs.model.bo.SnmpQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.topo.PhySetting;
import com.wdkj.plugs.model.vo.topo.PhyTopoCoordinate;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.List;
import java.util.Map;


@Mapper
@Component
public interface IPhysTopoLinksDao {
    List<PhysTopoLinks> findSnmpRepeatByIp(@Param("links") List<PhysTopoLinks> links);

    void delTopoCooByDevIds(@Param("devIds") HashSet<Integer> devIds);

    List<PhysTopoLinks> findSnmpLLDPByIp(@Param("links") List<PhysTopoLinks> links);

    Integer getTopoByName(@Param("name") String name, @Param("orgIds") List<Integer> orgIds);

    List<Map<String, Object>> findSnmpLLDP();

    List<PhysTopoLinks> getLLDPs(@Param("flag") String flag);

    List<PhysTopoLinks> getLLDPsAll();

    List<PhyTopoCoordinate> getPhyCooById(@Param("topId") String topId, @Param("topoId") Integer topoId);

    int setPhyCoo(@Param("pathTopologyCoordinates") List<PhyTopoCoordinate> pathTopologyCoordinates);

    int updateCoo(@Param("phyTopoCoordinates") List<PhyTopoCoordinate> phyTopoCoordinates);

    int delPhyCoo(@Param("topoIds") List<Integer> topoIds);

    int delPhyCooByChildren(@Param("nodeIds") List<String> nodeIds);

    int delDesPhyCoo(@Param("userId") Integer userId, @Param("topId") String topId, @Param("pathTopoCoorType") Integer pathTopoCoorType);

    List<Map<String, String>> getDevInfo();


//    void delTopoCooByDevIds(@Param("links") List<PhysTopoLinks> links);

    void save(@Param("repeats") List<PhysTopoLinks> repeats, @Param("orgId") Integer orgId, @Param("userId") Integer userId);

    void delByTopoId(@Param("topoId") String topoId);

    void delLLDP(@Param("delLinks") List<PhysTopoLinks> delLinks);

    List<VNodesVo> findTopoListByTopoId(@Param("topoId") Integer topoId, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    List<VNodesVo> findChildTopoListByTopoId(@Param("topoId") Integer topoId, @Param("childId") Integer childId, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    List<VNodesVo> findFatherTopoListByTopoId(@Param("topoId") Integer topoId, @Param("childId") Integer childId, @Param("orgIds") List<Integer> orgIds, @Param("devIds") List<Integer> devIds, @Param("creatorId") Integer creatorId);

    List<VNodesVo> findFatherTopoListByTopoId2(@Param("topoId") Integer topoId, @Param("childId") Integer childId, @Param("orgIds") List<Integer> orgIds, @Param("devIds") List<Integer> devIds, @Param("creatorId") Integer creatorId);

    List<VNodesVo> findFatherTopoListByTopoId3(@Param("topoId") Integer topoId, @Param("childId") Integer childId, @Param("orgIds") List<Integer> orgIds, @Param("devIds") List<Integer> devIds, @Param("creatorId") Integer creatorId);

    List<Integer> findFatherTopoListByTopoId1(@Param("topoId") Integer topoId, @Param("childId") Integer childId, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    List<VLinkRouteVo> findTopoLinksListByTopoId(@Param("topoIds") List<Integer> topoIds, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    PageList<PhysTopoLinks> getPhysTopoLinksPage(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,
                                                 @Param("devName") String devName, @Param("devIP") String devIP, PageBounds pageBounds);

    List<Map<String, Object>> finLinkBydevIpAndPeerIp(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    List<PhysTopoLinks> finLinkBydevIpOrPeerIp(@Param("devIp") String devIp);

    List<Map<String, Object>> findFaultAll(@Param("orgIds") List<Integer> orgIds);

    void delete(@Param("links") List<PhysTopoLinks> links);

    void update(@Param("link") PhysTopoLinks link);

    void deleteByids(@Param("ids") String[] ids);

    Integer getLinksByIP(@Param("obj2") String obj2, @Param("obj4") String obj4, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    String getLinksByPortId(@Param("devId") Integer devId, @Param("peerId") Integer peerId, @Param("devPortId") String devPortId, @Param("peerPortId") String peerPortId, @Param("orgId") String orgId);

    String getPortInfoById(@Param("portId") String portId);

    Integer getLinksByIPAndPort(@Param("obj2") String obj2, @Param("obj4") String obj4, @Param("devPortId") String devPortId, @Param("peerPortId") String peerPortId, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    String findLLDP(@Param("devId") Integer devId, @Param("devPort") String devPort, @Param("peerId") Integer peerId, @Param("peerPort") String peerPort);

    String getPortById(@Param("portId") String portId);

    List<VLinkRouteVo> getAllPorts();

    List<Map<String, Object>> getAllPortsByIds(@Param("portIdStr") String idStr);

    PhySetting getSetting(@Param("orgId") Integer orgId);

    int insertSetting(@Param("data") Integer data, @Param("orgId") Integer orgId);

    int updateSetting(@Param("data") Integer data, @Param("orgId") Integer orgId);

    void delTopoLinkNotRepeat();

    List<Integer> getSyslinkIdByIps(@Param("repeatId") String[] repeatId);

    List<Integer> getSyslinkIdByIp(@Param("repeatId") String[] repeatId);

    VFaultIpVo getFaultIpList(@Param("ip") String ip, @Param("linkid") String linkid, @Param("orgIds") List<Integer> orgIds);

    Integer getById(@Param("id") Long id);

    PhysTopoLinks getLinkById(@Param("id") Long id);

    String getDevIdBySnmp(@Param("routeId") Integer routeId);

    List<String> getDevIps(String devId);

    Map<String, Object> getSnmp(@Param("routeId") Integer routeId);

    List<Map<String, String>> getDevIdBySpeculate(@Param("routeId") Integer routeId);

    void replaceNodeListLoc(@Param("nodeList") List<PhysicTopoTask> nodeList);

    List<PhysicTopoTask> findTopoTaskBytopoId(@Param("topoId") String topoId, @Param("taskId") Integer taskId);

    void updateTopoTaskLoc(@Param("topoId") String topoId);

    Map<String, Integer> getLocalXY(@Param("topoId") Integer topoId);

    void updateTopoTask(@Param("topoId") Integer topoId, @Param("taskId") Integer taskId, @Param("locX") Integer locX, @Param("locY") Integer locY);

    Integer getPhysLinksByIds(@Param("idss") String[] idss);

    PhysTopoLinks getDataById(@Param("id") Long id);

    List<VLinkDataVo> getLinkData(@Param("linkId") Integer linkId);

    Map<String, String> getSnmpDataByRouteId(@Param("routeId") Integer routeId);

    Integer getWaring(@Param("routeId") Integer routeId, @Param("currentNodeIp") String currentNodeIp, @Param("nextNodeIp") String nextNodeIp);

    Integer getSnmpWaring(@Param("routeId") Integer routeId);


    List<Map<String, String>> queryDevPort(@Param("devId") Integer devId);

    List<String> findLinksPortIdByDevId(@Param("devId") String devId);

    List<String> findLinksPortIdByPeerId(@Param("devId") String devId);

    List<VSnmpIpPairVo> getIpList1(@Param("snmpQuery") SnmpQuery snmpQuery);

    List<VRateUnit> getSnmpTaskRateList1(@Param("list") PageList<VSnmpIpPairVo> ipVoList);

    List<VSnmpIpPairVo> getSnmpLinkId1(@Param("list") PageList<VSnmpIpPairVo> ipVoList);

    List<Snmp> getDelayLossTrend(Map<String, Object> param);

    List<SnmpFlow> getSnmpFlowTrend(Map<String, Object> param);

    EngineRoute getEngineRouteById(@Param("id") Integer id);

    List<Device> findDevicesByIds(@Param("devIds") List<Integer> devIds);

    List<Integer> queryDeviceOrg();

    BackgroundImage getDefaultBackgroundImage();

    List<SysDataTable> findSysDataTableByKey(@Param("key") String key);

    void detetePhyInDefaultUser(@Param("topologyIds") List<Integer> ids);

    List<PathTopologyCoordinate> queryPathTopologyCoordinates(@Param("query") PathTopologyCoordinateQuery query);

    void deletePathTopologyCoordinateByTopoIdAndUserId(@Param("pathTopologyId") Integer pathTopologyId, @Param("userId") Integer userId, @Param("pathTopoCoorType") Integer pathTopoCoorType);

    void updateDisableState(@Param("ids") List<Long> ids);

    void updateEnableState(@Param("ids") List<Long> ids);

    List<PhysTopoLinks> getLinkAll(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    List<SnmpPortRel> getLLDPAll();

    List<Integer> getDevPortIdAll();

    List<Map<String, String>> findPhysTopoLinkByLinkId(@Param("linkIds") String childrenLink);

    String queryDevPortChangeState(@Param("devPortIds") String devPortIds);

    String queryRouteAlarmState(@Param("routeIdStr") String routeIdStr, @Param("dataSource") Integer dataSource);

    List<Map<String, String>> queryRouteByLinkIds(@Param("linkIds") String childrenLink);

    List<Map<String, Object>> queryGetherRate();
}