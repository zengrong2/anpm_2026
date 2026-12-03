package com.wdkj.plugs.phystopo.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.PathTopologyCoordinate;
import com.wdkj.plugs.model.po.PhysTopology;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.model.po.TopoDefUser;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceQuery;
import com.wdkj.plugs.model.vo.VLLDPVo;
import com.wdkj.plugs.model.vo.topo.PhyTopoCoordinate;

import java.util.List;
import java.util.Map;

/**
 * @ClassName IPhysTopoService
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/5/18 15:11
 */
public interface IPhysTopoService {

	void savePhysTopologyCoordinate(List<PathTopologyCoordinate> pathTopologyCoordinates,Integer userId);

	List<PhysTopology> getPhysTopoList(List<Integer> orgIds, Integer creatorId);

    PhysTopology getPhysTopoById(Integer topoId);

    List<VLLDPVo> getLLDPLinksById(Integer topoId);

    PageList<Map<String, String>> snmptaskListPage(String devName, String devIP,String topoId,List<Integer> orgIds,Integer creatorId,Integer pageNo,Integer pageSize);

    List<Map<String, String>> snmptaskList(String devName, String devIP,String topoId,List<Integer> orgIds,Integer creatorId);

    PageList<Device> snmptaskListTemp(DeviceQuery query,List<Integer> orgIds,Integer creatorId);

    Integer saveOrUpdate(PhysTopology topology) throws Exception;

    void saveChildren(PhysTopology topology, List<Integer> childrenId) throws Exception;

    void delPhyCoo(PhysTopology topology,Integer userId);

    int delChildren(PhysTopology topology, List<Integer> childrenId);

    void delTaskById(String ids);

    void updateCoo(List<PhyTopoCoordinate> phyTopoCoordinate, List<Integer> orgIds);

    Result<?> addTopoDev(String ids, String topoId, Boolean isadd, User user, List<Integer> orgIds, Integer creatorId);

    List<Map<String, String>> snmptaskDelList(String devName, String devIP, String topoId);

    PageList<Map<String, String>> snmptaskDelListPage(String devName, String devIP, String topoId, Integer pageNo, Integer pageSize);

    PageList<Device> snmptaskDelListPageTemp(DeviceQuery query);

    PageList<PhysTopology> getPhysTopoListPage(List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize);

    void updateTopoDefault(Integer id, Integer userId,Integer type);

    TopoDefUser getDefTopo(Integer id, Integer type);

    List<SnmpDevInfo> getDevByTopoId(Integer id);

    List<SnmpDevInfo> queryDevByTopoId(List<Integer> physTopoIds);

    PhysTopology getPhysTopo(Integer id, String name,User user);

    List<PhysTopology> getPhysTopoByName(String topologyName,Integer orgId);

    List<PhysTopology> getPhysTopoChildById(Integer id, String topologyName,List<Integer> orgIds, Integer creatorId);

    PageList<PhysTopology> getPhysTopoChildByIdPage(Integer id, String topologyName,List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize);

    List<PhysTopology> getPhysTopoChild(Integer id, List<Integer> childrenId, String name);

    PageList<PhysTopology> getPhysTopoChildPage(Integer id, List<Integer> childrenId, String name, Integer pageNo, Integer pageSize);

    Integer getPhysTopoByIds(String[] idss);

    int getDeviceCountByTopoId(Integer id);

    String queryPhysTopoList(Integer topologyId, String childrenLink);
}
