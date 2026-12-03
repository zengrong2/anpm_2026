package com.wdkj.plugs.pathtopo.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.PathTopologyCoordinateQuery;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineEventPO;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.LinkRoutePath;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.topo.VPathTopoTaskVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * @ClassName IPathTopoDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:34
 */
@Mapper
@Component
public interface IPathTopoDao {

    PageList<VPathTopologyVo> getPathTopoList(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, PageBounds pageBounds);

    List<PeerToPeerTopologySubtaskVo> findPeerToPeerTopologySubtaskVoByPeerToPeerTopologyId(@Param("peertopeerTopologyId")Integer peertopeerTopologyId);

    void deletePathTopo(@Param("topologyIds") List<Integer> topologyIds);

    void addPathTopo(PathTopology pathTopology);

    void updatePathTopo(PathTopology pathTopology);

    PageList<VPathTopoTaskVo> getFilterTopoTaskList(@Param("filterTaskIds") List<Integer> filterTaskIds, @Param("groupIds") List<Integer> groupIds, @Param("topologyId")Integer topologyId, @Param("filterFlag") Integer filterFlag, @Param("keywords") String keywords, PageBounds pageBounds);

    PageList<VPathTopoTaskVo> getTaskFilterTopoTaskList(@Param("filterTaskIds") List<Integer> filterTaskIds, @Param("groupIds") List<Integer> groupIds, @Param("topologyId")Integer topologyId, @Param("filterFlag") Integer filterFlag, @Param("keywords") String keywords, @Param("orgIds")List<Integer> orgId,@Param("configType")Integer configType,PageBounds pageBounds);

    void updateFilterTask(@Param("topologyId")Integer topologyId, @Param("ids")String ids);

    List<Map<String, Object>> getPathTopoPulldown(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    VPathTopologyVo getPathTopoById(@Param("id") Integer id);

    VPathTopologyVo getTopoId(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("topologyId") Integer topologyId);


    int updateLayoutModel(@Param("topologyId") Integer topologyId, @Param("layoutModel")String layoutModel);

    int updateConfigShowField(@Param("topologyId") Integer topologyId, @Param("configShowField")String configShowField);

    List<LinkRoutePath> getLinkRoutePath(@Param("orgIds") List<Integer> orgIds,
                                         @Param("creatorId") Integer creatorId,
                                         @Param("topologyId") Integer topologyId,
                                         @Param("filterTaskId")  String filterTaskId);

    List<LinkRoutePath> getTaskLinkRoutePath(@Param("orgIds") List<Integer> orgIds,
                                             @Param("creatorId") Integer creatorId,
                                             @Param("topologyId")Integer topologyId ,
                                             @Param("filterTaskId") String filterTaskId);

    List<String> findPeerVPathTopologyVoTask(@Param("orgIds") List<Integer> orgIds,  @Param("creatorId") Integer creatorId, @Param("filterTaskId") String filterTaskId);

    Integer getPropTaskCount(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, @Param("topologyId")Integer topologyId);

    Integer queryPropTaskCount(@Param("filterTaskIds") List<Integer> filterTaskIds, @Param("groupIds") List<Integer> groupIds, @Param("topologyId")Integer topologyId);

    Integer queryTaskPropTaskCount(@Param("filterTaskIds") List<Integer> filterTaskIds, @Param("groupIds") List<Integer> groupIds, @Param("topologyId")Integer topologyId);

    List<VFaultIpVo> getFaultIpList(@Param("orgIds") List<Integer> orgIds,@Param("ipCollect") List<String> ipCollect);

    @Deprecated
    List<VFaultIpVo> getFaultIpListByIp(@Param("orgIds") List<Integer> orgIds,@Param("ip") Long ip);

    List<VFaultIpVo> getFaultIpList(@Param("orgIds") List<Integer> orgIds);

    void updateTopoDefault(@Param("id") Integer id);

    void updateTopoDefaultByUserId(@Param("userId") Integer userId);

    Integer getPathTopoDefalut(@Param("creatorId") Integer creatorId);

    Integer getgroupByid(@Param("groupId")Integer groupId);

    PathTopology getPathTopoByName(@Param("topologyName") String topologyName);

    List<PathTopology> findPathTopoByNames(@Param("topologyName") String topologyName);

    Integer findDefByuserId(@Param("userId")Integer userId,@Param("type") Integer type);

    void updateDef(@Param("topoid")Integer topoid, @Param("userId")Integer userId,@Param("type") Integer type,@Param("date") Date date);
    void saveDef(@Param("topoid")Integer topoid, @Param("userId")Integer userId,@Param("type") Integer type,@Param("date") Date date);

    TopoDefUser getDefTopo(@Param("userId")Integer userId, @Param("topoType")Integer topoType);

    Integer getPathTopoByIds(@Param("ids")String[] ids);

    List<VPathTopoInterfaceVo> getInterfaceDeviceName(@Param("probeCode")String probeCode,@Param("orgIds") List<Integer> orgIds);

    String getDestName(@Param("ip") String ip, @Param("groupId") Integer groupId, @Param("orgIds") List<Integer> orgIds);

    List<TopoNameIp> getDestNameList(@Param("groupId") Integer groupId, @Param("orgIds") List<Integer> orgIds,@Param("getherCode") String getherCode);

    List<TopoNameIp> getDeviceNameList(@Param("gentherId") String gentherId,@Param("orgIds") List<Integer> orgIds);

    List<TopoNameIp> getDeviceNameListTwo(@Param("gentherId") String gentherId,@Param("orgIds") List<Integer> orgIds);

    String getDeviceName(@Param("ip") String ip,@Param("orgIds") List<Integer> orgIds);

    void detetePathTopoInDashboard(@Param("topologyIds") List<Integer> topoIds);

    int delPathCoo(@Param("topoIds") List<Integer> topoIds);

    LogBrokenEvent getBroken(@Param("linkId")Integer linkId);

    LogEventRoute getRouteEventLog(@Param("logTracertId")Integer logTracertId);

    List<VPathTopoTaskVO> queryFilterTopoTasks(@Param("filterTaskIds") List<Integer> filterTaskIds, @Param("groupIds") List<Integer> groupIds, @Param("topologyId")Integer topologyId);

    List<VPathTopoTaskVO> queryTaskFilterTopoTasks(@Param("filterTaskIds") List<Integer> filterTaskIds, @Param("groupIds") List<Integer> groupIds, @Param("topologyId")Integer topologyId);

    @Deprecated
    Integer queryLastEngineRouteId(@Param("taskId")Integer taskId);

    EngineRoute queryEngineRouteById(@Param("routeId")Integer routeId);

    EngineEventPO getEngineEventPOByrRouteId(@Param("linkId")Integer linkId);

    LogBrokenEvent getInterrupt(@Param("linkId") Integer linkId);

    List<Device> findDevicesByIds(@Param("devIds")List<Integer> devIds);

    List<SnmpLinkCompletionData> getSnmpLinkCompletionDataById(@Param("routeIds")List<Integer> routeIds);

    /*List<RouteParaQuery> getALlPathLinkPara(@Param("routeIds") List<Integer> routeIds);*/

    @Deprecated
    List<RouteParaQuery> getALlPathLinkPara(@Param("routeIds") List<Integer> routeIds,@Param("startTime")String startTime,@Param("endTime")String endTime);

    /* 拓扑图 二层节点的查询 */

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(@Param("routeIdAll") List<Integer> routeIdAll);

    List<String> getSpecialLines(@Param("orgIds")List<Integer> orgIds);

    List<SpecialData> getSpecialDataList(@Param("orgIds")List<Integer> orgIds);

    void setFaultPathTopo(@Param("id")Integer id, @Param("faultFlag")Integer faultFlag);

    List<Map<String, Object>> findGroupInfosByTaskIds(@Param("ids")List<Integer> ids);

    List<VPathTopologyVo> findGroupVPathTopologyVoTaskCount(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("ids")List<Integer> ids);

    List<VPathTopologyVo> findTaskVPathTopologyVoTaskCount(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("ids")List<Integer> ids);

    List<VPathTopologyVo> findPeerVPathTopologyVoTaskCount(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("ids")List<Integer> ids);

    PageList<PathTopoData> findGroupVPathTopologyVoTask(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("topoId")Integer topoId, @Param("targetIp")String targetIp, @Param("sourceIp")String sourceIp, @Param("preIp")String preIp,@Param("linkIds")List<Integer> linkIds, PageBounds pageBounds);

    PageList<PathTopoData> findTaskVPathTopologyVoTask(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,@Param("topoId")Integer topoId, @Param("targetIp")String targetIp, @Param("sourceIp")String sourceIp,@Param("preIp")String preIp,@Param("linkIds")List<Integer> linkIds, PageBounds pageBounds);

    List<EngineRouteTaskLinkNumPo> getEngineRouteCount(@Param("taskIds")List<Integer> taskIds);

    PathTopologyCoordinate queryPathTopologyCoordinate(@Param("query")PathTopologyCoordinateQuery query);

    PathTopologyCoordinate queryPhysTopologyCoordinateByTopoIdAndUserId(@Param("query")PathTopologyCoordinateQuery query);

    List<PathTopologyCoordinate> queryPathTopologyCoordinates(@Param("query") PathTopologyCoordinateQuery query,@Param("pathTopoCoorType")Integer pathTopoCoorType);

    int insertPathTopologyCoordinate(@Param("pathTopologyCoordinates")PathTopologyCoordinate pathTopologyCoordinates);

    int updatePathTopologyCoordinateById(@Param("pathTopologyCoordinates") List<PathTopologyCoordinate> pathTopologyCoordinates);

    int insertNodeCoordinates(@Param("nodeCoordinates") List<PathTopologyCoordinate> nodeCoordinates);

    int deleteNodeCoordinates(@Param("pathTopologyCoordinate") PathTopologyCoordinate pathTopologyCoordinate);

    int exsitRouteChange(@Param("routePathList") List<LinkRoutePath> routePathList, @Param("time") Long ct);

    List<Integer> exsitRouteChangeNewRouteId(@Param("time") Long ct);

    BackgroundImage getDefaultBackgroundImage();

    Map<String, Integer> getDefaultLayoutModel();

    List<Device> finAllDeviceByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<Device> finAllDeviceByDevIds(@Param("orgIds")List<Integer> orgIds);

    void updatePathTopoDirection(@Param("topologyId")Integer topologyId, @Param("directionVerticalTransverse")Integer directionVerticalTransverse);

    void saveTopoHeadEndShowNodeNum(TopoHeadEndShowNodeNum topoHeadEndShowNodeNum);

    List<SysDataTable> findSysDataTableByKey(@Param("key")String key);

    TopoHeadEndShowNodeNum getTopoHeadEndShowNodeNumById(@Param("id")Integer id);

    void updateTopoDirectionVerticalTransverse(TopoDirectionVerticalTransverse topoDirectionVerticalTransverse);

    void updateTopoFiberOrRoutine(TopoFiberOrRoutineModel topoFiberOrRoutineModel);

    TopoFiberOrRoutineModel getTopoFiberOrRoutineById(Integer id);

    void detetePathTopoInDefaultUser(@Param("topologyIds") List<Integer> topoIds);

    List<DevPort> querySnmpDevPortById(@Param("postIds")List<Integer> postIds);

    List<DevPort> querySnmpDevPortAll(@Param("id") Integer id);

    List<DevPort> querySnmpDevPortAndGetherCodeAll(@Param("getherCodes")List<String> getherCodes);

	List<PathTopoAlarm> getAlarmList(List<Integer> taskIdList);


    List<String> queryProbeState();

    String getPathTopoDelayLossFlowMinute();

    List<PathTopologyCoordinate> queryPathTopologyCoordinateList(@Param("topoIds")List<Integer> pathTopologyIds,@Param("userId") Integer userId, @Param("pathTopoCoorType") Integer pathTopoCoorType);

    void batchInsertPhysTopologyCoordinate(@Param("lists") List<PathTopologyCoordinate> insertNodeCoos);

    List<DashboardComponent> findDashboardComponentByContainTopoIds(@Param("topoIds")List<Integer> topoIds);

    void batchUpdateDashboardComponentUpdateTopoIds(@Param("records")List<DashboardComponentUpdateTopoId> records);

    String getPathDedicatedLineMatchRules();

    List<Integer> findAllOrgIds();
}
