package com.wdkj.plugs.phystopo.service.impl;

import cn.hutool.core.map.MapUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceQuery;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.vo.VLLDPVo;
import com.wdkj.plugs.model.vo.topo.PhyTopoCoordinate;
import com.wdkj.plugs.phystopo.dao.click.IClickPhysTopoDao;
import com.wdkj.plugs.phystopo.dao.mysql.IPhysTopoDao;
import com.wdkj.plugs.phystopo.dao.mysql.IPhysTopoLinksDao;
import com.wdkj.plugs.phystopo.service.IPhysTopoLinksService;
import com.wdkj.plugs.phystopo.service.IPhysTopoService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.STRING_INVALID;

/**
 * @ClassName PhysTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
public class PhysTopoServiceImpl implements IPhysTopoService {

    private static Logger logger = LoggerFactory.getLogger(PhysTopoServiceImpl.class);

    @Autowired
    private IPhysTopoDao physTopoDao;
    @Autowired
    private IPhysTopoLinksDao physTopolinksDao;
    @Autowired
    private IClickPhysTopoDao clickPhysTopoDao;
    @Lazy
    @Autowired
    private IPhysTopoLinksService physTopoLinksService;
    @Autowired
    private IPhysTopoLinksDao physTopoLinksDao;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private IOrgQueryService orgQueryService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Override
    public PageList<PhysTopology> getPhysTopoListPage(List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return physTopoDao.getPhysTopoListPage(orgIds, creatorId, pageBounds);
    }

    @Override
    public void updateTopoDefault(Integer id, Integer userId, Integer type) {


    }

    @Override
    public String queryPhysTopoList(Integer topologyId, String childrenLink) {
        if (StringUtils.isBlank(childrenLink)) {
            return "";
        }
        // 通过线路ID，查询接口
        List<Map<String, String>> dataMap = physTopolinksDao.findPhysTopoLinkByLinkId(childrenLink);
        if (CollectionUtils.isEmpty(dataMap)) {
            return "";
        }
        Set<Integer> devPortIds = new HashSet<>();
        dataMap.forEach(data -> {
            devPortIds.add(MapUtil.getInt(data, "devPortId", -1));
            devPortIds.add(MapUtil.getInt(data, "peerPortId", -1));
        });

        String devPortIdStr = StringUtils.join(devPortIds, ",");
        // 查询设备的状态是否改变
        String devPortState = physTopolinksDao.queryDevPortChangeState(devPortIdStr);
        if (StringUtils.isBlank(devPortState)) {
            devPortState = BaseConstant.STRING_INVALID;
        }
        String routeAlarm = queryRouteByLinkIds(childrenLink);
        return devPortState + routeAlarm;
    }

    private String queryRouteByLinkIds(String childrenLink) {

        // 查询线上的 路径 ID
        List<Map<String, String>> routeList = physTopolinksDao.queryRouteByLinkIds(childrenLink);
        if (!CollectionUtils.isEmpty(routeList)) {

            // 保证顺序，方面后面生成 md5 的值
            Map<Integer, Set<Integer>> routeDataMap = new TreeMap<>();
            routeList.forEach(data -> {
                Integer routeId = MapUtil.getInt(data, "routeId", -1);
                Integer routeType = MapUtil.getInt(data, "routeType", -1);
                if (routeType >= 0) {
                    routeDataMap.put(routeType, Sets.newHashSet());
                    routeDataMap.get(routeType).add(routeId);
                }
            });
            List<String> routeAlarms = new ArrayList<>(2);
            // 查询关联的路径是否发生的告警信息
            for (Map.Entry<Integer, Set<Integer>> entry : routeDataMap.entrySet()) {
                Integer dataSource = entry.getKey();
                Set<Integer> routeIds = entry.getValue();
                String routeAlarm = physTopolinksDao.queryRouteAlarmState(StringUtils.join(routeIds, ","), dataSource);
                if (StringUtils.isBlank(routeAlarm)) {
                    routeAlarm = BaseConstant.STRING_INVALID;
                }
                routeAlarms.add(routeAlarm);
            }
            return StringUtils.join(routeAlarms, ",");
        }
        // 无效的默认值
        return BaseConstant.STRING_INVALID;
    }

    /*@Override
    @Transactional(rollbackFor = Exception.class)
    public void savePhysTopologyCoordinate(List<PathTopologyCoordinate> pathTopologyCoordinates,Integer userId) {
        pathTopologyCoordinates.get(0).setPathTopoCoorType(null != pathTopologyCoordinates.get(0).getPathTopoCoorType()?pathTopologyCoordinates.get(0).getPathTopoCoorType():1);
        List<PathTopologyCoordinate> updateCoos = new ArrayList<>();
        Integer pathTopologyId = pathTopologyCoordinates.get(0).getPathTopologyId();
        Integer pathTopoCoorType = pathTopologyCoordinates.get(0).getPathTopoCoorType();
        // 缩放
        PathTopologyCoordinate dbPathTopologyCoordinate = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(pathTopologyId,userId,pathTopoCoorType);
        //整个构件图的缩放比例
        PathTopologyCoordinate  pathTopologyCoordinate= new PathTopologyCoordinate();
        BeanUtils.copyProperties(pathTopologyCoordinates.get(0), pathTopologyCoordinate);
        if (Objects.isNull(dbPathTopologyCoordinate)) {
            pathTopologyCoordinate.setCreateTime(new Date());
            pathTopologyCoordinate.setNodeId("0");
            physTopoDao.insertPhysTopologyCoordinate(pathTopologyCoordinate);
        } else {
            pathTopologyCoordinate.setNodeId("0");
            pathTopologyCoordinate.setId(dbPathTopologyCoordinate.getId());
            updateCoos.add(pathTopologyCoordinate);
            physTopoDao.updatePhysTopologyCoordinateById(updateCoos);
        }
        // 节点坐标
        //todo 这里前端只能一个节点一个节点传过来，以后再优化
        for (PathTopologyCoordinate nodePathTopologyCoordinate : pathTopologyCoordinates) {
            if (ObjectUtils.isEmpty(nodePathTopologyCoordinate.getPathTopologyId())) {
                continue;
            }
            if (ObjectUtils.isEmpty(nodePathTopologyCoordinate.getNodeId())) {
                continue;
            }
            if (ObjectUtils.isEmpty(nodePathTopologyCoordinate.getNodeX()) || ObjectUtils.isEmpty(nodePathTopologyCoordinate.getNodeY())) {
                continue;
            }
            String nodeId = StringUtils.isNotBlank(nodePathTopologyCoordinate.getNodeId())?nodePathTopologyCoordinate.getNodeId():"0";
            PathTopologyCoordinate nodeCoordinate = physTopoDao.queryPhysTopologyCoordinate(nodePathTopologyCoordinate.getPathTopologyId(),userId,nodeId,pathTopoCoorType);
            if (Objects.isNull(nodeCoordinate)) {
                physTopoDao.insertPhysTopologyCoordinate(nodePathTopologyCoordinate);
            } else {
                nodePathTopologyCoordinate.setId(nodeCoordinate.getPathTopologyId());
                updateCoos.add(nodePathTopologyCoordinate);
            }
        }
        physTopoDao.updatePhysTopologyCoordinateById(updateCoos);

    }*/

    @Override
//    @Async("phyThreadPool")
//    @Transactional(rollbackFor = Exception.class)
    public void savePhysTopologyCoordinate(List<PathTopologyCoordinate> pathTopologyCoordinates, Integer userId) {
        pathTopologyCoordinates = pathTopologyCoordinates.stream().distinct().collect(Collectors.toList());
        Integer pathTopologyId = pathTopologyCoordinates.get(0).getPathTopologyId();
        Integer childTopoId = pathTopologyCoordinates.get(0).getChildTopoId();
        Integer pathTopoCoorType = pathTopologyCoordinates.get(0).getPathTopoCoorType();
        if (null != childTopoId) {
            List<PathTopologyCoordinate> updateSubgraphCoos = new ArrayList<>();
            String nodeId = pathTopologyId + "_" + childTopoId;
            //拓扑图的子图保存
            PathTopologyCoordinate dbPathTopologyCoordinate = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserIdAndNodeId(pathTopologyId, userId, nodeId, pathTopoCoorType);
            //子图拓扑的缩放比例
            PathTopologyCoordinate pathTopologyCoordinate = new PathTopologyCoordinate();
            BeanUtils.copyProperties(pathTopologyCoordinates.get(0), pathTopologyCoordinate);
            if (Objects.isNull(dbPathTopologyCoordinate)) {
                pathTopologyCoordinate.setCreateTime(new Date());
                pathTopologyCoordinate.setNodeId(nodeId);
                pathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                physTopoDao.insertPhysTopologyCoordinate(pathTopologyCoordinate);
            } else {
                pathTopologyCoordinate.setId(dbPathTopologyCoordinate.getId());
                pathTopologyCoordinate.setNodeId(nodeId);
                pathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                updateSubgraphCoos.add(pathTopologyCoordinate);
                physTopoDao.updatePhysTopologyCoordinateById(updateSubgraphCoos);
            }
        } else {
            List<PathTopologyCoordinate> updateWholeCoos = new LinkedList<>();
            // 缩放
            PathTopologyCoordinate dbPathTopologyCoordinate = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(pathTopologyId, userId, pathTopoCoorType);
            //整个构件图的缩放比例
            PathTopologyCoordinate pathTopologyCoordinate = new PathTopologyCoordinate();
            BeanUtils.copyProperties(pathTopologyCoordinates.get(0), pathTopologyCoordinate);
            if (Objects.isNull(dbPathTopologyCoordinate)) {
                pathTopologyCoordinate.setCreateTime(new Date());
                pathTopologyCoordinate.setNodeId("0");
                pathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                physTopoDao.insertPhysTopologyCoordinate(pathTopologyCoordinate);
            } else {
                pathTopologyCoordinate.setNodeId("0");
                pathTopologyCoordinate.setId(dbPathTopologyCoordinate.getId());
                pathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                updateWholeCoos.add(pathTopologyCoordinate);
                physTopoDao.updatePhysTopologyCoordinateById(updateWholeCoos);
            }
            List<PathTopologyCoordinate> updateNodeCoos = new ArrayList<>(255);
            List<PathTopologyCoordinate> insertNodeCoos = new ArrayList<>(255);
            // 节点坐标
            //todo 这里前端只能一个节点一个节点传过来，以后再优化
            long a = System.currentTimeMillis();
            Set<Integer> pathTopologyIds = pathTopologyCoordinates.stream().map(PathTopologyCoordinate::getPathTopologyId).collect(Collectors.toSet());
            List<PathTopologyCoordinate> nodeCoordinateList = physTopoDao.queryPhysTopologyCoordinateList(Lists.newArrayList(pathTopologyIds), userId, pathTopoCoorType);
            Map<String, PathTopologyCoordinate> dataMap = Maps.newHashMap();
            if (!CollectionUtils.isEmpty(nodeCoordinateList)) {
                nodeCoordinateList.forEach(pathTopology -> {
                    String nodeId = StringUtils.isNotBlank(pathTopology.getNodeId()) ? pathTopology.getNodeId() : "0";
                    dataMap.put(pathTopology.getPathTopologyId() + "_" + pathTopology.getUserId() + "_" + nodeId, pathTopology);
                });
            }
            for (PathTopologyCoordinate nodePathTopologyCoordinate : pathTopologyCoordinates) {
                if (ObjectUtils.isEmpty(nodePathTopologyCoordinate.getPathTopologyId())) {
                    continue;
                }
                if (ObjectUtils.isEmpty(nodePathTopologyCoordinate.getNodeId())) {
                    continue;
                }
                if (ObjectUtils.isEmpty(nodePathTopologyCoordinate.getNodeX()) || ObjectUtils.isEmpty(nodePathTopologyCoordinate.getNodeY())) {
                    continue;
                }
                String nodeId = StringUtils.isNotBlank(nodePathTopologyCoordinate.getNodeId()) ? nodePathTopologyCoordinate.getNodeId() : "0";

                String key = nodePathTopologyCoordinate.getPathTopologyId() + "_" + userId + "_" + nodeId;
                PathTopologyCoordinate nodeCoordinate = dataMap.get(key);
//                PathTopologyCoordinate nodeCoordinate = physTopoDao.queryPhysTopologyCoordinate(nodePathTopologyCoordinate.getPathTopologyId(), userId, nodeId, pathTopoCoorType);
                if (Objects.isNull(nodeCoordinate)) {
                    nodePathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                    insertNodeCoos.add(nodePathTopologyCoordinate);
//                    physTopoDao.insertPhysTopologyCoordinate(nodePathTopologyCoordinate);
                } else {
                    nodePathTopologyCoordinate.setId(nodeCoordinate.getPathTopologyId());
                    nodePathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                    updateNodeCoos.add(nodePathTopologyCoordinate);
                }
            }
            long b = System.currentTimeMillis();

            a = System.currentTimeMillis();
            if (!CollectionUtils.isEmpty(updateNodeCoos)) {
                physTopoDao.updatePhysTopologyCoordinateById(updateNodeCoos);
            }
            if (!CollectionUtils.isEmpty(insertNodeCoos)) {
                physTopoDao.batchInsertPhysTopologyCoordinate(insertNodeCoos);
            }
            b = System.currentTimeMillis();
            logger.info("获取物理拓扑--- 编辑坐标节点对， 耗时：{}", b - a);
        }
    }

    @Override
    public List<PhysTopology> getPhysTopoList(List<Integer> orgIds, Integer creatorId) {
        return physTopoDao.getPhysTopoList(orgIds, creatorId);
    }

    @Override
    public TopoDefUser getDefTopo(Integer id, Integer type) {
        return physTopoDao.getDefTopo(id, type);
    }

    @Override
    public List<SnmpDevInfo> getDevByTopoId(Integer id) {
        return physTopoDao.getDevByTopoId(id + "");
    }

    @Override
    public List<SnmpDevInfo> queryDevByTopoId(List<Integer> physTopoIds) {
        return physTopoDao.queryDevByTopoId(physTopoIds);
    }

    @Override
    public PhysTopology getPhysTopo(Integer id, String name, User user) {
        PhysTopology physTopo = physTopoDao.getPhysTopo(name, user.getOrgId());
        if (physTopo != null && !physTopo.getId().equals(id)) {
            return physTopo;
        }
        return null;
    }

    @Override
    public List<PhysTopology> getPhysTopoByName(String topologyName, Integer orgId) {
        return physTopoDao.getPhysTopoByName(topologyName, orgId);
    }

    @Override
    public List<PhysTopology> getPhysTopoChildById(Integer id, String topologyName, List<Integer> orgId, Integer creatorId) {
        List<Map<String, Integer>> fatherRel = physTopoDao.getPhyChildRel();
        // child_id分组
        Map<String, List<Map<String, Integer>>> childMap = fatherRel.stream().collect(
                Collectors.groupingBy(
                        v -> v.get("childrenid") + ""
                ));
        // 需要排除的所有层级父id
        List<String> obj = new ArrayList<>();
        // 递归拿到所有父id
        getFarId(id, childMap, obj);
        // 排除所有子id和上一层父id
        List<PhysTopology> child = physTopoDao.getPhysTopoChildById(id, topologyName, orgId, creatorId);
        return child.stream().filter(v -> !obj.contains(v.getId() + "")).collect(Collectors.toList());
    }


    @Override
    public PageList<PhysTopology> getPhysTopoChildByIdPage(Integer id, String topologyName, List<Integer> orgId, Integer creatorId, Integer pageNo, Integer pageSize) {
        List<Map<String, Integer>> fatherRel = physTopoDao.getPhyChildRel();
        // child_id分组
        Map<String, List<Map<String, Integer>>> childMap = fatherRel.stream().collect(
                Collectors.groupingBy(
                        v -> v.get("childrenid") + ""
                ));
        // 需要排除的所有层级父id
        List<Integer> topologyIds = new ArrayList<>();
        // 递归拿到所有父id
        getFarIdPage(id, childMap, topologyIds);
        // 排除所有子id和上一层父id
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<PhysTopology> child = physTopoDao.getPhysTopoChildByIdPage(id, topologyName, orgId, creatorId, topologyIds, pageBounds);
        return child;
    }

    private void getFarId(Integer id, Map<String, List<Map<String, Integer>>> childMap, List<String> obj) {
        List<Map<String, Integer>> list = childMap.get(id + "");
        if (!ObjectUtils.isEmpty(list)) {
            for (Map<String, Integer> stringMap : list) {
                String topologyId = String.valueOf(stringMap.get("topologyid"));
                obj.add(topologyId);
                getFarId(Integer.valueOf(topologyId), childMap, obj);
            }
        }
    }

    private void getFarIdPage(Integer id, Map<String, List<Map<String, Integer>>> childMap, List<Integer> obj) {
        List<Map<String, Integer>> list = childMap.get(id + "");
        if (!ObjectUtils.isEmpty(list)) {
            for (Map<String, Integer> stringMap : list) {
                Integer topologyId = stringMap.get("topologyid");
                obj.add(topologyId);
                getFarIdPage(Integer.valueOf(topologyId), childMap, obj);
            }
        }
    }

    @Override
    public List<PhysTopology> getPhysTopoChild(Integer id, List<Integer> childrenId, String name) {
        return physTopoDao.getPhysTopoChild(id, childrenId, name);
    }


    @Override
    public PageList<PhysTopology> getPhysTopoChildPage(Integer id, List<Integer> childrenId, String name, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return physTopoDao.getPhysTopoChildPage(id, childrenId, name, pageBounds);
    }

    @Override
    public Integer getPhysTopoByIds(String[] idss) {
        return physTopoDao.getPhysTopoByIds(idss);
    }

    @Override
    public int getDeviceCountByTopoId(Integer id) {
        return physTopoDao.getDeviceCountByTopoId(id);
    }

    @Override
    public PhysTopology getPhysTopoById(Integer topoId) {
        return physTopoDao.getPhysTopoById(topoId);
    }

    @Override
    public List<VLLDPVo> getLLDPLinksById(Integer topoId) {
        List<PhysTopoLLDPLink> lldpLinksAll = physTopoDao.getLLDPLinksById(topoId);
        if (null == lldpLinksAll || lldpLinksAll.size() == 0) {
            return Collections.EMPTY_LIST;
        }
        /*List<Integer> lldpLinksIds = lldpLinksAll.stream().map(link -> link.getDevInterId()).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(lldpLinksAll)) {
            return Collections.EMPTY_LIST;
        }List<VLLDPVo> lldpFlowSpeed = clickPhysTopoDao.getLldpFlowSpeed(lldpLinksIds);*/
        List<VLLDPVo> lldpFlowSpeed = getLldpFlowSpeed(lldpLinksAll);
        Map<String, VLLDPVo> lldpFlowSpeedCacheData = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(lldpFlowSpeed)) {
            lldpFlowSpeed.stream().filter(vo -> StringUtils.isNotBlank(vo.getInterfaceId())).forEach(vlldpVo -> {
                lldpFlowSpeedCacheData.put(vlldpVo.getInterfaceId(), vlldpVo);
            });
        }
        List<VLLDPVo> lldpSpeed = new LinkedList<>();
        VLLDPVo vlldpVo = null;
        String interfaceIdStr = "";
        for (PhysTopoLLDPLink physTopoLLDPLink : lldpLinksAll) {
            Integer interfaceId = physTopoLLDPLink.getDevInterId();
            vlldpVo = new VLLDPVo();
            interfaceIdStr = String.valueOf(interfaceId);
            vlldpVo.setInterfaceId(interfaceIdStr);
            /*vlldpVo.setFlowIntoSpeed("--");
            vlldpVo.setFlowOutSpeed("--");
            vlldpVo.setInterfaceId("--");*/
            vlldpVo.setFlowIntoSpeed("");
            vlldpVo.setFlowOutSpeed("");
            vlldpVo.setInterfaceId("--");
            VLLDPVo vo = lldpFlowSpeedCacheData.get(interfaceIdStr);
            if (Objects.nonNull(vo)) {
                vlldpVo.setFlowIntoSpeed(Gpd(Double.valueOf(vo.getFlowIntoSpeed())));
                vlldpVo.setFlowOutSpeed(Gpd(Double.valueOf(vo.getFlowOutSpeed())));

            }
            String portName = physTopoDao.getPortNameById(interfaceIdStr);
            vlldpVo.setInterfaceId(StringUtils.defaultIfBlank(portName, "--"));
            vlldpVo.setToIp(physTopoLLDPLink.getToIp());
            vlldpVo.setDevName(physTopoLLDPLink.getDevName());
            vlldpVo.setDeviceType(null != physTopoLLDPLink.getDeviceType() ? physTopoLLDPLink.getDeviceType() : 5);
            lldpSpeed.add(vlldpVo);
        }
        return lldpSpeed;
    }

    /**
     * 查询snmp_flow流速数据
     *
     * @param lldpLinksAll
     * @return
     */
    private List<VLLDPVo> getLldpFlowSpeed(List<PhysTopoLLDPLink> lldpLinksAll) {
        if (CollectionUtils.isEmpty(lldpLinksAll)) {
            return Collections.emptyList();
        }
        // 按tableName分组收集devInterId
        Map<String, List<Integer>> snmpFlowTableNameMap = lldpLinksAll.stream().collect(Collectors.groupingBy(
                item -> DynamicTableContext.genSnmpFlowTableName(item.getDevId()),
                Collectors.mapping(PhysTopoLLDPLink::getDevInterId, Collectors.toList())
        ));

        // 查询并合并结果
        return snmpFlowTableNameMap.entrySet().stream()
                .map(entry -> clickPhysTopoDao.getLldpFlowSpeedBySnmpFlowTableName(
                        entry.getKey(),
                        entry.getValue()
                )).filter(list -> !CollectionUtils.isEmpty(list)).flatMap(List::stream)
                .collect(Collectors.toList());
    }

    private String Gpd(Double flowSpeed) {
        return flowSpeed < 1000 ?
                String.format("%.2f", flowSpeed).concat("bps") : flowSpeed / 1000 < 1000 ?
                String.format("%.2f", flowSpeed / 1000).concat("Kbps") : flowSpeed / 1000 / 1000 < 1000 ?
                String.format("%.2f", flowSpeed / 1000 / 1000).concat("Mbps") : String.format("%.2f", flowSpeed / 1000 / 1000 / 1000).concat("Gbps");
    }

    @Override
    public PageList<Map<String, String>> snmptaskListPage(String devName, String devIP, String topoId, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, String>> result = physTopoDao.snmptaskListPage(devName, devIP, topoId, orgIds, creatorId, pageBounds);
        return result;
    }

    @Override
    public List<Map<String, String>> snmptaskList(String devName, String devIP, String topoId, List<Integer> orgIds, Integer creatorId) {
        List<Map<String, String>> result = physTopoDao.snmptaskList(devName, devIP, topoId, orgIds, creatorId);
        return result;
    }

    @Override
    public PageList<Device> snmptaskListTemp(DeviceQuery query, List<Integer> orgIds, Integer creatorId) {
        String[] groupIds = null;
        if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(query.getGroupIds())) {
            groupIds = query.getGroupIds().split(",");
        }
        if (Objects.nonNull(query.getGetherId())) {
            String getherCode = physTopoDao.queryGetherCodeByGetherId(query.getGetherId());
            query.setGetherCode(org.apache.commons.lang3.StringUtils.defaultString(getherCode, STRING_INVALID));
        }
        Map<Integer, String> deviceTypeMap = new HashMap<>();
        Map<Integer, String> deviceFactoryMap = new HashMap<>();
        Map<Integer, String> orgNameMap = new HashMap<>();
        Map<String, String> getherNameMap = new HashMap<>();
        long aaaa = System.currentTimeMillis();
        List<Org> orgList = orgQueryService.queryAllOrg();
        List<DeviceType> deviceTypes = physTopoDao.findAllDeviceType();
        List<DeviceFactory> deviceFactorys = physTopoDao.findAllDeviceFactory();
        List<SysGether> getherList = physTopoDao.findAllGether();
        long bbbb = System.currentTimeMillis();
        logger.info("b-a查询组装耗时=" + (bbbb - aaaa));

        // 查询机构
        if (!CollectionUtils.isEmpty(orgList)) {
            orgNameMap.putAll(orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName)));
        }
        // 查询采集器的名称
        if (!CollectionUtils.isEmpty(getherList)) {
            getherNameMap.putAll(getherList.stream().collect(Collectors.toMap(SysGether::getCode, SysGether::getName)));
        }

        if (!CollectionUtils.isEmpty(deviceTypes)) {
            deviceTypeMap.putAll(deviceTypes.stream().collect(Collectors.toMap(DeviceType::getId, DeviceType::getName)));
        }
        if (!CollectionUtils.isEmpty(deviceFactorys)) {
            deviceFactoryMap.putAll(deviceFactorys.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName)));
        }
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<Device> result = physTopoDao.snmptaskListTemp(query, orgIds, groupIds, pageBounds);
        long cccc = System.currentTimeMillis();
        logger.info("c-b查询组装耗时=" + (cccc - bbbb));
        result.forEach(device -> {
            device.setDeviceTypeName(deviceTypeMap.getOrDefault(device.getDeviceType(), ""));
            device.setFactoryName(deviceFactoryMap.getOrDefault(device.getFactory(), ""));
            device.setOrgName(orgNameMap.getOrDefault(device.getOrgId(), ""));
            device.setGetherName(getherNameMap.getOrDefault(device.getGetherCode(), ""));
        });

        return result;
    }

    @Override
    public List<Map<String, String>> snmptaskDelList(String devName, String devIP, String topoId) {
        List<Map<String, String>> result = physTopoDao.snmptaskDelList(devName, devIP, topoId);
        return result;
    }

    @Override
    public PageList<Map<String, String>> snmptaskDelListPage(String devName, String devIP, String topoId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, String>> result = physTopoDao.snmptaskDelListPage(devName, devIP, topoId, pageBounds);
        return result;
    }

    @Override
    public PageList<Device> snmptaskDelListPageTemp(DeviceQuery query) {
        String[] groupIds = null;
        if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(query.getGroupIds())) {
            groupIds = query.getGroupIds().split(",");
        }
        if (Objects.nonNull(query.getGetherId())) {
            String getherCode = physTopoDao.queryGetherCodeByGetherId(query.getGetherId());
            query.setGetherCode(org.apache.commons.lang3.StringUtils.defaultString(getherCode, STRING_INVALID));
        }
        Map<Integer, String> deviceTypeMap = new HashMap<>();
        Map<Integer, String> deviceFactoryMap = new HashMap<>();
        Map<Integer, String> orgNameMap = new HashMap<>();
        Map<String, String> getherNameMap = new HashMap<>();

        List<Org> orgList = orgQueryService.queryAllOrg();
        List<DeviceType> deviceTypes = physTopoDao.findAllDeviceType();
        List<DeviceFactory> deviceFactorys = physTopoDao.findAllDeviceFactory();
        List<SysGether> getherList = physTopoDao.findAllGether();
        // 查询机构
        if (!CollectionUtils.isEmpty(orgList)) {
            orgNameMap.putAll(orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName)));
        }
        // 查询采集器的名称
        if (!CollectionUtils.isEmpty(getherList)) {
            getherNameMap.putAll(getherList.stream().collect(Collectors.toMap(SysGether::getCode, SysGether::getName)));
        }

        if (!CollectionUtils.isEmpty(deviceTypes)) {
            deviceTypeMap.putAll(deviceTypes.stream().collect(Collectors.toMap(DeviceType::getId, DeviceType::getName)));
        }
        if (!CollectionUtils.isEmpty(deviceFactorys)) {
            deviceFactoryMap.putAll(deviceFactorys.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName)));
        }

        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<Device> result = physTopoDao.snmptaskDelListPageTemp(query, pageBounds, groupIds);
        result.forEach(device -> {
            device.setDeviceTypeName(deviceTypeMap.getOrDefault(device.getDeviceType(), ""));
            device.setFactoryName(deviceFactoryMap.getOrDefault(device.getFactory(), ""));
            device.setOrgName(orgNameMap.getOrDefault(device.getOrgId(), ""));
            device.setGetherName(getherNameMap.getOrDefault(device.getGetherCode(), ""));
        });
        return result;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer saveOrUpdate(PhysTopology topology) throws Exception {
        topology.setUpdateTime(new Date());

        if (topology.getId() == null) {

            //根据名称获取数据
            PhysTopology physTopology = physTopoDao.getPhysTopo(topology.getTopologyName(), topology.getOrgId());
            if (physTopology != null) {
                throw new ServiceException(localeMessage.getMessage("phytopo.nameExists"));
            }
            topology.setCreateTime(new Date());
            physTopoDao.save(topology);
        } else {

            //校验id
            if (topology.getId() <= 0) {
                throw new ServiceException(localeMessage.getMessage("phytopo.correctId"));
            }
            PhysTopology physTopology = physTopoDao.getPhysTopo(topology.getTopologyName(), topology.getOrgId());
            if (physTopology != null && !physTopology.getId().equals(topology.getId())) {
                throw new ServiceException(localeMessage.getMessage("phytopo.nameExists"));
            }

            PhysTopology physTopology1 = physTopoDao.getPhysTopoById(topology.getId());
            if (physTopology1 == null) {
                throw new ServiceException(localeMessage.getMessage("phytopo.correctId"));
            }
            physTopoDao.update(topology);
        }
        return topology.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveChildren(PhysTopology topology, List<Integer> childrenId) {
        //校验id
        topology.setCreateTime(new Date());
        Integer id = topology.getId();
        // 父图设备id
        List<Integer> fId = physTopoDao.devInfoById(id);
        for (Integer integer : childrenId) {
            // 查询子图设备id
            List<Integer> cId = physTopoDao.devInfoById(integer);
            boolean hasCommonElements = fId.stream()
                    .anyMatch(cId::contains);
            if (hasCommonElements) {
                throw new RuntimeException(localeMessage.getMessage("phytopo.sameDevice"));
            }
        }
        physTopoDao.saveChildren(topology, childrenId);
//        physTopoLinksDao.delPhyCoo(Collections.singletonList(id));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delPhyCoo(PhysTopology topology, Integer userId) {
//        physTopoLinksDao.delDesPhyCoo(topology.getId(), String.valueOf(topology.getTopId()));
        physTopoLinksDao.deletePathTopologyCoordinateByTopoIdAndUserId(topology.getId(), userId, 1);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int delChildren(PhysTopology topology, List<Integer> childrenId) {
        int integer = physTopoDao.delChildren(topology, childrenId);
        // 这里删除孩子节点图的坐标
        if (!CollectionUtils.isEmpty(childrenId)) {
            List<String> nodeIds = new LinkedList<>();
            Integer topologyId = topology.getId();
            for (Integer cId : childrenId) {
                nodeIds.add(topologyId + "_" + cId);
            }
            if (!CollectionUtils.isEmpty(nodeIds)) {
//                physTopoLinksDao.delPhyCooByChildren(nodeIds);
            }

        }

        return integer;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delTaskById(String ids) {
        List<Integer> idArray = ListUtils.StringToList(ids);
        if (CollectionUtils.isEmpty(idArray)) {
            return;
        }
        physTopoDao.delTaskById(idArray);
        // 刪除子图关联关系
        physTopoDao.delAllChildren(idArray);
        // 删除后需要将仪表盘中配置的也一并删除
        List<DashboardComponent> dashboardComponent = physTopoDao.findDashboardComponentByContainTopoIds(idArray);
        if (!CollectionUtils.isEmpty(dashboardComponent)) {
            List<DashboardComponentUpdateTopoId> dashboardComponentUpdateTopoIds = new ArrayList<>();
            dashboardComponent.forEach(item -> {
                List<Integer> topoIds = Arrays.stream(item.getTopoId().split(",")).map(Integer::parseInt).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(topoIds)) {
                    List<String> newTopoIds = new ArrayList<>();
                    for (Integer topoId : topoIds) {
                        if (!idArray.contains(topoId)) {
                            newTopoIds.add(String.valueOf(topoId));
                        }
                    }
                    String topoIdsStr = newTopoIds.stream().collect(Collectors.joining(","));
                    DashboardComponentUpdateTopoId dashboardComponentUpdateTopoId = new DashboardComponentUpdateTopoId();
                    dashboardComponentUpdateTopoId.setId(item.getId());
                    dashboardComponentUpdateTopoId.setTopoId(topoIdsStr);
                    dashboardComponentUpdateTopoIds.add(dashboardComponentUpdateTopoId);
                }
            });
            if (!CollectionUtils.isEmpty(dashboardComponentUpdateTopoIds)) {
                physTopoDao.batchUpdateDashboardComponentUpdateTopoIds(dashboardComponentUpdateTopoIds);
            }
        }
//        physTopoDao.delTaskInDashboard(idArray);
        // 删除坐标
        physTopoLinksDao.delPhyCoo(idArray);
        //
        physTopoLinksDao.detetePhyInDefaultUser(idArray);
    }

    @Override
    @Async("plugTaskExecutor")
    public void updateCoo(List<PhyTopoCoordinate> phyTopoCoordinates, List<Integer> orgIds) {
        // 编程式事务
        transactionTemplate.execute(status -> {
            for (PhyTopoCoordinate phyTopoCoordinate : phyTopoCoordinates) {
                String devInfo = phyTopoCoordinate.getDevInfo();
                if (ObjectUtils.isEmpty(devInfo)) {
                    // 移动子图框
                    phyTopoCoordinate.setTopId(phyTopoCoordinate.getTopId());
                    phyTopoCoordinate.setDevId(0);
                } else {
                    // 移动设备节点
                    phyTopoCoordinate.setTopId(phyTopoCoordinate.getTopId());
                    int idx = devInfo.indexOf("_");
                    String devId = devInfo.substring(0, idx);
                    String childName = devInfo.substring(idx + 1);
                    Integer childId = physTopolinksDao.getTopoByName(childName, orgIds);
                    if (childId.equals(phyTopoCoordinate.getTopoId())) {
                        // 核心区设备节点
                        phyTopoCoordinate.setChildTopoId(0);
                    } else {
                        phyTopoCoordinate.setChildTopoId(childId);
                        phyTopoCoordinate.setChildName(childName);
                    }
                    phyTopoCoordinate.setDevId(Integer.valueOf(devId));
                }
            }
            physTopoLinksDao.updateCoo(phyTopoCoordinates);
            return true;
        });
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public synchronized Result<?> addTopoDev(String ids, String topoId, Boolean isadd, User user, List<Integer> orgIds, Integer creatorId) {
        List<PhysTopoOrTask> list = new LinkedList<>();
        String[] arr = ids.split(",");
        List<String> devIds = Arrays.asList(arr);
        String[] tasks = new String[arr.length];
        Integer i = 0;
        for (String s : arr) {
            PhysTopoOrTask topoOrTask = new PhysTopoOrTask();
            topoOrTask.setTopoId(topoId);
            topoOrTask.setTaskId(s);
            tasks[i++] = s;
            list.add(topoOrTask);
        }
//        if (isadd) {
//
//        }
        if (list.size() > 0) {
            //获取该topo图下的所有设备,判断是否存在，然后进行添加

            //判断是否新增还是移除
            if (isadd) {
                for (PhysTopoOrTask task : list) {
                    List<PhysicTopoTask> taskList = physTopoLinksDao.findTopoTaskBytopoId(task.getTopoId(), Integer.parseInt(task.getTaskId()));
                    if (taskList.size() > 0) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.addedAgain"));
                    }
                }
                physTopoDao.addTopoDev(list);
                physTopoLinksService.updateLinks(user, orgIds, creatorId);
            } else {
                // 删除数据
                physTopoDao.delTopoDev(list);
                List<SnmpDevInfo> taskList = physTopoDao.getDevByIds(tasks);
                physTopoLinksService.getIndel(taskList, topoId, user);
//                physTopoLinksDao.delPhyCoo(Arrays.asList(topoId));
                PhysTopology physTopology = physTopoDao.getPhysTopoById(Integer.parseInt(topoId));
                if (null != physTopology) {
                    for (String devId : devIds) {
                        physTopoDao.deletePhysicsTopoCoordinateByTopoIdAndUserIdAndNodeId(topoId, user.getId(), devId + "_" + physTopology.getTopologyName(), 1);
                    }
                }
            }
            // 移除坐标 topoId

        }
        /*physTopoLinksDao.delPhyCoo(Arrays.asList(topoId));*/
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("physic_topology", "topology_name", "id", ids));
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

}
