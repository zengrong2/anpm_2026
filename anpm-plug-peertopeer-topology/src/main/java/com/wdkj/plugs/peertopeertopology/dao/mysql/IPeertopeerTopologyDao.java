package com.wdkj.plugs.peertopeertopology.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.MessageQuery;
import com.wdkj.plugs.model.bo.PeertopeerTaskQuery;
import com.wdkj.plugs.model.bo.PeertopeerTopologyQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

/**
 * Description:
 * Created by zengrong ON 2023/06/15.
 */
@Mapper
public interface IPeertopeerTopologyDao {


    List<PeertopeerTopologyVo> getPageList(@Param("peertopeerTopologyQuery")PeertopeerTopologyQuery peertopeerTopologyQuery);

    List<NewPeertopeerTopologyVo> getNewPageList(@Param("peertopeerTopologyQuery")PeertopeerTopologyQuery peertopeerTopologyQuery, List<Integer> filterTaskIds);

    List<VSysDialConfigVo> findVSysDialConfigVosByTaskIds(@Param("taskIds")List<Integer> taskIds);

    List<Link> findEngineRouteByTaskIds(@Param("taskIds")List<Integer> allTaskIds);

    Org getOrgById(@Param("orgId") Integer orgId);

    SysGether getSysGetherById(@Param("probeId")String probeId);

    List<VSysDialConfigVo> getSysDialConfigVoCountByIds(@Param("taskIds")List<Integer> taskIds);

    void insert(PeertopeerTopology peertopeerTopology);

    void deleteByIds(@Param("ids")List<Integer> ids);

    void deletePeerToPeerTopologySubtaskByPeertopeerTopologyId(@Param("peertopeerTopologyId")Integer peertopeerTopologyId);

    void deletePeerToPeerTopologySubtaskByPeertopeerTopologyIds(@Param("peertopeerTopologyIds")List<Integer> peertopeerTopologyIds);

    void update(PeertopeerTopology peertopeerTopology);

    void newUpdate(NewPeertopeerTopology peertopeerTopology);

    List<PeertopeerTopologyVo> findPeertopeerTopologyVoByIds(@Param("ids")List<Integer> ids);

    List<NewPeertopeerTopologyVo> findNewPeertopeerTopologyVoByIds(@Param("ids")List<Integer> ids);

    PeertopeerTopologyVo getPeertopeerTopologyVoById(@Param("id")Integer id);

    Link getLinkById(@Param("routeId")Integer routeId);

    LogBrokenEvent getBroken(@Param("routeId")Integer routeId);

    String getDegradationIp(@Param("routeId")Integer routeId);

    String getLoseDeEventIp(@Param("routeId")Integer routeId);

    PeertopeerTopologyVo getPeertopeerTopologyByStartTaskIdAndEndTaskId(@Param("id")Integer id, @Param("startTaskId")Integer startTaskId, @Param("endTaskId")Integer endTaskId);

    List<SpecialData> getSpecialDataListByZip(String zip);

    List<SpecialData> getSpecialDataListByAip(String zip);

    LogEventRoute getRouteEventLog(Integer logTracertId);

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(Integer routeId);

    List<Device> findDevicesByIds(List<Integer> devIds);

    List<PeertopeerSysDialConfigVo> findSysDialConfigVoByOrgIdsAndProbeId(@Param("orgIds")List<Integer> orgIds, @Param("probeId")Integer probeId);

    PageList<PeertopeerTaskVo> findSysDialConfigVoByOrgIdsAndProbeIdPage(@Param("query") PeertopeerTaskQuery query,@Param("groupIds") String[] groupIds,PageBounds pageBounds);

    Long findSysDialConfigVoByOrgIdsAndProbeIdTotalNum(@Param("query") PeertopeerTaskQuery query);

    List<LogBrokenEvent> findBrokenByRouteIds(@Param("routeIds")List<Integer> routeIds);

    List<LogBrokenEvent> findDegradationIpByRouteIds(@Param("routeIds")List<Integer> routeIds);

    List<LogBrokenEvent> findLoseDeEventIpByRouteIds(@Param("routeIds")List<Integer> routeIds);

    List<LogEventRoute> findRouteEventLogByLogTracertIds(@Param("logTracertIds")List<Integer> logTracertIds);

    List<SpecialData> getSpecialData(@Param("orgIds") List<Integer> orgIds);

    void newInsert(NewPeertopeerTopology peertopeerTopology);

    void batchInsertPeerToPeerTopologySubtask(@Param("peerToPeerTopologySubtasks")List<PeerToPeerTopologySubtask> peerToPeerTopologySubtasks);

    NewPeertopeerTopologyVo getNewPeertopeerTopologyVoById(Integer id);

    List<PeerToPeerTopologySubtaskVo> findPeerToPeerTopologySubtaskIdsByPeertopeerTopologyIds(@Param("peertopeerTopologyIds")List<Integer> peertopeerTopologyIds);

    List<VSysGetherVo> findSysGetherListByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<PeerToPeerTopologySubtaskVo> findPeerToPeerTopologySubtaskVoByPeerToPeerTopologyId(@Param("peertopeerTopologyId")Integer peertopeerTopologyId);

    NewPeertopeerTopologyVo getUpdateRouteTopology(Integer id);

    List<EngineRouteTaskLinkNumPo> getEngineRouteCount(@Param("taskIds") List<Integer> taskIds);

    List<EngineRouteTaskLinkNumPo> getEngineRouteCountByTaskIds(@Param("taskIds") List<Integer> taskIds);

    List<NodeIpDeviceName> queryDialTaskDestName(List<Integer> orgIds, List<String> ipList, List<String> getherCode);

    List<NodeIpDeviceName> queryInterfaceManager(List<Integer> orgIds, List<String> ipList, List<String> getherCodes);

    List<NodeIpDeviceName> queryDevicePort(List<String> ipList, List<Integer> getherId);

    List<Integer> queryProbeIds(List<Integer> routeIdList);

    List<String> queryProbeCodes(List<Integer> routeIdList);

    List<ProbeAndTask> queryProbeCodesByTask(List<Integer> routeIdList);

    List<Device> finAllDeviceByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<Device> finAllDeviceByDevIds(@Param("devIds")List<Integer> devIds);

    List<Group> queryGroups();
}
