package com.wdkj.plugs.phystopo.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.PathTopologyCoordinateQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceQuery;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.vo.VNodesVo;
import com.wdkj.plugs.model.vo.topo.PhysTopoTask;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;


@Mapper
@Component
public interface IPhysTopoDao {
    PageList<PhysTopology> getPhysTopoListPage(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, PageBounds pageBounds);

    PhysTopology getPhysTopoById(@Param("topoId") Integer topoId);

    List<PhysTopoLLDPLink> getLLDPLinksById(@Param("topoId") Integer topoId);

    String getPortNameById(@Param("portId") String portId);

    List<Map<String, String>> getTopoLink();

    List<Map<String, String>> getTaskRel();

    List<Map<String, String>> snmptaskList(@Param("devName") String devName, @Param("devIP") String devIP, @Param("topoId") String topoId,@Param("orgIds") List<Integer> orgIds, @Param("creatorId")Integer creatorId);


    PageList<Device> snmptaskListTemp(@Param("query") DeviceQuery query,@Param("orgIds") List<Integer> orgIds,@Param("groupIds") String[] groupIds,PageBounds pageBounds);

    PageList<Map<String, String>> snmptaskListPage(@Param("devName") String devName, @Param("devIP") String devIP, @Param("topoId") String topoId,@Param("orgIds") List<Integer> orgIds, @Param("creatorId")Integer creatorId,PageBounds pageBounds);


    List<PhysTopologyNode> snmptaskByIp(@Param("devName") String devName, @Param("devId") Integer devId, @Param("topoIds") List<Integer> topoIds,@Param("orgIds") List<Integer> orgIds);

    List<Integer> devInfoById(@Param("id") Integer id);

    List<PhysTopologyNode> snmptaskByIp1(@Param("devId") Integer devId, @Param("topoId") Integer topoId, @Param("orgIds") List<Integer> orgIds);

    List<Map<String, Object>> snmptaskIp(@Param("devName") String devName, @Param("devIP") String devIP, @Param("topoId") Integer topoId, @Param("orgIds") List<Integer> orgIds);

    List<Map<String, Object>> snmptaskIp1(@Param("topoId") Integer topoId , @Param("devId") Integer devId, @Param("orgIds") List<Integer> orgIds);

    List<Map<String, Object>> snmptaskIp1BatchTask(@Param("topoId") Integer topoId);

    List<Map<String, Object>> snmptaskIp1BatchLink(@Param("orgIds") List<Integer> orgIds);

    void update(@Param("topo") PhysTopology topology);

    Integer save(@Param("topo") PhysTopology topology);

    Integer saveChildren(@Param("topo")PhysTopology topology, @Param("childrenId") List<Integer> childrenId);

    Integer delChildren(@Param("topo")PhysTopology topology, @Param("childrenId") List<Integer> childrenId);

    Integer delAllChildren(@Param("ids") List<Integer> ids);

    void delTaskById(@Param("ids") List<Integer> ids);

    void addTopoDev(@Param("list") List<PhysTopoOrTask> list);

    void delTopoDev(@Param("list") List<PhysTopoOrTask> list);

    List<Map<String, String>> snmptaskDelList(@Param("devName") String devName, @Param("devIP") String devIP, @Param("topoId") String topoId);

    PageList<Map<String, String>> snmptaskDelListPage(@Param("devName") String devName, @Param("devIP") String devIP, @Param("topoId") String topoId,PageBounds pageBounds);

    PageList<Device> snmptaskDelListPageTemp(@Param("query") DeviceQuery query, PageBounds pageBounds, @Param("groupIds") String[] groupIds);

    List<PhysTopology> getPhysTopoList(@Param("orgIds") List<Integer> orgIds, @Param("creatorId")Integer creatorId);

    void updateTopoDefaultByUserId(@Param("userId") Integer userId);

    void updateTopoDefault(@Param("id") Integer id);

    List<SnmpDevInfo> getDevByTopoId(@Param("topoId")String topoId);

    List<SnmpDevInfo> getDevByIds(@Param("tasks")String[] tasks);

    TopoDefUser getDefTopo(@Param("userId")Integer userId, @Param("topoType")Integer topoType);

    String getInfoByName(@Param("name")String name, @Param("orgIds") List<Integer> orgId);

    PhysTopology getPhysTopo(@Param("topologyName")String topologyName,@Param("orgId") Integer orgId);

    void delTaskInDashboard(@Param("ids") List<Integer> ids);

    List<PhysTopology> getPhysTopoByName(@Param("topologyName")String topologyName,@Param("orgId")Integer orgId);

    List<PhysTopology> getPhysTopoChildById(@Param("topoId") Integer topoId, @Param("topologyName") String topologyName,@Param("orgIds") List<Integer> orgId, @Param("creatorId")Integer creatorId);

    PageList<PhysTopology> getPhysTopoChildByIdPage(@Param("topoId") Integer topoId, @Param("topologyName") String topologyName,@Param("orgIds") List<Integer> orgId, @Param("creatorId")Integer creatorId, @Param("topologyIds")List<Integer> topologyIds,PageBounds pageBounds);

    List<Map<String,Integer>> getPhyChildRel();

    List<PhysTopology> getPhysTopoChild(@Param("id")Integer id, @Param("childrenId")List<Integer> childrenId, @Param("topologyName")String topologyName);

    PageList<PhysTopology> getPhysTopoChildPage(@Param("id")Integer id, @Param("childrenId")List<Integer> childrenId, @Param("topologyName")String topologyName,PageBounds pageBounds);

    List<PhysTopology> getPhysTopoChildByTopoId(Integer id,Integer fatherId);

    List<PhysTopoTask> getPhysTopoTask();



    List<VNodesVo> getPhysTopoNode(@Param("topoIds") List<Integer> topoIds, @Param("orgIds") List<Integer> orgId);

    PhysTopology getPhysTopoFatherByTopoId( @Param("topologyId")Integer runDownTopoId);

    Integer getPhysTopoByIds(@Param("idss")String[] idss);

    List<SysDataTable> findSysDataTableByKey(@Param("key")String key);

    int getDeviceCountByTopoId(@Param("topoId")Integer id);

	PathTopologyCoordinate queryPhysTopologyCoordinate(@Param("topoId") Integer topoId ,@Param("userId") Integer userId,@Param("nodeId")String nodeId,@Param("pathTopoCoorType")Integer pathTopoCoorType);

    PathTopologyCoordinate queryPhysTopologyCoordinateByTopoIdAndUserId(@Param("topoId") Integer topoId ,@Param("userId") Integer userId,@Param("pathTopoCoorType")Integer pathTopoCoorType);


    void insertPhysTopologyCoordinate(@Param("pathTopologyCoordinate")PathTopologyCoordinate pathTopologyCoordinate);

    void updatePhysTopologyCoordinateById(List<PathTopologyCoordinate> pathTopologyCoordinates);

    PathTopologyCoordinate queryPhysTopologyCoordinateByTopoIdAndUserIdAndNodeId(@Param("topoId")Integer topoId, @Param("userId")Integer userId, @Param("nodeId")String nodeId,@Param("pathTopoCoorType")Integer pathTopoCoorType);

    void deletePhysicsTopoCoordinateByTopoIdAndUserIdAndNodeId(@Param("topoId")String topoId, @Param("userId")Integer id, @Param("nodeId")String nodeId,@Param("pathTopoCoorType")Integer pathTopoCoorType);

    List<DashboardComponent> findDashboardComponentByContainTopoIds(@Param("topoIds")List<Integer> topoIds);

    void batchUpdateDashboardComponentUpdateTopoIds(@Param("records")List<DashboardComponentUpdateTopoId> records);

    List<SnmpDevInfo> queryDevByTopoId(@Param("physTopoIds") List<Integer> physTopoIds);

    List<PathTopologyCoordinate> queryPhysTopologyCoordinateList(@Param("topoIds")List<Integer> pathTopologyIds,@Param("userId") Integer userId, @Param("pathTopoCoorType") Integer pathTopoCoorType);

    void batchInsertPhysTopologyCoordinate(@Param("lists") List<PathTopologyCoordinate> insertNodeCoos);

    String queryGetherCodeByGetherId(@Param("getherId") Integer getherId);

    List<SysGether> findAllGether();

    List<DeviceType> findAllDeviceType();

    List<DeviceFactory> findAllDeviceFactory();
}
