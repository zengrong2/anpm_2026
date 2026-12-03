package com.wdkj.plugs.pathtopo.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.bean.graph.LinkInfo;
import com.wdkj.plugs.bean.graph.Node;
import com.wdkj.plugs.bean.graph.TopGraph;
import com.wdkj.plugs.core.dao.IDataTableQueryDao;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.SpecialDataNameQuery;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.bo.path.RoutePathFlow;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.LinkRoutePath;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.to.TraceRouteData;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.model.vo.topo.*;
import com.wdkj.plugs.pathtopo.dao.click.IClickPathTopoDao;
import com.wdkj.plugs.pathtopo.dao.mysql.IPathTopoDao;
import com.wdkj.plugs.pathtopo.handle.PathTopoQueryServiceHandle;
import com.wdkj.plugs.pathtopo.service.IPathTopoService;
import com.wdkj.plugs.pathtopo.service.IPathTopoServiceExt;
import com.wdkj.plugs.pathtopo.utils.CircleNodesUtils;
import com.wdkj.plugs.pathtopo.web.PathTopoController;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import com.wdkj.plugs.utils.topo.TopoNode;
import com.wdkj.plugs.utils.topo.TopoNodeUtil;
import com.wdkj.plugs.utils.topo.topology.ComUtil;
import com.wdkj.plugs.utils.topo.topology.PathTopGraphUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;

import javax.sql.DataSource;
import java.io.Console;
import java.io.IOException;
import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;
import static java.util.stream.Collectors.groupingBy;

/**
 * @ClassName PathTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
public class PathTopoServiceImpl implements IPathTopoService, DisposableBean {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger log = LoggerFactory.getLogger(PathTopoController.class);
    @Autowired
    private IPathTopoDao pathTopoDao;
    @Autowired
    private IClickPathTopoDao clickPathTopoDao;
    @Autowired
    private IPathTopoServiceExt pathTopoServiceExt;
    @Resource
    private IOrgQueryService orgQueryService;
    @Autowired
    private PathTopoPeerRestTemplateAware pathTopoRestTemplateAware;

    @Autowired
    private PeertopeerTopologyRestTemplateAware peertopeerTopologyRestTemplateAware;

    @Value("${delayPacketLossFlowQueryMinute:5}")
    private Integer delayPacketLossFlowQueryMinute;

    @Resource
    private PathTopoRestTemplateAware ptRestTemplateAware;

    @Autowired
    private InternationalizationControlService internationalizationControlService;

    @Autowired
    private PathTopoSpecialDataRestTemplateAware pathTopoSpecialDataRestTemplateAware;

    //数据缓存过期时间过期时间 半个小时=60000*30
    @Value("${dataCacheRefreshExpirationTime: 1800000}")
    private Integer dataCacheRefreshExpirationTime;

    @Autowired
    private IDataTableQueryDao dataTableQueryDao;

    /***
     *   查询线程池 配置
     */
    private ThreadPoolExecutor executor;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private RedisUtil redisUtil;

    private JdbcTemplate jdbcTemplate;
    @Autowired
    public void setJdbcTemplate(@Qualifier("gaussDataSource") DataSource dataSource) {
        this.jdbcTemplate = new JdbcTemplate(dataSource);
    }

    //位置信息最大高度与节点之间的比率
    Double maxy = 100.0;
    int XY_RATIO = 100;
    private static Map<Integer, Map<Integer, String>> starMap = new HashMap<>(32);

    @Override
    public PageList<VPathTopologyVo> getPathTopoList(List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<VPathTopologyVo> pageList = pathTopoDao.getPathTopoList(orgIds, creatorId, pageBounds);
        Map<Integer, Integer> groupTaskCountMap = new HashMap<>();
        Map<Integer, Integer> taskTaskCountMap = new HashMap<>();
        Map<Integer, Integer> peerToPeerTaskCountMap = new HashMap<>();
        if (null != pageList && pageList.size() > 0) {
            List<Integer> groupVPathTopologyVoIds = pageList.stream().filter(p -> 1 != p.getManageMode()).map(p -> p.getId()).collect(Collectors.toList());
            List<VPathTopologyVo> groupTaskCounts = pathTopoDao.findGroupVPathTopologyVoTaskCount(orgIds, creatorId, groupVPathTopologyVoIds);
            for (VPathTopologyVo groupTaskCount : groupTaskCounts) {
                groupTaskCountMap.put(groupTaskCount.getId(), groupTaskCount.getManageNum());
            }
            List<Integer> peerVPathTopologyVoIds = pageList.stream().filter(p -> null != p.getManageMode() && 2 == p.getManageMode() && StringUtils.isNotBlank(p.getFilterTaskId())).map(p -> p.getId()).collect(Collectors.toList());
            List<VPathTopologyVo> peerTaskCounts = pathTopoDao.findPeerVPathTopologyVoTaskCount(orgIds, creatorId, peerVPathTopologyVoIds);
            for (VPathTopologyVo taskTaskCount : peerTaskCounts) {
                peerToPeerTaskCountMap.put(taskTaskCount.getId(), taskTaskCount.getManageNum());
            }
            List<Integer> taskVPathTopologyVoIds = pageList.stream().filter(p -> null != p.getManageMode() && 1 == p.getManageMode() && StringUtils.isNotBlank(p.getFilterTaskId())).map(p -> p.getId()).collect(Collectors.toList());
            List<VPathTopologyVo> taskTaskCounts = pathTopoDao.findTaskVPathTopologyVoTaskCount(orgIds, creatorId, taskVPathTopologyVoIds);
            for (VPathTopologyVo taskTaskCount : taskTaskCounts) {
                taskTaskCountMap.put(taskTaskCount.getId(), taskTaskCount.getManageNum());
            }
        }
        for (VPathTopologyVo vPathTopologyVo : pageList) {
            if (null != vPathTopologyVo.getManageMode() && 1 == vPathTopologyVo.getManageMode()) {
                vPathTopologyVo.setManageNum(null != taskTaskCountMap.get(vPathTopologyVo.getId()) ? taskTaskCountMap.get(vPathTopologyVo.getId()) : 0);
            } else if (null != vPathTopologyVo.getManageMode() && 2 == vPathTopologyVo.getManageMode()) {
                vPathTopologyVo.setManageNum(null != peerToPeerTaskCountMap.get(vPathTopologyVo.getId()) ? peerToPeerTaskCountMap.get(vPathTopologyVo.getId()) : 0);
            } else {
                vPathTopologyVo.setManageNum(null != groupTaskCountMap.get(vPathTopologyVo.getId()) ? groupTaskCountMap.get(vPathTopologyVo.getId()) : 0);
            }
        }
        return pageList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deletePathTopo(String ids) {
        List<Integer> idArr = ListUtils.StringToList(ids);
        if (CollectionUtils.isEmpty(idArr)) {
            return;
        }
        pathTopoDao.deletePathTopo(idArr);
        // 删除拓扑图后  还要删除在仪表盘中已经配置的记录
        detetePathTopoInDashboard(idArr);
        // 删除坐标
        pathTopoDao.deletePathTopo(idArr);
        //
        pathTopoDao.detetePathTopoInDefaultUser(idArr);
    }

    public void detetePathTopoInDashboard(List<Integer> idArray) {

        // 删除后需要将仪表盘中配置的也一并删除
        List<DashboardComponent> dashboardComponent = pathTopoDao.findDashboardComponentByContainTopoIds(idArray);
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
                pathTopoDao.batchUpdateDashboardComponentUpdateTopoIds(dashboardComponentUpdateTopoIds);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addPathTopo(PathTopology pathTopology) {
        pathTopoDao.addPathTopo(pathTopology);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updatePathTopo(PathTopology pathTopology) {
        pathTopoDao.updatePathTopo(pathTopology);
    }

    @Override
    public PageList<VPathTopoTaskVo> getFilterTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        List<Integer> filterTaskIds = new ArrayList<>(5);
        if (StringUtils.isNotEmpty(filterTaskId)) {
            String[] split = filterTaskId.split(",");
            for (int i = 0; i < split.length; i++) {
                try {
                    filterTaskIds.add(Integer.parseInt(split[i]));
                } catch (NumberFormatException e) {

                }
            }
        }
        List<Integer> filterGroupIds = new ArrayList<>(5);
        if (StringUtils.isNotBlank(groupIds)) {
            String[] groupIdsSplit = groupIds.split(",");
            for (int i = 0; i < groupIdsSplit.length; i++) {
                filterGroupIds.add(Integer.parseInt(groupIdsSplit[i]));
            }
        }
//        如果  filterTaskIds没得对象 证明 没得规律对象 防止sql 出错  添加一个不可能的id
        if (filterTaskIds.size() == 0) {
            filterTaskIds.add(-1);
        }
        return pathTopoDao.getFilterTopoTaskList(filterTaskIds, filterGroupIds, topologyId, 1, keywords, pageBounds);
    }

    @Override
    public PageList<VPathTopoTaskVo> getTaskFilterTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize, List<Integer> orgIds, Integer configType) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        List<Integer> filterTaskIds = new ArrayList<>(5);
        if(null != topologyId){
            if (StringUtils.isNotEmpty(filterTaskId)) {
                filterTaskIds = ListUtils.StringToList(filterTaskId);
            }
            if (filterTaskIds.size() == 0) {
                filterTaskIds.add(-1);
            }
        }
        List<Integer> filterGroupIds = new ArrayList<>(5);
        if (StringUtils.isNotBlank(groupIds)) {
            filterGroupIds = ListUtils.StringToList(groupIds);
        }

//        如果  filterTaskIds没得对象 证明 没得规律对象 防止sql 出错  添加一个不可能的id


        PageList<VPathTopoTaskVo> recordList = pathTopoDao.getTaskFilterTopoTaskList(filterTaskIds, filterGroupIds, topologyId, 1, keywords, orgIds, configType, pageBounds);
        if (CollectionUtils.isEmpty(recordList)) {
            return recordList;
        }
        List<Integer> ids = recordList.stream().map(VPathTopoTaskVo::getId).collect(Collectors.toList());

        Map<Integer, String> orgNameMap = new HashMap<>(ids.size());
        List<Org> orgs = orgQueryService.queryAllOrg();
        if (!CollectionUtils.isEmpty(orgs)) {
            orgNameMap = orgs.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
        }

        Map<Integer, Integer> taskNumLink = new LinkedHashMap<>();
        // 查询路径数
        List<EngineRouteTaskLinkNumPo> engineRouteCountAll = pathTopoDao.getEngineRouteCount(ids);
        if (!CollectionUtils.isEmpty(engineRouteCountAll)) {
            taskNumLink = engineRouteCountAll.stream().collect(Collectors.toMap(EngineRouteTaskLinkNumPo::getTaskId, EngineRouteTaskLinkNumPo::getNumLink));
        }
        List<Map<String, Object>> groupMapList = pathTopoDao.findGroupInfosByTaskIds(ids);
        for (VPathTopoTaskVo vPathTopoTaskVo : recordList) {

            vPathTopoTaskVo.setOrgName(orgNameMap.getOrDefault(vPathTopoTaskVo.getOrgId(), null));

            List<Map<String, Object>> groupInfosMap = groupMapList.stream().filter(it -> it.get("taskid").equals(vPathTopoTaskVo.getId())).collect(Collectors.toList());
            if (groupInfosMap.size() > 0) {
                List<Integer> groupIdsList = groupInfosMap.stream().filter(group -> null != group.get("groupId")).map(m -> (Integer) m.get("groupId")).collect(Collectors.toList());
                List<String> groupNameList = groupInfosMap.stream().filter(group -> null != group.get("groupName")).map(m -> m.get("groupName").toString()).collect(Collectors.toList());
                vPathTopoTaskVo.setGroupIds(groupIdsList);
                vPathTopoTaskVo.setGroupNames(groupNameList.stream().collect(Collectors.joining(",")));
            } else {
                vPathTopoTaskVo.setGroupIds(null);
                vPathTopoTaskVo.setGroupNames("--");
            }
            //赋值运行状态
            if (Objects.isNull(vPathTopoTaskVo.getRunState())) {
                if (vPathTopoTaskVo.getStartState() != 1) {
                    vPathTopoTaskVo.setRunState(StatusEnum.STATUS4.code());
                } else {
                    vPathTopoTaskVo.setRunState(StatusEnum.STATUS1.code());
                }
            }
            //  获取路径数
            Integer numLink = taskNumLink.getOrDefault(vPathTopoTaskVo.getId(), null);
            if (Objects.nonNull(numLink)) {
                vPathTopoTaskVo.setUrlNum(Long.valueOf(numLink));
            }
        }
        return recordList;
    }

    @Override
    public PageList<VPathTopoTaskVo> getPathTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        List<Integer> filterTaskIds = new ArrayList<>(5);
        if (StringUtils.isNotEmpty(filterTaskId)) {
            filterTaskIds = ListUtils.StringToList(filterTaskId);
        }
        List<Integer> filterGroupIds = new ArrayList<>(5);
        if (StringUtils.isNotBlank(groupIds)) {
            filterGroupIds = ListUtils.StringToList(groupIds);
        }
        return pathTopoDao.getFilterTopoTaskList(filterTaskIds, filterGroupIds, topologyId, 0, keywords, pageBounds);
    }

    @Override
    public PageList<VPathTopoTaskVo> getTaskPathTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize, List<Integer> orgIds, Integer configType) {
        List<Integer> filterTaskIds = new ArrayList<>(5);
        if (StringUtils.isNotBlank(filterTaskId)) {
            filterTaskIds = ListUtils.StringToList(filterTaskId);
        }
        List<Integer> filterGroupIds = new ArrayList<>(5);
        if (StringUtils.isNotBlank(groupIds)) {
            filterGroupIds = ListUtils.StringToList(groupIds);
        }

//        如果  filterTaskIds没得对象 证明 没得规律对象 防止sql 出错  添加一个不可能的id
        if (filterTaskIds.size() == 0) {
            filterTaskIds.add(-1);
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<VPathTopoTaskVo> recordList = pathTopoDao.getTaskFilterTopoTaskList(filterTaskIds, filterGroupIds, topologyId, 0, keywords, orgIds, configType, pageBounds);
        if (CollectionUtils.isEmpty(recordList)) {
            return recordList;
        }
        List<Integer> ids = recordList.stream().map(VPathTopoTaskVo::getId).collect(Collectors.toList());
        Map<Integer, String> orgNameMap = new HashMap<>(ids.size());
        List<Org> orgs = orgQueryService.queryAllOrg();
        if (!CollectionUtils.isEmpty(orgs)) {
            orgNameMap = orgs.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
        }
        List<Map<String, Object>> groupMapList = pathTopoDao.findGroupInfosByTaskIds(ids);
        Map<Integer, Integer> taskNumLink = new HashMap<>(ids.size());
        // 查询路径数
        List<EngineRouteTaskLinkNumPo> engineRouteCountAll = pathTopoDao.getEngineRouteCount(ids);
        if (!CollectionUtils.isEmpty(engineRouteCountAll)) {
            taskNumLink = engineRouteCountAll.stream().collect(Collectors.toMap(EngineRouteTaskLinkNumPo::getTaskId, EngineRouteTaskLinkNumPo::getNumLink));
        }
        for (VPathTopoTaskVo vPathTopoTaskVo : recordList) {

            vPathTopoTaskVo.setOrgName(orgNameMap.getOrDefault(vPathTopoTaskVo.getOrgId(), null));

            List<Map<String, Object>> groupInfosMap = groupMapList.stream().filter(it -> it.get("taskid").equals(vPathTopoTaskVo.getId())).collect(Collectors.toList());
            if (groupInfosMap.size() > 0) {
                List<Integer> groupIdsList = groupInfosMap.stream().filter(group -> null != group.get("groupId")).map(m -> (Integer) m.get("groupId")).collect(Collectors.toList());
                List<String> groupNameList = groupInfosMap.stream().filter(group -> null != group.get("groupName")).map(m -> m.get("groupName").toString()).collect(Collectors.toList());
                vPathTopoTaskVo.setGroupIds(groupIdsList);
                vPathTopoTaskVo.setGroupNames(groupNameList.stream().collect(Collectors.joining(",")));
            } else {
                vPathTopoTaskVo.setGroupIds(null);
                vPathTopoTaskVo.setGroupNames("--");
            }
            //赋值运行状态
            if (Objects.isNull(vPathTopoTaskVo.getRunState())) {
                if (vPathTopoTaskVo.getStartState() != 1) {
                    vPathTopoTaskVo.setRunState(StatusEnum.STATUS4.code());
                } else {
                    vPathTopoTaskVo.setRunState(StatusEnum.STATUS1.code());
                }
            }
            //  获取路径数
            Integer numLink = taskNumLink.getOrDefault(vPathTopoTaskVo.getId(), null);
            if (Objects.nonNull(numLink)) {
                vPathTopoTaskVo.setUrlNum(Long.valueOf(numLink));
            }
        }
        return recordList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateFilterTask(Integer topologyId, String ids) {
        VPathTopologyVo pathTopologyVo = pathTopoDao.getPathTopoById(topologyId);
        if (null != pathTopologyVo) {
            Integer manageMode = pathTopologyVo.getManageMode();
            if (0 != manageMode && StringUtils.isNotBlank(pathTopologyVo.getFilterTaskId())) {
                List<String> beforeList = Arrays.asList(pathTopologyVo.getFilterTaskId().split(","));
                List<String> afterList = Arrays.asList(ids.split(","));
                ids = beforeList.stream().filter(e -> {
                    return !afterList.contains(e);
                }).collect(Collectors.joining(","));
            }
        }
        pathTopoDao.updateFilterTask(topologyId, ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addFilterTask(Integer topologyId, String ids) {
        VPathTopologyVo pathTopologyVo = pathTopoDao.getPathTopoById(topologyId);
        if (null != pathTopologyVo) {
            Integer manageMode = pathTopologyVo.getManageMode();
            if (0 != manageMode && StringUtils.isNotBlank(pathTopologyVo.getFilterTaskId())) {
                StringBuffer sb = new StringBuffer().append(pathTopologyVo.getFilterTaskId()).append(",").append(ids);
                ids = sb.toString();
            }
        }
        pathTopoDao.updateFilterTask(topologyId, ids);
    }

    @Override
    public List<Map<String, Object>> getPathTopoPulldown(List<Integer> orgIds, Integer creatorId) {
        List<Map<String, Object>> maps = pathTopoDao.getPathTopoPulldown(orgIds, creatorId);
        return maps;
    }

    @Override
    public VPathTopologyVo getPathTopoById(Integer id) {
        return pathTopoDao.getPathTopoById(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTopoDefault(Integer topoid, Integer userId, Integer type) {
        Integer def = pathTopoDao.findDefByuserId(userId, type);
        if (def > 0) {
            pathTopoDao.updateDef(topoid, userId, type, new Date());
        } else {
            pathTopoDao.saveDef(topoid, userId, type, new Date());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void setFaultPathTopo(Integer id, Integer faultFlag) {
        pathTopoDao.setFaultPathTopo(id, faultFlag);
    }

    @Override
    public Integer getgroupByid(Integer groupId) {
        return pathTopoDao.getgroupByid(groupId);
    }

    @Override
    public PathTopology getPathTopoByName(String topologyName) {
        return pathTopoDao.getPathTopoByName(topologyName);
    }

    @Override
    public List<PathTopology> findPathTopoByNames(String topologyName) {
        return pathTopoDao.findPathTopoByNames(topologyName);
    }

    @Override
    public TopoDefUser getDefTopo(Integer id, Integer type) {
        return pathTopoDao.getDefTopo(id, type);
    }

    @Override
    public Integer getPathTopoByIds(String[] ids) {
        return pathTopoDao.getPathTopoByIds(ids);
    }

    @Override
    public List<VFaultIpVo> getFaultIpList(List<Integer> orgIds, Integer creatorId, Integer topologyId) {
//        VPathTopologyVo topo = pathTopoDao.getTopoId(orgIds, creatorId,topologyId);
        return pathTopoDao.getFaultIpList(orgIds);
    }

    public PathTopologyVO getPathFibreTopoResultOld(List<Integer> orgIds, Integer creatorId, Integer topologyId) {
        getStarMap();
        //查询该机构或该用户的拓扑
        PathTopologyVO result = new PathTopologyVO();
        VPathTopologyVo topoId = pathTopoDao.getTopoId(orgIds, creatorId, topologyId);
        if (topoId == null) {
            return result;
        }
        String filterTaskId = topoId.getFilterTaskId();
        /*Integer groupId = topoId.getGroupId();*/
        List<Integer> groupIds = new ArrayList<>();
        if (StringUtils.isNotBlank(topoId.getGroupIds())) {
            List<String> groupIdsStr = Arrays.asList(topoId.getGroupIds().split(","));
            groupIds = groupIdsStr.stream().map(Integer::parseInt).collect(Collectors.toList());
        }
        List<Integer> filterTaskIds = new ArrayList<>();
        if (StringUtils.isNotEmpty(filterTaskId)) {
            String[] split = filterTaskId.split(",");
            for (int i = 0; i < split.length; i++) {
                if (Objects.nonNull(split[i]) && !Objects.equals(split[i], "null")) {
                    filterTaskIds.add(Integer.parseInt(split[i]));
                }
            }
        }
        List<VPathTopoTaskVO> tasks = pathTopoDao.queryFilterTopoTasks(filterTaskIds, groupIds, topoId.getId());
        if (CollectionUtils.isEmpty(tasks)) {
            return result;
        }
        Map<Integer, VPathTopoTaskVO> tasksTep = tasks.stream().collect(Collectors.toMap(
                VPathTopoTaskVO::getId, item -> item, (v1, v2) -> v1.getReportTime() > v2.getReportTime() ? v1 : v2));
        List<NodeRouteVO> vNodeRouteVos = new ArrayList<>();
        Map<String, NodesVO> nodeMap = new HashMap<>(12);
        //查出节点别名
//        List<TopoNameIp> destNameIpList = pathTopoDao.getDestNameList(groupId, orgIds);
//        List<TopoNameIp> deviceNameIpList = pathTopoDao.getDeviceNameList(orgIds);
        List<VPathTopoTaskVO> taskList = new ArrayList<>(tasksTep.values());
        for (int x = 0; x < taskList.size(); x++) {
            VPathTopoTaskVO task = taskList.get(x);
            String sourceIp = task.getSourceIp();
            String destIp = task.getDestIp();
            if (StringUtils.isBlank(sourceIp) || StringUtils.isBlank(destIp)) {
                continue;
            }
            Integer id = task.getId();
            String destIpName = task.getDestIpName();
            String createTime = task.getCreateTime();
            Integer routeId = task.getRouteId();
            Integer alarmId = task.getAlarmId();
            String probeName = task.getProbeName();
            Integer alarmStartTime = task.getAlarmStartTime();
            Integer recoveryTime = task.getRecoveryTime();
            Integer state = task.getState();
            if (Objects.isNull(state)) {
                state = 1000;
            }
            String faultDesc = task.getFaultDesc();
            // 连接线
            NodeRouteVO routeVO = new NodeRouteVO();
            routeVO.setId(id);
            routeVO.setValue(0.1);
            routeVO.setSource(sourceIp + " " + probeName);
            if (StringUtils.isNotBlank(destIpName)) {
                routeVO.setTarget(destIpName + " " + destIp);
            } else {
                routeVO.setTarget(destIp);
            }
            routeVO.setDestIpName(destIpName);
            routeVO.setCreateTs(createTime);
            if (state <= 4) {
                routeVO.setState(state);
                if (Objects.nonNull(alarmStartTime)) {
                    if (Objects.nonNull(recoveryTime)) {
                        routeVO.setFaultDesc(faultDesc + DateUtil.secondToTime(Long.valueOf(recoveryTime) - Long.valueOf(alarmStartTime)));
                    } else {
                        routeVO.setFaultDesc(faultDesc + DateUtil.secondToTime(Long.valueOf(DateUtil.getNowTime() - alarmStartTime)));
                    }
                }

            }
            routeVO.setState(state);
            routeVO.setFaultId(alarmId);
            vNodeRouteVos.add(routeVO);
            // 显示优先级：目标名称>设备名称>接口名称
//            String sourceNodeAlias = dealNodeAlias(sourceIp, sourceIp + "_" + sourceIp, interfaceVoHashMap, deviceNameIpList, destNameIpList);
//            String destNodeAlias = dealNodeAlias(destIp, sourceIp + "_" + destIp, interfaceVoHashMap, deviceNameIpList, destNameIpList);
            // 源端
            NodesVO sourceNodesVO;
            if (Objects.isNull(nodeMap.get(sourceIp))) {
                sourceNodesVO = new NodesVO();
                // 节点IP
                sourceNodesVO.setName(sourceIp + " " + probeName);
                // 探针IP
                sourceNodesVO.setProbeIp(sourceIp);
                sourceNodesVO.setState(state);
                if (state <= 4 || state.equals(1000)) {
                    sourceNodesVO.setShowFlag(true);
                } else {
                    sourceNodesVO.setShowFlag(false);
                }
                // 探针名
                sourceNodesVO.setProbeName(probeName);
            } else {
                sourceNodesVO = nodeMap.get(sourceIp);
            }
            // 目标端
            NodesVO destNodesVO;
            String name = "";
            if (Objects.isNull(nodeMap.get(destIp))) {
                destNodesVO = new NodesVO();
                if (StringUtils.isNotBlank(destIpName)) {
                    name = destIpName + " " + destIp;
                } else {
                    name = destIp;
                }
                destNodesVO.setAliases(destIpName);
                destNodesVO.setName(name);
                destNodesVO.setState(state);
                if (state <= 4) {
                    destNodesVO.setShowFlag(true);
                } else {
                    destNodesVO.setShowFlag(false);
                }
                destNodesVO.setRouteId(routeId);
                destNodesVO.setReportId(alarmId);
            } else {
                destNodesVO = nodeMap.get(destIp);
            }
            nodeMap.put(sourceIp, sourceNodesVO);
            nodeMap.put(name, destNodesVO);
        }
        //故障处理
//        dealFault(orgIds, ipList, vNodeRouteVos);
        List<NodesVO> vNodesVos = new ArrayList<>(nodeMap.values());
        vNodesVos = vNodesVos.stream()
                .collect(Collectors.collectingAndThen(Collectors
                        .toCollection(() -> new TreeSet<>(Comparator.comparing(NodesVO::getName))), ArrayList::new));
        // 排序: 中断 -> 劣化 -> 正常
        vNodeRouteVos = vNodeRouteVos.stream().sorted(Comparator.comparing(NodeRouteVO::getState)).collect(Collectors.toList());
        vNodesVos = vNodesVos.stream().sorted(Comparator.comparing(NodesVO::getState)).collect(Collectors.toList());
        return new PathTopologyVO(vNodesVos, vNodeRouteVos);
    }

    @Override
    public void updateLayoutModel(Integer topologyId, String layoutModel) {
        pathTopoDao.updateLayoutModel(topologyId, layoutModel);
    }

    @Override
    public void updateConfigShowField(Integer topologyId, String configShowField) {
        if (StringUtils.isBlank(configShowField)) {
            configShowField = "";
        }
        pathTopoDao.updateConfigShowField(topologyId, configShowField);
    }

    @Override
    public Result<?> getPathFibreTopoResult(List<Integer> orgIds, Integer creatorId, Integer topologyId, Integer pathtopoType) {
        //查询该机构或该用户的拓扑
        PathFibreTopologyVO result = new PathFibreTopologyVO();
        VPathTopologyVo topoId = pathTopoDao.getTopoId(orgIds, creatorId, topologyId);
        if (topoId == null) {
            return new Result<>(MessageEnum.SUCCESS, result);
        }
        /*处理仪表盘-选择拓扑样式0横向，1竖向
        pathtopoType路径拓扑样式 1：拓扑图-横向 2：纤维图-横向，3:拓扑图-竖向，4:拓扑图斥力，5:纤维图-竖向'*/
        if (null != pathtopoType) {
            topoId.setDirectionVerticalTransverse(StringUtils.isNotBlank(DashboardPathTopoLayoutModelEnum.lable(pathtopoType)) ? Integer.parseInt(DashboardPathTopoLayoutModelEnum.lable(pathtopoType)) : 0);
        }
        String filterTaskId = topoId.getFilterTaskId();
        /*Integer groupId = topoId.getGroupId();*/
        List<Integer> groupIds = ListUtils.StringToList(topoId.getGroupIds());
        List<Integer> filterTaskIds = getFilterTaskIds(filterTaskId);
        // 查询所有任务
        // 查询告警信息需要排除已经被屏蔽了的数据（engine_alarm_derive 表 clean_flag = 1 ）
        List<VPathTopoTaskVO> tasks = null;
        if (null != topoId.getManageMode() && 1 == topoId.getManageMode()) {
            tasks = pathTopoDao.queryTaskFilterTopoTasks(filterTaskIds, groupIds, topoId.getId());
        } else if (null != topoId.getManageMode() && 2 == topoId.getManageMode()) {
            tasks = pathTopoDao.queryTaskFilterTopoTasks(filterTaskIds, groupIds, topoId.getId());
        } else {
            tasks = pathTopoDao.queryFilterTopoTasks(filterTaskIds, groupIds, topoId.getId());
        }
        /*List<VPathTopoTaskVO> tasks = pathTopoDao.queryFilterTopoTasks(filterTaskIds, groupId, topoId.getId());*/
        if (CollectionUtils.isEmpty(tasks)) {
            return new Result<>(MessageEnum.SUCCESS, result);
        }
        //源Ip和展示源ip的集合
        Map<String, String> showProbeIpMap = new HashMap<>();
        //目标ip和展示目标ip的集合
        Map<String, String> showDestIpMap = new HashMap<>();
        // 按照任务去重
        Map<Integer, VPathTopoTaskVO> dataMap = new HashMap<>();
        for (VPathTopoTaskVO task : tasks) {
            showProbeIpMap.put(task.getSourceIp(), task.getShowSourceIp());
            showDestIpMap.put(task.getDestIp(), task.getShowDestIp());
            dataMap.putIfAbsent(task.getId(), task);

            List<Integer> alarmIds = dataMap.get(task.getId()).getAlarmIds();
            if (CollectionUtils.isEmpty(alarmIds)) {
                alarmIds = new ArrayList<>();
            }
            alarmIds.add(task.getAlarmId());
            dataMap.get(task.getId()).setAlarmIds(alarmIds);
        }

        tasks = Lists.newArrayList(dataMap.values());
        // 按时间升序
//        Map<Integer, VPathTopoTaskVO> tasksTep = tasks.stream().collect(Collectors.toMap(
//                VPathTopoTaskVO::getId, item -> item, (v1, v2) -> v1.getReportTime() > v2.getReportTime() ? v1 : v2));
        //查出节点别名
//        List<VPathTopoTaskVO> taskList = new ArrayList<>(tasksTep.values());
        // 排序: 中断 -> 劣化 -> 正常
        tasks = tasks.stream().sorted(Comparator.comparing(VPathTopoTaskVO::getState)).collect(Collectors.toList());
        long alarmCount = tasks.stream().filter(s -> s.getState() <= 4).count();
        // 按照源分组
        Map<String, List<VPathTopoTaskVO>> map = tasks.stream()
                .filter(e -> Objects.nonNull(e.getSourceIp()))
                .collect(groupingBy(m -> Objects.isNull(m.getProbeName()) ? "" : m.getProbeName() + SPACE + m.getShowSourceIp()));
        Map<String, Integer> map1 = new HashMap<>(12);
        for (Map.Entry<String, List<VPathTopoTaskVO>> entry : map.entrySet()) {
            map1.putIfAbsent(entry.getKey(), entry.getValue().size());
        }
        /*
         *  1,总任务数小于50 则全部正常展示
         *  2,总任务数大于50 则:
         *      a,异常>=50 全部正常展示,正常收缩
         *      b,异常<50 则
         *          b1:当异常==0 取总数前50个，按探针查找对应的正常任务数，每个探针剩下的则分别收缩
         *          b2:当异常>0且<50  全部正常展示,正常收缩
         */
        PathFibreTopologyVO pathFibreTopologyVO;
        int size = tasks.size();
        int switchCount = 50;
        if (size > switchCount) {
            if (alarmCount >= switchCount) {
                // 无异常
                pathFibreTopologyVO = getNormalPathFibreTopologyVO(map, true);
            } else {
                // 无异常
                if (alarmCount == 0) {
                    int normalSta = 1000;
                    pathFibreTopologyVO = new PathFibreTopologyVO();
                    // 多个源
                    List<FibreSourceVO> sourceVOS = new ArrayList<>();
                    // 取总数前50个
                    List<VPathTopoTaskVO> taskVOS = tasks.subList(0, switchCount);
                    // 按探针查找对应的正常任务数
                    Map<String, List<VPathTopoTaskVO>> mapGroup = taskVOS.stream()
                            .filter(e -> Objects.nonNull(e.getSourceIp()))
                            .collect(groupingBy(m -> Objects.isNull(m.getProbeName()) ? "" : m.getProbeName() + " " + m.getSourceIp()));
                    for (Map.Entry<String, List<VPathTopoTaskVO>> ob : mapGroup.entrySet()) {
                        // 每个源下任务
                        List<FibreNodeVO> fibreNodeVOS = new ArrayList<>();
                        String sourceName = ob.getKey();
                        List<VPathTopoTaskVO> vos = ob.getValue();
                        if (CollectionUtils.isEmpty(vos)) {
                            continue;
                        }
                        for (VPathTopoTaskVO m : vos) {
                            FibreNodeVO vo = new FibreNodeVO();
                            vo.setName((Objects.isNull(m.getDestIpName()) ? "" : m.getDestIpName()) + "\n" + m.getDestIp());
                            vo.setState(m.getState());
                            vo.setCreateTs(m.getCreateTime());
                            vo.setTaskId(m.getId());
                            vo.setSourceIp(m.getSourceIp());
                            vo.setDestIp(m.getDestIp());
                            vo.setDestIpName(m.getDestIpName());
                            vo.setConfigType(m.getConfigType());
                            vo.setKey(m.getDestIp() + "_" + vo.getTaskId());
                            fibreNodeVOS.add(vo);
                        }
                        String key = ob.getKey();
                        // 该源总任务数
                        Integer count = map1.get(key) - vos.size();
                        if (count != 0) {
                            fibreNodeVOS.add(fibreNodeVOS.size(), new FibreNodeVO(count + localeMessage.getMessage("pathtopo.indivual"), normalSta));
                        }
                        // 去重
                        Set<FibreNodeVO> set = new LinkedHashSet<>();
                        set.addAll(fibreNodeVOS);
                        // 单个源
                        FibreSourceVO vo = new FibreSourceVO();
                        vo.setName(sourceName);
                        vo.setChildren(new ArrayList<>(fibreNodeVOS));
                        vo.setKey(sourceName);
                        sourceVOS.add(vo);
                    }
                    pathFibreTopologyVO.setChildren(sourceVOS);
                } else {
                    // 有异常
                    pathFibreTopologyVO = getNormalPathFibreTopologyVO(map, true);
                }
            }
        } else {
            pathFibreTopologyVO = getNormalPathFibreTopologyVO(map, false);
        }
        if (map.size() == 1) {
            FibreSourceVO sourceVO = new FibreSourceVO();
            sourceVO.setName(pathFibreTopologyVO.getChildren().get(0).getName());
            sourceVO.setKey(pathFibreTopologyVO.getChildren().get(0).getName());
            sourceVO.setChildren(pathFibreTopologyVO.getChildren().get(0).getChildren());
            byte[] backgroundImage = handleBackgroundImage(topoId);
            sourceVO.setBackgroundImage(backgroundImage);
            //处理拓扑图方向首次加载，目标数小于等于30时，横向显示；目标数大于30时，竖向显示；
            Integer directionVerticalTransverse = handleTopoDirection(topoId, pathFibreTopologyVO.getChildren());
            sourceVO.setDirectionVerticalTransverse(directionVerticalTransverse);
            //处理纤维图线长度
            sourceVO.setFibreTopoLineLengthPercentage(handleFibreTopoLineLengthPercentage());
            sourceVO.setDashFibreTopoLineLengthPercentage(handleDashFibreTopoLineLengthPercentage());
            for (FibreNodeVO fibreNodeVO : sourceVO.getChildren()) {
                if (null != showProbeIpMap.get(fibreNodeVO.getSourceIp())) {
                    fibreNodeVO.setSourceIp(showProbeIpMap.get(fibreNodeVO.getSourceIp()));
                }
                if (null != showDestIpMap.get(fibreNodeVO.getDestIp())) {
                    fibreNodeVO.setName(StringUtils.isNotBlank(fibreNodeVO.getDestIpName()) ? fibreNodeVO.getDestIpName() + "\n" + showDestIpMap.get(fibreNodeVO.getDestIp()) : "" + showDestIpMap.get(fibreNodeVO.getDestIp()));
                }
            }
            return new Result<>(MessageEnum.SUCCESS, sourceVO);
        }
        pathFibreTopologyVO.setName(topoId.getTopologyName());
        pathFibreTopologyVO.setKey(topoId.getTopologyName());
        byte[] backgroundImage = handleBackgroundImage(topoId);
        pathFibreTopologyVO.setBackgroundImage(backgroundImage);
        //处理拓扑图方向首次加载，目标数小于等于30时，横向显示；目标数大于30时，竖向显示；
        Integer directionVerticalTransverse = handleTopoDirection(topoId, pathFibreTopologyVO.getChildren());
        pathFibreTopologyVO.setDirectionVerticalTransverse(directionVerticalTransverse);
        //处理纤维图线长度
        pathFibreTopologyVO.setFibreTopoLineLengthPercentage(handleFibreTopoLineLengthPercentage());
        pathFibreTopologyVO.setDashFibreTopoLineLengthPercentage(handleDashFibreTopoLineLengthPercentage());
        for (FibreSourceVO fibreSourceVO : pathFibreTopologyVO.getChildren()) {
            for (FibreNodeVO fibreNodeVO : fibreSourceVO.getChildren()) {
                if (null != showProbeIpMap.get(fibreNodeVO.getSourceIp())) {
                    fibreNodeVO.setSourceIp(showProbeIpMap.get(fibreNodeVO.getSourceIp()));
                }
                if (null != showDestIpMap.get(fibreNodeVO.getDestIp())) {
                    fibreNodeVO.setName(StringUtils.isNotBlank(fibreNodeVO.getDestIpName()) ? fibreNodeVO.getDestIpName() + "\n" + showDestIpMap.get(fibreNodeVO.getDestIp()) : "" + showDestIpMap.get(fibreNodeVO.getDestIp()));
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS, pathFibreTopologyVO);
    }

    /**
     * 处理纤维图线长度
     */
    private Double handleFibreTopoLineLengthPercentage() {
        //处理纤维图线长度
        List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("fibreTopoLinePercentage");
        Double fibreTopoLineLengthPercentage = null;
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            fibreTopoLineLengthPercentage = StringUtils.isNotBlank(sysDataTables.get(0).getValue()) ? Double.parseDouble(sysDataTables.get(0).getValue()) : null;
        }
        return fibreTopoLineLengthPercentage;
    }

    private Double handleDashFibreTopoLineLengthPercentage() {
        //处理纤维图线长度
        List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("dashFibreTopoLinePercentage");
        Double fibreTopoLineLengthPercentage = null;
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            fibreTopoLineLengthPercentage = StringUtils.isNotBlank(sysDataTables.get(0).getValue()) ? Double.parseDouble(sysDataTables.get(0).getValue()) : null;
        }
        return fibreTopoLineLengthPercentage;
    }

    private List<Integer> getFilterTaskIds(String filterTaskId) {
        // 已被过滤任务
        if (StringUtils.isNotEmpty(filterTaskId)) {
            String[] split = filterTaskId.split(",");
            List<Integer> filterTaskIds = new ArrayList<>(split.length);
            for (String id : split) {
                if (Objects.nonNull(id) && !Objects.equals(id, "null")) {
                    filterTaskIds.add(Integer.parseInt(id));
                }
            }
            return filterTaskIds;
        }
        return Collections.EMPTY_LIST;
    }

    /**
     * 构造正常展示结构
     */
    private PathFibreTopologyVO getNormalPathFibreTopologyVO(Map<String, List<VPathTopoTaskVO>> map, Boolean shrinkFlag) {
        int normalSta = 1000;
        PathFibreTopologyVO pathFibreTopologyVO;
        pathFibreTopologyVO = new PathFibreTopologyVO();
        // 多个源
        List<FibreSourceVO> sourceVOS = new ArrayList<>();
        for (Map.Entry<String, List<VPathTopoTaskVO>> entry : map.entrySet()) {
            // 每个源下任务
            List<FibreNodeVO> fibreNodeVOS = new ArrayList<>();
            String sourceName = entry.getKey();
            List<VPathTopoTaskVO> vos = entry.getValue();
            if (CollectionUtils.isEmpty(vos)) {
                continue;
            }
            for (VPathTopoTaskVO m : vos) {
                if (shrinkFlag && m.getState() == normalSta) {
                    continue;
                }
                Integer state = m.getState();
                FibreNodeVO vo = new FibreNodeVO();
                vo.setName((Objects.isNull(m.getDestIpName()) ? "" : m.getDestIpName()) + "\n" + m.getDestIp());
                if (Objects.nonNull(state) && state <= 4) {
                    vo.setReportIds(m.getAlarmIds());
                    vo.setTaskId(m.getId());
                    vo.setSourceIp(m.getSourceIp());
                } else {
                    vo.setTaskId(m.getId());
                    vo.setSourceIp(m.getSourceIp());
                }
                vo.setConfigType(m.getConfigType());
                vo.setDestIp(m.getDestIp());
                vo.setDestIpName(m.getDestIpName());
                vo.setState(state);
                vo.setCreateTs(m.getCreateTime());
                vo.setKey(m.getDestIp() + "_" + vo.getTaskId());
                fibreNodeVOS.add(vo);
            }
            if (shrinkFlag) {
                long alarmCount = vos.stream().filter(s -> s.getState() == normalSta).count();
                if (alarmCount != 0) {
                    fibreNodeVOS.add(fibreNodeVOS.size(), new FibreNodeVO(alarmCount + localeMessage.getMessage("pathtopo.indivual"), normalSta));
                }
            }
            Set<FibreNodeVO> set = new LinkedHashSet<>();
            set.addAll(fibreNodeVOS);
            // 单个源
            FibreSourceVO vo = new FibreSourceVO();
            vo.setName(sourceName);
            vo.setKey(sourceName);
            vo.setChildren(new ArrayList<>(fibreNodeVOS));
            sourceVOS.add(vo);
        }
        pathFibreTopologyVO.setChildren(sourceVOS);
        return pathFibreTopologyVO;
    }

    /*@Override
    public VTopoData getPathTopoData(String linkIds, String devIp, List<String> ipList) {
        //查询时延丢包流速
        VTopoData topoData = null;
        VTopoData topoFlowData = null;
        for (String ips : ipList) {
            String[] ipArr = ips.split("-");
            String preIp = ipArr[0];
            String curIp = ipArr[1];
            VTopoData pathTopoData = clickPathTopoDao.getPathTopoData(getSql(preIp, curIp, linkIds));
            VTopoData pathTopoFlowData = clickPathTopoDao.getPathTopoFlowData(devIp, preIp, curIp);

            if (topoData == null) {
                topoData = pathTopoData;
            } else {
                if (pathTopoData != null) {
                    topoData = topoData.getCreateTs() > pathTopoData.getCreateTs() ? topoData : pathTopoData;
                }
            }
            if (topoFlowData == null) {
                topoFlowData = pathTopoFlowData;
            } else {
                if (pathTopoData != null) {
                    topoFlowData = topoFlowData.getCreateTs() > pathTopoFlowData.getCreateTs() ? topoFlowData : pathTopoFlowData;
                }
            }

        }


        VTopoData data = new VTopoData();
        if (Objects.nonNull(topoData)) {
            data.setDelay(topoData.getDelay());
            data.setLossRate(topoData.getLossRate());
            data.setCurIp(topoData.getCurIp());
            data.setPreIp(topoData.getPreIp());
        }
        if (Objects.nonNull(topoFlowData)) {
            data.setFlowIntoSpeed(topoFlowData.getFlowIntoSpeed());
            data.setFlowOutSpeed(topoFlowData.getFlowOutSpeed());
            data.setCurIp(topoFlowData.getCurIp());
            data.setPreIp(topoFlowData.getPreIp());
        }
        return data;
    }*/

    @Override
    public VNodeTopologyResult getPathTopologyResult(List<Integer> orgIds, Integer creatorId, Integer topologyId, Boolean flagT, User user, Double width, Double height, Integer pathTopoCoorType, Integer pathtopoType) throws IOException, ClassNotFoundException {
        PathTopoQueryServiceHandle queryServiceHandle = null;
        long startA = System.currentTimeMillis();
        try {
            getStarMap();
            maxy = 100.0;
            //查询该机构或该用户的拓扑
            VNodeTopologyResult result = new VNodeTopologyResult();
            result.setNodeList(new LinkedList<>());
            result.setNodeRouteList(new LinkedList<>());
            result.setConfigShowField("all");

            // 如果为null，就直接返回空
            if (Objects.isNull(topologyId)) {
                return result;
            }

            VPathTopologyVo topoId = pathTopoDao.getTopoId(orgIds, creatorId, topologyId);
            log.info("查询原始数据耗DDD时=" + (System.currentTimeMillis() - startA));
            if (Objects.isNull(topoId)) {
                return result;
            }
            // 如果是 仪表盘的路径拓扑 并且 图形的布局字段值为空。就默认设置个布局方式。
            if (Objects.nonNull(pathTopoCoorType) && BaseConstant.FIGURE_2 == pathTopoCoorType && StringUtils.isBlank(topoId.getLayoutModel())) {
                topoId.setLayoutModel(STRING_0);
            }
            /*这个判断是处理仪表盘选择样式:2是仪表盘的路径拓扑，0是拓扑管理的路径拓扑，如果是2仪表盘的路径拓扑样式由仪表盘那边选择的样式控制
            pathtopoType路径拓扑样式 1：拓扑图-横向 2：纤维图-横向，3:拓扑图-竖向，4:拓扑图斥力，5:纤维图-竖向*/
            boolean dashboardAndTopoLayoutModelIsSame = false;
            if (BaseConstant.FIGURE_2 == pathTopoCoorType && null != pathtopoType) {
                String topoLayoutModel = topoId.getLayoutModel();
                topoId.setLayoutModel(StringUtils.isNotBlank(DashboardPathTopoLayoutModelEnum.lable(pathtopoType)) ? DashboardPathTopoLayoutModelEnum.lable(pathtopoType) : "0");
                String dashboardLayoutModel = topoId.getLayoutModel();
                if (StringUtils.isNotBlank(topoLayoutModel) && StringUtils.isNotBlank(dashboardLayoutModel)) {
                    if (topoLayoutModel.equals(dashboardLayoutModel)) {
                        dashboardAndTopoLayoutModelIsSame = true;
                    }
                }
            }
            // 这只显示字段配置
            result.setConfigShowField(StringUtils.defaultIfBlank(topoId.getConfigShowField(), "all"));
            Map<String, String> showProbeIpMap = new HashMap<>();
            Map<String, String> showDestIpMap = new HashMap<>();
            // add by zyt 20230329 start+
            if (Objects.nonNull(flagT) && flagT) {
                // 路径拓扑的分组
                List<Integer> groupIds = ListUtils.StringToList(topoId.getGroupIds());
                Integer count = 0;
                List<Integer> filterTaskIds = getFilterTaskIds(topoId.getFilterTaskId());
                if (null != topoId.getManageMode() && 1 == topoId.getManageMode()) {
                    // 查询拓扑-管理类型是任务的所有任务
                    count = pathTopoDao.queryTaskPropTaskCount(filterTaskIds, groupIds, topoId.getId());
                } else if (null != topoId.getManageMode() && 0 == topoId.getManageMode()) {
                    // 查询拓扑-管理类型是分组的所有任务
                    count = pathTopoDao.queryPropTaskCount(filterTaskIds, groupIds, topoId.getId());
                }
                if ((count > FIGURE_50 && topoId.getFiberRoutineModel() == null) || (topoId.getFiberRoutineModel() != null && topoId.getFiberRoutineModel() == 1)) {
                    // 只有大于50个的时候才是默认进来纤维图
                    // 端到端没有纤维图
                    // 1 代表就是纤维图
                    result.setShowFlag(STRING_1);
                    return result;
                }
            }
            log.info("查询原始数据耗CCC时=" + (System.currentTimeMillis() - startA));
            // 创建线程池
            createPathTopoQueryServiceThreadPool();
            queryServiceHandle = new PathTopoQueryServiceHandle(pathTopoDao, clickPathTopoDao, pathTopoServiceExt, executor);
            log.info("查询原始数据耗EEE时=" + (System.currentTimeMillis() - startA));
            List<LinkRoutePath> beforeRoutePathList = null;
            //拓扑图-管理方式-存在任务和分组（0分组,1任务,2端到端）
            if (null != topoId.getManageMode() && 1 == topoId.getManageMode()) {
                beforeRoutePathList = pathTopoDao.getTaskLinkRoutePath(orgIds, creatorId, topoId.getId(), topoId.getFilterTaskId());
            } else if (null != topoId.getManageMode() && 2 == topoId.getManageMode()) {
                // 调用端到端拓扑图
                List<VNodeRouteVo> vNodeRouteVos1 = new ArrayList<>();
                List<VNodesVo> vNodesVos1 = new ArrayList<>();
                List<LinkRoutePath> routePathList = new ArrayList<>();
                if (StringUtils.isNotBlank(topoId.getFilterTaskId())) {
                    List<String> taskIds = Arrays.asList(topoId.getFilterTaskId().split(","));
                    topoId.setFilterTaskId(taskIds.stream().distinct().collect(Collectors.joining(",")));
                }
                List<Integer> peerTaskIdList = new ArrayList<>();
                getPeerToPeerData(topoId.getFilterTaskId(), routePathList, user, vNodeRouteVos1, vNodesVos1, topoId, peerTaskIdList);

                if (ObjectUtils.isEmpty(vNodesVos1)) {
                    VNodeTopologyResult vNodeTopologyResultnew = new VNodeTopologyResult();
                    vNodeTopologyResultnew.setFaultFlag(topoId.getFaultFlag());
                    return vNodeTopologyResultnew;
                }
                Map<String, String> probeIpMap = new HashMap<>();
                List<Map<Integer, List<String>>> linkIdAndNodeIps = new LinkedList<>();
                Map<Integer, Integer> taskDestTypeMap = new HashMap<>();
                for (int x = 0, routePathListSize = routePathList.size(); x < routePathListSize; x++) {
                    showProbeIpMap.put(routePathList.get(x).getProbeIp(), routePathList.get(x).getShowProbeIp());
                    showDestIpMap.put(routePathList.get(x).getDestIp(), routePathList.get(x).getShowDestIp());
                    LinkRoutePath routePath = routePathList.get(x);
                    String path = routePath.getRoutePath();
                    String[] ipArr = path.split(",");
                    Map<Integer, List<String>> linkIdAndNodeIp = new HashMap<>(12);
                    linkIdAndNodeIp.put(routePath.getLinkId(), Lists.newArrayList(ipArr));
                    linkIdAndNodeIps.add(linkIdAndNodeIp);
                    taskDestTypeMap.put(routePath.getLinkId(), routePath.getTaskDestType());

                    String probeIp = routePath.getProbeIp();
                    if (null == probeIpMap.get(probeIp)) {
                        probeIpMap.put(probeIp, probeIp);
                    }
                }
                // 生成节点坐标 无缩放数据 第一次进入
                PathTopologyCoordinateQuery query = new PathTopologyCoordinateQuery();
                query.setUserId(user.getId());
                query.setPathTopologyId(topologyId);
                query.setPathTopoCoorType(null != pathTopoCoorType ? pathTopoCoorType : 0);
                //找出routePathList里面的所有公共链路
                //所有目标链路
                Map<String, Map<String, List<String>>> destLinkMap = new HashMap<>();
                Map<String, Set<String>> otherIp = new HashMap<>();
                routePathList.forEach(it -> {
                    if (!destLinkMap.containsKey(it.getProbeIp())) {
                        destLinkMap.put(it.getProbeIp(), new HashMap<>());
                    }
                    if (!otherIp.containsKey(it.getProbeIp())) {
                        otherIp.put(it.getProbeIp(), new HashSet<>());
                    }
                    String[] arr = it.getRoutePath().split(",");
                    if (arr.length >= 2) {
                        if (!destLinkMap.get(it.getProbeIp()).containsKey(arr[arr.length - 2])) {
                            destLinkMap.get(it.getProbeIp()).put(arr[arr.length - 2], new ArrayList<>());
                        }
                        destLinkMap.get(it.getProbeIp()).get(arr[arr.length - 2]).add(arr[arr.length - 1]);
                    }
                    if (arr.length > 2) {
                        otherIp.get(it.getProbeIp()).addAll(Arrays.asList(arr).subList(0, arr.length - 2));
                    }
                });
                List<String> getherCodes = routePathList.stream().map(LinkRoutePath::getProbeCode).distinct().collect(Collectors.toList());
                // 查询路径拓扑加载时延流量周期配置 分钟数
                Integer pathTopoDelayLossFlowMinute = getPathTopoDelayLossFlowMinute();
                // 执行线程查询数据
                queryServiceHandle.execOrgIdsQuery(orgIds, null, pathTopoDelayLossFlowMinute, getherCodes);

                //查询所有告警路径
                List<VFaultIpVo> faultIpVos = queryServiceHandle.getAlarmMap();
                Map<String, Integer> deviceTypeMap = queryServiceHandle.getDeviceTypeMap();
                handleFaultInfo(vNodesVos1, vNodeRouteVos1, faultIpVos, true);
                Map<String, List<String>> allShrinkIp = new HashMap<>();
                Map<String, Map<String, List<String>>> newDestLinkMap = new HashMap<>();
                //找出所有的目标节点后，找出大于12个连接的节点
                for (String probeIp : destLinkMap.keySet()) {
                    newDestLinkMap.put(probeIp, new HashMap<>());
                    allShrinkIp.put(probeIp, new ArrayList<>());
                    for (String ip : destLinkMap.get(probeIp).keySet()) {
                        if (destLinkMap.get(probeIp).get(ip).size() >= 60) {//可能需要收缩
                            //判断这个ip是否在其他路径的中间出现过（不是倒数第二跳），如果出现过则不收缩
                            if (!otherIp.get(probeIp).contains(ip)) { //没有出现过，收缩
                                newDestLinkMap.get(probeIp).put(ip, destLinkMap.get(probeIp).get(ip));
                                allShrinkIp.get(probeIp).addAll(destLinkMap.get(probeIp).get(ip));
                            }
                        }
                    }
                }

                //需要收缩的二层节点已经找到，找需要被收缩的节点
                List<VNodesVo> allList = handleAlgorithmVNodesVi(vNodesVos1, routePathList, allShrinkIp, newDestLinkMap);
                handleBreakNodePreviousStarNodeShow(vNodeRouteVos1, vNodesVos1);
                //处理坐标数据
                PathTopologyLocXLocYMinMax pathTopologyLocXLocYMinMax = handleCoordinatesData(topologyId, user, width, height, vNodesVos1, routePathList, probeIpMap, query, allList, pathTopoCoorType, topoId.getLayoutModel(), dashboardAndTopoLayoutModelIsSame);
                //处理中断后的节点显示灰色节点
//            handleInterruptShowGrayNode(linkIdAndNodeIps, vNodesVos1, vNodeRouteVos1);
                /*handleInterruptShowGrayNode(faultIpVos, vNodesVos1, vNodeRouteVos1, linkIdAndNodeIps);*/
                if (!CollectionUtils.isEmpty(vNodeRouteVos1)) {
                    List<VNodeRouteVo> vNodeRouteVosList = new ArrayList<>();
                    for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
                        if (StringUtils.isNotBlank(vNodeRouteVo.getSourceIp()) && StringUtils.isNotBlank(vNodeRouteVo.getTargetIp())) {
                            if (!("*").equals(vNodeRouteVo.getSourceIp()) && vNodeRouteVo.getSourceIp().equals(vNodeRouteVo.getTargetIp())) {
                                continue;
                            }
                        }
                        vNodeRouteVosList.add(vNodeRouteVo);
                    }
                    vNodeRouteVos1 = vNodeRouteVosList;
                }
                //处理图标逻辑
                handleIconShowType(taskDestTypeMap, vNodesVos1, orgIds, showProbeIpMap, showDestIpMap,deviceTypeMap);
                //背景图
                byte[] backgroundImage = handleBackgroundImage(topoId);
                //处理拓扑图分布

                getLayoutModel(topoId, routePathList, vNodesVos1);
                //查询路径拓扑定位
                PathTopologyCoordinate pathTopologyCoordinate = handleTopologyPositionAndNodeCount(topologyId, user, vNodeRouteVos1, allShrinkIp, allList, pathTopoCoorType);
//                handlePeerStarNode(peerTaskIdList,allList,vNodeRouteVos1,routePathList);
                handleIsUseCoordinate(width, height, allList, pathTopologyLocXLocYMinMax, pathTopoCoorType);
                // 设置探针离线状态值，端到端不需要设置探针红色
//                settingProbeOffline(allList);
                if (null != pathTopologyCoordinate) {
                    pathTopologyCoordinate.setPeertopeerTopology(true);
                    VNodeTopologyResult vNodeTopologyResult = new VNodeTopologyResult(allList, vNodeRouteVos1, topoId.getFaultFlag(), topoId.getLayoutModel(), pathTopologyCoordinate, backgroundImage, pathTopologyLocXLocYMinMax, topoId.getMaxNodeHopsNum());
                    vNodeTopologyResult.setConfigShowField(result.getConfigShowField());
                    return vNodeTopologyResult;
                }
                PathTopologyCoordinate pathTopologyCoordinateTemp = new PathTopologyCoordinate();
                pathTopologyCoordinateTemp.setPeertopeerTopology(true);
                VNodeTopologyResult vNodeTopologyResult = new VNodeTopologyResult(allList, vNodeRouteVos1, topoId.getFaultFlag(), topoId.getLayoutModel(), pathTopologyCoordinateTemp, backgroundImage, pathTopologyLocXLocYMinMax, topoId.getMaxNodeHopsNum());
                vNodeTopologyResult.setConfigShowField(result.getConfigShowField());
                return vNodeTopologyResult;

            } else {
                beforeRoutePathList = pathTopoDao.getLinkRoutePath(orgIds, creatorId, topoId.getId(), topoId.getFilterTaskId());
            }
            if (CollectionUtils.isEmpty(beforeRoutePathList)) {
                return result;
            }
            List<LinkRoutePath> routePathList = null;
            log.info("查询原始数据耗BBB时=" + (System.currentTimeMillis() - startA));
            if (1 == topoId.getFaultFlag()) {
                List<Integer> faultIpVosTemp = pathTopoServiceExt.queryAlarmRouteList(orgIds);
                routePathList = beforeRoutePathList.stream().filter(route -> faultIpVosTemp.contains(route.getLinkId())).collect(Collectors.toList());
            } else {
                routePathList = beforeRoutePathList;
            }

            if (CollectionUtils.isEmpty(routePathList)) {
                result.setFaultFlag(topoId.getFaultFlag());
                return result;
            }
            //限制节点数量,默认5000,配置在数据库中
            int nodeTotalNum = routePathList.stream().map(LinkRoutePath::getRoutePath).filter(StringUtils::isNotBlank)
                    .map(path -> path.replaceAll(",,", ",")).mapToInt(path -> path.split(",").length).sum();
            //查询字典表对比
            List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("pathTopoLoadDurationAndNodeNum");
            Integer loadMaxNodeNum = BaseConstant.FIGURE_5000;
            if (!CollectionUtils.isEmpty(sysDataTables)) {
                //设置放大缩小比例
                for (SysDataTable sysDataTable : sysDataTables) {
                    if (("loadNodeNum").equals(sysDataTable.getLable())) {
                        loadMaxNodeNum = Integer.parseInt(sysDataTable.getValue());
                    }
                }
            }
            if (nodeTotalNum>loadMaxNodeNum) {
                result.setFaultFlag(topoId.getFaultFlag());
                return result;
            }

            // 查询路径拓扑加载时延流量周期配置 分钟数
            Integer pathTopoDelayLossFlowMinute = getPathTopoDelayLossFlowMinute();
            // 创建线程池
//            createPathTopoQueryServiceThreadPool();
//            queryServiceHandle = new PathTopoQueryServiceHandle(pathTopoDao, clickPathTopoDao, pathTopoServiceExt, executor);
            List<Integer> linkIds = routePathList.stream().map(LinkRoutePath::getLinkId).collect(Collectors.toList());
            List<String> getherCodes = routePathList.stream().map(LinkRoutePath::getProbeCode).distinct().collect(Collectors.toList());
            log.info("查询原始数据耗AAA时=" + (System.currentTimeMillis() - startA));
            // 执行线程查询数据
            queryServiceHandle.execOrgIdsQuery(orgIds, linkIds, pathTopoDelayLossFlowMinute, getherCodes);
            // 执行第二个任务
            /*queryServiceHandle.execLinkIdsQuery(linkIds, delayPacketLossFlowQueryHour);*/
            queryServiceHandle.execRoutePathListQuery(routePathList, pathTopoDelayLossFlowMinute);
            Integer appearNum = topoId.getAppearNum();
            List<VNodeRouteVo> vNodeRouteVos = new LinkedList<>();

            Map<String, VNodesVo> nodeMap = new LinkedHashMap<>();
            HashMap<String, VNodeRouteVo> nodeRouteVoMap = new LinkedHashMap<>();
            List<String> starList = new LinkedList<>();

            List<String> probeList = new LinkedList<>();
            Map<String, VPathTopoInterfaceVo> interfaceVoHashMap = new LinkedHashMap<>();
            Map<String, TopoNameIp> deviceNameIpMap = new LinkedHashMap<>();

            Map<String, TopoNameIp> destNameIpMap = new LinkedHashMap<>();
            /*destNameIpList = removeNull(destNameIpList);*/
            /*deviceNameIpList = removeNull(deviceNameIpList);*/
            List<Map<Integer, List<String>>> linkIdAndNodeIps = new LinkedList<>();
            log.info("查询原始数据耗时=" + (System.currentTimeMillis() - startA));
            long startU = System.currentTimeMillis();
            Map<String, RouteParaQuery> linkMap = queryServiceHandle.getLinkMap();
            log.info("查询异步1数据耗时=" + (System.currentTimeMillis() - startU));
            long startUU = System.currentTimeMillis();
            Map<String, RoutePathFlow> fMap = queryServiceHandle.getFlowMap();
            log.info("查询异步2数据耗时=" + (System.currentTimeMillis() - startUU));
            long startUUU = System.currentTimeMillis();
            Map<String, RoutePathFlow> dedicatedLineFlowMap = queryServiceHandle.getDedicatedLineFlowMap();
            log.info("查询异步3数据耗时=" + (System.currentTimeMillis() - startUUU));
            long startUUUU = System.currentTimeMillis();
            List<SpecialDataOperatorCache> specialDataOperatorList = queryServiceHandle.getSpecialDataOperatorList();
            log.info("查询异步4数据耗时=" + (System.currentTimeMillis() - startUUUU));
            long startUUUUU = System.currentTimeMillis();
            Map<String, Integer> deviceTypeMap = queryServiceHandle.getDeviceTypeMap();
            log.info("查询异步5数据耗时=" + (System.currentTimeMillis() - startUUUUU));
            //查询所有告警路径
            long startUUUUUU = System.currentTimeMillis();
            List<VFaultIpVo> faultIpVos = queryServiceHandle.getAlarmMap();
            log.info("查询异步6数据耗时=" + (System.currentTimeMillis() - startUUUUUU));
            //判断是否中断  add by zyt start 20230413
            // key 为 routeId+节点的Ip
            long startUUUUUUU = System.currentTimeMillis();
            Map<String, Integer> dataMap = handleLinkDeviceTypeMap(linkIds);
            log.info("查询异步7数据耗时=" + (System.currentTimeMillis() - startUUUUUUU));
            // add by zyt end 20230413
//        找到当前组织下所有 专线
            /*List<String> specialLines = getSpecialLines(orgIds);*/
            //处理是否是专线和专线运营商名称
            long startUUUUUUUU = System.currentTimeMillis();
            SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndOperatorNameMap(orgIds,specialDataOperatorList);
            log.info("查询异步8数据耗时=" + (System.currentTimeMillis() - startUUUUUUUU));
            log.info("查询异步数据耗时=" + (System.currentTimeMillis() - startU));
            Map<Integer, Integer> taskDestTypeMap = new HashMap<>();
            // 查询虚拟节点
            List<Integer> linkIdList = new ArrayList<>();
            List<String> ipList = new ArrayList<>();
            for (LinkRoutePath linkRoutePath : routePathList) {
                showProbeIpMap.put(linkRoutePath.getProbeIp(), linkRoutePath.getShowProbeIp());
                showDestIpMap.put(linkRoutePath.getDestIp(), linkRoutePath.getShowDestIp());
                linkIdList.add(linkRoutePath.getLinkId());
                List<String> ipArr = Lists.newArrayList(linkRoutePath.getRoutePath().split(","));
                ipList.add(ipArr.get(ipArr.size() - 1));
            }
            long startP = System.currentTimeMillis();
            Map<String, NodeIpDeviceName> nodeDeviceMap = pathTopoServiceExt.queryVirtualHostNodes(linkIdList, ipList, orgIds);
            log.info("查询虚拟节点数据耗时=" + (System.currentTimeMillis() - startP));
            for (LinkRoutePath linkRoutePath : routePathList) {
                if (nodeDeviceMap == null) {
                    break;
                }
                taskDestTypeMap.put(linkRoutePath.getLinkId(), linkRoutePath.getTaskDestType());
                if (StringUtils.isBlank(linkRoutePath.getRoutePath())) {
                    continue;
                }
                Integer linkId = linkRoutePath.getLinkId();
                if (linkId == null) {
                    continue;
                }
                List<String> ipArr = Lists.newArrayList(linkRoutePath.getRoutePath().split(","));
                NodeIpDeviceName nodeIpDeviceNameVirtualNode = nodeDeviceMap.get(linkId + "");
                if (nodeIpDeviceNameVirtualNode != null) {
                    linkRoutePath.setVirtualNode(1);
                    linkRoutePath.setVirtualNodeAliases(nodeIpDeviceNameVirtualNode.getDeviceName());
                    // 默认生成一个无效的IP地址，主要防止算法乱连线 (生成的IP最后一位默认为 -9999)
                    String path = linkRoutePath.getProbeId() + "_" + ipArr.get(ipArr.size() - 2) + "_" + linkRoutePath.getDestIp() + "_" + STRING_INVALID;
                    ipArr.add(ipArr.size() - 1, path);
                    linkRoutePath.setRoutePath(StringUtils.join(ipArr, ","));
                }
            }
            log.info("查询组织和路径拓扑信息数据耗时=" + (System.currentTimeMillis() - startA));
            long startB = System.currentTimeMillis();
            //路径最大节点跳数
            Integer maxNodeHopsNum = 0;
            Map<String, String> probeIpMap = new HashMap<>();
            //处理路径节点生成节点信息和线路信息
            maxNodeHopsNum = getMaxNodeHopsNum(orgIds, routePathList, probeIpMap, probeList, interfaceVoHashMap, deviceNameIpMap, destNameIpMap, linkIdAndNodeIps, topoId, faultIpVos, dataMap, nodeMap, starList, nodeRouteVoMap, specialDataMatchConfig, linkMap, fMap, dedicatedLineFlowMap, maxNodeHopsNum, vNodeRouteVos);
            List<VNodesVo> vNodesVos1 = removeNode(new ArrayList<>(nodeMap.values()));
            List<VNodeRouteVo> vNodeRouteVos1 = new ArrayList<>(nodeRouteVoMap.values());
            //把线路重合和交叉的所有linkid赋值到节点上
//            handleVNodesVoLinkIds(vNodesVos1, newNodeLinkMap);
            //List<VFaultIpVo> faultIpVos = pathTopoServiceExt.queryAlarmList(orgIds, Lists.newArrayList(ips));
//            List<VFaultIpVo> faultIpVos = queryServiceHandle.getAlarmMap();
            // 处理告警信息
            handleFaultInfo(vNodesVos1, vNodeRouteVos1, faultIpVos, false);
            // 处理不可用节点线上的显示信息,暂时注释，前端有更好的解决方法了
//            handleNotAvailableNodeIndicatorInfo(vNodeRouteVos1,linkMap,fMap);

            if (vNodesVos1.size() > appearNum) {
                //判断收缩
                //处理节点层级,如果该节点有多个层级，保留最大的
                vNodesVos1.stream().filter(vNodesVo -> {
                    List<Integer> levelList = vNodesVo.getLevel();
                    return Objects.nonNull(vNodesVo) && levelList.size() > 1;
                }).forEach(vNodesVo -> {
                    Integer max = Collections.max(vNodesVo.getLevel());
                    vNodesVo.setLevel(Lists.newArrayList(max));
                });
                shrink(vNodesVos1, vNodeRouteVos1, appearNum);
            }
            log.info("查询循环组装数据和节点故障信息数据耗时=" + (System.currentTimeMillis() - startB));
            long startC = System.currentTimeMillis();
            // 生成节点坐标 无缩放数据 第一次进入
            PathTopologyCoordinateQuery query = new PathTopologyCoordinateQuery();
            query.setUserId(user.getId());
            query.setPathTopologyId(topologyId);
            //找出routePathList里面的所有公共链路
            //所有目标链路
            Map<String, Map<String, List<String>>> destLinkMap = new HashMap<>();
            Map<String, Set<String>> otherIp = new HashMap<>();
            routePathList.forEach(it -> {
                if (!destLinkMap.containsKey(it.getProbeIp())) {
                    destLinkMap.put(it.getProbeIp(), new HashMap<>());
                }
                if (!otherIp.containsKey(it.getProbeIp())) {
                    otherIp.put(it.getProbeIp(), new HashSet<>());
                }
                String[] arr = it.getRoutePath().split(",");
                if (arr.length >= 2 && !arr[arr.length - 2].equals("*")) {
                    if (!destLinkMap.get(it.getProbeIp()).containsKey(arr[arr.length - 2])) {
                        destLinkMap.get(it.getProbeIp()).put(arr[arr.length - 2], new ArrayList<>());
                    }
                    destLinkMap.get(it.getProbeIp()).get(arr[arr.length - 2]).add(arr[arr.length - 1]);
                }
                if (arr.length > 2) {
                    otherIp.get(it.getProbeIp()).addAll(Arrays.asList(arr).subList(0, arr.length - 2));
                }
            });
            Map<String, List<String>> allShrinkIp = new HashMap<>();
            Map<String, Map<String, List<String>>> newDestLinkMap = new HashMap<>();
            //找出所有的目标节点后，找出大于12个连接的节点
            for (String probeIp : destLinkMap.keySet()) {
                newDestLinkMap.put(probeIp, new HashMap<>());
                allShrinkIp.put(probeIp, new ArrayList<>());
                for (String ip : destLinkMap.get(probeIp).keySet()) {
                    if (destLinkMap.get(probeIp).get(ip).size() >= 60) {//可能需要收缩
                        //判断这个ip是否在其他路径的中间出现过（不是倒数第二跳），如果出现过则不收缩
                        if (!otherIp.get(probeIp).contains(ip)) { //没有出现过，收缩
                            newDestLinkMap.get(probeIp).put(ip, destLinkMap.get(probeIp).get(ip));
                            allShrinkIp.get(probeIp).addAll(destLinkMap.get(probeIp).get(ip));
                        }
                    }
                }
            }
            log.info("查询目录路径数据耗时=" + (System.currentTimeMillis() - startC));
            //需要收缩的二层节点已经找到，找需要被收缩的节点
            long startD = System.currentTimeMillis();
            List<VNodesVo> allList = handleAlgorithmVNodesVi(vNodesVos1, routePathList, allShrinkIp, newDestLinkMap);
            log.info("查询算法数据耗时=" + (System.currentTimeMillis() - startD));
            long startE = System.currentTimeMillis();
            handleBreakNodePreviousStarNodeShow(vNodeRouteVos1, vNodesVos1);
            log.info("查询路径拓扑前面节点星号数据耗时=" + (System.currentTimeMillis() - startE));
            //处理坐标系数
            long startF = System.currentTimeMillis();
            PathTopologyLocXLocYMinMax pathTopologyLocXLocYMinMax = handleCoordinatesData(topologyId, user, width, height, vNodesVos1, routePathList, probeIpMap, query, allList, pathTopoCoorType, topoId.getLayoutModel(), dashboardAndTopoLayoutModelIsSame);
            log.info("查询路径拓扑最大最小坐标数据耗时=" + (System.currentTimeMillis() - startF));
            //处理中断后的节点显示灰色节点
//            handleInterruptShowGrayNode(linkIdAndNodeIps, vNodesVos1, vNodeRouteVos1);
            long startG = System.currentTimeMillis();
            handleInterruptShowGrayNode(faultIpVos, vNodesVos1, vNodeRouteVos1, linkIdAndNodeIps);
            if (!CollectionUtils.isEmpty(vNodeRouteVos1)) {
                List<VNodeRouteVo> vNodeRouteVosList = new ArrayList<>();
                for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
                    if (StringUtils.isNotBlank(vNodeRouteVo.getSourceIp()) && StringUtils.isNotBlank(vNodeRouteVo.getTargetIp())) {
                        if (!("*").equals(vNodeRouteVo.getSourceIp()) && vNodeRouteVo.getSourceIp().equals(vNodeRouteVo.getTargetIp())) {
                            continue;
                        }
                    }
                    vNodeRouteVosList.add(vNodeRouteVo);
                }
                vNodeRouteVos1 = vNodeRouteVosList;
            }
            log.info("查询路径拓扑节点灰色显示数据耗时=" + (System.currentTimeMillis() - startG));
            long startH = System.currentTimeMillis();
            //处理图标逻辑
            handleIconShowType(taskDestTypeMap, allList, orgIds, showProbeIpMap, showDestIpMap,deviceTypeMap);
            log.info("处理图标类型查询耗时=" + (System.currentTimeMillis() - startH));
            long startI = System.currentTimeMillis();
            //背景图
            byte[] backgroundImage = handleBackgroundImage(topoId);
            //处理拓扑图分布
            getLayoutModel(topoId, routePathList, allList);
            log.info("处理拓扑图分布查询耗时=" + (System.currentTimeMillis() - startI));
            long startL = System.currentTimeMillis();
            //查询路径拓扑定位和节点数量
            PathTopologyCoordinate pathTopologyCoordinate = handleTopologyPositionAndNodeCount(topologyId, user, vNodeRouteVos1, allShrinkIp, allList, pathTopoCoorType);
            //重新处理*节点
            if (beforeRoutePathList.size() > 0) {
//                handleStarNode(beforeRoutePathList.stream().map(LinkRoutePath::getTaskId).collect(Collectors.toList()), allList, vNodeRouteVos1, beforeRoutePathList);
                handleStarNode2(faultIpVos, allList, vNodeRouteVos1, beforeRoutePathList);
            }
            //处理拉伸后文本靠右展示
            if (allList.size() > 0) {
                handleTextRightShow(allList, vNodeRouteVos1);
            }
            //处理仪表盘的路径拓扑坐标是否在画布内，如果是则使用后端节点坐标，否则使用前端节点坐标
            handleIsUseCoordinate(width, height, allList, pathTopologyLocXLocYMinMax, pathTopoCoorType);
            // 设置探针离线状态值
            settingProbeOffline(allList);
            log.info("路径节点坐标信息查询耗时=" + (System.currentTimeMillis() - startL));
            log.info("查询所有数据耗时=" + (System.currentTimeMillis() - startA));
            if (null != pathTopologyCoordinate) {
                VNodeTopologyResult vNodeTopologyResult = new VNodeTopologyResult(allList, vNodeRouteVos1, topoId.getFaultFlag(), topoId.getLayoutModel(), pathTopologyCoordinate, backgroundImage, pathTopologyLocXLocYMinMax, maxNodeHopsNum);
                vNodeTopologyResult.setConfigShowField(result.getConfigShowField());
                return vNodeTopologyResult;
            }
            VNodeTopologyResult vNodeTopologyResult = new VNodeTopologyResult(allList, vNodeRouteVos1, topoId.getFaultFlag(), topoId.getLayoutModel(), backgroundImage, pathTopologyLocXLocYMinMax, maxNodeHopsNum);
            vNodeTopologyResult.setConfigShowField(result.getConfigShowField());
            return vNodeTopologyResult;
        } catch (Exception e) {
            throw e;
        } finally {
            if (queryServiceHandle != null) {
                queryServiceHandle.clear();
            }
        }
    }

    private Integer getMaxNodeHopsNum(List<Integer> orgIds, List<LinkRoutePath> routePathList, Map<String, String> probeIpMap, List<String> probeList, Map<String, VPathTopoInterfaceVo> interfaceVoHashMap, Map<String, TopoNameIp> deviceNameIpMap, Map<String, TopoNameIp> destNameIpMap, List<Map<Integer, List<String>>> linkIdAndNodeIps, VPathTopologyVo topoId, List<VFaultIpVo> faultIpVos, Map<String, Integer> dataMap, Map<String, VNodesVo> nodeMap, List<String> starList, HashMap<String, VNodeRouteVo> nodeRouteVoMap, SpecialDataMatchConfig specialDataMatchConfig, Map<String, RouteParaQuery> linkMap, Map<String, RoutePathFlow> fMap, Map<String, RoutePathFlow> dedicatedLineFlowMap, Integer maxNodeHopsNum, List<VNodeRouteVo> vNodeRouteVos) {
        for (int x = 0, routePathListSize = routePathList.size(); x < routePathListSize; x++) {
            LinkRoutePath routePath = routePathList.get(x);
//                if(routePath.getLinkId().equals(1024)){
//                    System.out.println(1);
//                }
            String probeIp = routePath.getProbeIp();
            if (null == probeIpMap.get(probeIp)) {
                probeIpMap.put(probeIp, probeIp);
            }
            Integer destType = routePath.getDestType();
            String probeName = routePath.getProbeName();
            String probeCode = routePath.getProbeCode();
            String path = routePath.getRoutePath();
            String probeId = routePath.getProbeId();
            Integer taskId = routePath.getTaskId();
            // 虚拟节点名称
            String virtualNodeAliases = routePath.getVirtualNodeAliases();
            //【路径拓扑】一开始就一直不通，且一跳节点都没有探测到的任务在路径拓扑中展示问题处理
            if (StringUtils.isNotBlank(path)) {
                path = path.replaceAll(",,", ",");
                routePath.setRoutePath(path);
            }

            //同样的探针只查询一次
            if (StringUtils.isNotBlank(probeIp) && !probeList.contains(probeIp)) {
                probeList.add(probeIp);
                //查询接口设备名称
                List<VPathTopoInterfaceVo> deviceNameList = pathTopoDao.getInterfaceDeviceName(probeCode, orgIds);
                if (!CollectionUtils.isEmpty(deviceNameList)) {
                    for (VPathTopoInterfaceVo interfaceVo : deviceNameList) {
                        interfaceVoHashMap.putIfAbsent(probeIp + "_" + interfaceVo.getInterfaceIp(), interfaceVo);
                    }
                }
                //查询设备管理名称
                List<TopoNameIp> deviceNameIpList = new ArrayList<>();
                List<TopoNameIp> deviceNameIpListOne = pathTopoDao.getDeviceNameList(probeId, orgIds);
                List<TopoNameIp> deviceNameIpListTwo = pathTopoDao.getDeviceNameListTwo(probeId, orgIds);
                if (null != deviceNameIpListOne && deviceNameIpListOne.size() > 0) {
                    deviceNameIpList.addAll(deviceNameIpListOne);
                }
                if (null != deviceNameIpListTwo && deviceNameIpListTwo.size() > 0) {
                    deviceNameIpList.addAll(deviceNameIpListTwo);
                }
                deviceNameIpList = removeNull(deviceNameIpList);
                if (!CollectionUtils.isEmpty(deviceNameIpList)) {
                    for (TopoNameIp topoNameIp : deviceNameIpList) {
                        // 由于 接口的Ip是用逗号分隔了，这里做一个处理。
                        String ip = topoNameIp.getIp();
                        if(StringUtils.isNotBlank(ip)){
                            String[] ips = StringUtils.split(ip, SEMICOLON);
                            for (String ipStr : ips) {
                                deviceNameIpMap.putIfAbsent(probeIp + "_" + ipStr, topoNameIp);
                            }
                        }
                    }
                }
                List<TopoNameIp> destNameIpList = pathTopoDao.getDestNameList(null, orgIds, probeCode);
                if (!CollectionUtils.isEmpty(destNameIpList)) {
                    destNameIpList = removeNull(destNameIpList);
                    for (TopoNameIp destNameIp : destNameIpList) {
                        destNameIpMap.putIfAbsent(probeIp + "_" + destNameIp.getIp(), destNameIp);
                    }
                }
            }

            Integer linkId = routePath.getLinkId();
            Integer orgId = routePath.getOrgId();

            //处理不可信节点
            HashMap<String, Boolean> untrustNodeMap = new HashMap<>(12);
            if (StringUtils.isNotBlank(routePath.getUntrustNodes())) {
                String[] nodes = routePath.getUntrustNodes().split(",");
                for (String nodeIp : nodes) {
                    untrustNodeMap.put(nodeIp + "_" + probeIp, true);
                }
            }
            if (path == null) {
                continue;
            }
            String[] ipArr = path.split(",");
            Set<String> ipTtlSet = new HashSet<>();
            for (int i = 0; i < ipArr.length; i++) {
                if (ipTtlSet.contains(ipArr[i]) && !"*".equals(ipArr[i])) {
                    ipArr[i] = ipArr[i] + "TTL" + i;
                }
                ipTtlSet.add(ipArr[i]);
            }

            // 存入 link_id 和 路径的集合
            Map<Integer, List<String>> linkIdAndNodeMap = new HashMap<>();
            linkIdAndNodeMap.put(linkId, Lists.newArrayList(ipArr));
            linkIdAndNodeIps.add(linkIdAndNodeMap);

            List<VNodeRouteVo> routeVoList = new LinkedList<>();
            String lastyesIp = "";

            boolean flagTwo = false;
            String ip = "", prevNodeIp = "";
            Integer twoDeviceType = null;
            Integer virtualNodeState = 0;
            //处理路径拓扑增加配置首尾显示的节点数,重新生成路径节点信息
            Integer linkNodeHopsNum = ipArr.length - 1;
            Set<String> visitedSet = new HashSet<>();
            ipArr = handleHeadAndEndShowNodeNum(topoId, faultIpVos, routePath, linkId, ipArr);
            for (int j = 0, size = ipArr.length; j < size; j++) {
                ip = ipArr[j];

                // 获取前一个节点的IP
                if (j == 0) {
                    prevNodeIp = "";
                } else {
                    prevNodeIp = ipArr[j - 1];
                }
                //找到下一个可见iP
                String nextIp = findNextIp(ipArr, j);
//                    if(ip.equals("119.6.197.201")){
//                        linkNodeHopsNum = ipArr.length-1;
//                    }

                virtualNodeState = 0;

                // 是否是 虚拟节点
                if (ip.contains(STRING_INVALID)) {
                    virtualNodeState = 1;
                }

                //判断是否二层设备标识  add by zyt start 20230413
                twoDeviceType = dataMap.getOrDefault(linkId + "_" + ip, null);
                flagTwo = Objects.nonNull(twoDeviceType);
                //判断是否二层设备标识  add by zyt end 20230413
                if (j == 0) {
                    lastyesIp = ipArr[0];
                } else if (!"*".equals(ipArr[j - 1])) {
                    lastyesIp = ipArr[j - 1];
                }
                boolean flag = false;
                if (j == 0) {
                    //封装探针ip
                    String ipId = probeIp + "_" + ip;
                    flag = nodeMap.containsKey(ipId);
                    if (flag) {
                        VNodesVo vNodesVo = nodeMap.get(ipId);
                        ipId = vNodesVo.getId();
                        vNodesVo.getLevel().add(j);
                        vNodesVo.getLinkIds().add(linkId);
                        handleNodeVoNextIp(ipArr, j, vNodesVo);
                    } else {
                        VNodesVo nodesVo = new VNodesVo();
                        nodesVo.setValue(ip);
                        nodesVo.setNodeId(ip);
                        nodesVo.setId(ipId);
                        nodesVo.getLevel().add(j);
                        nodesVo.setType(1);
                        nodesVo.setProbeIp(probeIp);
                        nodesVo.setAliases(probeName);
                        nodesVo.setOrgId(orgId);
                        nodesVo.setSuspect(false);
                        nodesVo.getLinkIds().add(linkId);
                        handleNodeVoNextIp(ipArr, j, nodesVo);
                        /*setLogBrokenEvent(logBrokenEvent, ip, nodesVo);*/
                        /*nodesVo.getLinkIds().add(linkId);*/

                        nodeMap.put(ipId, nodesVo);
                    }

                    VNodeRouteVo sourceRoute = new VNodeRouteVo();
                    sourceRoute.setId(x + "" + j);
                    sourceRoute.setParentId("0");
                    sourceRoute.setSource(ipId);
                    sourceRoute.setSourceIp(ip);
                    sourceRoute.setPreIp(ip);
                    sourceRoute.getLinkIds().add(linkId);
                    sourceRoute.getLinkStr().add(sourceRoute.getPreIp() + "-" + nextIp);
                    sourceRoute.setSuspect(false);
                    sourceRoute.setOrgId(orgId);
                    sourceRoute.setNextIp(getNodeVoNextIp(ipArr, j));
                    visitedSet.add(ipId);
                    routeVoList.add(sourceRoute);
                    continue;
                }

                if ("*".equals(delTtl(ip))) {
                    starList.add(ip);
                } else {

                    if (starList.size() > 0) {
//                        Map<Integer, String> map = starMap.get(starList.size());
                        String preIp = "";
                        int starIndex = starList.size();
                        for (int i = 0; i < starList.size(); i++) {
                            VNodeRouteVo upRoute = routeVoList.get(routeVoList.size() - 1);
                            if (i == 0) {
                                preIp = upRoute.getSourceIp();
                            }
                            // update by zyt 20230328 start
//                            String starId = probeIp + "_" + map.get(i + 1) + "_" + linkId + "_" + j;
                            String starId = probeIp + "_" + lastyesIp + "_" + (i + 1);
                            ;
                            // update by zyt 20230328 end
                            String starValue = starList.get(i);

                            upRoute.setTarget(starId);
                            upRoute.setTargetIp(starValue);
                            upRoute.setCurIp(ip);
                            /*if (specialLines.contains(ip)) {
                                upRoute.setSpecialLine(1);
                            }*/

                            // 是否是专线 0：否、1：是
                            /*SpecialDataMatchVo dataMatchVo =
                                    specialDataMatchConfig.getDedicatedLineIdentification(prevNodeIp, ip);
                            upRoute.setSpecialLine(dataMatchVo.isSpecialMathState() ? 1 : 0);
                            upRoute.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                            upRoute.setSpecialId(dataMatchVo.toSpecialId());*/
                            upRoute.setSpecialLine(0);
                            upRoute.setOperatorName("");
                            upRoute.setSpecialId(null);

                            upRoute.setOrgId(orgId);
                            VNodeRouteVo routeVo = nodeRouteVoMap.get(upRoute.getSource() + "_" + upRoute.getTarget());
                            String routeId;
                            if (routeVo == null) {
                                if (null != routePath.getStartScalingNodeIndex() && i == routePath.getStartScalingNodeIndex()) {
                                    upRoute.setScalingSplicingPoint(1);
                                }
                                //处理每个线路的节点对信息
                                handleVNodeRouteLinkNodePairVo(linkId, upRoute, upRoute.getPreIp(), upRoute.getCurIp());
                                nodeRouteVoMap.put(upRoute.getSource() + "_" + upRoute.getTarget(), upRoute);
                                routeId = upRoute.getId();
                            } else {
                                routeId = routeVo.getId();
                                if (routeVo.getId().equals("00")) {
                                    System.out.println(1);
                                }
                                routeVo.getLinkStr().add(routeVo.getPreIp() + "-" + ip);
                                routeVo.getLinkIds().add(linkId);
                                //处理每个线路的节点对信息
                                handleVNodeRouteLinkNodePairVo(linkId, routeVo, routeVo.getPreIp(), ip);
                            }

                            VNodeRouteVo currRoute = new VNodeRouteVo();
                            currRoute.setId(x + "" + j + "" + i);
                            currRoute.setParentId(routeId);
                            currRoute.setSource(starId);
                            currRoute.setSourceIp(starValue);
                            currRoute.setPreIp(preIp);
                            currRoute.setCurIp(ip);
                            currRoute.setVirtualNode(virtualNodeState);
                            /*if (specialLines.contains(ip)) {
                                currRoute.setSpecialLine(1);
                            }*/
                            // 是否是专线 0：否、1：是
                            /*dataMatchVo =
                                    specialDataMatchConfig.getDedicatedLineIdentification(prevNodeIp, ip);
                            upRoute.setSpecialLine(dataMatchVo.isSpecialMathState() ? 1 : 0);
                            upRoute.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                            upRoute.setSpecialId(dataMatchVo.toSpecialId());*/
                            upRoute.setSpecialLine(0);
                            upRoute.setOperatorName("");
                            upRoute.setSpecialId(null);

//                                currRoute.setSpecialLine(specialDataIpMap.containsKey(ip) ? 1 : 0);
//                                currRoute.setOperatorName(StringUtils.isNotBlank(specialDataIpMap.get(ip))?specialDataIpMap.get(ip):"");

                            currRoute.getLinkIds().add(linkId);
                            currRoute.getLinkStr().add(currRoute.getPreIp() + "-" + ip);
                            currRoute.setSuspect(false);
                            currRoute.setOrgId(orgId);
                            currRoute.setNextIp(getNodeVoNextIp(ipArr, j));
                            routeVoList.add(currRoute);

                            VNodesVo starNode = nodeMap.containsKey(starId) ? nodeMap.get(starId) : new VNodesVo();
                            starNode.setValue(starValue);
                            starNode.setProbeIp(probeIp);
                            starNode.setId(starId);
                            // update by zyt 20230328 start
//                            starNode.setNodeId(lastyesIp + "_" + (i + 1) + "_" + linkId);
                            starNode.setNodeId(lastyesIp + "_" + (i + 1));
                            // update by zyt 20230328 end
                            starNode.setOrgId(orgId);
                            starNode.setSuspect(false);
                            starNode.getLevel().add(j - starList.size() + i);
                            starNode.getLinkIds().add(linkId);
                            handleNodeVoNextIp(ipArr, j - starIndex, starNode);
                            starNode.setVirtualNode(virtualNodeState);
                            /*setLogBrokenEvent(logBrokenEvent, ip, starNode);*/
//                                starNode.getLinkIds().add(linkId);
                            nodeMap.put(starId, starNode);
                            starIndex = starIndex - 1;
                        }
                        starList.clear();
                    }
//                    lastyesIp = ip;

                    String currUid = probeIp + "_" + ip;
                    if (flag) {
                        VNodesVo vNodesVo = nodeMap.get(currUid);
                        currUid = vNodesVo.getId();
                        vNodesVo.getLevel().add(j);
                        vNodesVo.getLinkIds().add(linkId);
                        handleNodeVoNextIp(ipArr, j, vNodesVo);
                        if (j == (ipArr.length - 1)) {
                            if (vNodesVo.getType() != 4) {
                                vNodesVo.setType(4);
                                //处理目标节点回显路径ids
                                VNodesVo existNode = nodeMap.containsKey(currUid) ? nodeMap.get(currUid) : new VNodesVo();
                                if (null != existNode) {
                                    if (null != existNode.getType() && existNode.getType() == 4) {
                                        vNodesVo.setDespLinkIds(existNode.getDespLinkIds());
                                    }
                                    vNodesVo.setLinkIds(existNode.getLinkIds());
                                    handleNodeVoNextIp(ipArr, j, vNodesVo);
                                }
                                vNodesVo.getDespLinkIds().add(linkId);
                                //处理目标节点回显路径ids
                            }
                        } else {
                            if (flagTwo) {
                                vNodesVo.setType(6);
                                vNodesVo.setTwoDeviceType(twoDeviceType);
                            }
                        }
                    } else {
                        VNodesVo vo = nodeMap.get(currUid);
                        if (Objects.nonNull(vo)) {
                            if (j == (ipArr.length - 1)) {
                                VNodesVo nodesVo = new VNodesVo();
                                nodesVo.setValue(ip);
                                nodesVo.setProbeIp(probeIp);
                                nodesVo.setNodeId(ip);
                                nodesVo.setId(currUid);
                                nodesVo.getLevel().add(j);
                                nodesVo.setType(4);
                                //处理目标节点回显路径ids
                                VNodesVo existNode = nodeMap.containsKey(currUid) ? nodeMap.get(currUid) : new VNodesVo();
                                if (null != existNode) {
                                    if (null != existNode.getType() && existNode.getType() == 4) {
                                        nodesVo.setDespLinkIds(existNode.getDespLinkIds());
                                    }
                                    nodesVo.setLinkIds(existNode.getLinkIds());
                                    handleNodeVoNextIp(ipArr, j, nodesVo);
                                }
                                nodesVo.getDespLinkIds().add(linkId);
                                //处理目标节点回显路径ids
                                nodesVo.setOrgId(orgId);
                                nodesVo.setVirtualNode(virtualNodeState);
                                nodesVo.setSuspect(untrustNodeMap.get(ip + "_" + probeIp) == null ? false : true);
                                String nodeAlias = "";
                                if (virtualNodeState == 1) {
                                    nodeAlias = virtualNodeAliases;
                                } else {
                                    // 显示优先级：目标名称>设备名称（关联显示）>设备名称（设备管理）
                                    nodeAlias = dealNodeAlias(ip, currUid, interfaceVoHashMap, deviceNameIpMap, destNameIpMap);

                                }
                                nodesVo.setAliases(nodeAlias);
                                nodesVo.getLinkIds().add(linkId);
                                handleNodeVoNextIp(ipArr, j, nodesVo);
                                /*setLogBrokenEvent(logBrokenEvent, ip, nodesVo);*/
                                nodeMap.put(currUid, nodesVo);
                            } else {
                                vo.getLinkIds().add(linkId);
                                handleNodeVoNextIp(ipArr, j, vo);
                            }
                        } else {
                            VNodesVo nodesVo = new VNodesVo();
                            nodesVo.setValue(ip);
                            nodesVo.setProbeIp(probeIp);
                            nodesVo.setNodeId(ip);
                            nodesVo.setId(currUid);
                            nodesVo.setVirtualNode(virtualNodeState);
                            nodesVo.getLevel().add(j);
                            if (j == (ipArr.length - 1)) {
                                nodesVo.setType(4);
                                //处理目标节点回显路径ids
                                VNodesVo existNode = nodeMap.containsKey(currUid) ? nodeMap.get(currUid) : new VNodesVo();
                                if (null != existNode) {
                                    if (null != existNode.getType() && existNode.getType() == 4) {
                                        nodesVo.setDespLinkIds(existNode.getDespLinkIds());
                                    }
                                    nodesVo.setLinkIds(existNode.getLinkIds());
                                    handleNodeVoNextIp(ipArr, j, nodesVo);
                                }
                                nodesVo.getDespLinkIds().add(linkId);
                                //处理目标节点回显路径ids
                            } else {
                                if (flagTwo) {
                                    nodesVo.setType(6);
                                    nodesVo.setTwoDeviceType(twoDeviceType);
                                } else {
                                    nodesVo.setType(2);
                                }
                            }
                            nodesVo.setOrgId(orgId);
                            nodesVo.setSuspect(untrustNodeMap.get(ip + "_" + probeIp) == null ? false : true);
                            String nodeAlias = "";
                            if (virtualNodeState == 1) {
                                nodeAlias = virtualNodeAliases;
                            } else {
                                // 显示优先级：目标名称>设备名称（关联显示）>设备名称（设备管理）
                                nodeAlias = dealNodeAlias(ip, delTtl(currUid), interfaceVoHashMap, deviceNameIpMap, destNameIpMap);
                            }

                            nodesVo.setAliases(nodeAlias);
                            nodesVo.getLinkIds().add(linkId);
                            handleNodeVoNextIp(ipArr, j, nodesVo);
                            /*setLogBrokenEvent(logBrokenEvent, ip, nodesVo);*/
                            nodeMap.put(currUid, nodesVo);
                        }

                    }


                    VNodeRouteVo upRoute = routeVoList.get(routeVoList.size() - 1);
                    upRoute.setOrgId(orgId);
                    upRoute.setTarget(currUid);
                    upRoute.setTargetIp(ip);
                    upRoute.setNextIp(getNodeVoNextIp(ipArr, j));

                    upRoute.setCurIp(ip);
                    SpecialDataMatchVo dataMatchVo =
                            specialDataMatchConfig.getDedicatedLineIdentification(prevNodeIp, ip);
                    /*upRoute.setSpecialLine(dataMatchVo.isSpecialMathState() ? 1 : 0);
                    upRoute.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                    upRoute.setSpecialId(dataMatchVo.toSpecialId());*/
                    //设置节点连线上的专线运营商和下行带宽和专线id
                    setOperatorNameAndDownBandwidth(upRoute, dataMatchVo);

//                        upRoute.setSpecialLine(specialDataIpMap.containsKey(ip) ? 1 : 0);
//                        upRoute.setOperatorName(StringUtils.isNotBlank(specialDataIpMap.get(ip))?specialDataIpMap.get(ip):"");

                    if (j == (ipArr.length - 1)) {
                        upRoute.setDestType(destType);
                    }
                    String sourceIp = ("*").equals(upRoute.getSourceIp()) && !("*").equals(upRoute.getTargetIp()) ? upRoute.getPreIp() : upRoute.getSourceIp();
//
                    String para = linkId + "_" + removeTTLFromIp(upRoute.getPreIp()) + "_" + removeTTLFromIp(upRoute.getTargetIp());
                    extractedRoutePara(linkMap, fMap, dedicatedLineFlowMap, para, removeTTLFromIp(upRoute.getTargetIp()), upRoute, probeCode, dataMatchVo.getSpecialId());
//                        extractedRoutePara(linkMap, fMap, para, taskId, upRoute);

                    VNodeRouteVo routeVo = nodeRouteVoMap.get(upRoute.getSource() + "_" + upRoute.getTarget());
                    String routeId;
                    if (routeVo == null) {
                        if (null != routePath.getStartScalingNodeIndex() && j == routePath.getStartScalingNodeIndex()) {
                            upRoute.setScalingSplicingPoint(1);
                        }
                        //处理每个线路的节点对信息
                        handleVNodeRouteLinkNodePairVo(linkId, upRoute, upRoute.getPreIp(), upRoute.getCurIp());
                        nodeRouteVoMap.put(upRoute.getSource() + "_" + upRoute.getTarget(), upRoute);
                        routeId = upRoute.getId();
                    } else {
                        routeId = routeVo.getId();
                        if (!ip.equals(routeVo.getTargetIp())) {
                            routeVo.getLinkStr().add(ip + "-" + nextIp);
                        }
                        routeVo.getLinkIds().add(linkId);
                        //处理每个线路的节点对信息
                        /*handleVNodeRouteLinkNodePairVo(linkId, routeVo, ip, nextIp);*/
                        handleVNodeRouteLinkNodePairVo(linkId, routeVo, upRoute.getPreIp(), ip);
                    }
                    VNodeRouteVo currRoute = new VNodeRouteVo();
                    currRoute.setId(x + "" + j);
                    currRoute.setParentId(routeId);
                    currRoute.setSource(currUid);
                    currRoute.setSourceIp(ip);
                    currRoute.setVirtualNode(virtualNodeState);
                    currRoute.setPreIp(ip);
                    currRoute.getLinkIds().add(linkId);
                    currRoute.setSuspect(untrustNodeMap.get(ip + "_" + probeIp) == null ? false : true);
                    currRoute.getLinkStr().add(ip + "-" + nextIp);
                    currRoute.setNextIp(getNodeVoNextIp(ipArr, j));
                    visitedSet.add(currUid);
                    routeVoList.add(currRoute);

                }
            }
            if (linkNodeHopsNum + 1 > maxNodeHopsNum) {
                maxNodeHopsNum = linkNodeHopsNum + 1;
            }
            vNodeRouteVos.addAll(routeVoList);
        }
        return maxNodeHopsNum;
    }

    /**
     * 设置专线运营商名称和专线下行带宽和专线id
     *
     * @param upRoute     节点对连线对象
     * @param dataMatchVo 数据匹配对象
     */
    private void setOperatorNameAndDownBandwidth(VNodeRouteVo upRoute, SpecialDataMatchVo dataMatchVo) {
        upRoute.setSpecialLine(dataMatchVo.isSpecialMathState() ? 1 : 0);
        upRoute.setSpecialId(dataMatchVo.toSpecialId());
        upRoute.setOperatorName("");
        upRoute.setDownstreamBandwidth("");
        Optional.ofNullable(dataMatchVo.getOperatorName()).filter(StringUtils::isNotBlank)
                .ifPresent(operatorName -> {
                    if (operatorName.contains("_")) {
                        String[] operatorInfo = operatorName.split("_", 2);
                        upRoute.setOperatorName(operatorInfo[0]);
                        upRoute.setDownstreamBandwidth(operatorInfo[1]);
                    } else {
                        upRoute.setOperatorName(operatorName);
                    }
                });
    }

    private void extractedRoutePara(Map<String, RouteParaQuery> linkMap, Map<String, RoutePathFlow> fMap, Map<String, RoutePathFlow> dedicatedLineFlowMap, String para, String targetIp, VNodeRouteVo upRoute, String probeCode, Integer specialId) {
        extractedRoutePara(linkMap, fMap, para, targetIp, upRoute, probeCode);
        // 替换专线流量数据
        // specialId 等于 -1 代表一个无效值
        RoutePathFlow routePathFlow = dedicatedLineFlowMap.get(String.valueOf(specialId));
        if (Objects.nonNull(routePathFlow)) {
            upRoute.setFlowIntoSpeed(getFlowSpeed(routePathFlow.getFlowIntoSpeed()));
            upRoute.setFlowOutSpeed(getFlowSpeed(routePathFlow.getFlowOutSpeed()));
        }
    }


    /***
     *   查询匹配专线规则
     */
    public PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules() {

        String pathDedicatedLineMatchRules = pathTopoDao.getPathDedicatedLineMatchRules();
        if (StringUtils.isBlank(pathDedicatedLineMatchRules)) {
            return PathDedicatedLineMatchRuleType.Z_IP;
        }
        PathDedicatedLineMatchRuleType result = null;
        try {
            Integer matchRule = Integer.valueOf(pathDedicatedLineMatchRules);
            // 默认为 Z 端IP 进行匹配
            result = PathDedicatedLineMatchRuleType.getOrDefault(matchRule);
        } catch (Exception e) {
            log.error("专线匹配规则 配置有误，请检查表 sys_data_table 是否配置了 pathDedicatedLineMatchRules 字典数据。");
            result = PathDedicatedLineMatchRuleType.Z_IP;
        }
        return result;
    }


    /**
     * 处理是否是专线和专线运营商名称
     *
     * @param orgIds
     * @return
     */
    private SpecialDataMatchConfig handleSpecialDataZIpAndOperatorNameMap(List<Integer> orgIds,List<SpecialDataOperatorCache> specialDataList) {
        SpecialDataMatchConfig specialDataMatchConfig = new SpecialDataMatchConfig();

        Map<String, String> specialDataIpMap = new HashMap<>();
        PathDedicatedLineMatchRuleType type = queryPathDedicatedLineMatchRules();

        specialDataMatchConfig.setType(type);
        specialDataMatchConfig.setSpecialDataIpMap(specialDataIpMap);


        SpecialDataNameQuery specialDataNameQuery = new SpecialDataNameQuery();
        specialDataNameQuery.setOrgIds(orgIds);
        // 具体的查询方式参见：com.wdkj.plugs.specialdata.service.impl.SpecialDataOperatorAutoRefreshService
        /*List<EngineAlarmSpecialDataIpVo> specialDataList = pathTopoSpecialDataRestTemplateAware.findSpecialDataOperator(specialDataNameQuery);*/

        Map<String, String> operatorMap = new HashMap<>(10);
        operatorMap.put("0", "");
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                operatorMap.put(dataTable.getValue(), dataTable.getLable());
            }
        }
        String defaultOperator = operatorMap.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
        if (!CollectionUtils.isEmpty(specialDataList)) {
            specialDataList.forEach(specialData -> {
                String matchIp = specialData.getMatchIp(type);
                if (StringUtils.isNotBlank(matchIp)) {
                    String operatorName = "";
                    if (null != specialData.getOperator()) {
                        operatorName = operatorMap.getOrDefault(String.valueOf(specialData.getOperator()), defaultOperator);
                    }
                    specialDataIpMap.put(matchIp, operatorName);
                    specialDataMatchConfig.addSpecialDataIdMap(matchIp, operatorName, specialData.getId());
                }
            });
        }
        return specialDataMatchConfig;
    }

    /***
     *  感觉这里的 查询时长 没有意义， 因为 抽取是抽取的最近的 3 分钟的数据存库。数据库表里面只会有最近的三分钟的数据。这里的查询时间没有多大的意义。
     *  为了兼容之前的代码的写法，估这里还是按照时间查询，还是按照之前的查询时间。
     */
    private Integer getPathTopoDelayLossFlowMinute() {
        String value = pathTopoDao.getPathTopoDelayLossFlowMinute();
        if (StringUtils.isBlank(value)) {
            // 默认值为 3 分钟
            return delayPacketLossFlowQueryMinute;
        }
        return Integer.valueOf(value);
    }

    /***
     *   设置探针离线状态数据
     */
    private void settingProbeOffline(List<VNodesVo> allList) {
        if (CollectionUtils.isEmpty(allList)) {
            return;
        }
        // 查询离线的探针状态
        List<String> offlineProbeList = pathTopoDao.queryProbeState();
//        offlineProbeList.add("10.0.0.247");

        allList.stream().filter(vo ->
                Objects.equals(vo.getType(), TypeEnum.TYPE1.code()) && offlineProbeList.contains(vo.getProbeIp())).forEach(vNodesVo -> {
            // 设置成中断状态
            vNodesVo.setState(1);
        });
    }

    /**
     * 处理仪表盘的路径拓扑坐标是否在画布内，如果是则使用后端节点坐标，否则使用前端节点坐标
     *
     * @param width
     * @param height
     * @param allList
     * @param pathTopologyLocXLocYMinMax
     */
    private void handleIsUseCoordinate(Double width, Double height, List<VNodesVo> allList, PathTopologyLocXLocYMinMax pathTopologyLocXLocYMinMax, Integer pathTopoCoorType) {
        if (BaseConstant.FIGURE_2 == pathTopoCoorType) {//pathTopoCoorType=2是仪表盘
            double maxLocX = allList.stream().filter(nodesVo -> nodesVo.getLocX() >= 0).mapToDouble(VNodesVo::getLocX).max().orElse(0.0);
            double minLocX = allList.stream().filter(nodesVo -> nodesVo.getLocX() >= 0).mapToDouble(VNodesVo::getLocX).min().orElse(0.0);
            double maxLocY = allList.stream().filter(nodesVo -> nodesVo.getLocY() >= 0).mapToDouble(VNodesVo::getLocY).max().orElse(0.0);
            double minLocY = allList.stream().filter(nodesVo -> nodesVo.getLocY() >= 0).mapToDouble(VNodesVo::getLocY).min().orElse(0.0);
            double heightMax = height + 200;
            double widthMax = width + 200;
            if (0 <= minLocX && maxLocX <= widthMax && 0 <= minLocY && maxLocY <= heightMax) {
                pathTopologyLocXLocYMinMax.setUseCoordinate(true);
            }
        }
    }

    private void handleTextRightShow(List<VNodesVo> allList, List<VNodeRouteVo> vNodeRouteVos1) {
        List<String> rightNodeList = allList.stream().filter(it -> it.getRight() == 1).map(VNodesVo::getId).collect(Collectors.toList());
        vNodeRouteVos1.stream().filter(it -> rightNodeList.contains(it.getTarget())).forEach(it -> it.setRight(1));
    }

    /**
     * 处理每个线路当前不为星号节点ip和上一个不为星号的节点ip
     *
     * @param linkId
     * @param currRoute
     */
    private void handleVNodeRouteLinkNodePairVo(Integer linkId, VNodeRouteVo currRoute, String curIp, String preIp) {
        if (currRoute != null) {
            VNodeRouteLinkNodePairVo vNodeRouteLinkNodePairVo = new VNodeRouteLinkNodePairVo();
            vNodeRouteLinkNodePairVo.setLinkId(linkId);
            vNodeRouteLinkNodePairVo.setCurIp(curIp);
            vNodeRouteLinkNodePairVo.setPreIp(preIp);

            // 使用 TreeSet 来存储并去重
            Set<VNodeRouteLinkNodePairVo> nodeRouteLinkNodePairVos = new TreeSet<>();
            if (!CollectionUtils.isEmpty(currRoute.getLinkNodePairVos())) {
                nodeRouteLinkNodePairVos.addAll(currRoute.getLinkNodePairVos());
            }
            nodeRouteLinkNodePairVos.add(vNodeRouteLinkNodePairVo);
            currRoute.setLinkNodePairVos(nodeRouteLinkNodePairVos);
        }
    }


    /***
     *  处理不可用节点线上的显示信息
     * @author zxq(956607644 @ qq.com)
     * @date 2024/11/18 15:23
     * @param vNodeRouteVos1
     * @param linkMap 时延数据
     * @param flowMap 流速信息
     * @return void
     */
    private void handleNotAvailableNodeIndicatorInfo(List<VNodeRouteVo> vNodeRouteVos1, Map<String, RouteParaQuery> linkMap, Map<String, RoutePathFlow> flowMap) {
        log.info("vNodeRouteVos1 ---- ", vNodeRouteVos1);
        /***
         *
         * 处理线路：处理不可用节点及其之前的连线应该根据故障链路显示对应的颜色且不应显示时延与丢包
         *
         */
        vNodeRouteVos1.stream().filter(vo -> Boolean.TRUE.equals(vo.getSuspect()))
                .forEach(vo -> {
                    // 如果不可用节点是目标节点
                    String nextIp = vo.getNextIp();
                    if (StringUtils.isBlank(nextIp)) {

                        // 流量是写在 后面节点上的
                        RoutePathFlow flow = flowMap.get(vo.getOrgId() + "_" + vo.getTargetIp());
                        if (Objects.nonNull(flow)) {
                            vo.setFlowIntoSpeed(DataUnitUtils.GpdAbbr(flow.getFlowIntoSpeed()));
                            vo.setFlowOutSpeed(DataUnitUtils.GpdAbbr(flow.getFlowOutSpeed()));
                        }

                        vNodeRouteVos1.stream()
                                .filter(vo2 -> StringUtils.equals(vo2.getCurIp(), vo.getPreIp()))
                                .filter(vo2 -> vo2.getLinkIds().stream().anyMatch(linkIds -> vo.getLinkIds().contains(linkIds)))
                                .forEach(vo2 -> {
                                    if (vo2.getDelay() == null) {
                                        vo2.setDelay(vo.getDelay());
                                    }
                                    if (vo2.getLossRate() == null) {
                                        vo2.setLossRate(vo.getLossRate());
                                    }
                                    if (vo2.getFlowOutSpeed() == null) {
                                        vo2.setFlowOutSpeed(vo.getFlowOutSpeed());
                                    }
                                    if (vo2.getFlowIntoSpeed() == null) {
                                        vo2.setFlowIntoSpeed(vo.getFlowIntoSpeed());
                                    }
                                });
                    } else {
                        // 如果是中间节点。就要向后面查找数据
                        vNodeRouteVos1.stream()
                                .filter(vo2 -> StringUtils.equals(vo2.getPreIp(), vo.getCurIp()))
                                .filter(vo2 -> vo2.getLinkIds().stream().anyMatch(linkIds -> vo.getLinkIds().contains(linkIds)))
                                .forEach(vo2 -> {

                                    RoutePathFlow flow = flowMap.get(vo2.getOrgId() + "_" + vo2.getTargetIp());
                                    if (Objects.nonNull(flow)) {
                                        vo.setFlowIntoSpeed(DataUnitUtils.GpdAbbr(flow.getFlowIntoSpeed()));
                                        vo.setFlowOutSpeed(DataUnitUtils.GpdAbbr(flow.getFlowOutSpeed()));
                                    }
                                    if (vo.getDelay() == null) {
                                        vo.setDelay(vo2.getDelay());
                                    }
                                    if (vo.getLossRate() == null) {
                                        vo.setLossRate(vo2.getLossRate());
                                    }
                                    if (vo.getFlowOutSpeed() == null) {
                                        vo.setFlowOutSpeed(vo2.getFlowOutSpeed());
                                    }
                                    if (vo.getFlowIntoSpeed() == null) {
                                        vo.setFlowIntoSpeed(vo2.getFlowIntoSpeed());
                                    }
                                });

                    }
                });


    }

    private String findNextIp(String[] ipArr, int j) {
        for (int i = j + 1; i < ipArr.length; i++) {
            if (!ipArr[i].equals("*")) {
                return ipArr[i];
            }
        }
        return null;
    }


    private String findPreIp(String[] ipArr, int j) {
        for (int i = j - 1; i >= 0; i--) {
            if (!ipArr[i].equals("*")) {
                return ipArr[i];
            }
        }
        return null;
    }

    private void handlePeerStarNode(List<Integer> taskIdList, List<VNodesVo> allList, List<VNodeRouteVo> vNodeRouteVos1, List<LinkRoutePath> routePathList) {
        List<PathTopoAlarm> alarmList = pathTopoDao.getAlarmList(taskIdList);
        Set<String> ipLinkList = new HashSet<>();
        Map<String, List<String>> ipMap = new HashMap<>();
        vNodeRouteVos1.forEach(it -> {
            if (!ipMap.containsKey(it.getSourceIp())) {
                ipMap.put(it.getSourceIp(), new ArrayList<>());
            }
            ipMap.get(it.getSourceIp()).add(it.getTargetIp());
            ipLinkList.add(it.getSourceIp() + "-" + it.getTargetIp());
        });
        Map<String, List<VNodesVo>> nodeMap = allList.stream().collect(Collectors.groupingBy(VNodesVo::getId));
        Map<String, Integer> alarmMap = new HashMap<>();
        Map<String, Integer> alarmMap2 = new HashMap<>();
        Set<Integer> alarmRouteIdList = new HashSet<>();
        alarmList.forEach(it -> {
            if (!ipLinkList.contains(it.getAlarmIp())) {
                return;
            }
            if (!alarmMap.containsKey(it.getAlarmIp())) {
                alarmMap.put(it.getAlarmIp(), it.getAlarmType());
            }
            if (alarmMap.get(it.getAlarmIp()) > it.getAlarmType()) {
                alarmMap.put(it.getAlarmIp(), it.getAlarmType());
            }
            if (it.getAlarmType() == 1) {
                alarmRouteIdList.add(it.getRouteId());
            }
        });
        alarmMap.keySet().forEach(it -> {
            alarmMap2.put(it.split("-")[1], alarmMap.get(it));
        });
        //先找出所有有中断的路径
        Map<Integer, List<LinkRoutePath>> breakRouteMap = new HashMap<>();
        routePathList.stream().filter(it -> {
            if (alarmRouteIdList.contains(it.getLinkId())) {
                return true;
            } else if (it.getLinkIdList().size() > 0) {
                for (Integer linkId : it.getLinkIdList()) {
                    if (alarmRouteIdList.contains(linkId)) {
                        return true;
                    }
                }
                return false;
            } else {
                return false;
            }
        }).forEach(it -> {
            breakRouteMap.put(it.getLinkId(), Collections.singletonList(it));
            it.getLinkIdList().forEach(id -> {
                breakRouteMap.put(id, Collections.singletonList(it));
            });
        });
        //通过截取每个路径中断之后的所有ip放进list
        List<String> afterBreakIp = new ArrayList<>();
        routePathList.forEach(it -> it.setRoutePathSplit(it.getRoutePath() != null ? Arrays.asList(it.getRoutePath().split(",")) : new ArrayList<>()));

        alarmList.stream().filter(it -> it.getAlarmType() == 1).forEach(it -> {
            String rightAlarmIp = it.getAlarmIp().split("-")[1];
            if (!breakRouteMap.containsKey(it.getRouteId())) {
                return;
            }
            String routePath = breakRouteMap.get(it.getRouteId()).get(0).getRoutePath();
            String[] afterIps = routePath.split(rightAlarmIp + ",");
            for (int i = 0; i < afterIps.length; i++) {
                if (i == 0) {
                    continue;
                }
                String after = rightAlarmIp;
                for (String s : afterIps[i].split(",")) {
                    if (after == null || "".equals(after)) {
                        after = s;
                        continue;
                    }
                    if ("".equals(s)) {
                        continue;
                    }
                    afterBreakIp.add(it.getRouteId() + "," + after + "," + s);
                    after = s;

                }
            }
        });
        //统计出现次数
        List<Integer> errorState = Arrays.asList(1, 2, 3);
        //处理自身颜色
        //记录id颜色
        Map<String, Integer> nodeColorMap = new HashMap<>();
        List<VNodesVo> nodesVoList = allList;
//                .stream().filter(it-> it.getId().split("_").length > 2).collect(Collectors.toList());
        nodesVoList.forEach(it -> {
            boolean find = false;
            List<String> alarmIpList = new ArrayList<>();
            String[] ipArr = it.getId().split("_");
            if (ipArr.length == 2) {
                alarmIpList.add(ipArr[1]);
            } else {
                for (String nextIp : ipMap.get(it.getNodeId()) == null ? new ArrayList<String>() : ipMap.get(it.getNodeId())) {
                    String alarmIp = ipArr[1] + "-" + nextIp;
                    alarmIpList.add(alarmIp);
                }
            }
            for (String alarmIp : alarmIpList) {
                Map<String, Integer> useMap = alarmIp.split("-").length == 1 ? alarmMap2 : alarmMap;
                if (useMap.containsKey(alarmIp)) {
                    it.setInterruptShowGrayNode(null);
                    find = true;
                    it.setInterruptShowGrayNode(null);
                    if (!nodeColorMap.containsKey(alarmIp)) {
                        nodeColorMap.put(it.getId(), useMap.get(alarmIp));
                        it.setState(useMap.get(alarmIp));
                    }
                    if (nodeColorMap.get(alarmIp) != null && nodeColorMap.get(alarmIp) < it.getState()) {
                        it.setState(useMap.get(alarmIp));
                    }
                    if (it.getState() == 1) {
                        break;
                    }
                }
            }
            if (!find) {
                it.setState(null);
                boolean gray = alarmRouteIdList.containsAll(it.getLinkIds().stream().filter(id -> id > -1).collect(Collectors.toList()));
                int count = 0;
                for (String nextIp : ipMap.get(it.getNodeId()) == null ? new ArrayList<String>() : ipMap.get(it.getNodeId())) {
                    for (Integer linkId : it.getLinkIds()) {
                        if (afterBreakIp.contains(linkId + "," + it.getValue() + "," + nextIp)) {
                            count++;
                        }
                    }
                }
                if (gray && (count == it.getLinkIds().stream().filter(id -> id > -1).count()
                        || ipMap.get(it.getNodeId()) == null
                )) {
//                    if(gray && (count == it.getLinkIds().size() || !noDestLinkList.contains(it.getNodeId()))){
                    it.setInterruptShowGrayNode(1);//在中断之后的ip中，则是灰色
                    nodeColorMap.put(it.getId(), 5);
                } else {
                    it.setInterruptShowGrayNode(null);
                    nodeColorMap.put(it.getId(), 4);
                }
            }
        });
        //处理完自身颜色后处理前后线路颜色
        for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
            boolean findAlarm = false;
//            if (vNodeRouteVo.getSourceIp().equals("*") || vNodeRouteVo.getTargetIp().equals("*")) {
//                System.out.println(1);
//            }
            //通过sourceNode来获取下一个是否有多个target
//            if (vNodeRouteVo.getSource().equals("10.0.0.244_59.37.136.14_2")
//            ) {
//                System.out.println(1);
//            }
            for (String ip : vNodeRouteVo.getLinkStr()) {
                if (alarmMap.containsKey(ip)) {
                    vNodeRouteVo.setInterruptShowGrayNode(null);
                    findAlarm = true;
                    int state = alarmMap.get(ip);
                    if (vNodeRouteVo.getState() == null || vNodeRouteVo.getState() > state) {
                        vNodeRouteVo.setState(state);
                        vNodeRouteVo.setInterruptShowGrayNode(null);
                    }
                    if (vNodeRouteVo.getState() == 1) {
                        break;
                    }
                }
            }
//            System.out.println(1);
            if (!findAlarm) {
                int count = 0;
                vNodeRouteVo.setState(null);
                vNodeRouteVo.setInterruptShowGrayNode(null);
                String ipStr = vNodeRouteVo.getSourceIp() + "," + vNodeRouteVo.getTargetIp();
                for (Integer linkId : vNodeRouteVo.getLinkIds()) {
                    if (afterBreakIp.contains(linkId + "," + ipStr)) {
                        count++;
                    }
                }
                if (vNodeRouteVo.getLinkIds().size() == count) {
                    vNodeRouteVo.setInterruptShowGrayNode(1);
                }
            }

        }
//        nodeColorMap.keySet().forEach(it -> {
//            System.out.println("id:" + it + ",value:" + nodeColorMap.get(it));
//        });
//        for (VNodesVo vNodesVo : nodesVoList) {
//            System.out.println("i:" + vNodesVo.getId() + ",state:" + vNodesVo.getState() + ",int:" + vNodesVo.getInterruptShowGrayNode());
//        }
//        for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
//            System.out.println("s:" + vNodeRouteVo.getSource() + ",t:" + vNodeRouteVo.getTarget() + ",state:" + vNodeRouteVo.getState() + ",int:" + vNodeRouteVo.getInterruptShowGrayNode());
//        }
//        System.out.println(1);
    }


    private void handleStarNode2(List<VFaultIpVo> faultIpVos, List<VNodesVo> allList, List<VNodeRouteVo> vNodeRouteVos1, List<LinkRoutePath> routePathList) {
        if (CollectionUtils.isEmpty(faultIpVos)) {
            return;
        }
        List<PathTopoAlarm> alarmList = new LinkedList<>();
        faultIpVos.stream().filter(vFaultIpVo -> {
            Integer state = vFaultIpVo.getState();
            return Objects.nonNull(state);
        }).forEach(vFaultIpVo -> {
            if (StringUtils.isNotBlank(vFaultIpVo.getLinkIds())) {
                List<Integer> linkIdAll = ListUtils.StringToList(vFaultIpVo.getLinkIds());
                for (Integer linkId : linkIdAll) {
                    PathTopoAlarm pathTopoAlarm = new PathTopoAlarm();
                    pathTopoAlarm.setRouteId(linkId);
                    pathTopoAlarm.setAlarmType(vFaultIpVo.getState());
                    pathTopoAlarm.setAlarmIp(vFaultIpVo.getErrorIp());
                    alarmList.add(pathTopoAlarm);
                }
            }
        });
        if (CollectionUtils.isEmpty(alarmList)) {
            return;
        }
        Map<String, Integer> alarmMap = new HashMap<>();
        Map<String, Integer> alarmMap2 = new HashMap<>();
        Set<Integer> alarmRouteIdList = new HashSet<>();
        alarmList.forEach(it -> {
            Integer routeId = it.getRouteId();
            String key = routeId + "_" + it.getAlarmIp();
            if (!alarmMap.containsKey(key)) {
                alarmMap.put(key, it.getAlarmType());
            }
            if (alarmMap.get(key) > it.getAlarmType()) {
                alarmMap.put(key, it.getAlarmType());
            }
            if (it.getAlarmType() == 1) {
                alarmRouteIdList.add(it.getRouteId());
            }
        });
        alarmMap.keySet().forEach(it -> {
            String ip = it.split("-")[1];
            String[] s = it.split("_");
            String key = s[0] + "_" + ip;
            alarmMap2.put(key, alarmMap.get(it));
        });
        //先找出所有有中断的路径
        Map<Integer, List<LinkRoutePath>> breakRouteMap = routePathList.stream().filter(it -> alarmRouteIdList.contains(it.getLinkId())).collect(Collectors.groupingBy(LinkRoutePath::getLinkId));
        //通过截取每个路径中断之后的所有ip放进list
        List<String> afterBreakIp = new LinkedList<>();
        routePathList.forEach(it -> it.setRoutePathSplit(it.getRoutePath() != null ? Arrays.asList(it.getRoutePath().split(",")) : new ArrayList<>()));
        alarmList.stream().filter(it -> it.getAlarmType() == 1).forEach(it -> {
            String rightAlarmIp = it.getAlarmIp().split("-")[1];
            if (!breakRouteMap.containsKey(it.getRouteId())) {
                return;
            }
            String routePath = breakRouteMap.get(it.getRouteId()).get(0).getRoutePath();
            String[] afterIps = routePath.split(rightAlarmIp + ",");
            for (int i = 0; i < afterIps.length; i++) {
                if (i == 0) {
                    continue;
                }
                String after = rightAlarmIp;
                for (String s : afterIps[i].split(",")) {
                    if (after == null || "".equals(after)) {
                        after = s;
                        continue;
                    }
                    if ("".equals(s)) {
                        continue;
                    }
                    afterBreakIp.add(it.getRouteId() + "," + after + "," + s);
                    after = s;

                }
            }
        });
        //处理自身颜色
        //记录id颜色
        Map<String, Integer> nodeColorMap = new LinkedHashMap<>();
        List<VNodesVo> nodesVoList = Lists.newArrayList(allList);
        nodesVoList.forEach(it -> {
            boolean find = false;
            List<String> alarmIpList = new LinkedList<>();
            String[] ipArr = it.getId().split("_");
            if (ipArr.length == 2) {
                alarmIpList.add(ipArr[1]);
            } else if (ipArr.length == 4) {
                alarmIpList.add(ipArr[1] + "_" + ipArr[2] + "_" + ipArr[3]);
            } else if (ipArr.length == 3) {
                for (String nextIp : it.getNextIps()) {
                    String alarmIp = ipArr[1] + "-" + nextIp;
                    alarmIpList.add(alarmIp);
                }
            } else if (ipArr.length == 5) {
                for (String nextIp : it.getNextIps()) {
                    String alarmIp = ipArr[1] + "_" + ipArr[2] + "_" + ipArr[3] + "-" + nextIp;
                    alarmIpList.add(alarmIp);
                }
            }
            Set<Integer> linkIds = it.getLinkIds();
            for (String alarmIp : alarmIpList) {
                Map<String, Integer> useMap = alarmIp.split("-").length == 1 ? alarmMap2 : alarmMap;
               String key =  getIpKey(useMap, linkIds, alarmIp);
                if (StringUtils.isNotBlank(key)) {
                    it.setInterruptShowGrayNode(null);
                    find = true;
                    it.setInterruptShowGrayNode(null);
                    if (!nodeColorMap.containsKey(alarmIp)) {
                        nodeColorMap.put(it.getId(), useMap.get(key));
                        it.setState(useMap.get(key));
                    }
                    if (nodeColorMap.get(alarmIp) != null && nodeColorMap.get(alarmIp) < it.getState()) {
                        it.setState(useMap.get(key));
                    }
                    if (Objects.nonNull(it.getState()) && it.getState() == 1) {
                        break;
                    }
                }
            }
            if (!find) {
                it.setState(null);
                int type = 0;
                if(Objects.nonNull(it.getType())){
                    type = it.getType();
                }
                boolean gray = alarmRouteIdList.containsAll(it.getLinkIds());
                int count = 0;
                for (String nextIp : it.getNextIps()) {
                    for (Integer linkId : it.getLinkIds()) {
                        if (afterBreakIp.contains(linkId + "," + it.getValue() + "," + nextIp)) {
                            count++;
                        }
                    }
                }
                if (gray && ((count == it.getLinkIds().size() || (type == 4 && count <= it.getLinkIds().size())) || it.getNextIps().size() == 0)) {
                    it.setInterruptShowGrayNode(1);//在中断之后的ip中，则是灰色
                    nodeColorMap.put(it.getId(), 5);
                } else {
                    it.setInterruptShowGrayNode(null);
                    nodeColorMap.put(it.getId(), 4);
                }
            }
        });
        //处理完自身颜色后处理前后线路颜色
        for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
            Set<Integer> linkIds = vNodeRouteVo.getLinkIds();
            boolean findAlarm = false;
            for (String ip : vNodeRouteVo.getLinkStr()) {
                String key =  getIpKey(alarmMap, linkIds, removeTTLFromIp(ip));
                if (StringUtils.isNotBlank(key)) {
                    vNodeRouteVo.setInterruptShowGrayNode(null);
                    findAlarm = true;
                    int state = alarmMap.get(key);
                    if (vNodeRouteVo.getState() == null || vNodeRouteVo.getState() > state) {
                        vNodeRouteVo.setState(state);
                        vNodeRouteVo.setInterruptShowGrayNode(null);
                    }
                    if (Objects.nonNull(vNodeRouteVo.getState()) && vNodeRouteVo.getState() == 1) {
                        break;
                    }
                }
            }
            if (!findAlarm) {
                int count = 0;
                vNodeRouteVo.setState(null);
                vNodeRouteVo.setInterruptShowGrayNode(null);
                String ipStr = vNodeRouteVo.getSourceIp() + "," + vNodeRouteVo.getTargetIp();
                for (Integer linkId : vNodeRouteVo.getLinkIds()) {
                    if (afterBreakIp.contains(linkId + "," + ipStr)) {
                        count++;
                    }
                }
                if (vNodeRouteVo.getLinkIds().size() == count) {
                    vNodeRouteVo.setInterruptShowGrayNode(1);
                }
            }

        }
    }

    private String getIpKey(Map<String, Integer> useMap, Set<Integer> linkIds, String alarmIp) {
        String result_key = "";
        boolean b = useMap.containsKey(alarmIp);
        if (!b) {
            for (Integer linkId : linkIds) {
                String key = linkId + "_" + alarmIp;
                b = useMap.containsKey(key);
                if (b) {
                    result_key = key;
                    break;
                }
            }
        }else{
            result_key = alarmIp;
        }
        return result_key;
    }


    private void handleStarNode(List<Integer> taskIdList, List<VNodesVo> allList, List<VNodeRouteVo> vNodeRouteVos1, List<LinkRoutePath> routePathList) {
        List<PathTopoAlarm> alarmList = pathTopoDao.getAlarmList(taskIdList);
        Map<String, List<VNodesVo>> nodeMap = allList.stream().collect(Collectors.groupingBy(VNodesVo::getId));
        Map<String, Integer> alarmMap = new HashMap<>();
        Map<String, Integer> alarmMap2 = new HashMap<>();
        Set<Integer> alarmRouteIdList = new HashSet<>();
        alarmList.forEach(it -> {
            if (!alarmMap.containsKey(it.getAlarmIp())) {
                alarmMap.put(it.getAlarmIp(), it.getAlarmType());
            }
            if (alarmMap.get(it.getAlarmIp()) > it.getAlarmType()) {
                alarmMap.put(it.getAlarmIp(), it.getAlarmType());
            }
            if (it.getAlarmType() == 1) {
                alarmRouteIdList.add(it.getRouteId());
            }
        });
        alarmMap.keySet().forEach(it -> {
            alarmMap2.put(it.split("-")[1], alarmMap.get(it));
        });
        //先找出所有有中断的路径
        Map<Integer, List<LinkRoutePath>> breakRouteMap = routePathList.stream().filter(it -> alarmRouteIdList.contains(it.getLinkId())).collect(Collectors.groupingBy(LinkRoutePath::getLinkId));
        //通过截取每个路径中断之后的所有ip放进list
        List<String> afterBreakIp = new ArrayList<>();
        routePathList.forEach(it -> it.setRoutePathSplit(it.getRoutePath() != null ? Arrays.asList(it.getRoutePath().split(",")) : new ArrayList<>()));
        alarmList.stream().filter(it -> it.getAlarmType() == 1).forEach(it -> {
            String rightAlarmIp = it.getAlarmIp().split("-")[1];
            if (!breakRouteMap.containsKey(it.getRouteId())) {
                return;
            }
            String routePath = breakRouteMap.get(it.getRouteId()).get(0).getRoutePath();
            String[] afterIps = routePath.split(rightAlarmIp + ",");
            for (int i = 0; i < afterIps.length; i++) {
                if (i == 0) {
                    continue;
                }
                String after = rightAlarmIp;
                for (String s : afterIps[i].split(",")) {
                    if (after == null || "".equals(after)) {
                        after = s;
                        continue;
                    }
                    if ("".equals(s)) {
                        continue;
                    }
                    afterBreakIp.add(it.getRouteId() + "," + after + "," + s);
                    after = s;

                }
            }
        });
        //统计出现次数
        List<Integer> errorState = Arrays.asList(1, 2, 3);
        //处理自身颜色
        //记录id颜色
        Map<String, Integer> nodeColorMap = new HashMap<>();
        List<VNodesVo> nodesVoList = allList;
//                .stream().filter(it-> it.getId().split("_").length > 2).collect(Collectors.toList());
        nodesVoList.forEach(it -> {
            boolean find = false;
            List<String> alarmIpList = new ArrayList<>();
            String[] ipArr = it.getId().split("_");
            if (ipArr.length == 2) {
                alarmIpList.add(ipArr[1]);
            } else if (ipArr.length == 4) {
                alarmIpList.add(ipArr[1] + "_" + ipArr[2] + "_" + ipArr[3]);
            } else if (ipArr.length == 3) {
                for (String nextIp : it.getNextIps()) {
                    String alarmIp = ipArr[1] + "-" + nextIp;
                    alarmIpList.add(alarmIp);
                }
            } else if (ipArr.length == 5) {
                for (String nextIp : it.getNextIps()) {
                    String alarmIp = ipArr[1] + "_" + ipArr[2] + "_" + ipArr[3] + "-" + nextIp;
                    alarmIpList.add(alarmIp);
                }
            }
            for (String alarmIp : alarmIpList) {
                Map<String, Integer> useMap = alarmIp.split("-").length == 1 ? alarmMap2 : alarmMap;
                if (useMap.containsKey(alarmIp)) {
                    it.setInterruptShowGrayNode(null);
                    find = true;
                    it.setInterruptShowGrayNode(null);
                    if (!nodeColorMap.containsKey(alarmIp)) {
                        nodeColorMap.put(it.getId(), useMap.get(alarmIp));
                        it.setState(useMap.get(alarmIp));
                    }
                    if (nodeColorMap.get(alarmIp) != null && nodeColorMap.get(alarmIp) < it.getState()) {
                        it.setState(useMap.get(alarmIp));
                    }
                    if (it.getState() == 1) {
                        break;
                    }
                }
            }
            if (!find) {
                it.setState(null);
                boolean gray = alarmRouteIdList.containsAll(it.getLinkIds());
                int count = 0;
                for (String nextIp : it.getNextIps()) {
                    for (Integer linkId : it.getLinkIds()) {
                        if (afterBreakIp.contains(linkId + "," + it.getValue() + "," + nextIp)) {
                            count++;
                        }
                    }
                }
                if (gray && (count == it.getLinkIds().size() || it.getNextIps().size() == 0)) {
                    it.setInterruptShowGrayNode(1);//在中断之后的ip中，则是灰色
                    nodeColorMap.put(it.getId(), 5);
                } else {
                    it.setInterruptShowGrayNode(null);
                    nodeColorMap.put(it.getId(), 4);
                }
            }
        });
        //处理完自身颜色后处理前后线路颜色
        for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
            boolean findAlarm = false;
//            if (vNodeRouteVo.getSourceIp().equals("*") || vNodeRouteVo.getTargetIp().equals("*")) {
//                System.out.println(1);
//            }
            //通过sourceNode来获取下一个是否有多个target
//            if (vNodeRouteVo.getSource().equals("10.0.0.122_10.0.0.122") && vNodeRouteVo.getTarget().equals("10.0.0.122_10.0.0.1")
//            ) {
//                System.out.println(1);
//            }
            for (String ip : vNodeRouteVo.getLinkStr()) {
                if (alarmMap.containsKey(ip)) {
                    vNodeRouteVo.setInterruptShowGrayNode(null);
                    findAlarm = true;
                    int state = alarmMap.get(ip);
                    if (vNodeRouteVo.getState() == null || vNodeRouteVo.getState() > state) {
                        vNodeRouteVo.setState(state);
                        vNodeRouteVo.setInterruptShowGrayNode(null);
                    }
                    if (vNodeRouteVo.getState() == 1) {
                        break;
                    }
                }
            }
//            System.out.println(1);
            if (!findAlarm) {
                int count = 0;
                vNodeRouteVo.setState(null);
                vNodeRouteVo.setInterruptShowGrayNode(null);
                String ipStr = vNodeRouteVo.getSourceIp() + "," + vNodeRouteVo.getTargetIp();
                for (Integer linkId : vNodeRouteVo.getLinkIds()) {
                    if (afterBreakIp.contains(linkId + "," + ipStr)) {
                        count++;
                    }
                }
                if (vNodeRouteVo.getLinkIds().size() == count) {
                    vNodeRouteVo.setInterruptShowGrayNode(1);
                }
            }

        }
//        nodeColorMap.keySet().forEach(it -> {
//            System.out.println("id:" + it + ",value:" + nodeColorMap.get(it));
//        });
//        for (VNodesVo vNodesVo : nodesVoList) {
//            System.out.println("i:" + vNodesVo.getId() + ",state:" + vNodesVo.getState() + ",int:" + vNodesVo.getInterruptShowGrayNode());
//        }
//        for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
//            System.out.println("s:" + vNodeRouteVo.getSource() + ",t:" + vNodeRouteVo.getTarget() + ",state:" + vNodeRouteVo.getState() + ",int:" + vNodeRouteVo.getInterruptShowGrayNode());
//        }
//        System.out.println(1);
    }


    public boolean setEq(Set<Integer> id1, Set<Integer> id2) {
        if (id1.size() != id2.size()) {
            return false;
        }
        for (Integer id : id1) {
            if (!id2.contains(id)) {
                return false;
            }
        }
        return true;
    }

    /**
     * 1、处理中断节点前面是星号显示红色或者劣化节点前面是星号显示黄色问题
     * 2、处理不可用节点及其之前的连线应该根据故障链路显示对应的颜色且不应显示时延与丢包
     *
     * @param vNodeRouteVos1
     * @param vNodesVos1
     */
    private void handleBreakNodePreviousStarNodeShow(List<VNodeRouteVo> vNodeRouteVos1, List<VNodesVo> vNodesVos1) {


        /***
         *
         * 处理节点：处理不可用节点及其之前的连线应该根据故障链路显示对应的颜色且不应显示时延与丢包
         * （显示下一个节点的状态信息）,这个节点的颜色，又下一个节点决定
         */
        vNodesVos1.stream().filter(vo -> Boolean.TRUE.equals(vo.getSuspect()))
                .forEach(vo -> {
                    vNodesVos1.stream()
                            .filter(vo2 -> vo.getLinkIds().stream().anyMatch(linkIds -> vo2.getLinkIds().contains(linkIds)))
                            .filter(vo2 -> vo.getNextIps().contains(vo2.getValue()))
                            .forEach(vo2 -> {
                                // 修改 不可信节点的 颜色状态
                                if (vo2.getState() != null && vo2.getState() != 0) {
                                    vo.setState(vo2.getState());
                                }
                            });
                });


        /***
         *
         * 处理线路：处理不可用节点及其之前的连线应该根据故障链路显示对应的颜色且不应显示时延与丢包
         *
         */
        vNodeRouteVos1.stream().filter(vo -> Boolean.TRUE.equals(vo.getSuspect()))
                .forEach(vo -> {
                    if (vo.getState() != null && vo.getState() != 0) {
                        vo.setDelay(null);
                        vo.setLossRate(null);
                        vo.setFlowIntoSpeed(null);
                        vo.setFlowOutSpeed(null);
                    }

                    vNodeRouteVos1.stream()
                            .filter(vo2 -> StringUtils.equals(vo2.getCurIp(), vo.getPreIp()))
                            .filter(vo2 -> vo2.getLinkIds().stream().anyMatch(linkIds -> vo.getLinkIds().contains(linkIds)))
                            .forEach(vo2 -> {
//
                                // 修改 不可信节点前面的连线的 颜色状态
                                if (vo.getState() != null && vo.getState() != 0) {
                                    vo2.setDelay(null);
                                    vo2.setLossRate(null);
                                    vo2.setFlowIntoSpeed(null);
                                    vo2.setFlowOutSpeed(null);
                                    vo2.setState(vo.getState());
                                }
                            });
                });


        /*vNodesVos1.forEach(vo -> {
            if (vo.getState() != null && vo.getState() == 1) {
                vNodesVos1.forEach(vo2 -> {
                    if (("*").equals(vo2.getValue())) {
                        Set<Integer> linkIds = vo.getLinkIds();
                        Set<Integer> linkIdsTwo = vo2.getLinkIds();
                        boolean containsAny = linkIdsTwo.stream().anyMatch(linkIds::contains);
                        if (containsAny) {
                            String currentIp = vo.getValue();
                            Set<String> nextIps = vo2.getNextIps();
                            if (nextIps.contains(currentIp)) {
                                vo2.setState(1);
                            }
                        }
                    }
                });
            }
        });*/

        /*vNodeRouteVos1.forEach(vo -> {
            if (vo.getState() != null && vo.getState() == 1) {
                vNodeRouteVos1.forEach(vo2 -> {
                    if (("*").equals(vo2.getTargetIp())) {
                        Set<Integer> linkIds = vo.getLinkIds();
                        Set<Integer> linkIdsTwo = vo2.getLinkIds();
                        boolean containsAny = linkIdsTwo.stream().anyMatch(linkIds::contains);
                        if (containsAny) {
                            String currentIp = vo.getCurIp();
                            String nextIp = vo2.getCurIp();
                            if (currentIp.equals(nextIp)) {
                                vo2.setState(1);
                            }
                        }
                    }
                });
            }
        });*/
    }

    /**
     * 处理当前节点信息里面增加下一个不为星号的节点ip
     *
     * @param ipArr
     * @param j
     * @param nodesVo
     */
    private void handleNodeVoNextIp(String[] ipArr, int j, VNodesVo nodesVo) {
        String indexZIp = getNodeVoNextIp(ipArr, j);
        if (StringUtils.isNotBlank(indexZIp)) {
            nodesVo.getNextIps().add(indexZIp);
        }
    }


    private String getNodeVoNextIp(String[] ipArr, int j) {
        if (j < (ipArr.length - 1)) {
            String indexZIp = "";
            if (("*").equals(ipArr[j])) {
                for (int indexZ = j + 1; indexZ < ipArr.length; indexZ++) {
                    if (!("*").equals(ipArr[indexZ])) {
                        indexZIp = ipArr[indexZ];
                        break;
                    }
                }
            } else {
                for (int indexZ = j + 1; indexZ < ipArr.length; indexZ++) {
                    indexZIp = ipArr[indexZ];
                    break;
                }
            }
            return indexZIp;
        }
        return "";
    }

    /**
     * 处理背景图片
     *
     * @param topoId
     * @return
     */
    private byte[] handleBackgroundImage(VPathTopologyVo topoId) {
        byte[] backgroundImage = null;
        if (null != topoId.getBackgroundImage()) {
            backgroundImage = topoId.getBackgroundImage();
        } else {
            BackgroundImage defaultBackgroundImage = pathTopoDao.getDefaultBackgroundImage();
            if (null != defaultBackgroundImage) {
                backgroundImage = defaultBackgroundImage.getImage();
            }
        }
        return backgroundImage;
    }

    private String removeTTLFromIp(String ip) {
        if (StringUtils.isNotBlank(ip)) {
            ip = ip.replaceAll("TTL\\d+", "");
        }
        return ip;
    }

    private PathTopologyCoordinate handleTopologyPositionAndNodeCount(Integer topologyId, User user, List<VNodeRouteVo> vNodeRouteVos1, Map<String, List<String>> allShrinkIp, List<VNodesVo> allList, Integer pathTopoCoorType) {
        PathTopologyCoordinateQuery pathTopologyCoordinateQuery = new PathTopologyCoordinateQuery();
        pathTopologyCoordinateQuery.setUserId(user.getId());
        pathTopologyCoordinateQuery.setPathTopologyId(topologyId);
        pathTopologyCoordinateQuery.setPathTopoCoorType(pathTopoCoorType);
        pathTopologyCoordinateQuery.setNodeId("0");
        PathTopologyCoordinate pathTopologyCoordinate = pathTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(pathTopologyCoordinateQuery);
        if (null == pathTopologyCoordinate) {
            pathTopologyCoordinateQuery.setPathTopoCoorType(0);
            PathTopologyCoordinate firstNodePathTopologyCoordinate = pathTopoDao.queryPathTopologyCoordinate(pathTopologyCoordinateQuery);
            if (null != firstNodePathTopologyCoordinate) {
                firstNodePathTopologyCoordinate.setNodeId("0");
                firstNodePathTopologyCoordinate.setId(null);
                pathTopoDao.insertPathTopologyCoordinate(firstNodePathTopologyCoordinate);
                pathTopologyCoordinate = firstNodePathTopologyCoordinate;
            } else {
                List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("pathTopoScaleScaleCoordinates");
                //设置放大缩小比例
                Double zoomXMultiple = 1.5d;
                Double zoomYMultiple = 1.5d;
                if (!CollectionUtils.isEmpty(sysDataTables)) {
                    for (SysDataTable sysDataTable : sysDataTables) {
                        if (("zoomXMultiple").equals(sysDataTable.getLable())) {
                            zoomXMultiple = Double.parseDouble(sysDataTable.getValue());
                        } else if (("zoomYMultiple").equals(sysDataTable.getLable())) {
                            zoomYMultiple = Double.parseDouble(sysDataTable.getValue());
                        }
                    }
                }
                PathTopologyCoordinate newPathTopologyCoordinate = new PathTopologyCoordinate();
                newPathTopologyCoordinate.setNodeId("0");
                newPathTopologyCoordinate.setId(null);
                newPathTopologyCoordinate.setZoomXMultiple(zoomXMultiple);
                newPathTopologyCoordinate.setZoomYMultiple(zoomYMultiple);
                newPathTopologyCoordinate.setCoordinateHeight(1d);
                newPathTopologyCoordinate.setCoordinateWidth(1d);
                newPathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                newPathTopologyCoordinate.setUserId(user.getId());
                pathTopoDao.insertPathTopologyCoordinate(newPathTopologyCoordinate);
                pathTopologyCoordinate = newPathTopologyCoordinate;
            }
        }
        for (VNodeRouteVo vNodeRouteVo : vNodeRouteVos1) {
            List<String> mapShrinkIpVals = allShrinkIp.get(vNodeRouteVo.getSource().split("_")[0]);
            if (!CollectionUtils.isEmpty(mapShrinkIpVals)) {
                if (mapShrinkIpVals.contains(vNodeRouteVo.getTargetIp())) {
                    vNodeRouteVo.setChildFlag(1);
                }
            }

//            if (allShrinkIp.get(vNodeRouteVo.getSource().split("_")[0]).contains(vNodeRouteVo.getTargetIp())) {
//                vNodeRouteVo.setChildFlag(1);
//            }
        }
        //计算节点数量
        for (VNodesVo vo : allList) {
            //计算数量
            vo.setAllChildCount(vo.getChildList().size());
            int normalCount = 0;
            int breakCount = 0;
            int lossCount = 0;
            int unKnowCount = 0;
            for (VNodesVo vNodesVo : vo.getChildList()) {
                if (vNodesVo.getInterruptShowGrayNode() != null && vNodesVo.getInterruptShowGrayNode() == 1) {
                    unKnowCount++;
                } else if (vNodesVo.getState() == null) {
                    normalCount++;
                } else if (vNodesVo.getState() == 1) {
                    breakCount++;
                } else {
                    lossCount++;
                }
            }
            vo.setNormalChildCount(normalCount);
            vo.setBreakChildCount(breakCount);
            vo.setLossChildCount(lossCount);
            vo.setUnKnowChildCount(unKnowCount);
            //重组节点坐标
            if (vo.getChildList().size() != 0) {
                new CircleNodesUtils(vo.getChildList());
            }
        }
        return pathTopologyCoordinate;
    }

    /**
     * 处理坐标数据
     *
     * @param topologyId
     * @param user
     * @param width
     * @param height
     * @param vNodesVos1
     * @param routePathList
     * @param probeIpMap
     * @param query
     * @param allList
     * @return
     */
    private PathTopologyLocXLocYMinMax handleCoordinatesData(Integer topologyId, User user, Double width, Double height, List<VNodesVo> vNodesVos1, List<LinkRoutePath> routePathList, Map<String, String> probeIpMap, PathTopologyCoordinateQuery query, List<VNodesVo> allList, Integer pathTopoCoorType, String layoutModel, Boolean dashboardAndTopoLayoutModelIsSame) {
        List<PathTopologyCoordinate> coordinates = new LinkedList<>();
        //当仪表盘拓扑跟路径拓扑展示方式一致时使用路径拓扑的坐标，不一样时则使用原始生成的坐标
        if (dashboardAndTopoLayoutModelIsSame) {
            pathTopoCoorType = BaseConstant.FIGURE_0;
        }
        //处理坐标系数
        long startF = System.currentTimeMillis();
        if (BaseConstant.FIGURE_2 != pathTopoCoorType) {//路径拓扑时才需要坐标，仪表盘不需要
            coordinates = pathTopoDao.queryPathTopologyCoordinates(query, pathTopoCoorType);
        }
        log.info("查询坐标数据耗时=" + (System.currentTimeMillis() - startF));
        long startL = System.currentTimeMillis();
        PathTopologyLocXLocYMinMax pathTopologyLocXLocYMinMax = handlePathTopologyLocXLocYMinMax(allList, probeIpMap, width, height, layoutModel);
        dealCoordinate(topologyId, user, routePathList, allList, coordinates, pathTopologyLocXLocYMinMax, pathTopoCoorType);

        Map<String, PathTopologyCoordinate> map = coordinates.stream().filter(it -> !"0".equals(it.getNodeId()))
                .collect(Collectors.toMap(
                        coordinate -> coordinate.getNodeId() + "_" + coordinate.getPathTopologyId(),
                        Function.identity(),
                        (existingValue, newValue) -> existingValue
                ));
//            coordinates = null ;
        log.info("查询处理最大最小坐标数据耗时=" + (System.currentTimeMillis() - startL));
        if (!ObjectUtils.isEmpty(coordinates)) {
            long startM = System.currentTimeMillis();
            // 查询该拓扑图是否有路径切换，如果有则删除历史坐标
            long time = coordinates.get(0).getCreateTime().getTime() / 1000;
            /*int count = pathTopoDao.exsitRouteChange(routePathList, time);*/
            int count = 0;
            List<Integer> routeChangeNewRouteIds = pathTopoDao.exsitRouteChangeNewRouteId(time);
            if(!CollectionUtils.isEmpty(routeChangeNewRouteIds) && !CollectionUtils.isEmpty(routePathList)){
                Long countLong = routePathList.stream().filter(routeChange-> null != routeChange.getLinkId() && routeChangeNewRouteIds.contains(routeChange.getLinkId())).count();
                count = null != countLong ? countLong.intValue() : 0;
            }
            // (1)坐标保存后有路径切换记录，则需重新刷新坐标
            // (2)如果存在虚拟节点，之前保存位置，后面又取消虚拟节点，也会重新定位(这个直接判断节点的个数是否相等就行了)
            boolean refreshNodeState = (allList.size() != map.size() && vNodesVos1.size() != map.size());
            if (count > 0 || refreshNodeState) {
                // 删除坐标
                PathTopologyCoordinate coordinate = new PathTopologyCoordinate();
                coordinate.setPathTopologyId(topologyId);
                coordinate.setPathTopoCoorType(query.getPathTopoCoorType());
                pathTopoDao.deleteNodeCoordinates(coordinate);
                // 保存坐标
                saveCoo(topologyId, user, vNodesVos1, pathTopologyLocXLocYMinMax, pathTopoCoorType);
            } else {
                // 存在历史坐标，覆盖坐标
                vNodesVos1.forEach(v -> {
                    String nodeId = v.getId();
                    PathTopologyCoordinate coordinate = map.get(nodeId + "_" + topologyId);
                    if (coordinate != null) {
                        v.setLocX(coordinate.getNodeX());
                        v.setLocY(coordinate.getNodeY());
                    }
                });
            }
            log.info("查询刷新坐标数据耗时=" + (System.currentTimeMillis() - startM));
        } else {
            long startM = System.currentTimeMillis();
            // 保存坐标
            saveCoo(topologyId, user, vNodesVos1, pathTopologyLocXLocYMinMax, pathTopoCoorType);
            log.info("查询保存坐标数据耗时=" + (System.currentTimeMillis() - startM));
        }
        return pathTopologyLocXLocYMinMax;
    }

    /**
     * 处理算法数据 坐标数据
     *
     * @param vNodesVos1
     * @param routePathList
     * @param allShrinkIp
     * @param newDestLinkMap
     * @return
     */
    private List<VNodesVo> handleAlgorithmVNodesVi(List<VNodesVo> vNodesVos1, List<LinkRoutePath> routePathList, Map<String, List<String>> allShrinkIp, Map<String, Map<String, List<String>>> newDestLinkMap) {
        List<VNodesVo> allList = new LinkedList<>();
        for (VNodesVo vo : vNodesVos1) {
            if (newDestLinkMap.get(vo.getProbeIp()).containsKey(vo.getNodeId())) {
                vo.setShrinkFlag(1);
                List<String> childIpList = newDestLinkMap.get(vo.getProbeIp()).get(vo.getNodeId());
                for (VNodesVo vNodesVo : vNodesVos1) {
                    if (childIpList.contains(vNodesVo.getNodeId()) && vNodesVo.getProbeIp().equals(vo.getProbeIp())) {
                        vo.getChildList().add(vNodesVo);
                    }
                }
            }
            if (!allShrinkIp.get(vo.getProbeIp()).contains(vo.getNodeId())) {
                allList.add(vo);
            }
        }
        for (LinkRoutePath linkRoutePath : routePathList) {
            for (String ip : allShrinkIp.get(linkRoutePath.getProbeIp())) {
                if (linkRoutePath.getDestIp().equals(ip)) {
                    linkRoutePath.setRoutePath(handleStr(linkRoutePath.getRoutePath().replace(linkRoutePath.getDestIp(), "")));
                }
            }
            String s = linkRoutePath.getRoutePath().substring(linkRoutePath.getRoutePath().length() - 1);
            if (s.equals(",")) {
                linkRoutePath.setRoutePath(linkRoutePath.getRoutePath().substring(0, linkRoutePath.getRoutePath().length() - 1));
            }
        }
        /*for (LinkRoutePath linkRoutePath : routePathList) {
            String s = linkRoutePath.getRoutePath().substring(linkRoutePath.getRoutePath().length() - 1);
            if (s.equals(",")) {
                linkRoutePath.setRoutePath(linkRoutePath.getRoutePath().substring(0, linkRoutePath.getRoutePath().length() - 1));
            }
        }*/
        allList = findTopoXYNew(vNodesVos1, routePathList);
        return allList;
    }


    private String handleStr(String str) {
        if (str.contains(",,")) {
            str = str.replaceAll(",,", ",");
            handleStr(str);
        }
        return str;
    }

    private void getPeerToPeerData(String ids, List<LinkRoutePath> linkRoutePath, User user, List<VNodeRouteVo> obj, List<VNodesVo> nodesVos, VPathTopologyVo topoId, List<Integer> peerTaskIdList) {
        PeertopeerMontageTopologyQuery query = new PeertopeerMontageTopologyQuery();
        query.setIds(ids);
        List<GongHangIndexDataVo> gongHangIndexDataVos = pathTopoRestTemplateAware.postBatch(query);
        //处理路径拓扑增加配置首尾显示的节点数,重新生成路径节点信息
        handlePeerToPeerHeadAndEndShowNodeNum(topoId, gongHangIndexDataVos);
        Map<String, VNodesVo> nodeMap = new LinkedHashMap<>();
        int tempLinkId = 0;//临时设置的路径id
        Set<String> allSet = new HashSet<>();
        if (!CollectionUtils.isEmpty(gongHangIndexDataVos)) {
            gongHangIndexDataVos = gongHangIndexDataVos.stream().filter(data -> data != null && data.getPeertopeerTopologyId() != null).sorted((o1, o2) -> Integer.compare(o1.getPeertopeerTopologyId(), o2.getPeertopeerTopologyId())).collect(Collectors.toList());
        }
        for (GongHangIndexDataVo post : gongHangIndexDataVos) {
            if (1 == topoId.getFaultFlag()) {
                if (null != post.getFaultFlag() && !post.getFaultFlag()) {
                    continue;
                }
            }
            tempLinkId = tempLinkId - 1;
            if (ObjectUtils.isEmpty(post) || CollectionUtils.isEmpty(post.getListl())) {
                // 空则直接返回 跳过此任务
                continue;
            }
            List<GongHangLinkFigureBo> listl = post.getListl();
            String probeIp = listl.get(0).getIP1();
            // 封装连线
            getRoutePath(linkRoutePath, listl, probeIp);
            List<Integer> postAllLinkIds = listl.stream().map(GongHangLinkFigureBo::getLinkId).distinct().collect(Collectors.toList());
            int j = 1;
            int z = 1;
            for (int i = 0; i < listl.size(); i++) {
                if (i < (listl.size() - 1)) {
                    if (!listl.get(i).getLinkId().equals(listl.get(i + 1).getLinkId())) {
                        listl.get(i).setLinkId(listl.get(i + 1).getLinkId());
                        listl.get(i).setDirection(listl.get(i + 1).getDirection());
                    }
                }
                peerTaskIdList.add(listl.get(i).getBizDataId());
                // 初始化节点
                VNodesVo nodesVo = createVNodesVo(listl, i, probeIp, user.getOrgId());
                // 初始化线路
                VNodeRouteVo vNodeRouteVo = createVNodeRouteVo(i, listl);
                if (null != post.getStartScalingNodeIndex() && i == (post.getStartScalingNodeIndex() - 1)) {
                    vNodeRouteVo.setScalingSplicingPoint(1);
                }
                // source
                if ("*".equals(listl.get(i).getIP1()) && i < listl.size() - 1 && "*".equals(listl.get(i + 1).getIP1())) {
                    // 连续星号拿到第一个星号前一个节点
                    vNodeRouteVo.setSource(probeIp + "_" + listl.get(i - j).getIP1() + "_" + j);
                    nodesVo.setId(probeIp + "_" + listl.get(i - j).getIP1() + "_" + j);
                    nodesVo.setNodeId(listl.get(i - j).getIP1() + "_" + j);
                    j++;
                } else if ("*".equals(listl.get(i).getIP1()) && i > 0) {
                    vNodeRouteVo.setSource(probeIp + "_" + listl.get(i - j).getIP1() + "_" + j);
                    nodesVo.setId(probeIp + "_" + listl.get(i - j).getIP1() + "_" + j);
                    nodesVo.setNodeId(listl.get(i - j).getIP1() + "_" + j);
                    // 星号结束，重置下标
                    j = 1;
                } else {
                    vNodeRouteVo.setSource(probeIp + "_" + listl.get(i).getIP1());
                    nodesVo.setId(probeIp + "_" + listl.get(i).getIP1());
                    nodesVo.setNodeId(listl.get(i).getIP1());
                }
//                vNodeRouteVo.setSourceIp(listl.get(i).getIP1());
//                vNodeRouteVo.setSourceIp(listl.get(0).getIP1());
                // target
                // 连续星号
                if ("*".equals(listl.get(i).getIP1()) && i < listl.size() - 1 && "*".equals(listl.get(i + 1).getIP1())) {
                    vNodeRouteVo.setTarget(probeIp + "_" + listl.get(i - z).getIP1() + "_" + (z + 1));
                    vNodeRouteVo.setTargetIp("*");
                    z++;
                } else if (i < listl.size() - 1 && "*".equals(listl.get(i + 1).getIP1())) {
                    // 星号开始，重置下标
                    z = 1;
                    vNodeRouteVo.setTarget(probeIp + "_" + listl.get(i).getIP1() + "_" + z);
                    vNodeRouteVo.setTargetIp("*");
                } else {
                    vNodeRouteVo.setTarget(probeIp + "_" + listl.get(i).getNextIp());
                    vNodeRouteVo.setTargetIp(listl.get(i).getNextIp());
                }
                String key = vNodeRouteVo.getSource() + "#" + vNodeRouteVo.getTarget();
                if (!allSet.contains(key)) {
                    //处理每个线路的节点对信息
                    if (!CollectionUtils.isEmpty(vNodeRouteVo.getLinkIds())) {
                        for (Integer linkId : vNodeRouteVo.getLinkIds()) {
                            handleVNodeRouteLinkNodePairVo(linkId, vNodeRouteVo, vNodeRouteVo.getCurIp(), vNodeRouteVo.getPreIp());
                        }
                    }
                    obj.add(vNodeRouteVo);
                } else {
                    //处理同一条线路，颜色的权重
                    Integer newNodeRouteState = vNodeRouteVo.getState();
                    if (null != newNodeRouteState && newNodeRouteState > 0) {
                        Optional<VNodeRouteVo> existVNodeRouteVo = obj.stream().filter(nodeRoute -> nodeRoute.getSource().equals(vNodeRouteVo.getSource()) && nodeRoute.getTarget().equals(vNodeRouteVo.getTarget())).findFirst();
                        if (existVNodeRouteVo.isPresent()) {
                            Integer beforeNodeRouteState = existVNodeRouteVo.get().getState();
                            if (null == beforeNodeRouteState) {
                                existVNodeRouteVo.get().setState(newNodeRouteState);
                                existVNodeRouteVo.get().setInterruptShowGrayNode(null);
                                // 更新已存在的线路里面的路径id参数值
                                Set<Integer> linkIds = new TreeSet<>();
                                linkIds.add(tempLinkId);
                                linkIds.addAll(existVNodeRouteVo.get().getLinkIds());
                                linkIds.addAll(vNodeRouteVo.getLinkIds());
                                existVNodeRouteVo.get().setLinkIds(linkIds);
                                existVNodeRouteVo.get().setDirecion(vNodeRouteVo.getDirecion());
                            } else {
                                if (newNodeRouteState < beforeNodeRouteState) {
                                    existVNodeRouteVo.get().setState(newNodeRouteState);
                                    existVNodeRouteVo.get().setInterruptShowGrayNode(null);
                                    // 更新已存在的线路里面的路径id参数值
                                    Set<Integer> linkIds = new TreeSet<>();
                                    linkIds.add(tempLinkId);
                                    linkIds.addAll(existVNodeRouteVo.get().getLinkIds());
                                    linkIds.addAll(vNodeRouteVo.getLinkIds());
                                    existVNodeRouteVo.get().setLinkIds(linkIds);
                                }
                            }
                        }
                        //处理每个线路的节点对信息
                        if (!CollectionUtils.isEmpty(vNodeRouteVo.getLinkIds())) {
                            for (Integer linkId : vNodeRouteVo.getLinkIds()) {
                                handleVNodeRouteLinkNodePairVo(linkId, existVNodeRouteVo.get(), vNodeRouteVo.getCurIp(), vNodeRouteVo.getPreIp());
                            }
                        }
                    }
                }
                allSet.add(key);
                //处理悬浮目标节点整个路径高亮问题，给despLinkIds字段赋值，tempLinkId是临时设置的路径id，因为端对端一条路径有很多个不同路径id，并且不同端对端存在交叉路径id
                //，所有用一个临时设置的路径id设置进去
//                Optional<VNodesVo> existingNode = nodesVos.stream().filter(node -> node.equals(nodesVo)).findFirst();
                Optional<VNodesVo> existingNode = nodesVos.stream().filter(node -> node.getId().equals(nodesVo.getId())).findFirst();
                if (existingNode.isPresent()) {
                    // 更新已存在的节点对象的参数值
                    Set<Integer> linkIds = new TreeSet<>();
                    linkIds.add(tempLinkId);
                    linkIds.addAll(existingNode.get().getLinkIds());
                    linkIds.addAll(nodesVo.getLinkIds());
                    existingNode.get().setLinkIds(linkIds);
                    if (4 == nodesVo.getType()) {
                        Set<Integer> despLinkIds = new TreeSet<>();
                        despLinkIds.add(tempLinkId);
                        existingNode.get().getDespLinkIds().addAll(despLinkIds);
                    }
                    //处理同一个节点，颜色的权重
                    Integer newNodeStatus = nodesVo.getState();
                    if (null != newNodeStatus && newNodeStatus > 0) {
                        Integer beforeNodeStatus = existingNode.get().getState();
                        if (null == beforeNodeStatus) {
                            existingNode.get().setState(newNodeStatus);
                            existingNode.get().setInterruptShowGrayNode(null);
                        } else {
                            if (newNodeStatus < beforeNodeStatus) {
                                existingNode.get().setState(newNodeStatus);
                                existingNode.get().setInterruptShowGrayNode(null);
                            }
                        }
                    }
                } else {
                    Set<Integer> linkIds = new TreeSet();
                    linkIds.add(tempLinkId);
                    linkIds.addAll(nodesVo.getLinkIds());
                    nodesVo.setLinkIds(linkIds);
                    if (4 == nodesVo.getType()) {
                        Set<Integer> despLinkIds = new TreeSet();
                        despLinkIds.add(tempLinkId);
                        nodesVo.getDespLinkIds().addAll(despLinkIds);
                    }
                    nodesVos.add(nodesVo);
                }
                vNodeRouteVo.getLinkStr().add(vNodeRouteVo.getSourceIp() + "-" + vNodeRouteVo.getTargetIp());
            }
            // 删除最后一条
            /*obj.remove(obj.size() - 1);*/
        }
    }

    /**
     * 处理路径拓扑增加配置首尾显示的节点数,重新生成路径节点信息
     *
     * @param topoId
     * @param gongHangIndexDataVos
     */
    private void handlePeerToPeerHeadAndEndShowNodeNum(VPathTopologyVo topoId, List<GongHangIndexDataVo> gongHangIndexDataVos) {

        Integer headShowNodeHopNum = null != topoId.getHeadShowNodeNum() ? topoId.getHeadShowNodeNum() : 0;
        Integer endShowNodeHopNum = null != topoId.getEndShowNodeNum() ? topoId.getEndShowNodeNum() : 0;
        topoId.setMaxNodeHopsNum(0);
        for (GongHangIndexDataVo post : gongHangIndexDataVos) {
            List<GongHangLinkFigureBo> listl = post.getListl();
            Boolean isExistScalingNode = false;
            if (!CollectionUtils.isEmpty(listl)) {
                List<GongHangLinkFigureBo> newListl = new ArrayList<>();
                //计算最大路径节点跳数
                Integer linkNodeHopsNum = listl.size();
                if (linkNodeHopsNum > topoId.getMaxNodeHopsNum()) {
                    topoId.setMaxNodeHopsNum(linkNodeHopsNum);
                }
                //当路径跳数小于设置的开始跳数和结束跳数之和则不收缩
                int totalShowNodeHopNum = endShowNodeHopNum + headShowNodeHopNum;
                if (totalShowNodeHopNum < linkNodeHopsNum && totalShowNodeHopNum > 0) {
                    //告警路径节点都展示
                    boolean isFaultAlarmLink = listl.stream().filter(gh -> ("r").equals(gh.getNodeColor()) || ("y").equals(gh.getNodeColor())).count() > 0 ? true : false;
                    if (!isFaultAlarmLink) {
                        Integer newEndShowNodeHopNum = linkNodeHopsNum - endShowNodeHopNum;
                        isExistScalingNode = true;
                        for (int i = 0; i < listl.size(); i++) {
                            if (i < headShowNodeHopNum || i >= newEndShowNodeHopNum) {
                                newListl.add(listl.get(i));
                            }
                        }
                    } else {
                        newListl.addAll(listl);
                    }
                } else {
                    newListl.addAll(listl);
                }
                for (int index = 0; index < newListl.size(); index++) {
                    if (index <= (newListl.size() - 2)) {
                        String nextIp = "";
                        for (int i = index + 1; i < newListl.size(); i++) {
                            if (!("*").equals(newListl.get(i).getIP1())) {
                                nextIp = newListl.get(i).getIP1();
                                break;
                            }
                        }
                        newListl.get(index).setNextIp(nextIp);
                    }
                }
                post.setListl(newListl);
            }
            if (isExistScalingNode) {
                post.setStartScalingNodeIndex(headShowNodeHopNum);
                post.setEndScalingNodeIndex(endShowNodeHopNum);
            }
        }
    }

    private void getRoutePath(List<LinkRoutePath> linkRoutePath2, List<GongHangLinkFigureBo> list, String probeIp) {
        StringBuilder pathRoute1 = new StringBuilder();
        for (GongHangLinkFigureBo gongHangLinkFigureBo : list) {
            pathRoute1.append(gongHangLinkFigureBo.getIP1()).append(",");
        }
        String pathRoute = pathRoute1.substring(0, pathRoute1.length() - 1);
        LinkRoutePath linkRoutePath = new LinkRoutePath();
        linkRoutePath.setLinkId(list.get(0).getLinkId());
        linkRoutePath.setTaskId(list.get(0).getBizDataId());
        linkRoutePath.setProbeIp(probeIp);
        linkRoutePath.setProbeId(list.get(0).getLinkId() + "");
        linkRoutePath.setRoutePath(pathRoute);
        linkRoutePath.setLinkIdList(list.stream().map(GongHangLinkFigureBo::getLinkId).collect(Collectors.toList()));
        linkRoutePath2.add(linkRoutePath);
    }

    private byte[] getBackImage(VPathTopologyVo topoId) {
        byte[] backgroundImage = handleBackgroundImage(topoId);
        return backgroundImage;
    }

    private void dealCoordinate(Integer topologyId, User user, List<LinkRoutePath> routePathList, List<VNodesVo> vNodesVos1, List<PathTopologyCoordinate> coordinates, PathTopologyLocXLocYMinMax pathTopologyLocXLocYMinMax, Integer pathTopoCoorType) {

        // 查询已经存在 坐标点位置
        Map<String, PathTopologyCoordinate> map = coordinates.stream().filter(it -> !"0".equals(it.getNodeId()))
                .collect(Collectors.toMap(
                        coordinate -> coordinate.getNodeId() + "_" + coordinate.getPathTopologyId(),
                        Function.identity(),
                        (existingValue, newValue) -> existingValue
                ));
        if (!ObjectUtils.isEmpty(coordinates)) {
            // 查询该拓扑图是否有路径切换，如果有则删除历史坐标
            long time = coordinates.get(0).getCreateTime().getTime() / 1000;
            /*int count = pathTopoDao.exsitRouteChange(routePathList, time);*/
            int count = 0;
            List<Integer> routeChangeNewRouteIds = pathTopoDao.exsitRouteChangeNewRouteId(time);
            if(!CollectionUtils.isEmpty(routeChangeNewRouteIds) && !CollectionUtils.isEmpty(routePathList)){
                Long countLong = routePathList.stream().filter(routeChange-> null != routeChange.getLinkId() && routeChangeNewRouteIds.contains(routeChange.getLinkId())).count();
                count = null != countLong ? countLong.intValue() : 0;
            }
            // (1)坐标保存后有路径切换记录，则需重新刷新坐标
            // (2)如果存在虚拟节点，之前保存位置，后面又取消虚拟节点，也会重新定位(这个直接判断节点的个数是否相等就行了)
            boolean refreshNodeState = vNodesVos1.size() != map.size();
            if (count > 0 || refreshNodeState) {
                // 删除坐标
                PathTopologyCoordinate coordinate = new PathTopologyCoordinate();
                coordinate.setPathTopologyId(topologyId);
                coordinate.setPathTopoCoorType(pathTopoCoorType);
                pathTopoDao.deleteNodeCoordinates(coordinate);
                // 保存坐标
                saveCoo(topologyId, user, vNodesVos1, pathTopologyLocXLocYMinMax, pathTopoCoorType);
            } else {
                // 存在历史坐标，覆盖坐标
                vNodesVos1.forEach(v -> {
                    String nodeId = v.getId();
                    PathTopologyCoordinate coordinate = map.get(nodeId + "_" + topologyId);
                    if (coordinate != null) {
                        v.setLocX(coordinate.getNodeX());
                        v.setLocY(coordinate.getNodeY());
                    }
                });
            }
        } else {
            // 保存坐标
            saveCoo(topologyId, user, vNodesVos1, pathTopologyLocXLocYMinMax, pathTopoCoorType);
        }
    }

    /**
     * 把线路重合和交叉的所有linkid赋值到节点上
     * @param vNodesVos1
     * @param vNodeRouteVos1
     */
//    private void handleVNodesVoLinkIds(List<VNodesVo> vNodesVos1, List<VNodeRouteVo> vNodeRouteVos1) {
//        Map<String, Set<Integer>> resultMap = vNodeRouteVos1.stream().filter(nr->!("*").equals(nr.getTargetIp()))
//                .collect(Collectors.groupingBy(VNodeRouteVo::getTargetIp, Collectors.mapping(VNodeRouteVo::getLinkIds, Collectors.toList())))
//                .entrySet().stream().collect(Collectors.toMap(Map.Entry::getKey, entry -> entry.getValue().stream().flatMap(Collection::stream)
//                .collect(Collectors.toSet())));
//        for (VNodesVo vNodesVo:vNodesVos1) {
//            if(resultMap.containsKey(vNodesVo.getValue())){
//                vNodesVo.setLinkIds(resultMap.get(vNodesVo.getValue()));
//            }
//        }
//    }


    /**
     * 处理路径拓扑增加配置首尾显示的节点数,重新生成路径节点信息
     *
     * @param topoId
     * @param faultIpVos
     * @param routePath
     * @param linkId
     * @param ipArr
     * @return
     */
//    private String[] handleHeadAndEndShowNodeNum(VPathTopologyVo topoId, List<VFaultIpVo> faultIpVos, LinkRoutePath routePath, Integer linkId, String[] ipArr, String ip) {
//        Integer headShowNodeNum = null != topoId.getHeadShowNodeNum()?topoId.getHeadShowNodeNum():0;
//        Integer endShowNodeNum = null != topoId.getEndShowNodeNum()?topoId.getEndShowNodeNum():0;
//
//        List<String> routePathIps = new ArrayList<>();
//        Boolean isExistScalingNode = false;
//        //当相差2时则还原路径拓扑,不收缩
//        if(2 == (endShowNodeNum-headShowNodeNum)){
//            for (int i = 0; i < ipArr.length; i++) {
//                ip = ipArr[i];
//                routePathIps.add(ip);
//            }
//        }else{
//            //告警路径节点都展示
//            boolean isFaultAlarmLink = handleNodeIsFaultAlarm(linkId,faultIpVos);
//            for (int i = 0; i < ipArr.length; i++) {
//                ip = ipArr[i];
//                if(!isFaultAlarmLink && endShowNodeNum < ipArr.length){
//                    if((headShowNodeNum<i) && (i<=(endShowNodeNum-1))){
//                        isExistScalingNode = true;
//                        continue;
//                    }
//                }
//                routePathIps.add(ip);
//            }
//        }
//        routePath.setRoutePath(routePathIps.stream().collect(Collectors.joining(",")));
//        ipArr = routePath.getRoutePath().split(",");
//        if(isExistScalingNode){
//            routePath.setStartScalingNodeIndex(headShowNodeNum+1);
//            routePath.setEndScalingNodeIndex(endShowNodeNum);
//        }
//        return ipArr;
//    }
    private String[] handleHeadAndEndShowNodeNum(VPathTopologyVo topoId, List<VFaultIpVo> faultIpVos, LinkRoutePath routePath, Integer linkId, String[] ipArr) {
        Integer headShowNodeHopNum = null != topoId.getHeadShowNodeNum() ? topoId.getHeadShowNodeNum() : 0;
        Integer endShowNodeHopNum = null != topoId.getEndShowNodeNum() ? topoId.getEndShowNodeNum() : 0;

        List<String> routePathIps = new ArrayList<>();
        List<String> routePathIpsTemp = new ArrayList<>();
        Boolean isExistScalingNode = false;
        Integer linkNodeHopsNum = ipArr.length;
        for (int i = 0; i < ipArr.length; i++) {
            routePathIpsTemp.add(ipArr[i]);
        }
        //当路径跳数小于设置的开始跳数和结束跳数之和则不收缩
        int totalShowNodeHopNum = endShowNodeHopNum + headShowNodeHopNum;
        if (totalShowNodeHopNum < linkNodeHopsNum && totalShowNodeHopNum > 0) {
            //告警路径节点不缩略
            boolean isFaultAlarmLink = handleNodeIsFaultAlarm(linkId, faultIpVos);
//            boolean isFaultAlarmLink = false;
            if (isFaultAlarmLink) {
                routePathIps.addAll(routePathIpsTemp);
            } else {
                Integer newEndShowNodeHopNum = linkNodeHopsNum - endShowNodeHopNum;
                isExistScalingNode = true;
                for (int i = 0; i < ipArr.length; i++) {
                    if (i < headShowNodeHopNum || i >= newEndShowNodeHopNum) {
                        routePathIps.add(ipArr[i]);
                    }
                }
            }
        } else {
            routePathIps.addAll(routePathIpsTemp);
        }
        routePath.setRoutePath(routePathIps.stream().collect(Collectors.joining(",")));
        ipArr = routePath.getRoutePath().split(",");
        if (isExistScalingNode) {
            routePath.setStartScalingNodeIndex(headShowNodeHopNum);
            routePath.setEndScalingNodeIndex(endShowNodeHopNum);
        }
        return ipArr;
    }

    /**
     * 处理判断路径是否是故障路径
     *
     * @param topoLinkId
     * @param faultIpVos
     * @return
     */
    private Boolean handleNodeIsFaultAlarm(Integer topoLinkId, List<VFaultIpVo> faultIpVos) {
        boolean isFaultAlarm = false;
        List<VFaultIpVo> faultIpVoList = faultIpVos.stream().filter(vFaultIpVo -> {
            return StringUtils.isNotBlank(vFaultIpVo.getLinkIds()) && StringUtils.isNotBlank(vFaultIpVo.getErrorIp());
        }).filter(faultIpVo -> {
            // 加上链路ID，来区别重复的数据
            Boolean isExits = false;
            List<Integer> linkIds = ListUtils.toListSort(faultIpVo.getLinkIds());
            if (linkIds.contains(topoLinkId)) {
                isExits = true;
            }
            return isExits;
        }).collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(faultIpVoList)) {
            isFaultAlarm = true;
        }
        return isFaultAlarm;
    }

    /**
     * 处理拓扑图方向首次加载，目标数小于等于30时，横向显示；目标数大于30时，竖向显示；
     *
     * @param topoId
     * @param fibreSourceVOs
     * @return
     */
    private Integer handleTopoDirection(VPathTopologyVo topoId, List<FibreSourceVO> fibreSourceVOs) {
        Integer directionVerticalTransverse = 0;
        if (null == topoId.getDirectionVerticalTransverse()) {
            List<FibreNodeVO> fibreNodeVOList = new ArrayList<>();
            for (FibreSourceVO fibreSourceVO : fibreSourceVOs) {
                if (!CollectionUtils.isEmpty(fibreSourceVO.getChildren())) {
                    fibreNodeVOList.addAll(fibreSourceVO.getChildren());
                }
            }
            long targetNodeCount = fibreNodeVOList.stream().count();
            if (targetNodeCount >= 50) {
                directionVerticalTransverse = 1;
                pathTopoDao.updatePathTopoDirection(topoId.getId(), directionVerticalTransverse);
            } else {
                pathTopoDao.updatePathTopoDirection(topoId.getId(), directionVerticalTransverse);
            }
        } else {
            directionVerticalTransverse = topoId.getDirectionVerticalTransverse();
        }
        return directionVerticalTransverse;
    }

    /**
     * 2024-06-12 张高力确认
     * 默认加载时，根据算法规则，自动选择使用哪种布局方式，手动修改布局方式后，保存布局方式，下次加载时使用保存的布局方式。
     * 平均跳数：J，所有路径跳数总和/路径数
     * 中间节点数：M，归并后，中间节点数
     * 目标数：T
     * J>=10，默认使用树型图，10在数据库可配置
     * 5<=J<=10，若T/（M/路径数）>2，使用星形图，否则使用树型图，2在数据库可配置
     * J<5，使用星形图图，5在数据库可配置
     *
     * @param topoId
     * @param routePathList
     * @param vNodesVos1
     */
    private void getLayoutModel(VPathTopologyVo topoId, List<LinkRoutePath> routePathList, List<VNodesVo> vNodesVos1) {
        if (ObjectUtils.isEmpty(topoId.getLayoutModel())) {
            // 无记录 使用默认布局方式
            // 路径数
            double pathSize = Double.parseDouble(String.valueOf(routePathList.size()));
            double totalPath = 0d;
            for (LinkRoutePath linkRoutePath : routePathList) {
                int length = linkRoutePath.getRoutePath().split(",").length;
                totalPath = totalPath + Double.parseDouble(String.valueOf(length));
            }
            // 目标节点
            double targetNodeCount = 0d;
            // 探针
            double sourceNodeCount = 0d;
            for (VNodesVo nodesVo : vNodesVos1) {
                Integer inconType = nodesVo.getInconType();
                if (inconType.equals(1)) {
                    sourceNodeCount++;
                }
                if (inconType.equals(6)) {
                    targetNodeCount++;
                }
            }
            // 默认参数
//            Map<String, Integer> defaultLayoutModel = pathTopoDao.getDefaultLayoutModel();
            Double avgHopMax = 10d;
            Double avgHopMin = 5d;
            Double pathParam = 2d;
            List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("topoLayoutModel");
            if (!CollectionUtils.isEmpty(sysDataTables)) {
                for (SysDataTable sysDataTable : sysDataTables) {
                    if (("avgHopMax").equals(sysDataTable.getLable())) {
                        avgHopMax = Double.parseDouble(sysDataTable.getValue());
                    } else if (("avgHopMin").equals(sysDataTable.getLable())) {
                        avgHopMin = Double.parseDouble(sysDataTable.getValue());
                    } else if (("pathParam").equals(sysDataTable.getLable())) {
                        pathParam = Double.parseDouble(sysDataTable.getValue());
                    }
                }
            }
            // 中间节点
            double M = (Double.parseDouble(String.valueOf(vNodesVos1.size())) - sourceNodeCount - targetNodeCount);
            double param = 0d;
            if (M != 0d) {
                param = targetNodeCount / (M / pathSize);
            }
            double J = (totalPath / Double.parseDouble(String.valueOf(routePathList.size())));
            topoId.setLayoutModel("0");
            if (J > avgHopMax) {
                topoId.setLayoutModel("0");
            } else if (J <= avgHopMax && J >= avgHopMin) {
                if (param > pathParam) {
                    topoId.setLayoutModel("2");
                }
            } else if (J < avgHopMin) {
                topoId.setLayoutModel("2");
            }
        }
    }

    /**
     * 处理图标展示类型
     *
     * @param taskDestTypeMap
     * @param vNodesVos1
     */
    private void handleIconShowType(Map<Integer, Integer> taskDestTypeMap, List<VNodesVo> vNodesVos1, List<Integer> orgIds, Map<String, String> showProbeIpMap, Map<String, String> showDestIpMap,Map<String, Integer> deviceTypeMap) {
        //处理设备类型
        /*Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(orgIds);*/
        if (!CollectionUtils.isEmpty(vNodesVos1)) {
            for (VNodesVo vNodesVo : vNodesVos1) {
                if (null == vNodesVo.getType()) {
                    vNodesVo.setInconType(3);//未知节点
                } else if (1 == vNodesVo.getType()) {
                    vNodesVo.setInconType(1);//探针节点
                    if (null != showProbeIpMap.get(vNodesVo.getValue())) {
                        vNodesVo.setValue(showProbeIpMap.get(vNodesVo.getValue()));
                    }
                } else if (2 == vNodesVo.getType()) {
                    vNodesVo.setInconType(2);//中间节点
                } else if (4 == vNodesVo.getType()) {
                    vNodesVo.setInconType(6);//目标节点
                    if (null != showDestIpMap.get(vNodesVo.getValue())) {
                        vNodesVo.setValue(showDestIpMap.get(vNodesVo.getValue()));
                    }
                } else if (6 == vNodesVo.getType()) {
                    vNodesVo.setInconType(4);//二层节点
                } else {
                    vNodesVo.setInconType(2);//中间节点
                }
                if (null != vNodesVo.getTwoDeviceType()) {
                    vNodesVo.setInconType(4);//二层节点
                    vNodesVo.setInconDeviceType(vNodesVo.getTwoDeviceType());
                }
                if (null != vNodesVo.getVirtualNode() && 1 == vNodesVo.getVirtualNode()) {
                    vNodesVo.setInconType(5);//虚拟节点
                }
                if (StringUtils.isNotBlank(vNodesVo.getDevType())) {
                    vNodesVo.setInconDeviceType(Integer.parseInt(vNodesVo.getDevType()));//展示节点设备类型图标
                }
                if (6 == vNodesVo.getInconType()) {//目标节点
                    //拨测任务对应的目标类型
                    for (Integer linkId : vNodesVo.getLinkIds()) {
                        if (null != taskDestTypeMap.get(linkId)) {
                            vNodesVo.setInconDeviceType(taskDestTypeMap.get(linkId));//展示节点设备类型图标
                        }
                    }
                    //设备管理纳管的设备类型
                    if (null != deviceTypeMap.get(vNodesVo.getValue())) {
                        vNodesVo.setDeviceManageInconDeviceType(deviceTypeMap.get(vNodesVo.getValue()));
                    }
                } else {
                    if (StringUtils.isNotBlank(vNodesVo.getDevType())) {
                        vNodesVo.setInconDeviceType(Integer.parseInt(vNodesVo.getDevType()));//展示节点设备类型图标
                    }
                }
                if (null == vNodesVo.getInconDeviceType()) {
                    if (null != deviceTypeMap.get(vNodesVo.getValue())) {
                        vNodesVo.setInconDeviceType(deviceTypeMap.get(vNodesVo.getValue()));
                    }
                }
            }
        }
    }

    /**
     * 处理获取设备类型
     *
     * @param orgIds
     * @return
     */
    private Map<String, Integer> handleDeviceTypeMap(List<Integer> orgIds) {
        Map<String, Integer> deviceTypeMap = new HashMap<>();
        long start = System.currentTimeMillis();
        if(!CollectionUtils.isEmpty(orgIds)){
            for (Integer orgId:orgIds) {
                String cacheKey = CacheKeyGenerator.generateFaultListKey("deviceTypeMapQuery", orgId, null);//缓存key值
                Object redisData = redisUtil.getCompressed(cacheKey);
                Map<String, Integer> dataMapReal = ObjectConvertToVarietyUtil.toStringIntegerMap(redisData);//映射缓存数据
                if(!CollectionUtils.isEmpty(dataMapReal)){
                    deviceTypeMap.putAll(dataMapReal);
                }
            }
        }else{
            List<Integer> dbOrgIds = pathTopoDao.findAllOrgIds();
            if(!CollectionUtils.isEmpty(dbOrgIds)){
                for (Integer orgId:dbOrgIds) {
                    String cacheKey = CacheKeyGenerator.generateFaultListKey("deviceTypeMapQuery", orgId, null);//缓存key值
                    Object redisData = redisUtil.getCompressed(cacheKey);
                    Map<String, Integer> dataMapReal =  ObjectConvertToVarietyUtil.toStringIntegerMap(redisData);//映射缓存数据
                    if(!CollectionUtils.isEmpty(dataMapReal)){
                        deviceTypeMap.putAll(dataMapReal);
                    }
                }
            }
        }
        log.info("查询设备类型redis耗时=" + (System.currentTimeMillis() - start));
        if(CollectionUtils.isEmpty(deviceTypeMap)){
            List<Device> allDevice = pathTopoDao.finAllDeviceByOrgIds(orgIds);
            if (!CollectionUtils.isEmpty(allDevice)) {
                for (Device device : allDevice) {
                    deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                }
                List<Device> snmpDevPortVos = pathTopoDao.finAllDeviceByDevIds(orgIds);
                if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                    for (Device device : snmpDevPortVos) {
                        if (null == deviceTypeMap.get(device.getDeviceIp())) {
                            deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                        }
                    }
                }
            }
        }
        return deviceTypeMap;
    }

    private Map<String, Integer> handleDeviceTypeMapBefore(List<Integer> orgIds) {
        Map<String, Integer> deviceTypeMap = new HashMap<>();
        List<Device> allDevice = pathTopoDao.finAllDeviceByOrgIds(orgIds);
        if (!CollectionUtils.isEmpty(allDevice)) {
//            deviceTypeMap = allDevice.stream().collect(Collectors.toMap(Device::getDeviceIp, Device::getDeviceType));
            for (Device device : allDevice) {
                deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
            }
            /*List<Integer> devIds = allDevice.stream().map(d -> d.getId()).collect(Collectors.toList());*/
            List<Device> snmpDevPortVos = pathTopoDao.finAllDeviceByDevIds(orgIds);
            if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                for (Device device : snmpDevPortVos) {
                    if (null == deviceTypeMap.get(device.getDeviceIp())) {
                        deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                    }
                }
            }
        }
        return deviceTypeMap;
    }

    private void saveCoo(Integer topologyId, User user, List<VNodesVo> vNodesVos1, PathTopologyLocXLocYMinMax pathTopologyLocXLocYMinMax, Integer pathTopoCoorType) {
        Double zoomXMultiple = 1.5d;
        Double zoomYMultiple = 1.5d;
        Double coordinateX = 1d;
        Double coordinateY = 1d;
        DecimalFormat decimalFormat = new DecimalFormat("#.####");
        List<PathTopologyCoordinate> nodeCoordinatesInsert = new ArrayList<>();
        for (VNodesVo vNodesVo : vNodesVos1) {
            if (null != vNodesVo.getLocX()) {
                String focXFormatNUm = decimalFormat.format(vNodesVo.getLocX());
                double focX = Double.parseDouble(focXFormatNUm);
                vNodesVo.setLocX(focX);
            }
            if (null != vNodesVo.getLocY()) {
                String focYFormatNUm = decimalFormat.format(vNodesVo.getLocY());
                double focY = Double.parseDouble(focYFormatNUm);
                vNodesVo.setLocY(focY);
            }
            PathTopologyCoordinate pathTopologyCoordinate = new PathTopologyCoordinate();
            pathTopologyCoordinate.setPathTopologyId(topologyId);
            pathTopologyCoordinate.setNodeId(vNodesVo.getId());
            pathTopologyCoordinate.setNodeX(vNodesVo.getLocX());
            pathTopologyCoordinate.setNodeY(vNodesVo.getLocY());
            pathTopologyCoordinate.setCreateTime(new Date());
            pathTopologyCoordinate.setUserId(user.getId());
            pathTopologyCoordinate.setZoomXMultiple(zoomXMultiple);
            pathTopologyCoordinate.setZoomYMultiple(zoomYMultiple);
            pathTopologyCoordinate.setCoordinateX(coordinateX);
            pathTopologyCoordinate.setCoordinateY(coordinateY);
            pathTopologyCoordinate.setPathTopoCoorType(null != pathTopoCoorType ? pathTopoCoorType : 0);
            nodeCoordinatesInsert.add(pathTopologyCoordinate);
        }
        if(!CollectionUtils.isEmpty(nodeCoordinatesInsert)){
            PathTopologyCoordinate coordinate = new PathTopologyCoordinate();
            coordinate.setPathTopologyId(topologyId);
            coordinate.setPathTopoCoorType(pathTopoCoorType);
            pathTopoDao.deleteNodeCoordinates(coordinate);
            batchJdbcInsertNodeCoordinates(nodeCoordinatesInsert);
        }
    }


    private void batchJdbcInsertNodeCoordinates(List<PathTopologyCoordinate> nodeCoordinatesInsert) {
        if (CollectionUtils.isEmpty(nodeCoordinatesInsert)) {
            log.info("批量插入节点坐标: 空列表，跳过执行");
            return;
        }

        long startTime = System.currentTimeMillis();
        int totalCount = nodeCoordinatesInsert.size();
        int successCount = 0;

        // 配置参数
        int batchSize = 500; // 根据数据库调整，通常500-2000
        List<List<PathTopologyCoordinate>> batches = partitionList(nodeCoordinatesInsert, batchSize);

        log.info("开始批量插入节点坐标，总数: {}, 分 {} 批执行", totalCount, batches.size());

        for (int i = 0; i < batches.size(); i++) {
            List<PathTopologyCoordinate> batch = batches.get(i);
            try {
                int batchResult = executeBatchInsert(batch);
                successCount += batchResult;
                log.debug("第 {} 批插入完成，本批: {} 条，累计: {} 条",i + 1, batchResult, successCount);
            } catch (Exception e) {
                log.error("第 {} 批插入失败，本批大小: {}", i + 1, batch.size(), e);
                // 根据业务决定：继续或终止
                // 如果需要保证原子性，可以在这里抛出异常
            }
        }

        long endTime = System.currentTimeMillis();
        log.info("批量插入节点坐标完成，总计: {} 条，成功: {} 条，耗时: {} ms",totalCount, successCount, (endTime - startTime));
    }

    private int executeBatchInsert(List<PathTopologyCoordinate> batch) {
        String sql = "INSERT INTO path_topology_coordinate (user_id, create_time, path_topology_id, node_id, " +
                "node_x, node_y, zoom_x_multiple, zoom_y_multiple, coordinate_x, coordinate_y, type) " +
                "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        List<Object[]> batchArgs = batch.stream()
                .map(item -> new Object[]{
                        item.getUserId(),
                        convertToSqlDate(item.getCreateTime()),
                        item.getPathTopologyId(),
                        item.getNodeId(),
                        item.getNodeX(),
                        item.getNodeY(),
                        item.getZoomXMultiple(),
                        item.getZoomYMultiple(),
                        item.getCoordinateX(),
                        item.getCoordinateY(),
                        item.getPathTopoCoorType()
                })
                .collect(Collectors.toList());

        int[] results = jdbcTemplate.batchUpdate(sql, batchArgs);
        return Arrays.stream(results).sum();
    }

    private java.sql.Date convertToSqlDate(Date utilDate) {
        return utilDate != null ? new java.sql.Date(utilDate.getTime()) : null;
    }

    private <T> List<List<T>> partitionList(List<T> list, int batchSize) {
        return IntStream.range(0, (list.size() + batchSize - 1) / batchSize)
                .mapToObj(i -> list.subList(i * batchSize, Math.min(list.size(), (i + 1) * batchSize)))
                .collect(Collectors.toList());
    }

    private PathTopologyLocXLocYMinMax handlePathTopologyLocXLocYMinMax(List<VNodesVo> vNodesVos1, Map<String, String> probeIpMap, Double widthDef, Double heightDef, String layoutModel) {
        long aa = System.currentTimeMillis();
        String probeIp = vNodesVos1.get(0).getProbeIp();
        VNodesVo probeNode = vNodesVos1.get(0);
        for (VNodesVo vo : vNodesVos1) {
            if (vo.getNodeId().equals(probeIp)) {
                probeNode = vo;
                break;
            }
        }
        Double width = widthDef - 100;
        Double height = heightDef - 50.0;
        // 初始化LocX,LocY最大值和LocX,LocY最小值为第一个元素
        double maxLocX = probeNode.getLocX();
        double minLocX = probeNode.getLocX();
        double maxLocY = probeNode.getLocY();
        double minLocY = probeNode.getLocY();
        double probeX = probeNode.getLocX();
        double probeY = probeNode.getLocY();
        if ("1".equals(layoutModel)) {//上下树形
            handleCoor(vNodesVos1, heightDef * 0.9, widthDef);//翻转坐标
        }
        //最小Y坐标的对象
        VNodesVo minYObj = probeNode;
        //最小X坐标的对象
        List<VNodesVo> probeIpVNodesVos1 = new LinkedList<>();
        // 循环遍历列表，更新最大值和最小值
        for (int i = 0; i < vNodesVos1.size(); i++) {
            VNodesVo vNodesVo = vNodesVos1.get(i);
            if (null != probeIpMap.get(vNodesVo.getValue())) {
                probeIpVNodesVos1.add(vNodesVo);
            }
            double locX = vNodesVo.getLocX();
            double locY = vNodesVo.getLocY();
            // 更新locX的最大值和最小值
            if (locX > maxLocX) {
                maxLocX = locX;
            } else if (locX < minLocX) {
                minLocX = locX;
            }
            // 更新locY的最大值和最小值
            if (locY > maxLocY) {
                maxLocY = locY;
            } else if (locY < minLocY) {
                minLocY = locY;
            }
        }
        List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("pathTopoScaleScaleCoordinates");
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            //设置放大缩小比例
            Double zoomXMultiple = 1.5d;
            Double zoomYMultiple = 1.5d;
            Double test = 0.0d;
            for (SysDataTable sysDataTable : sysDataTables) {
                if (("zoomXMultiple").equals(sysDataTable.getLable())) {
                    zoomXMultiple = Double.parseDouble(sysDataTable.getValue());
                } else if (("zoomYMultiple").equals(sysDataTable.getLable())) {
                    zoomYMultiple = Double.parseDouble(sysDataTable.getValue());
                } else if (("yyTest").equals(sysDataTable.getLable())) {
                    test = Double.parseDouble(sysDataTable.getValue());
                }
            }
            // 2024/06/13 yuyue
            double zoomMultiple = 1d;
            double moveX = 50.0;
//            double moveY = (height / 2 - probeNode.getLocY());
            double moveY = 0;
            double margin = 0d;//默认边框比例
            double marginAbs = 100d;//默认边框绝对值（px）
//                //计算最合适的放大比例
//                //计算x轴与y轴分别的最大差值
            double widthDiff = (width * margin) + marginAbs;//带上边框之后的宽度值
            double heightDiff = (height * margin) + marginAbs;//带上边框之后的宽度值Y
            double diffX = maxLocX - minLocX;//x轴最大宽度
            double diffY = maxLocY - minLocY;//x轴最大宽度
            double zoomMultipleX = (width) / (diffX + widthDiff);//x放大比例
            double zoomMultipleY = (height) / (diffY + heightDiff);//y放大比例
            zoomMultiple = width > diffX ? diffY == 0 ? zoomMultipleX : Math.min(zoomMultipleX, zoomMultipleY) : zoomMultipleX;
            if (zoomMultiple > zoomXMultiple) {//zoomX作为最大放大比例使用
                zoomMultiple = zoomXMultiple;
            }
            if (zoomMultiple < zoomYMultiple) {//zoomYMultiple作为最小放大比例使用
                zoomMultiple = zoomYMultiple;
            }
//                moveX = (width - 100) > diffX ? -(probeNode.getLocX() + (diffX / 2)) * zoomMultiple : -width / 2;
//                //重新计算y轴偏移量
            if (maxLocY - minLocY < height) {
                //下方差
                double bottomDiff = (probeY - minLocY) / zoomMultiple * 1.263;
                //上方差
                double topDiff = (maxLocY - probeY) / zoomMultiple * 1.263;
                //如果下方差大于总体界面的一半，则往上移动差值
                if (bottomDiff > height / 2) {
                    moveY = bottomDiff - height / 2;
                } else if (topDiff > height / 2) { //如果上方差大于总体界面的一半，则往下移动
                    moveY = height / 2 - topDiff + 30;
                }

            }
//                //计算x轴动态缩放比例(框中的所有节点)
            diffX = diffX * zoomMultiple;//计算在缩放之后的x轴宽度x
//                //TODO:框中的节点这个判断可能有点问题，先判断所有节点的x轴看看效果
            double countWidth = "1".equals(layoutModel) ? height : width;
            if (0d != diffX && diffX < countWidth * 0.6) {//x轴整体宽度小于宽度的0.6
                //以宽度的2/3计算需要调整的比例
                double xCoordinateRatio = countWidth * 2 / 3 / diffX;
                //整体调整x轴坐标
                vNodesVos1.forEach(it -> it.setLocX(it.getLocX() * xCoordinateRatio));
                maxLocX = maxLocX * xCoordinateRatio;
                minLocX *= xCoordinateRatio;
//                    maxLocY *= xCoordinateRatio ;
//                    minLocY *= xCoordinateRatio ;
                //这种情况下，需要将探针的位置放到屏幕最左侧
//                    moveX = -width / 2;
            }
            if (maxLocX - minLocX < width) {
                moveX += (width - (maxLocX - minLocX)) / 4;
            }

//            probeNode.setLocX(0.0);
//            probeNode.setLocY(0.0);
//            return new PathTopologyLocXLocYMinMax(zoomMultiple, zoomMultiple, moveX, (probeNode.getLocY() * -zoomMultiple) + moveY);
            if ("1".equals(layoutModel)) {//上下树形
//                handleCoor(vNodesVos1, heightDef * 0.9, widthDef);//翻转坐标
                return new PathTopologyLocXLocYMinMax(zoomMultiple, zoomMultiple, width / 2 - probeNode.getLocX() * zoomMultiple, probeNode.getLocY() + 80);
            } else if ("2".equals(layoutModel)) {//星型
                return new PathTopologyLocXLocYMinMax(zoomMultiple, zoomMultiple, 0.0, 0.0);
            } else {
//                return new PathTopologyLocXLocYMinMax(zoomMultiple, zoomMultiple, moveX / zoomMultiple, height / 2 - probeNode.getLocY() * zoomMultiple);
                // fix BUG:26398 【V4.8.5】【路径拓扑】路径拓扑导入背景图1920*1080大小之后，尺寸比例不对，物理拓扑做同等修改
                // 修改：点击还原之后，不应该背景图在中间的位置，应该是在整个屏幕中间
                return new PathTopologyLocXLocYMinMax(zoomMultiple, zoomMultiple, moveX / zoomMultiple, 60D);
            }

        } else {
            return null;
        }

    }

    private void handleCoor(List<VNodesVo> vNodesVos1, Double height, Double width) {
        vNodesVos1.forEach(it -> {
            double normalX = it.getLocX() / width;
            double normalY = it.getLocY() / height;
            it.setLocX(normalY * width * 0.5);
            it.setLocY(normalX * height * 2.5);
        });
    }

    private List<String> getSpecialLines(List<Integer> orgIds) {
        return pathTopoDao.getSpecialLines(orgIds);

    }


    /**
     * 处理告警信息
     */
    private void handleFaultInfo(List<VNodesVo> vNodesVos1, List<VNodeRouteVo> vNodeRouteVos1, List<VFaultIpVo> faultIpVos, Boolean isPeerToPeer) {
        // 去重标志，主表ID+字表ID 去重
        List<Integer> faultIds = new LinkedList<>();
        // 预构建 faultIpVos 的映射表
        Map<String, List<VFaultIpVo>> faultIpMap = faultIpVos.stream()
                .filter(vFaultIpVo -> StringUtils.isNotBlank(vFaultIpVo.getLinkIds()) && StringUtils.isNotBlank(vFaultIpVo.getErrorIp()))
                .flatMap(faultIpVo -> {
                    List<Integer> linkIds = ListUtils.toListSort(faultIpVo.getLinkIds());
                    return linkIds.stream().map(linkId -> new AbstractMap.SimpleEntry<>(linkId + "-" + faultIpVo.getErrorIp(),faultIpVo));
                }).collect(Collectors.groupingBy(Map.Entry::getKey,Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        // 判断是否包含有虚拟节点
        boolean includeVirtualNodeState = false;
        for (VNodeRouteVo routeVo : vNodeRouteVos1) {
            if ("*".equals(routeVo.getTarget())) {
                continue;
            }
            if (routeVo.getTarget().contains(STRING_INVALID) && !includeVirtualNodeState) {
                includeVirtualNodeState = true;
            }
            List<String> keys = getRouteKey(routeVo, isPeerToPeer);
            // 使用Set来去重，确保同一个VFaultIpVo只被加入一次
            Set<VFaultIpVo> faultIpVoSet = new HashSet<>();
            for (String key : keys) {
                List<VFaultIpVo> list = faultIpMap.get(key);
                if (list != null) {
                    faultIpVoSet.addAll(list);
                }
            }
            List<VFaultIpVo> faultIpVoList = new ArrayList<>(faultIpVoSet);
            /*List<VFaultIpVo> faultIpVoList = faultIpVos.stream().filter(vFaultIpVo -> {
                return StringUtils.isNotBlank(vFaultIpVo.getLinkIds()) && StringUtils.isNotBlank(vFaultIpVo.getErrorIp());
            }).filter(faultIpVo -> {
                // 加上链路ID，来区别重复的数据
                Boolean isExits = false;
                List<Integer> linkIds = ListUtils.toListSort(faultIpVo.getLinkIds());
                for (Integer linkId : linkIds) {
                    String alarmKey = linkId + "-" + faultIpVo.getErrorIp();
                    if (keys.contains(alarmKey)) {
                        isExits = true;
                    }
                    if (isExits) {
                        break;
                    }
                }
                return isExits;
            }).collect(Collectors.toList());*/

            if (CollectionUtils.isEmpty(faultIpVoList)) {
                continue;
            }
//            去重faultIpVoList里面的重复数据
            faultIpVoList = faultIpVoList.stream().collect(Collectors.collectingAndThen(Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(s -> s.getId()))), ArrayList::new));
            List<Integer> linkIds = new LinkedList<>();
            if (!CollectionUtils.isEmpty(routeVo.getLinkIds())) {
                linkIds = Lists.newLinkedList(routeVo.getLinkIds());
            }
            // 告警信息
            for (VFaultIpVo faultIpVo : faultIpVoList) {
                // 故障的链路信息
                List<Integer> faultLinkIds = ListUtils.StringToList(faultIpVo.getLinkIds());
                for (Integer linkId : faultLinkIds) {
                    // 同一个链路 才会赋值
                    boolean relExists = linkIds.contains(linkId);
                    // 之前的代码，这样写了。会出现问题，修改成了 不判断 faultIds 集合了。
                    //   if (relExists && !faultIds.contains(faultIpVo.getId())) {
                    if (relExists && !faultIds.contains(faultIpVo.getId())) {
                        if (isPeerToPeer) {
                            routeVo.setFaultLink(faultIpVo.getFaultLink());
                            routeVo.setState(faultIpVo.getState());
                            routeVo.setFaultDesc(faultIpVo.getFaultDesc());
                            routeVo.getFaultIds().addAll(ListUtils.StringToList(faultIpVo.getAlarmDeriveIds()));
                            faultIds.add(faultIpVo.getId());
                            extractNodeState(vNodesVos1, routeVo, faultIpVo);
                            // 只需要赋值一次，解决 点击节点展示 故障详情
                            addFaultNodeInformation(vNodesVos1, routeVo, isPeerToPeer);
                        } else {
                            //优先 中断>时延劣化>丢包劣化
                            if (routeVo.getState() != null) {
                                //表示已经有状态了，
                                if (routeVo.getState() > faultIpVo.getState()) {
                                    routeVo.setState(faultIpVo.getState());
                                    extractNodeState(vNodesVos1, routeVo, faultIpVo);
                                }
                                faultIds.add(faultIpVo.getId());
                            } else {
                                routeVo.setFaultLink(faultIpVo.getFaultLink());
                                routeVo.setState(faultIpVo.getState());
                                routeVo.setFaultDesc(faultIpVo.getFaultDesc());
                                routeVo.getFaultIds().addAll(ListUtils.StringToList(faultIpVo.getAlarmDeriveIds()));
                                faultIds.add(faultIpVo.getId());
                                extractNodeState(vNodesVos1, routeVo, faultIpVo);
                                // 只需要赋值一次，解决 点击节点展示 故障详情
                                addFaultNodeInformation(vNodesVos1, routeVo, isPeerToPeer);
                            }
                        }
                    }
                }
            }
        }
        if (!includeVirtualNodeState) {
            return;
        }
        // 防止有重复数据节点IP
        Map<String, VNodeRouteVo> dataCacheMap = new HashMap<>(vNodeRouteVos1.size());
        for (VNodeRouteVo routeVo : vNodeRouteVos1) {
            dataCacheMap.put(routeVo.getPreIp() + "_" + routeVo.getCurIp(), routeVo);
        }
        // 处理显示 拼接虚拟节点 * 之前的节点路线不标红的逻辑。
//        Map<String, VNodeRouteVo> routeVoMap = vNodeRouteVos1.stream().collect(Collectors.toMap(t -> t.getSource(), Collectors.toList()));
        if (!CollectionUtils.isEmpty(dataCacheMap)) {
            for (Map.Entry<String, VNodeRouteVo> entry : dataCacheMap.entrySet()) {
                String key = entry.getKey();
                VNodeRouteVo value = entry.getValue();
                // 判断是否虚拟节点 ， 虚拟节点 默认会在 ip 地址的最后 拼接一个-9999 的标志
                if (key.contains("_" + STRING_INVALID) && !key.contains("_" + STRING_INVALID + "_")) {
                    if (StringUtils.isNotBlank(key)) {
                        String[] split = key.split(UNDERLINE);
                        if (split.length > 4) {
                            // 通过 ip 地址查找 * 节点之前的节点数据，设置状态
//                            String s = split[0] + UNDERLINE + split[2];
//                            VNodeRouteVo starPrevNode = dataCacheMap.get(s);
                            for (Map.Entry<String, VNodeRouteVo> stringVNodeRouteVoEntry : dataCacheMap.entrySet()) {
                                String key1 = stringVNodeRouteVoEntry.getKey();
                                String s = null;
                                String s1 = null;
                                try {
                                    s = key1.split("_")[0] + "_" + key1.split("_")[1]
                                            + "_" + key1.split("_")[2] + "_" + key1.split("_")[3];
                                    s1 = key.split("_")[1] + "_" + key.split("_")[2]
                                            + "_" + key.split("_")[3] + "_" + key.split("_")[4];
                                } catch (Exception e) {
                                    continue;
                                }
                                if (s.equals(s1)) {
                                    VNodeRouteVo starNode = stringVNodeRouteVoEntry.getValue();
                                    value.setState(starNode.getState());
                                    value.setFaultLink(starNode.getFaultLink());
                                    value.setFaultDesc(starNode.getFaultDesc());
                                    value.setFaultIds(starNode.getFaultIds());
                                }
                            }


                        }
                    }
                }

            }
        }
    }

    private List<String> getRouteKey(VNodeRouteVo routeVo, Boolean isPeerToPeer) {
        if (CollectionUtils.isEmpty(routeVo.getLinkIds())) {
            return Collections.EMPTY_LIST;
        }
        Set<Integer> linkIds = routeVo.getLinkIds();
        List<String> keys = new ArrayList<>(linkIds.size());

        // 这里 虚拟节点单独处理 ， 因为 虚拟节点的 IP 默认为 探针Id+上一个节点IP+目标IP+-9999
        VNodeRouteTargetIpObject targetIpObject = new VNodeRouteTargetIpObject(routeVo.getVirtualNode(), routeVo.getTargetIp(), routeVo.getPreIp());
        String targetIp = removeTTLFromIp(targetIpObject.getTargetIp());
        String preIp = removeTTLFromIp(targetIpObject.getPreIp());
        if (isPeerToPeer) {
            /*Integer direcion = null != routeVo.getDirection() ? routeVo.getDirection() : 0;*/
            for (Integer linkId : linkIds) {
                String key1 = linkId + "-" + targetIp + "-" + preIp;
                keys.add(key1);
                String key2 = linkId + "-" + preIp + "-" + targetIp;
                keys.add(key2);
                    /*String key = "";
                    if (1 == direcion) {
                        key = linkId + "-" + targetIp + "-" + preIp;
                        keys.add(key);
                    } else {
                        key = linkId + "-" + preIp + "-" + targetIp;
                        keys.add(key);
                    }*/
            }
        } else {
            for (Integer linkId : linkIds) {
                String key = linkId + "-" + preIp + "-" + targetIp;
                keys.add(key);
            }
        }
        return keys;
    }

    /**
     * 组装链路参数（时延、丢包、流速）
     */
    private void extractedRoutePara(Map<String, RouteParaQuery> linkMap, Map<String, RoutePathFlow> fMap, String para, String flowPara, VNodeRouteVo upRoute, String probeCode) {
        RouteParaQuery paraQuery = linkMap.get(para);
        RoutePathFlow flow = fMap.get(upRoute.getOrgId() + "_" + IpVerify.getShortIPv6(flowPara) + "_" + probeCode);
        if (Objects.nonNull(paraQuery)) {
//            log.info("paraQuery：{}", paraQuery);
            upRoute.setDelay("");
            upRoute.setLossRate("");

            if (StringUtils.isNotBlank(paraQuery.getDelay()) || StringUtils.isNotBlank(paraQuery.getLoseRate())) {
                upRoute.setDelay(StringUtils.defaultIfBlank(paraQuery.getDelay(), "--") + "ms");
                upRoute.setLossRate(StringUtils.defaultIfBlank(paraQuery.getLoseRate(), "--") + "%");
            }
        }
        if (Objects.nonNull(flow)) {
            upRoute.setFlowIntoSpeed(getFlowSpeed(flow.getFlowIntoSpeed()));
            upRoute.setFlowOutSpeed(getFlowSpeed(flow.getFlowOutSpeed()));
        }
    }

    private String getFlowSpeed(Double flowSpeed) {
        if (null != flowSpeed && flowSpeed == 0) {
            return "0.00b";
        }
        return DataUnitUtils.GpdAbbr(flowSpeed);
    }

    /**
     * 设置 节点 vNodesVos1 的故障信息数据
     */
    private void addFaultNodeInformation(List<VNodesVo> vNodesVos1, VNodeRouteVo routeVo, Boolean isPeerToPeer) {
        // 标红设置的是目标节点
        VNodesVo vo = vNodesVos1.stream()
                .filter(
                        m -> {
                            VNodeRouteTargetIpObject targetIpObject = new VNodeRouteTargetIpObject(routeVo.getVirtualNode(), routeVo.getTargetIp(), routeVo.getPreIp());
                            String targetIp = targetIpObject.getTargetIp();
                            return Objects.equals(m.getValue(), targetIp) &&
                                    Objects.equals(m.getId(), routeVo.getTarget());
                        })
                .findFirst().orElse(null);


        if (Objects.nonNull(vo)) {
            if (isPeerToPeer) {
                if (StringUtils.isNotBlank(routeVo.getFaultDesc())) {
                    StringBuffer sb = new StringBuffer();
                    if (StringUtils.isNotBlank(vo.getFaultDesc())) {
                        sb.append(vo.getFaultDesc());
                        sb.append(",");
                    }
                    sb.append(routeVo.getFaultDesc());
                    vo.setFaultDesc(sb.toString());
                }
                if (!CollectionUtils.isEmpty(routeVo.getFaultIds())) {
                    List<Integer> linkIds = new ArrayList();
                    linkIds.addAll(routeVo.getFaultIds());
                    linkIds.addAll(vo.getFaultIds());
                    vo.setFaultIds(linkIds);

                }
                if (null == vo.getFaultLink()) {
                    vo.setFaultLink(routeVo.getFaultLink());
                } else {
                    int faultLink = null != routeVo.getFaultLink() ? routeVo.getFaultLink() : 1;
                    vo.setFaultLink(vo.getFaultLink() + faultLink);
                }
            } else {
                // 这里要做个拼接的操作，不然会出现故障详情和故障清单对不上的问题，
                // 多个故障详情 用 #$ 分隔 ,由前端进行 分隔，就行了。
                List<Integer> faultIds = new ArrayList<>();
                faultIds.addAll(vo.getFaultIds());
                faultIds.addAll(routeVo.getFaultIds());
                vo.setFaultIds(faultIds);

                Integer faultLink = Objects.isNull(vo.getFaultLink()) ? 0 : vo.getFaultLink();
                Integer faultLink2 = Objects.isNull(routeVo.getFaultLink()) ? 0 : routeVo.getFaultLink();
                vo.setFaultLink(faultLink + faultLink2);


                String faultDesc = StringUtils.isBlank(vo.getFaultDesc()) ? "" : vo.getFaultDesc();
                String faultDesc1 = routeVo.getFaultDesc();
                if (StringUtils.isNotBlank(faultDesc1)) {
                    if (StringUtils.isBlank(faultDesc)) {
                        faultDesc = faultDesc1;
                    } else {
                        faultDesc = faultDesc + PATH_TOPOLOGY_ALARM_DESC_SEMICOLON + faultDesc1;
                    }
                }
                vo.setFaultDesc(faultDesc);
            }
        }
    }

    /**
     * 路径拓扑图目标节点异常状态
     */
    private void extractNodeState(List<VNodesVo> vNodesVos1, VNodeRouteVo routeVo, VFaultIpVo faultIpVo) {
        // 标红设置的是目标节点
        VNodesVo vo = vNodesVos1.stream()
                .filter(
                        m -> {
                            VNodeRouteTargetIpObject targetIpObject = new VNodeRouteTargetIpObject(routeVo.getVirtualNode(), routeVo.getTargetIp(), routeVo.getPreIp());
                            String targetIp = targetIpObject.getTargetIp();
                            return Objects.equals(m.getValue(), targetIp) &&
                                    Objects.equals(m.getId(), routeVo.getTarget());
                        })
                .findFirst().orElse(null);


        if (Objects.nonNull(vo)) {
            Integer voState = vo.getState();
            Integer state = faultIpVo.getState();
            if (Objects.nonNull(voState)) {
                if (voState < state) {
                    vo.setState(voState);
                } else {
                    vo.setState(state);
                }
            } else {
                vo.setState(state);
            }
        }
        // 把本身的节点标红
        if (Objects.equals(routeVo.getVirtualNode(), FIGURE_1)) {
            VNodesVo vNodesVo = vNodesVos1.stream()
                    .filter(m -> Objects.equals(m.getId(), routeVo.getSource()))
                    .findFirst().orElse(null);
            if (vNodesVo != null) {
                // 复制目标节点的 告警信息数据
                vNodesVo.setState(vo.getState());
            }
        }
    }

    public static class VNodeRouteTargetIpObject {
        private String targetIp;
        private String preIp;

        public VNodeRouteTargetIpObject(Integer virtualNode, String targetIp, String preIp) {
            this.targetIp = targetIp;
            this.preIp = preIp;
            if (Objects.equals(virtualNode, FIGURE_1)) {
                String[] split = targetIp.split(UNDERLINE);
                if (split.length >= 3) {
                    this.targetIp = split[2];
                    this.preIp = split[1];
                } else {
                    split = preIp.split(UNDERLINE);
                    if (split.length >= 3) {
                        this.targetIp = split[2];
                        this.preIp = split[1];
                    }
                }
            }
        }

        public void setTargetIp(String targetIp) {
            this.targetIp = targetIp;
        }

        public void setPreIp(String preIp) {
            this.preIp = preIp;
        }

        public String getTargetIp() {
            return targetIp;
        }

        public String getPreIp() {
            return preIp;
        }

    }

    /**
     * 路径拓扑图处理二层补全设备类型
     */
    private Map<String, Integer> handleLinkDeviceTypeMap(List<Integer> routeIds) {

        List<EngineLinkRouteResultPo> linkRoutePosAll = pathTopoDao.queryEngineLinkRouteResultDataByRouteId(null);
        if (CollectionUtils.isEmpty(linkRoutePosAll)) {
            return Collections.EMPTY_MAP;
        }
        List<EngineLinkRouteResultPo> linkRoutePos = new ArrayList<>();
        for (EngineLinkRouteResultPo engineLinkRouteResultPo : linkRoutePosAll) {
            if (routeIds.contains(engineLinkRouteResultPo.getRouteId())) {
                linkRoutePos.add(engineLinkRouteResultPo);
            }
        }
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return Collections.EMPTY_MAP;
        }
        // 查询设备数据
        List<Device> devices = pathTopoDao.findDevicesByIds(linkRoutePos.stream().map(EngineLinkRouteResultPo::getDevId).distinct().collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return Collections.EMPTY_MAP;
        }

        Map<String, Integer> linkDeviceTypeMap = new HashMap<>(12);

        Map<Integer, Integer> dataCacheMap = new LinkedHashMap<>();
        devices.forEach(device -> {
            dataCacheMap.put(device.getId(), device.getDeviceType());
        });

        Integer deviceType = null;
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            deviceType = dataCacheMap.get(linkRoutePo.getDevId());
            if (Objects.nonNull(deviceType)) {
                linkDeviceTypeMap.put(linkRoutePo.getRouteId() + "_" + linkRoutePo.getIp(), deviceType);
            }
        }
        return linkDeviceTypeMap;
    }


    /**
     * 处理中断后续节点置灰显示
     */
    private void handleInterruptShowGrayNodeBefore(List<VFaultIpVo> faultIpVos, List<VNodesVo> vNodesVos1, List<VNodeRouteVo> vNodeRouteVos1, List<Map<Integer, List<String>>> linkIdAndNodeIps) {
        //组装路径和故障节点的map
        Map<String, List<Integer>> errorIpAndLinIdMap = new LinkedHashMap<>();
        Map<Integer, Integer> faultLinkMap = new LinkedHashMap<>();
        // 只处理中断的的告警信息
        faultIpVos = faultIpVos.stream().filter(vFaultIpVo -> {
            return Objects.nonNull(vFaultIpVo.getState()) && vFaultIpVo.getState() == 1;
        }).collect(Collectors.toList());

        for (VFaultIpVo faultIpVo : faultIpVos) {
            List<Integer> linkIds = ListUtils.toListSort(faultIpVo.getLinkIds());
            for (Integer linkId : linkIds) {
                if (!faultLinkMap.containsKey(linkId)) {
                    faultLinkMap.put(linkId, linkId);
                }
                String key = linkId + "-" + faultIpVo.getErrorIp();
                if (!CollectionUtils.isEmpty(errorIpAndLinIdMap.get(key))) {
                    errorIpAndLinIdMap.get(key).add(linkId);
                } else {
                    List<Integer> newLinkIds = new LinkedList<>();
                    newLinkIds.add(linkId);
                    errorIpAndLinIdMap.put(key, newLinkIds);
                }
            }
        }
        Map<String, VNodeRouteVo> routeMap = new HashMap<>();
        vNodeRouteVos1.forEach(it -> {
            routeMap.put(it.getTarget(), it);
        });
        for (VNodeRouteVo vNodeRouteVo1 : vNodeRouteVos1) {
            //1是判断中断
            if (null != vNodeRouteVo1.getState() && 1 == vNodeRouteVo1.getState()) {
                // 排除虚拟节点
                if (Objects.equals(vNodeRouteVo1.getVirtualNode(), FIGURE_1) ||
                        vNodeRouteVo1.getTarget().contains(STRING_INVALID)) {
                    continue;
                }
                //产生故障的路径ids
                Set<Integer> alarmNodelinkIdsTemp = vNodeRouteVo1.getLinkIds();
                Set<Integer> alarmNodelinkIds = new TreeSet();
                for (Integer alarmNodelinkId : alarmNodelinkIdsTemp) {
                    String key = alarmNodelinkId + "-" + vNodeRouteVo1.getPreIp() + "-" + vNodeRouteVo1.getTargetIp();
                    List<Integer> newLinkIds = errorIpAndLinIdMap.get(key);
                    if (!CollectionUtils.isEmpty(newLinkIds)) {
                        if (newLinkIds.contains(alarmNodelinkId)) {
                            alarmNodelinkIds.add(alarmNodelinkId);
                        }
                    }
                }
                for (VNodesVo vNodeVo1 : vNodesVos1) {
                    Set<Integer> nodeLinkIds = vNodeVo1.getLinkIds();
                    //节点路径中是否存在故障路径id
                    boolean isExistLinkIds = false;
                    for (Integer alarmNodelinkId : alarmNodelinkIds) {
                        if (nodeLinkIds.contains(alarmNodelinkId)) {
                            isExistLinkIds = true;
                            break;
                        }
                    }
                    if (isExistLinkIds) {
                        //处理故障节点后面的节点显示颜色,正常路径或者故障路径则正常显示，其他情况则显示为灰色
                        c:
                        for (Map<Integer, List<String>> linkIdAndNodeIp : linkIdAndNodeIps) {
                            for (Map.Entry<Integer, List<String>> entry : linkIdAndNodeIp.entrySet()) {
                                if (nodeLinkIds.contains(entry.getKey())) {
                                    List<String> nodeIpList = entry.getValue();
                                    int startIndex = nodeIpList.indexOf(vNodeRouteVo1.getTargetIp()) + 1; // 获取某个参数的索引，并加1作为起始索引
                                    List<String> subList = nodeIpList.subList(startIndex, nodeIpList.size()); // 截取从起始索引到列表末尾的元素
                                    if (subList.contains(vNodeVo1.getValue())) {
                                        boolean isExistNormalLinkId = false;
                                        for (Integer nodeLinkId : nodeLinkIds) {
                                            if (!alarmNodelinkIds.contains(nodeLinkId)) {
                                                isExistNormalLinkId = true;
                                                break;
                                            }
                                        }
                                        if (!isExistNormalLinkId) {
                                            if (routeMap.containsKey(vNodeVo1.getId())) {
                                                //处理vNodeVo1节点的路径id是否有故障路径，如果存在并且以上条件满足则置灰，否则不置灰
                                                if (!CollectionUtils.isEmpty(vNodeVo1.getLinkIds())) {
                                                    Set<Integer> newNodeLinkIds = vNodeVo1.getLinkIds();
                                                    boolean isExistFaultLinkId = false;
                                                    for (Integer newNodeLinkId : newNodeLinkIds) {
                                                        if (null != faultLinkMap.get(newNodeLinkId)) {
                                                            isExistFaultLinkId = true;
                                                            break;
                                                        }
                                                    }
                                                    if (isExistFaultLinkId) {
                                                        vNodeVo1.setInterruptShowGrayNode(1);
                                                    }
                                                }
                                            } else {
                                                vNodeVo1.setInterruptShowGrayNode(1);
                                            }
                                        }
                                        break c;
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        //必须要vNodeRouteVos1和vNodesVos1相同的赋值为1时页面才起效果
        for (VNodeRouteVo vNodeRouteVo1 : vNodeRouteVos1) {
            for (VNodesVo vNodeVo1 : vNodesVos1) {
                if (vNodeRouteVo1.getTarget().equals(vNodeVo1.getId())) {
                    vNodeRouteVo1.setInterruptShowGrayNode(vNodeVo1.getInterruptShowGrayNode());
                }
            }
        }

        /**
         * 处理节点是中断或劣化节点的前一个节点是*号显示为中断或者劣化颜色
         */
        vNodesVos1.stream().filter(vo -> vo.getState() != null && vo.getState() != 0)
                .forEach(vo -> vNodesVos1.stream()
                                .filter(vo2 -> "*".equals(vo2.getValue()))
//                        .filter(vo2 -> vo2.getLinkIds().containsAll(vo.getLinkIds()))
                                .filter(vo2 -> vo2.getLinkIds().stream().anyMatch(linkIds -> vo.getLinkIds().contains(linkIds)))
                                .filter(vo2 -> vo2.getNextIps().contains(vo.getValue()))
                                .forEach(vo2 -> {
                                    if (null != vo.getState()) {
                                        if (null == vo2.getState()) {
                                            vo2.setState(vo.getState());
                                        } else {
                                            if (1 == vo.getState()) {
                                                vo2.setState(vo.getState());
                                            }
                                        }
                                    }
                                    vo2.setInterruptShowGrayNode(null);
                                })
                );

        /*
         * 处理线路是中断或劣化节点的前一个节点是*号显示为中断或者劣化颜色
         */
        vNodeRouteVos1.stream().filter(vo -> vo.getState() != null && vo.getState() != 0)
                .forEach(vo -> vNodeRouteVos1.stream()
                        .filter(vo2 -> "*".equals(removeTTLFromIp(vo2.getTargetIp())))
                        .filter(vo2 -> vo2.getLinkIds().containsAll(vo.getLinkIds()))
                        .filter(vo2 -> removeTTLFromIp(vo.getPreIp()).equals(removeTTLFromIp(vo2.getPreIp())))
                        .forEach(vo2 -> {
                            if (null != vo.getState()) {
                                if (null == vo2.getState()) {
                                    vo2.setState(vo.getState());
                                } else {
                                    if (1 == vo.getState()) {
                                        vo2.setState(vo.getState());
                                    }
                                }
                            }
                            vo2.setInterruptShowGrayNode(null);
                        })
                );

    }

    private void handleInterruptShowGrayNode(List<VFaultIpVo> faultIpVos, List<VNodesVo> vNodesVos1, List<VNodeRouteVo> vNodeRouteVos1, List<Map<Integer, List<String>>> linkIdAndNodeIps) {
        // 1. 构建辅助数据结构
        Map<String, List<Integer>> errorIpAndLinkIdMap = buildErrorIpLinkMap(faultIpVos);
        Map<Integer, Integer> faultLinkMap = buildFaultLinkMap(faultIpVos);
        Map<String, VNodeRouteVo> routeMap = buildRouteMap(vNodeRouteVos1);

        // 2. 处理中断路径
        processInterruptedRoutes(vNodeRouteVos1, vNodesVos1, errorIpAndLinkIdMap,
                faultLinkMap, routeMap, linkIdAndNodeIps);

        // 3. 同步中断显示状态
        syncInterruptShowGrayStatus(vNodeRouteVos1, vNodesVos1);

        // 4. 处理特殊节点状态
        processSpecialNodeStates(vNodesVos1, vNodeRouteVos1);

    }

    /**
     * 构建错误IP和链路ID的映射
     */
    private Map<String, List<Integer>> buildErrorIpLinkMap(List<VFaultIpVo> faultIpVos) {
        Map<String, List<Integer>> errorIpAndLinkIdMap = new HashMap<>();
        for (VFaultIpVo faultIpVo : faultIpVos) {
            List<Integer> linkIds = ListUtils.toListSort(faultIpVo.getLinkIds());
            for (Integer linkId : linkIds) {
                String key = linkId + "-" + faultIpVo.getErrorIp();
                errorIpAndLinkIdMap.computeIfAbsent(key, k -> new ArrayList<>()).add(linkId);
            }
        }
        return errorIpAndLinkIdMap;
    }

    /**
     * 构建故障链路映射
     */
    private Map<Integer, Integer> buildFaultLinkMap(List<VFaultIpVo> faultIpVos) {
        Map<Integer, Integer> faultLinkMap = new HashMap<>();
        for (VFaultIpVo faultIpVo : faultIpVos) {
            List<Integer> linkIds = ListUtils.toListSort(faultIpVo.getLinkIds());
            for (Integer linkId : linkIds) {
                faultLinkMap.putIfAbsent(linkId, linkId);
            }
        }
        return faultLinkMap;
    }

    /**
     * 构建路由映射 - 保留第一个值
     */
    private Map<String, VNodeRouteVo> buildRouteMap(List<VNodeRouteVo> vNodeRouteVos) {
        return vNodeRouteVos.stream().collect(Collectors.toMap(
                        VNodeRouteVo::getTarget,
                        Function.identity(),
                        (existing, replacement) -> existing  // 保留已存在的值
                ));
    }

    /**
     * 处理中断路由
     */
    private void processInterruptedRoutes(List<VNodeRouteVo> vNodeRouteVos,
                                          List<VNodesVo> vNodesVos,
                                          Map<String, List<Integer>> errorIpAndLinkIdMap,
                                          Map<Integer, Integer> faultLinkMap,
                                          Map<String, VNodeRouteVo> routeMap,
                                          List<Map<Integer, List<String>>> linkIdAndNodeIps) {

        for (VNodeRouteVo route : vNodeRouteVos) {
            if (!isInterruptedRoute(route)) {
                continue;
            }

            Set<Integer> alarmLinkIds = extractAlarmLinkIds(route, errorIpAndLinkIdMap);

            for (VNodesVo node : vNodesVos) {
                if (hasCommonLinkIds(node.getLinkIds(), alarmLinkIds)) {
                    processNodeGrayStatus(node, route, alarmLinkIds, faultLinkMap, routeMap, linkIdAndNodeIps);
                }
            }
        }
    }

    /**
     * 判断是否为中断路由
     */
    private boolean isInterruptedRoute(VNodeRouteVo route) {
        return route.getState() != null && route.getState() == 1
                && !isVirtualNode(route)
                && !route.getTarget().contains(STRING_INVALID);
    }

    /**
     * 判断是否为虚拟节点
     */
    private boolean isVirtualNode(VNodeRouteVo route) {
        return Objects.equals(route.getVirtualNode(), FIGURE_1);
    }

    /**
     * 提取告警链路ID
     */
    private Set<Integer> extractAlarmLinkIds(VNodeRouteVo route,
                                             Map<String, List<Integer>> errorIpAndLinkIdMap) {
        Set<Integer> alarmLinkIds = new TreeSet<>();

        for (Integer linkId : route.getLinkIds()) {
            String key = linkId + "-" + route.getPreIp() + "-" + route.getTargetIp();
            List<Integer> matchingLinkIds = errorIpAndLinkIdMap.get(key);
            if (!CollectionUtils.isEmpty(matchingLinkIds) && matchingLinkIds.contains(linkId)) {
                alarmLinkIds.add(linkId);
            }
        }
        return alarmLinkIds;
    }

    /**
     * 检查是否有共同的链路ID
     */
    private boolean hasCommonLinkIds(Set<Integer> nodeLinkIds, Set<Integer> alarmLinkIds) {
        return nodeLinkIds.stream().anyMatch(alarmLinkIds::contains);
    }

    /**
     * 处理节点灰色状态
     */
    private void processNodeGrayStatus(VNodesVo node,
                                       VNodeRouteVo route,
                                       Set<Integer> alarmLinkIds,
                                       Map<Integer, Integer> faultLinkMap,
                                       Map<String, VNodeRouteVo> routeMap,
                                       List<Map<Integer, List<String>>> linkIdAndNodeIps) {

        Optional<Map<Integer, List<String>>> matchingLinkMap = findMatchingLinkMap(
                node.getLinkIds(), linkIdAndNodeIps, route.getTargetIp(), node.getValue());

        if (matchingLinkMap.isPresent()) {
            if (!hasNormalLinkId(node.getLinkIds(), alarmLinkIds)) {
                setNodeGrayStatus(node, faultLinkMap, routeMap);
            }
        }
    }

    /**
     * 查找匹配的链路映射
     */
    private Optional<Map<Integer, List<String>>> findMatchingLinkMap(Set<Integer> nodeLinkIds,
                                                                     List<Map<Integer, List<String>>> linkIdAndNodeIps,
                                                                     String targetIp,
                                                                     String nodeValue) {
        return linkIdAndNodeIps.stream()
                .filter(linkMap -> nodeLinkIds.stream().anyMatch(linkMap::containsKey))
                .filter(linkMap -> isNodeAfterTarget(linkMap, nodeLinkIds, targetIp, nodeValue))
                .findFirst();
    }

    /**
     * 检查节点是否在目标IP之后
     */
    private boolean isNodeAfterTarget(Map<Integer, List<String>> linkMap,
                                      Set<Integer> nodeLinkIds,
                                      String targetIp,
                                      String nodeValue) {
        for (Integer linkId : nodeLinkIds) {
            if (linkMap.containsKey(linkId)) {
                List<String> nodeIpList = linkMap.get(linkId);
                int targetIndex = nodeIpList.indexOf(targetIp);
                if (targetIndex >= 0) {
                    List<String> subList = nodeIpList.subList(targetIndex + 1, nodeIpList.size());
                    return subList.contains(nodeValue);
                }
            }
        }
        return false;
    }

    /**
     * 检查是否有正常链路ID
     */
    private boolean hasNormalLinkId(Set<Integer> nodeLinkIds, Set<Integer> alarmLinkIds) {
        return nodeLinkIds.stream().anyMatch(linkId -> !alarmLinkIds.contains(linkId));
    }

    /**
     * 设置节点灰色状态
     */
    private void setNodeGrayStatus(VNodesVo node,
                                   Map<Integer, Integer> faultLinkMap,
                                   Map<String, VNodeRouteVo> routeMap) {
        boolean hasFaultLink = node.getLinkIds().stream()
                .anyMatch(faultLinkMap::containsKey);

        if (hasFaultLink && routeMap.containsKey(node.getId())) {
            node.setInterruptShowGrayNode(1);
        } else if (!routeMap.containsKey(node.getId())) {
            node.setInterruptShowGrayNode(1);
        }
    }

    /**
     * 同步中断显示状态
     */
    private void syncInterruptShowGrayStatus(List<VNodeRouteVo> vNodeRouteVos, List<VNodesVo> vNodesVos) {
        Map<String, Integer> nodeGrayStatusMap = vNodesVos.stream().filter(node->null != node.getInterruptShowGrayNode())
                .collect(Collectors.toMap(VNodesVo::getId, VNodesVo::getInterruptShowGrayNode));

        for (VNodeRouteVo route : vNodeRouteVos) {
            Integer grayStatus = nodeGrayStatusMap.get(route.getTarget());
            if (grayStatus != null) {
                route.setInterruptShowGrayNode(grayStatus);
            }
        }
    }

    /**
     * 处理特殊节点状态
     */
    private void processSpecialNodeStates(List<VNodesVo> vNodesVos, List<VNodeRouteVo> vNodeRouteVos) {
        processAsteriskNodes(vNodesVos);
        processAsteriskRoutes(vNodeRouteVos);
    }

    /**
     * 处理星号节点状态
     */
    private void processAsteriskNodes(List<VNodesVo> vNodesVos) {
        List<VNodesVo> abnormalNodes = vNodesVos.stream()
                .filter(vo -> vo.getState() != null && vo.getState() != 0)
                .collect(Collectors.toList());

        List<VNodesVo> asteriskNodes = vNodesVos.stream()
                .filter(vo -> "*".equals(vo.getValue()))
                .collect(Collectors.toList());

        for (VNodesVo abnormalNode : abnormalNodes) {
            for (VNodesVo asteriskNode : asteriskNodes) {
                if (isAsteriskNodeRelated(asteriskNode, abnormalNode)) {
                    updateAsteriskNodeState(asteriskNode, abnormalNode);
                }
            }
        }
    }

    /**
     * 检查星号节点是否相关
     */
    private boolean isAsteriskNodeRelated(VNodesVo asteriskNode, VNodesVo abnormalNode) {
        return asteriskNode.getLinkIds().stream().anyMatch(abnormalNode.getLinkIds()::contains)
                && asteriskNode.getNextIps().contains(abnormalNode.getValue());
    }

    /**
     * 更新星号节点状态
     */
    private void updateAsteriskNodeState(VNodesVo asteriskNode, VNodesVo abnormalNode) {
        if (abnormalNode.getState() != null) {
            if (asteriskNode.getState() == null) {
                asteriskNode.setState(abnormalNode.getState());
            } else if (abnormalNode.getState() == 1) {
                asteriskNode.setState(abnormalNode.getState());
            }
        }
        asteriskNode.setInterruptShowGrayNode(null);
    }

    /**
     * 处理星号路由状态
     */
    private void processAsteriskRoutes(List<VNodeRouteVo> vNodeRouteVos) {
        List<VNodeRouteVo> abnormalRoutes = vNodeRouteVos.stream()
                .filter(vo -> vo.getState() != null && vo.getState() != 0)
                .collect(Collectors.toList());

        List<VNodeRouteVo> asteriskRoutes = vNodeRouteVos.stream()
                .filter(vo -> "*".equals(vo.getTargetIp()))
                .collect(Collectors.toList());

        for (VNodeRouteVo abnormalRoute : abnormalRoutes) {
            for (VNodeRouteVo asteriskRoute : asteriskRoutes) {
                if (isAsteriskRouteRelated(asteriskRoute, abnormalRoute)) {
                    updateAsteriskRouteState(asteriskRoute, abnormalRoute);
                }
            }
        }
    }

    /**
     * 检查星号路由是否相关
     */
    private boolean isAsteriskRouteRelated(VNodeRouteVo asteriskRoute, VNodeRouteVo abnormalRoute) {
        return asteriskRoute.getLinkIds().containsAll(abnormalRoute.getLinkIds())
                && abnormalRoute.getPreIp().equals(asteriskRoute.getPreIp());
    }

    /**
     * 更新星号路由状态
     */
    private void updateAsteriskRouteState(VNodeRouteVo asteriskRoute, VNodeRouteVo abnormalRoute) {
        if (abnormalRoute.getState() != null) {
            if (asteriskRoute.getState() == null) {
                asteriskRoute.setState(abnormalRoute.getState());
            } else if (abnormalRoute.getState() == 1) {
                asteriskRoute.setState(abnormalRoute.getState());
            }
        }
        asteriskRoute.setInterruptShowGrayNode(null);
    }

    private boolean isGrayNodeTargetIp(List<String> showGrayIps, String nodeId, String grayNodeTargetIp) {
        if (CollectionUtils.isEmpty(showGrayIps)) {
            showGrayIps = new ArrayList<>(1);
        }
        boolean contains = showGrayIps.contains(nodeId);
        if (contains) {
            return true;
        }
        if (StringUtils.isNotBlank(grayNodeTargetIp)) {
            contains = nodeId.startsWith(grayNodeTargetIp) && !nodeId.equals(grayNodeTargetIp);
            if (contains) {
                return true;
            }
        }
        // 不存在的时候 , 处理星号节点的数据
        for (String showGrayIp : showGrayIps) {
            if (nodeId.startsWith(showGrayIp)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isContains(Set set1, Set set2) {
        if (set1 == null && set2 == null) {
            return false; // Both are null
        }
        if (set1 == null || set2 == null || set1.size() == 0 || set2.size() == 0) {
            return false;
        }
        Iterator ite1 = set1.iterator();
        Iterator ite2 = set2.iterator();
        boolean isFullEqual = false;
        while (ite2.hasNext()) {
            if (set1.contains(ite2.next())) {
                isFullEqual = true;
            }
        }
        return isFullEqual;
    }

    // 处理节点别名
    /*private String dealNodeAlias(String ip, String currUid, Map<String, VPathTopoInterfaceVo> interfaceVoHashMap, List<TopoNameIp> deviceNameList, List<TopoNameIp> destNameList) {
        VPathTopoInterfaceVo interfaceVo = interfaceVoHashMap.get(currUid);
        if (Objects.isNull(interfaceVo)) {
            Optional<TopoNameIp> destOp = destNameList.stream().filter(it -> Objects.nonNull(it.getIp()) && it.getIp().equals(ip)).findFirst();
            String destName = "";
            if (destOp.isPresent()) {
                destName = destOp.get().getName();
            }
            if (StringUtils.isNotBlank(destName)) {
                return destName;
            } else {
                String deviceName = "";
                if (CollectionUtils.isEmpty(deviceNameList)) {
                    return deviceName;
                }
                Optional<TopoNameIp> deviceOp = deviceNameList.stream().filter(it -> it.getIp().equals(ip)).findFirst();
                if (deviceOp.isPresent()) {
                    deviceName = deviceOp.get().getName();
                }
                return deviceName;
            }
        }
        return interfaceVo.getDeviceName();
    }*/
    // 处理节点别名  显示优先级：目标名称>设备名称（关联显示）>设备名称（设备管理）
    private String dealNodeAlias(String ip, String
            currUid, Map<String, VPathTopoInterfaceVo> interfaceVoHashMap, Map<String, TopoNameIp> deviceNameIpMap, Map<String, TopoNameIp> destNameIpMap) {
        String nodeName = "";
        /*if (null != destNameList && destNameList.size() > 0) {
            Optional<TopoNameIp> destOp = destNameList.stream().filter(it -> Objects.nonNull(it.getIp()) && it.getIp().equals(ip)).findFirst();
            if (destOp.isPresent()) {
                nodeName = destOp.get().getName();
            }
        }*/
        if (null != interfaceVoHashMap) {
            VPathTopoInterfaceVo interfaceVo = interfaceVoHashMap.get(currUid);
            if (null != interfaceVo) {
                nodeName = interfaceVo.getDeviceName();
            }
        }
        if (StringUtils.isBlank(nodeName) && null != destNameIpMap) {
            TopoNameIp destNameIp = destNameIpMap.get(currUid);
            if (null != destNameIp) {
                nodeName = destNameIp.getName();
            }
        }
        if (StringUtils.isBlank(nodeName) && null != deviceNameIpMap) {
            TopoNameIp topoNameIp = deviceNameIpMap.get(currUid);
            if (null != topoNameIp) {
                nodeName = topoNameIp.getName();
            }
            /*if (null != deviceNameList && deviceNameList.size() > 0) {
                Optional<TopoNameIp> deviceOp = deviceNameList.stream().filter(it -> it.getIp().equals(ip)).findFirst();
                if (deviceOp.isPresent()) {
                    nodeName = deviceOp.get().getName();
                }
            }*/
        }
        return nodeName;
    }

    private static void shrink(List<VNodesVo> vNodesVos, List<VNodeRouteVo> vNodeRouteVos, Integer appearNum) {
        /*
         * 从第一个节点开始相加，
         * 到超过配置数，
         * 从上一级开始收缩，从子节点最多的开始收缩，
         * 该节点收缩完成后再重新计算，如果还是超过配置数，则重新收缩该层级最多子节点的节点
         * 直至整体不超过配置数
         * */
        Map<Integer, List<VNodesVo>> collect = vNodesVos.stream().collect(groupingBy(t -> t.getLevel().get(0)));
        List<Integer> list = new ArrayList<>(collect.keySet());
        list = list.stream().sorted().collect(Collectors.toList());
        int num = 0;
        int key = 0;
        for (Integer integer : list) {
            num += collect.get(integer).size();
            if (num > appearNum) {
                key = integer - 1;
                break;
            }
        }
        //从该层级开始收缩
        List<VNodesVo> nodesVos = collect.getOrDefault(key, Lists.newLinkedList());
        Map<String, List<VNodeRouteVo>> routeMaps = new HashMap<>(16);
        for (VNodesVo nodesVo : nodesVos) {
//            if ("*".equals(nodesVo.getValue())){
//                continue;
//            }

            ArrayList<VNodeRouteVo> nodeRouteResult = new ArrayList<>();
            for (VNodeRouteVo routeVo : vNodeRouteVos) {
                if (nodesVo.getId().equals(routeVo.getSource())) {
                    nodeRouteResult.add(routeVo);
                    //找到该节点下的所有关系节点
                    Set<String> visitedIds = new HashSet<>();
                    getNodeRoute(routeVo.getId(), vNodeRouteVos, nodeRouteResult, visitedIds);
                }
            }

            //删除被收缩的节点关系
//            Iterator<VNodeRouteVo> iterator = vNodeRouteVos.iterator();
//            while (iterator.hasNext()){
//                VNodeRouteVo routeVo = iterator.next();
//                for (VNodeRouteVo vNodeRouteVo : nodeRouteResult) {
//                    if (routeVo.getId().equals(vNodeRouteVo.getId())){
//                        iterator.remove();
//                    }
//                }
//            }

            routeMaps.put(nodesVo.getId(), nodeRouteResult);
        }

        handleMaxNodeRoute(routeMaps, vNodesVos, appearNum);

    }

    private static void handleMaxNodeRoute
            (Map<String, List<VNodeRouteVo>> routeMaps, List<VNodesVo> vNodesVos, Integer appearNum) {
        //找到子节点最多的节点
        Map.Entry<String, List<VNodeRouteVo>> routeEntry = null;
        for (Map.Entry<String, List<VNodeRouteVo>> entry : routeMaps.entrySet()) {
            if (routeEntry == null) {
                routeEntry = entry;
            } else {
                routeEntry = routeEntry.getValue().size() < entry.getValue().size() ? entry : routeEntry;
            }
        }
        if (Objects.nonNull(routeEntry)) {
            //设置子节点最多的节点
//            List<VNodesVo> nodes = new ArrayList<>();
            for (VNodesVo nodesVo : vNodesVos) {
                if (nodesVo.getId().equals(routeEntry.getKey())) {
                    nodesVo.setUnfoldFlag(1);
//                nodesVo.getChildren().put("nodeRouteList",routeEntry.getValue());
//                nodesVo.getChildren().put("nodeList",nodes);
                    break;
                }
            }

            //删除已经处理的节点
            routeMaps.remove(routeEntry.getKey());
        }


        //删除该节点后的所有子节点
//        Iterator<VNodesVo> iterator = vNodesVos.iterator();
//        while (iterator.hasNext()){
//            VNodesVo nodesVo = iterator.next();
//            for (VNodeRouteVo routeVo : routeEntry.getValue()) {
//                if (nodesVo.getValue().equals(routeVo.getTargetIp())){
//                    nodes.add(nodesVo);
//                    iterator.remove();
//                    break;
//                }
//            }
//        }

        if (routeMaps.size() > 0) {
            if (vNodesVos.size() > appearNum) {
                handleMaxNodeRoute(routeMaps, vNodesVos, appearNum);
            }
        }
    }

    private static void getNodeRoute(String
                                             id, List<VNodeRouteVo> vNodeRouteVos, List<VNodeRouteVo> nodeRouteResult, Set<String> visitedIds) {
        // 如果当前id已经被访问过，直接返回，避免进入无限循环
        if (visitedIds.contains(id)) {
            return;
        }

        // 记录当前节点已访问
        visitedIds.add(id);

        // 根据sourceIp找到该ip的后面的所有对应关系
        Iterator<VNodeRouteVo> iterator = vNodeRouteVos.iterator();
        while (iterator.hasNext()) {
            VNodeRouteVo routeVo = iterator.next();
            String parentId = routeVo.getParentId();
            if (parentId.equals(id)) {
                nodeRouteResult.add(routeVo);
                // 递归调用时传入visitedIds，避免重复访问
                getNodeRoute(routeVo.getId(), vNodeRouteVos, nodeRouteResult, visitedIds);
            }
        }
    }


    private static void getStarMap() {
        if (starMap == null) {
            starMap = new HashMap<>(32);
        }
        if (starMap.size() == 0) {
            for (int i = 1; i < FIGURE_31; i++) {
                HashMap<Integer, String> map = new HashMap<>(12);
                for (int j = 0; j < i; j++) {
                    map.put(j + 1, i + "" + j);
                    starMap.put(i, map);
                }

            }
        }
    }

    public static List<VNodeRouteVo> removeRoute(List<VNodeRouteVo> nodesVos) {
        Set<VNodeRouteVo> set = new TreeSet<VNodeRouteVo>(new Comparator<VNodeRouteVo>() {
            @Override
            public int compare(VNodeRouteVo o1, VNodeRouteVo o2) {
                if (o1.getTarget() != null && o2.getTarget() != null) {
                    String s1 = o1.getSource().concat(o1.getTarget());
                    String s2 = o2.getSource().concat(o2.getTarget());
                    return s1.compareTo(s2);
                }
                return -1;
            }
        });

        set.addAll(nodesVos);
        return new ArrayList<>(set);
    }

    public static List<VNodesVo> removeNode(List<VNodesVo> nodesVos) {
        Set<VNodesVo> set = new TreeSet<VNodesVo>(new Comparator<VNodesVo>() {
            @Override
            public int compare(VNodesVo o1, VNodesVo o2) {
                String s1 = o1.getId().concat(o1.getValue());
                String s2 = o2.getId().concat(o2.getValue());
                return s1.compareTo(s2);

            }
        });

        set.addAll(nodesVos);
        return new ArrayList<>(set);
    }


    public String getSql(String preIp, String curIp, String linkIds) {
        StringBuilder sb = new StringBuilder();
        // update by zyt 20220513  start
//        long longPreIp = IPPoolUtil.ip2int(preIp);
//        long longCurIp = IPPoolUtil.ip2int(curIp);
        // update by zyt 20220513  start
        String[] linkIdArr = linkIds.split(",");
        for (int i = 0; i < linkIdArr.length; i++) {
            if (linkIdArr[i] == null || linkIdArr[i] == "") {
                continue;
            }
            // update by zyt 20230404start
//            String tableName = DynamicTableContext.genTraceDataTableName(curIp, Integer.parseInt(linkIdArr[i]));
            if (StringUtils.isBlank(linkIdArr[i])) {
                continue;
            }
            EngineRoute route = pathTopoDao.queryEngineRouteById(Integer.valueOf(linkIdArr[i]));
            String tableName = DynamicTableContext.genTraceDataTableName(route.getBizDataId(), route.getId(), route.getDataSource());
            Integer linId = Integer.valueOf(linkIdArr[i]);
            String sql = "SELECT\n" +
                    "\tpre_ip,\n" +
                    "\tcur_ip,\n" +
                    "\tdelay,\n" +
                    "\tlose_rate,\n" +
                    "\tabs_lose_rate,\n" +
                    "\tcreate_ts\n" +
                    "FROM\n" +
                    "\t" + tableName + " \n" +
                    "WHERE\n" +
                    "\tcur_ip = '" + curIp + "'" + "\n" +
                    "\tAND pre_ip = '" + preIp + "'" + "\n" +
                    "\tAND route_id = " + linId + "\n" +
                    "\tORDER BY\n" +
                    "\tcreate_ts DESC\n" +
                    "LIMIT 1";
            // update by zyt 20230404end
            sb.append(sql);
            if (i < linkIdArr.length - 1) {
                sb.append("\n union all \n");
            }
        }
        return sb.toString();
    }

    /*获取头并开始递归赋值xy -- 20210916调整算法-py*/
    private List<VNodesVo> findTopoXY(List<VNodesVo> nodeList, List<LinkRoutePath> linkRoutePath) throws
            IOException, ClassNotFoundException {

        List<String> tz = new ArrayList<>();
        List<String> proip = new ArrayList<>();
        String arrs = null;
        //获取探针
        for (int i = 0; i < linkRoutePath.size(); i++) {
            if (linkRoutePath.get(i).getRoutePath() == null) {
                continue;
            }
            String[] ar = linkRoutePath.get(i).getRoutePath().split(",");
            List<String> lis1 = new ArrayList<>();
            for (int j = 0; j < ar.length; j++) {
                if ("*".equals(ar[j]) || !lis1.contains(ar[j])) {
                    lis1.add(ar[j]);
                }
            }
            linkRoutePath.get(i).setRoutePath(String.join(",", lis1));
            if (ar[0] != null && !tz.contains(ar[0])) {
                tz.add(ar[0]);
                proip.add(linkRoutePath.get(i).getProbeIp());
            }
            if (arrs != null) {
                arrs += ("," + linkRoutePath.get(i).getLinkId());
            } else {
                arrs = linkRoutePath.get(i).getLinkId() + "";
            }
        }
//        System.out.println("================="+arrs);
        //获取每个探针下的点位xy轴
        Integer maxh1 = 0;
        for (int i = 0; i < tz.size(); i++) {
            List<LinkedHashMap<String, Object>> dfRoute = new ArrayList<>();
            for (int j = 0; j < linkRoutePath.size(); j++) {
                if (linkRoutePath.get(j).getRoutePath() == null) {
                    continue;
                }
                String[] arr = linkRoutePath.get(j).getRoutePath().split(",");
                if (tz.get(i).equals(arr[0])) {
                    LinkedHashMap<String, Object> map1 = new LinkedHashMap<>();
                    map1.put("routePath", linkRoutePath.get(j).getRoutePath());
                    map1.put("id", linkRoutePath.get(j).getLinkId());
                    map1.put("displayId", linkRoutePath.get(j).getProbeIp());
                    dfRoute.add(map1);
                }
            }
            Map<String, Object> res = TopoNodeUtil.findTopoXY(dfRoute, tz.get(i));
            Map<String, TopoNode> tree = (Map<String, TopoNode>) res.get("tree");
            String probe = proip.get(i);
//            log.debug("============================================");
//            log.debug(tree.toString());
            Integer maxh2 = 0;
            List<TopoNode> nodex = new ArrayList<>();
            List<TopoNode> nodey = new ArrayList<>();
            for (String k : tree.keySet()) {
                for (int j = 0; j < nodeList.size(); j++) {
                    if (tree.get(k).getNodeId().equals(nodeList.get(j).getNodeId())) {
                        if (!probe.equals(nodeList.get(j).getProbeIp())) {
                            continue;
                        }
                        Integer xx = tree.get(k).getX() == null ? 0 : Math.abs(tree.get(k).getX());
                        Integer yy = tree.get(k).getY() == null ? 0 : Math.abs(tree.get(k).getY());
                        if (tree.get(k).getX() == null) {
                            nodex.add(tree.get(k));
                        }
                        if (tree.get(k).getY() == null) {
                            nodey.add(tree.get(k));
                        }
                        Integer xxx = (100 + (xx * 100));
                        Integer yyy = (100 + (yy * 100) + maxh1);
                        if (yyy > maxh2) {
                            maxh2 = yyy;
                        }
                        nodeList.get(j).setLocX(Double.parseDouble(xxx + ""));
                        nodeList.get(j).setLocY(Double.parseDouble(yyy + ""));
                    }
                }
            }
            if (maxh2 > maxh1) {
                maxh1 = maxh2;
            }
        }
        return nodeList;
    }

    //    获取头并开始递归赋值xy
    private List<VNodesVo> findTopoUpdateXY1(List<VNodesVo> nodeList, List<VNodeRouteVo> nodeRouteList) {
        List<VNodesVo> arr = new ArrayList<>();
        List<VNodesVo> tops = new ArrayList<>();

        Double xx = 100.0;
        Double yy = 100.0;
        for (int i = 0; i < nodeList.size(); i++) {
            //当前节点没有定位则获取在线路中的位置信息
            if (nodeList.get(i).getLocX() == null || nodeList.get(i).getLocY() == null) {
                boolean istop = true;
                for (int k = 0; k < nodeList.size(); k++) {
                    //获取第一层数据
                    for (int j = 0; j < nodeRouteList.size(); j++) {
                        if (nodeRouteList.get(j).getTarget().equals(nodeList.get(i).getId())
                                && nodeRouteList.get(j).getSource().equals(nodeList.get(k).getId())
                                && (!nodeRouteList.get(j).getSource().equals(nodeRouteList.get(j).getTarget()))) {
                            istop = false;
                        }
                    }
                }
                //每列头位置
                if (istop) {
                    tops.add(nodeList.get(i));
                }
            }
        }
        for (int i = 0; i < tops.size(); i++) {
            setTopoxy(tops.get(i), nodeList, nodeRouteList, xx, maxy + XY_RATIO, arr);
        }
        return nodeList;
    }

    /**
     * 位置赋值xy
     *
     * @param vo            当前节点
     * @param nodeList      所有节点
     * @param nodeRouteList 所有线路
     * @param x             传入x
     * @param y             传入y
     * @param arr           已处理的节点信息
     * @return 处理结束的节点
     */
    private void setTopoxy(VNodesVo vo, List<VNodesVo> nodeList, List<VNodeRouteVo> nodeRouteList, Double
            x, Double y, List<VNodesVo> arr) {
        List<String> lastId = new ArrayList<>();
        //判断是否已处理当前节点
        for (int k = 0; k < arr.size(); k++) {
            if (arr.get(k).getId().equals(vo.getId())) {
                return;
            }
            if (arr.get(k).getLocX().equals(x) && arr.get(k).getLocY().equals(y)) {
                y = y + XY_RATIO;
                if (maxy < y) {
                    maxy = y;
                }
            }
        }
        //        当前节点赋值
        for (int i = 0; i < nodeList.size(); i++) {
            if (vo.getId().equals(nodeList.get(i).getId())) {
                nodeList.get(i).setLocY(y);
                nodeList.get(i).setLocX(x);
                arr.add(nodeList.get(i));
            }
        }
        //        获取下个节点的ip
        for (int i = 0; i < nodeRouteList.size(); i++) {
            if (vo.getId().equals(nodeRouteList.get(i).getSource())) {
                lastId.add(nodeRouteList.get(i).getTarget());
            }
        }
        for (int j = 0; j < lastId.size(); j++) {
            for (int i = 0; i < nodeList.size(); i++) {
                if (lastId.get(j).equals(nodeList.get(i).getId())) {
                    setTopoxy(nodeList.get(i), nodeList, nodeRouteList, x + XY_RATIO, y + (j * XY_RATIO), arr);
                }
            }
        }
        if (maxy < y) {
            maxy = y;
        }
        return;
    }

    //   获取头并开始递归赋值xy -- 20230323调整算法-zyt
    private List<VNodesVo> findTopoXYNew(List<VNodesVo> nodeList, List<LinkRoutePath> linkRoutePath) {

        List<String> tz = new ArrayList<>();
        List<String> proip = new ArrayList<>();
        String arrs = null;
        //获取探针
        for (int i = 0, size = linkRoutePath.size(); i < size; i++) {
            if (linkRoutePath.get(i).getRoutePath() == null) {
                continue;
            }
            String[] ar = linkRoutePath.get(i).getRoutePath().split(",");
//            List<String> lis1 = new ArrayList<>();
//            for (int j = 0; j < ar.length; j++) {
//                if ("*".equals(ar[j]) || !lis1.contains(ar[j])) {
//                    lis1.add(ar[j]);
//                }
//            }
//            linkRoutePath.get(i).setRoutePath(String.join(",", lis1));
            if (ar[0] != null && !tz.contains(ar[0])) {
                tz.add(ar[0]);
                proip.add(linkRoutePath.get(i).getProbeIp());
            }
            if (arrs != null) {
                arrs += ("," + linkRoutePath.get(i).getLinkId());
            } else {
                arrs = linkRoutePath.get(i).getLinkId() + "";
            }
        }
        //获取每个探针下的点位xy轴
        double maxh11 = 0;
        List<VNodesVo> nodeListTep = new ArrayList<>();
        List<LinkInfo> linkInfos = new ArrayList<>();
        double baseX = -1;
        for (int i = 0; i < tz.size(); i++) {
            double xOffset = -1;
            linkInfos.clear();
            for (int j = 0; j < linkRoutePath.size(); j++) {
                if (linkRoutePath.get(j).getRoutePath() == null) {
                    continue;
                }
                String[] arr = linkRoutePath.get(j).getRoutePath().split(",");
                if (tz.get(i).equals(arr[0])) {
                    LinkInfo info = new LinkInfo();
                    info.setLinkId(String.valueOf(linkRoutePath.get(j).getLinkId()));
                    info.setRoutePath(linkRoutePath.get(j).getRoutePath());
                    linkInfos.add(info);
                }
            }
            /*for (LinkInfo linkInfo : linkInfos) {
                System.out.println(linkInfo.getRoutePath());
            }*/
            TopGraph topGraph = PathTopGraphUtil.initGraph(linkInfos);
            Map<String, Node> nodeMap = topGraph.getNodeMap();
            String probe = proip.get(i);
            double maxh21 = 0;
//            for (String k : nodeMap.keySet()) {
//                for (int j = 0; j < nodeList.size(); j++) {
//                    String nodeId = nodeList.get(j).getNodeId();
//                    if (nodeMap.get(k).getNodeId().replace("#", "_").equals(nodeId)) {
//                        if (!probe.equals(nodeList.get(j).getProbeIp())) {
//                            continue;
//                        }
//                        //处理多个探针，x轴位置对不上问题
//                        if (baseX == -1) {
//                            baseX = nodeMap.get(k).getX();
//                        }
//                        if (i != 0) {
//                            if (xOffset == -1) {
//                                xOffset = baseX - nodeMap.get(k).getX();
//                            }
//                            nodeMap.get(k).setX(nodeMap.get(k).getX() + xOffset);
//                        }
//                        double xx = Objects.isNull(nodeMap.get(k).getX()) ? 0 : Math.abs(nodeMap.get(k).getX());
//                        double yy = Objects.isNull(nodeMap.get(k).getY()) ? 0 : Math.abs(nodeMap.get(k).getY());
//                        double xxx = (10 + xx * 140);
//                        double yyy = (50 + (yy * 50) + maxh11);
//                        if (yyy > maxh21) {
//                            maxh21 = yyy;
//                        }
//                        nodeList.get(j).setLocX(Double.parseDouble(xxx + ""));
//                        nodeList.get(j).setLocY(Double.parseDouble(yyy + ""));
//                        nodeListTep.add(nodeList.get(j));
//                    }
//                }
//            }
            // 创建一个映射，将 nodeId 映射到 nodeList 中的节点
            Map<String, VNodesVo> nodeIdMap = new HashMap<>();
            for (VNodesVo node : nodeList) {
                /*nodeIdMap.put(node.getNodeId(), node);*/
                nodeIdMap.put(node.getProbeIp() + "_" + node.getNodeId(), node);
            }

            for (String k : nodeMap.keySet()) {
                Node nodeFromMap = nodeMap.get(k);
                String nodeId = nodeFromMap.getNodeId().replace("#", "_");
                /*VNodesVo correspondingNode = nodeIdMap.get(nodeId);*/
                VNodesVo correspondingNode = nodeIdMap.get(probe + "_" + nodeId);
                if (correspondingNode == null) {
                    // 正则获取 nodeId 的 ip 地址
                    Pattern ipPattern = Pattern.compile("(\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3})");
                    Matcher matcher = ipPattern.matcher(nodeId);
                    if (matcher.find()) {
                        correspondingNode = new VNodesVo();
                        String ip = matcher.group(1);
                        VNodesVo vNodesVo = nodeIdMap.get(probe + "_" + ip);
                        BeanUtils.copyProperties(vNodesVo, correspondingNode);
                        correspondingNode.setNodeId(nodeId);
                        correspondingNode.setId(probe + "_" + nodeId);
                        correspondingNode.setValue(nodeId);
                        correspondingNode.setNextIps(nodeFromMap.getSons());
                    }
                }

                if (correspondingNode != null) {
                    if (!probe.equals(correspondingNode.getProbeIp())) {
                        continue;
                    }

                    // 处理多个探针，x轴位置对不上问题
                    if (baseX == -1) {
                        baseX = nodeFromMap.getX();
                    }

                    if (i != 0) {
                        if (xOffset == -1) {
                            xOffset = baseX - nodeFromMap.getX();
                        }
                        nodeFromMap.setX(nodeFromMap.getX() + xOffset);
                    }

                    double xx = Objects.isNull(nodeFromMap.getX()) ? 0 : Math.abs(nodeFromMap.getX());
                    double yy = Objects.isNull(nodeFromMap.getY()) ? 0 : Math.abs(nodeFromMap.getY());
                    double xxx = (10 + xx * 140);
                    double yyy = (50 + (yy * 50) + maxh11);

                    if (yyy > maxh21) {
                        maxh21 = yyy;
                    }

                    correspondingNode.setLocX(xxx);
                    correspondingNode.setLocY(yyy);
                    if (nodeFromMap.getRight() == 1) {
                        correspondingNode.setRight(nodeFromMap.getRight());
                    }
                    nodeListTep.add(correspondingNode);
                }
            }
            if (maxh21 > maxh11) {
                maxh11 = maxh21;
            }
        }

        // 对于多组探针对齐最大X轴
//        Double maxXLocX = null;
//        if (null != nodeListTep && nodeListTep.size() > 0) {
//            VNodesVo maxX = nodeListTep.stream().max(Comparator.comparing(VNodesVo::getLocX)).get();
//            maxXLocX = maxX.getLocX();
//        }
//        Map<String, List<VNodesVo>> map = nodeListTep.stream().collect(groupingBy(VNodesVo::getProbeIp));
//        for (Map.Entry<String, List<VNodesVo>> entry : map.entrySet()) {
//            List<VNodesVo> voList = entry.getValue();
//            VNodesVo noMax = voList.stream().max(Comparator.comparing(VNodesVo::getLocX)).get();
//            Double locX = noMax.getLocX();
//            if (locX < maxXLocX) {
//                for (VNodesVo vo : voList) {
//                    if (Objects.equals(vo.getLocX(), locX)) {
//                        vo.setLocX(maxXLocX);
//                    }
//                }
//            }
//        }
        //设置放大缩小比例
        Double nodeRouteZoomXMultiple = 0.5d;
        Double nodeRouteZoomYMultiple = 0.5d;
        List<SysDataTable> sysDataTables = pathTopoDao.findSysDataTableByKey("nodeRouteZoomMultiple");
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            for (SysDataTable sysDataTable : sysDataTables) {
                if (("nodeRouteZoomXMultiple").equals(sysDataTable.getLable())) {
                    nodeRouteZoomXMultiple = Double.parseDouble(sysDataTable.getValue());
                } else if (("nodeRouteZoomYMultiple").equals(sysDataTable.getLable())) {
                    nodeRouteZoomYMultiple = Double.parseDouble(sysDataTable.getValue());
                }
            }
        }
        Double finalNodeRouteZoomXMultiple = nodeRouteZoomXMultiple;
        Double finalNodeRouteZoomYMultiple = nodeRouteZoomYMultiple;
        nodeListTep.forEach(it -> {
            it.setLocX(it.getLocX() * finalNodeRouteZoomXMultiple);
            it.setLocY(it.getLocY() * finalNodeRouteZoomYMultiple);
        });
        return nodeListTep;
    }

    private LinkRoutePath createLinkRoutePath(GongHangLinkFigureBo firstLink, String pathRoute) {
        LinkRoutePath path = new LinkRoutePath();
        path.setLinkId(firstLink.getLinkId());
        path.setProbeIp(firstLink.getIP1());
        path.setProbeId(String.valueOf(firstLink.getLinkId()));
        path.setRoutePath(pathRoute);
        return path;
    }

    private VNodeRouteVo createVNodeRouteVo(int index, List<GongHangLinkFigureBo> links) {
        GongHangLinkFigureBo currentLink = links.get(index);
        VNodeRouteVo vNodeRouteVo = new VNodeRouteVo();
        vNodeRouteVo.setId(index + "");
        vNodeRouteVo.setParentId((index - 1) + "");
        vNodeRouteVo.setLinkIds(Collections.singleton(currentLink.getLinkId()));
        if (StringUtils.isNotBlank(currentLink.getIP1()) && !("*").equals(currentLink.getIP1())) {
            vNodeRouteVo.setPreIp(currentLink.getIP1());
        } else {
            for (int i = index; i >= 0; i--) {
                if (!("*").equals(links.get(i).getIP1())) {
                    vNodeRouteVo.setPreIp(links.get(i).getIP1());
                    break;
                }
            }
        }
        vNodeRouteVo.setCurIp(currentLink.getNextIp());
        vNodeRouteVo.setSuspect(false);

        if (index < links.size() - 1) {
            GongHangLinkFigureBo nextLink = links.get(index + 1);
            if (nextLink.getAvgDelay() != null) {
                vNodeRouteVo.setDelay(nextLink.getAvgDelay() + "ms");
            }
            if (nextLink.getAvgLossValue() != null) {
                vNodeRouteVo.setLossRate(nextLink.getAvgLossValue() + "%");
            }
            setRouteStatusByColor(vNodeRouteVo, nextLink != null ? nextLink.getNodeColor() : ""); // 防止空指针异常
        }
        vNodeRouteVo.setDirecion(0);
        if (null != currentLink.getDirection()) {
            vNodeRouteVo.setDirection(currentLink.getDirection());
        }
        vNodeRouteVo.setSourceIp(links.get(0).getIP1());
        return vNodeRouteVo;
    }

    private void setNodeStatusByColor(VNodesVo nodesVo, String nodeColor) {
        if ("r".equals(nodeColor)) {
            nodesVo.setState(1); // 红色
        } else if ("g".equals(nodeColor)) {
            nodesVo.setInterruptShowGrayNode(1); // 灰色
        } else if ("y".equals(nodeColor)) {
            nodesVo.setState(2); // 黄色
        }
    }

    private void setRouteStatusByColor(VNodeRouteVo routeVo, String nextColor) {
        if ("r".equals(nextColor)) {
            routeVo.setState(1); // 红色
        } else if ("g".equals(nextColor)) {
            routeVo.setInterruptShowGrayNode(1); // 灰色
        } else if ("y".equals(nextColor)) {
            routeVo.setState(2); // 黄色
        }
    }

    private VNodesVo createVNodesVo(List<GongHangLinkFigureBo> links, int index, String probeIp, int orgId) {
        GongHangLinkFigureBo node = links.get(index);
        VNodesVo nodesVo = new VNodesVo();
        nodesVo.setValue(node.getIP1());
        nodesVo.setProbeIp(probeIp);
        nodesVo.setOrgId(orgId);
        nodesVo.setAliases(node.getDeviceName());
        if (index == 0) {
            // 第一个节点设置为探针图标
            nodesVo.setType(1);
        } else if (index == links.size() - 1) {
            // 最后一个节点设置为目标节点图标
            nodesVo.setType(4);
        } else {
            /*nodesVo.setType(node.getDeviceType() == null ? 2 : node.getDeviceType());*/
            nodesVo.setType(2);
        }
        nodesVo.setTwoDeviceType(node.getTwoDeviceType());
        nodesVo.setLinkIds(Collections.singleton(node.getLinkId()));
        nodesVo.setSuspect(false);
        setNodeStatusByColor(nodesVo, node.getNodeColor());

        return nodesVo;
    }


    /**
     * 封装程序
     *
     * @return
     */
    private void extracted(TopGraph topGraph, List<LinkInfo> linkInfos, String fileName) {
        ComUtil.write(fileName, localeMessage.getMessage("pathtopo.TestCase:\n"));
        Map<String, Node> nodeMap = topGraph.getNodeMap();
        for (LinkInfo linkInfo : linkInfos) {
            ComUtil.write(fileName, linkInfo.getRoutePath() + ";" + "\n");
        }
        ComUtil.write(fileName, localeMessage.getMessage("pathtopo.TNIIAF") + "\n");
        for (Map.Entry<String, Node> entry1 : nodeMap.entrySet()) {
            Node node = entry1.getValue();
            Set<String> father = node.getFather();
            Set<String> sons = node.getSons();
            List<String> list1 = new ArrayList<>(father);
            List<String> list2 = new ArrayList<>(sons);
            if (!CollectionUtils.isEmpty(list1)) {
                for (int i = 0; i < list1.size(); i++) {
                    if (Objects.nonNull(list1.get(i))) {
                        list1.set(i, "\'" + list1.get(i) + "\'");
                    }
                }
            }
            if (!CollectionUtils.isEmpty(list2)) {
                for (int i = 0; i < list2.size(); i++) {
                    if (Objects.nonNull(list2.get(i))) {
                        list2.set(i, "\'" + list2.get(i) + "\'");
                    }
                }
            }
            ComUtil.write(fileName, "[");
            ComUtil.write(fileName, "'" + node.getNodeId() + "'" + "," + node.getX() + "," + node.getY() + "," +
                    (CollectionUtils.isEmpty(list1) ? "set()" : list1.toString()) + "," +
                    (CollectionUtils.isEmpty(list2) ? "set()" : list2.toString()) + "," + node.getRank() + "," + node.getOrder());
            ComUtil.write(fileName, "]" + "\n");
        }
    }

    public static <T> List<T> removeNull(List<? extends T> oldList) {
        List<T> listTemp = new ArrayList();
        for (T t : oldList) {
            if (t != null) {
                listTemp.add(t);
            }
        }
        return listTemp;
    }

    @Override
    public PathTopologyCoordinate queryPathTopologyCoordinate(PathTopologyCoordinateQuery query) {
        PathTopologyCoordinate pathTopologyCoordinate = pathTopoDao.queryPathTopologyCoordinate(query);
        return pathTopologyCoordinate;
    }

    @Override
    @Async("plugTaskExecutor")
    public void savePathTopologyCoordinate(List<PathTopologyCoordinate> pathTopologyCoordinates) {

        transactionTemplate.execute(status -> {

            pathTopologyCoordinates.get(0).setPathTopoCoorType(null != pathTopologyCoordinates.get(0).getPathTopoCoorType() ? pathTopologyCoordinates.get(0).getPathTopoCoorType() : 0);
            PathTopologyCoordinateQuery pathTopologyCoordinateQuery = new PathTopologyCoordinateQuery();
            List<PathTopologyCoordinate> updateCoos = new ArrayList<>();
            pathTopologyCoordinateQuery.setUserId(pathTopologyCoordinates.get(0).getUserId());
            pathTopologyCoordinateQuery.setPathTopologyId(pathTopologyCoordinates.get(0).getPathTopologyId());
            pathTopologyCoordinateQuery.setPathTopoCoorType(pathTopologyCoordinates.get(0).getPathTopoCoorType());
            // 缩放
            PathTopologyCoordinate dbPathTopologyCoordinate = pathTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(pathTopologyCoordinateQuery);
            //整个构件图的缩放比例
            PathTopologyCoordinate pathTopologyCoordinate = new PathTopologyCoordinate();
            BeanUtils.copyProperties(pathTopologyCoordinates.get(0), pathTopologyCoordinate);
            if (Objects.isNull(dbPathTopologyCoordinate)) {
                pathTopologyCoordinate.setCreateTime(new Date());
                pathTopologyCoordinate.setNodeId("0");
                pathTopoDao.insertPathTopologyCoordinate(pathTopologyCoordinate);
            } else {
                pathTopologyCoordinate.setNodeId("0");
                pathTopologyCoordinate.setId(dbPathTopologyCoordinate.getId());
                updateCoos.add(pathTopologyCoordinate);
                pathTopoDao.updatePathTopologyCoordinateById(updateCoos);
            }


            long a = System.currentTimeMillis();
            Integer userId = pathTopologyCoordinateQuery.getUserId();
            Integer pathTopoCoorType = pathTopologyCoordinateQuery.getPathTopoCoorType();
            Set<Integer> pathTopologyIds = pathTopologyCoordinates.stream().map(PathTopologyCoordinate::getPathTopologyId).collect(Collectors.toSet());
            List<PathTopologyCoordinate> nodeCoordinateList = pathTopoDao.queryPathTopologyCoordinateList(Lists.newArrayList(pathTopologyIds), userId, pathTopoCoorType);
            Map<String, PathTopologyCoordinate> dataMap = Maps.newHashMap();
            if (!CollectionUtils.isEmpty(nodeCoordinateList)) {
                nodeCoordinateList.forEach(pathTopology -> {
                    String nodeId = StringUtils.isNotBlank(pathTopology.getNodeId()) ? pathTopology.getNodeId() : "0";
                    dataMap.put(pathTopology.getPathTopologyId() + "_" + pathTopology.getUserId() + "_" + nodeId, pathTopology);
                });
            }
            // 节点坐标
            List<PathTopologyCoordinate> updateNodeCoos = new ArrayList<>(255);
            List<PathTopologyCoordinate> insertNodeCoos = new ArrayList<>(255);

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
                /*pathTopologyCoordinateQuery.setNodeId(nodePathTopologyCoordinate.getNodeId());*/
                String nodeId = StringUtils.isNotBlank(nodePathTopologyCoordinate.getNodeId()) ? nodePathTopologyCoordinate.getNodeId() : "0";
                String key = nodePathTopologyCoordinate.getPathTopologyId() + "_" + userId + "_" + nodeId;
                PathTopologyCoordinate nodeCoordinate = dataMap.get(key);
                if (Objects.isNull(nodeCoordinate)) {
                    nodePathTopologyCoordinate.setCreateTime(new Date());
                    insertNodeCoos.add(nodePathTopologyCoordinate);
//                pathTopoDao.insertPathTopologyCoordinate(nodePathTopologyCoordinate);
                } else {
                    nodePathTopologyCoordinate.setId(nodeCoordinate.getPathTopologyId());
                    updateNodeCoos.add(nodePathTopologyCoordinate);
//                nodeUpdateCoos.add(nodePathTopologyCoordinate);
                }
            }
            if (!CollectionUtils.isEmpty(updateNodeCoos)) {
                pathTopoDao.updatePathTopologyCoordinateById(updateNodeCoos);
            }

            if (!CollectionUtils.isEmpty(insertNodeCoos)) {
                pathTopoDao.batchInsertPhysTopologyCoordinate(insertNodeCoos);
            }

            long b = System.currentTimeMillis();
            log.info("获取路劲拓扑--- 编辑坐标节点对， 耗时：{}", b - a);
            return true;
        });

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveTopoHeadEndShowNodeNum(TopoHeadEndShowNodeNum topoHeadEndShowNodeNum) {
        pathTopoDao.saveTopoHeadEndShowNodeNum(topoHeadEndShowNodeNum);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTopoDirectionVerticalTransverse(TopoDirectionVerticalTransverse
                                                              topoDirectionVerticalTransverse) {
        pathTopoDao.updateTopoDirectionVerticalTransverse(topoDirectionVerticalTransverse);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateTopoFiberOrRoutine(TopoFiberOrRoutineModel topoFiberOrRoutineModel) {
        pathTopoDao.updateTopoFiberOrRoutine(topoFiberOrRoutineModel);
    }

    @Override
    public TopoHeadEndShowNodeNum getTopoHeadEndShowNodeNumById(Integer id) {
        TopoHeadEndShowNodeNum topoHeadEndShowNodeNum = pathTopoDao.getTopoHeadEndShowNodeNumById(id);
        return topoHeadEndShowNodeNum;
    }

    @Override
    public TopoFiberOrRoutineModel getTopoFiberOrRoutineById(Integer topologyId, List<Integer> orgIds, Integer
            creatorId) {
        TopoFiberOrRoutineModel topoFiberOrRoutineModel = pathTopoDao.getTopoFiberOrRoutineById(topologyId);
        VPathTopologyVo topoId = pathTopoDao.getTopoId(orgIds, creatorId, topologyId);
        if (Objects.isNull(topoId)) {
            return null;
        }
        // add by zyt 20230329 start
        // 路径拓扑的分组
        if (topoFiberOrRoutineModel.getFiberRoutineModel() == null) {
            List<Integer> groupIds = ListUtils.StringToList(topoId.getGroupIds());
            Integer count = 0;
            List<Integer> filterTaskIds = getFilterTaskIds(topoId.getFilterTaskId());
            if (null != topoId.getManageMode() && 1 == topoId.getManageMode()) {
                // 查询拓扑-管理类型是任务的所有任务
                count = pathTopoDao.queryTaskPropTaskCount(filterTaskIds, groupIds, topoId.getId());
            } else {
                // 查询拓扑-管理类型是分组的所有任务
                count = pathTopoDao.queryPropTaskCount(filterTaskIds, groupIds, topoId.getId());
            }
            if (count > FIGURE_30) {
                if (2 != topoId.getManageMode()) {//端对端没有纤维图
                    topoFiberOrRoutineModel.setFiberRoutineModel(1);
                }
                /*topoFiberOrRoutineModel.setFiberRoutineModel(1);*/
            }
            if (count > FIGURE_50) {
                if (2 != topoId.getManageMode()) {//端对端没有纤维图
                    pathTopoDao.updatePathTopoDirection(topologyId, 1);
                }
                /*pathTopoDao.updatePathTopoDirection(topologyId, 1);*/
            }
            if (2 == topoId.getManageMode()) {
                topoFiberOrRoutineModel.setFiberRoutineModel(0);
            }
            pathTopoDao.updateTopoFiberOrRoutine(topoFiberOrRoutineModel);
        }
        return topoFiberOrRoutineModel;
    }

    private PathtopoLabelShortConfig queryPathtopoLabelShortConfig() {

        DataTable pathtopoLabelShortConfig = dataTableQueryDao.findDataByKey("pathtopoLabelShortConfig");
        if (Objects.isNull(pathtopoLabelShortConfig)) {
            return PathtopoLabelShortConfig.defaultConfig();
        }
        PathtopoLabelShortConfig labelShortConfig = null;
        try {
            labelShortConfig = JsonUtils.json2pojo(pathtopoLabelShortConfig.getValue(), PathtopoLabelShortConfig.class);
        } catch (Exception e) {
            log.error("查询配置信息失败, error = >", e);
            labelShortConfig = PathtopoLabelShortConfig.defaultConfig();
        }
        return labelShortConfig;
    }


    @Override
    public void pathTopologyResultHandleAliases(VNodeTopologyResult pathTopologyResult) {
        List<VNodesVo> nodeList = pathTopologyResult.getNodeList();
        if (CollectionUtils.isEmpty(nodeList)) {
            return;
        }
        PathtopoLabelShortConfig labelShortConfig = queryPathtopoLabelShortConfig();
        nodeList.forEach(vNodeRouteVo -> {
            vNodeRouteVo.aliasesTextShort(labelShortConfig);
        });
    }

    @Override
    public synchronized void deleteNodeCoordinates(PathTopologyCoordinate pathTopologyCoordinate) {
        pathTopologyCoordinate.setPathTopoCoorType(null != pathTopologyCoordinate.getPathTopoCoorType() ? pathTopologyCoordinate.getPathTopoCoorType() : 0);
        pathTopoDao.deleteNodeCoordinates(pathTopologyCoordinate);
    }

    @Override
    public void destroy() throws Exception {
        if (null != executor) {
            TreadPoolUtil.getInstance().shutdown();
        }
    }

    private void createPathTopoQueryServiceThreadPool() {
        this.executor = TreadPoolUtil.getInstance().getExecutor();
    }

    @Override
    public PageList<PathTopoData> getTaskList(PathTopoData pathTopoData) {
        PageBounds pageBounds = new PageBounds(pathTopoData.getPageNo(), pathTopoData.getPageSize());
        VPathTopologyVo pathTopo = pathTopoDao.getPathTopoById(pathTopoData.getTopoId());
        PageList<PathTopoData> pathTopoDataList = null;
        if (ObjectUtils.isEmpty(pathTopo)) {
            return null;
        }
        // 需要特殊处理虚拟节点
        String preIp = pathTopoData.getPreIp();
        String targetIp = pathTopoData.getTargetIp();
        if (preIp != null && preIp.contains(STRING_INVALID)) {
            preIp = preIp.split("_")[1];
        }
        if (StringUtils.isNotBlank(preIp)) {
            preIp = IpVerify.getShortIPv6(preIp);
        }
        if (targetIp != null && targetIp.contains(STRING_INVALID)) {
            targetIp = targetIp.split("_")[2];
        }
        if (StringUtils.isNotBlank(targetIp)) {
            targetIp = IpVerify.getShortIPv6(targetIp);
        }
        if (StringUtils.isNotBlank(pathTopoData.getSourceIp())) {
            pathTopoData.setSourceIp(IpVerify.getShortIPv6(pathTopoData.getSourceIp()));
        }
        if (pathTopo.getManageMode().equals(0)) {
            // 0 分组 1任务
            pathTopoDataList = pathTopoDao.findGroupVPathTopologyVoTask(null, null, pathTopoData.getTopoId(), targetIp, pathTopoData.getSourceIp(), preIp, pathTopoData.getLinkIds(), pageBounds);
        } else {
            pathTopoDataList = pathTopoDao.findTaskVPathTopologyVoTask(null, null, pathTopoData.getTopoId(), targetIp, pathTopoData.getSourceIp(), preIp, pathTopoData.getLinkIds(), pageBounds);
        }
        if (!CollectionUtils.isEmpty(pathTopoDataList)) {
            queryTaskDestIpName(pathTopoDataList, pathTopoData.getOrgIds());
        }
        return pathTopoDataList;
    }

    private void queryTaskDestIpName(List<PathTopoData> resPages, List<Integer> orgIdList) {
        if (CollectionUtils.isEmpty(resPages)) {
            return;
        }
        Set<Integer> taskIds = resPages.stream().map(PathTopoData::getTaskId).collect(Collectors.toSet());
        DestIpDeviceNameQuery nameQuery = new DestIpDeviceNameQuery();
        nameQuery.setTaskIds(Lists.newArrayList(taskIds));
        nameQuery.setOrgIds(orgIdList);
        List<NodeIpDeviceName> destIpNamePos = ptRestTemplateAware.queryTaskDestIpName(nameQuery);
        if (CollectionUtils.isEmpty(destIpNamePos)) {
            return;
        }
        for (NodeIpDeviceName destIpNamePo : destIpNamePos) {
            PathTopoData configVo = resPages.stream().filter(pathTopoData -> {
                return Objects.equals(pathTopoData.getTaskId(), destIpNamePo.getTaskId());
            }).findFirst().orElse(null);
            if (configVo != null) {
                configVo.setDestIpName(destIpNamePo.getDeviceName());
            }
        }
    }

    @Override
    public Map<String, Object> getPeerToPeerTaskList(List<Integer> orgIds, Integer creatorId, PathTopoData
            pathTopoData, User user) {
        Map<String, Object> listPages = new HashMap<>();
        listPages.put("total", 0);
        listPages.put("size", pathTopoData.getPageSize());
        listPages.put("pages", pathTopoData.getPageNo());
        listPages.put("current", pathTopoData.getPageNo());
        listPages.put("records", new ArrayList<>());

        VPathTopologyVo topoId = pathTopoDao.getTopoId(orgIds, creatorId, pathTopoData.getTopoId());
        if (Objects.isNull(topoId)) {
            return listPages;
        }
        // 调用端到端拓扑图
        PeertopeerMontageTopologyQuery query = new PeertopeerMontageTopologyQuery();
        query.setIds(topoId.getFilterTaskId());
        //探针ip
        String sourceIp = pathTopoData.getSourceIp();
        //点击查询得节点对
        String preIp = pathTopoData.getPreIp();
        String targetIp = pathTopoData.getTargetIp();

        List<GongHangIndexDataVo> gongHangIndexDataVos = pathTopoRestTemplateAware.postBatch(query);
        if (ObjectUtils.isEmpty(gongHangIndexDataVos)) {
            return listPages;
        }
        List<Integer> peertopeerTopologyIds = new ArrayList<>();
        for (GongHangIndexDataVo gongHangIndexDataVo : gongHangIndexDataVos) {
            List<GongHangLinkFigureBo> gongHangLinkFigureBos = gongHangIndexDataVo.getListl();
            if (!CollectionUtils.isEmpty(gongHangLinkFigureBos)) {
                if (gongHangLinkFigureBos.size() >= 2) {
                    for (int i = 0; i < gongHangLinkFigureBos.size() - 1; i++) {
                        boolean isExistLinkId = false;
                        if (!CollectionUtils.isEmpty(pathTopoData.getLinkIds()) && null != gongHangLinkFigureBos.get(i).getLinkId()) {
                            if (pathTopoData.getLinkIds().contains(gongHangLinkFigureBos.get(i).getLinkId())) {
                                isExistLinkId = true;
                            }
                        }
                        /*if (!(sourceIp).equals(gongHangLinkFigureBos.get(0).getIP1())) {
                            break;
                        }
                        if ((sourceIp).equals(gongHangLinkFigureBos.get(0).getIP1())) {
                            if ((preIp).equals(gongHangLinkFigureBos.get(i).getIP1()) && (targetIp).equals(gongHangLinkFigureBos.get(i + 1).getIP1())) {
                                peertopeerTopologyIds.add(gongHangIndexDataVo.getPeertopeerTopologyId());
                                break;
                            }
                        }*/
                        if ((sourceIp).equals(gongHangLinkFigureBos.get(0).getIP1()) || isExistLinkId) {
                            if (((preIp).equals(gongHangLinkFigureBos.get(i).getIP1()) && (targetIp).equals(gongHangLinkFigureBos.get(i + 1).getIP1())) ||
                                    ((preIp).equals(gongHangLinkFigureBos.get(i).getIP1()) && (targetIp).equals(gongHangLinkFigureBos.get(i).getNextIp()))) {
                                peertopeerTopologyIds.add(gongHangIndexDataVo.getPeertopeerTopologyId());
                                break;
                            }
                        }
                    }
                }
            }
        }
        if (CollectionUtils.isEmpty(peertopeerTopologyIds)) {
            return listPages;
        }
        PeertopeerTopologyQuery peertopeerTopologyQuery = new PeertopeerTopologyQuery();
        peertopeerTopologyQuery.setPageNo(pathTopoData.getPageNo());
        peertopeerTopologyQuery.setPageSize(pathTopoData.getPageSize());
        peertopeerTopologyQuery.setPeertopeerTopologyIds(peertopeerTopologyIds);
        List<NewPeertopeerTopologyVo> newList = peertopeerTopologyRestTemplateAware.postBatch(peertopeerTopologyQuery);
        if (!CollectionUtils.isEmpty(newList)) {
            listPages.put("total", newList.size());
            listPages.put("records", newList.size() == 0 ? Collections.EMPTY_LIST : newList.stream().skip((pathTopoData.getPageNo() - 1) * pathTopoData.getPageSize()).limit(pathTopoData.getPageSize()).collect(Collectors.toList()));
            return listPages;
        }
        return listPages;
    }

//    private void handleNewRoutesTopologyInfo(Map<Integer, Link> engineRouteMap, Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap, List<Integer> allTaskIds, PeertopeerTopologyQuery query) {
//        List<Link> engineRoutes = peertopeerTopologyMapper.findEngineRouteByTaskIds(allTaskIds);//获取任务的最新活跃路径
//        if (null != engineRoutes && engineRoutes.size() > 0) {
//            List<Integer> routeIds = engineRoutes.stream().map(er -> er.getId()).collect(Collectors.toList());
//            List<String> destIps = engineRoutes.stream().map(er -> er.getDestIp()).collect(Collectors.toList());
//            Map<Integer, LogBrokenEvent> logBrokenEventsMap = new HashMap<>();
//            Map<Integer, String> degrIpsMap = new HashMap<>();
//            Map<Integer, String> loseIpsMap = new HashMap<>();
//            Map<Integer, LogEventRoute> eventRoutesMap = new HashMap<>();
//            List<LogBrokenEvent> logBrokenEvents = peertopeerTopologyMapper.findBrokenByRouteIds(routeIds);//查询中断事件
//            List<LogBrokenEvent> degrIps = peertopeerTopologyMapper.findDegradationIpByRouteIds(routeIds);//查询劣化事件
//            List<LogBrokenEvent> loseIps = peertopeerTopologyMapper.findLoseDeEventIpByRouteIds(routeIds);//查询丢包事件
//            Map<String,NodeIpDeviceName> lastNodeIpDeviceNameMap = this.batchGetVirtualNode(routeIds, destIps, query.getOrgIds());
//            //处理设备类型
//            Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(query.getOrgIds());
//            if (null != logBrokenEvents && logBrokenEvents.size() > 0) {
//                List<Integer> logTracertIds = new ArrayList<>();
//                for (LogBrokenEvent logBrokenEvent : logBrokenEvents) {
//                    logBrokenEventsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent);
//                    logTracertIds.add(logBrokenEvent.getLogTracertId());
//                }
//                //查询路径节点的事件状态
//                List<LogEventRoute> eventRoutes = peertopeerTopologyMapper.findRouteEventLogByLogTracertIds(logTracertIds);
//                if (null != eventRoutes && eventRoutes.size() > 0) {
//                    for (LogEventRoute logEventRoute : eventRoutes) {
//                        eventRoutesMap.put(Integer.parseInt(String.valueOf(logEventRoute.getId())), logEventRoute);
//                    }
//                }
//            }
//            if (null != degrIps && degrIps.size() > 0) {
//                for (LogBrokenEvent logBrokenEvent : degrIps) {
//                    degrIpsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent.getIp());
//                }
//            }
//            if (null != loseIps && loseIps.size() > 0) {
//                for (LogBrokenEvent logBrokenEvent : loseIps) {
//                    loseIpsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent.getIp());
//                }
//            }
//            for (Link link : engineRoutes) {
//                LogBrokenEvent logBrokenEvent = logBrokenEventsMap.get(link.getId());
//                String degrIp = degrIpsMap.get(link.getId());
//                String loseIp = loseIpsMap.get(link.getId());
//                LogEventRoute logEventRoute = null != logBrokenEvent ? eventRoutesMap.get(logBrokenEvent.getLogTracertId()) : null;
//                NodeIpDeviceName nodeIpDeviceName = null;
//                if(null != lastNodeIpDeviceNameMap && null != lastNodeIpDeviceNameMap.get(String.valueOf(link.getId()))){
//                    nodeIpDeviceName = lastNodeIpDeviceNameMap.get(String.valueOf(link.getId()));
//                }
//                List<GongHangLinkFigureBo> list2 = handleNewMonitorStatusRouteNodeList(link.getDestIp(), link, link.getId(), logBrokenEvent, degrIp, loseIp, logEventRoute, query,nodeIpDeviceName,deviceTypeMap);
//                engineRouteMap.put(link.getBizDataId(), link);
//                gongHangLinkFigureBoMap.put(link.getBizDataId(), list2);
//            }
//        }
//    }

    /**
     * 列表分页处理监测状态，获取路径节点状态（不包含时延丢包）
     *
     * @param destIp
     * @param link
     * @param sysLinkId
     * @param query
     * @return
     */
    private List<GongHangLinkFigureBo> handleNewMonitorStatusRouteNodeList(String destIp, Link link, Integer
            sysLinkId, LogBrokenEvent logBrokenEvent, String degrIp, String loseIp, LogEventRoute
                                                                                   eventRoute, PeertopeerTopologyQuery query, NodeIpDeviceName
                                                                                   lastNodeIpDeviceName, Map<String, Integer> deviceTypeMap) {
        //根据链路ID获得相应的链路
        /*Link link = peertopeerTopologyMapper.getLinkById(sysLinkId);*/
        if (link == null) {
            return null;
        }
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>();
        if (link.getUntrustNodes() != null) {
            String[] nodes = link.getUntrustNodes().split(",");
            for (String nodeIp : nodes) {
                untrustNodes.put(nodeIp, true);
            }
        }
        String[] routePaths = {};
        if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
            routePaths = link.getRoutePathLayer().split(",");
        }
//        NodeIpDeviceName lastNodeIpDeviceName = this.getVirtualNode(sysLinkId, destIp, query.getOrgIds());
        //获得指标链路图数据
        List<GongHangLinkFigureBo> listl = new LinkedList<>();
//        //设置源ip
//        GongHangLinkFigureBo sourceGongHangLinkFigureBo = new GongHangLinkFigureBo();
//        sourceGongHangLinkFigureBo.setIP1(link.getSourceIp());
//        sourceGongHangLinkFigureBo.setIsBroken(0);
//        sourceGongHangLinkFigureBo.setLinkId(link.getId());
//        sourceGongHangLinkFigureBo.setProbeIp(true);
//        listl.add(sourceGongHangLinkFigureBo);
        //判断是否中断
        /*LogBrokenEvent logBrokenEvent = peertopeerTopologyMapper.getBroken(sysLinkId);
        //查询劣化
        String degrIp = peertopeerTopologyMapper.getDegradationIp(sysLinkId);
        //查询丢包
        String loseIp = peertopeerTopologyMapper.getLoseDeEventIp(sysLinkId);*/
        Boolean isBroken = false;
        boolean isLastIpError = false;
        if (link.getRoutePathLayer() != null && !"".equals(link.getRoutePathLayer())) {
            for (int i = 0; i < routePaths.length; i++) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                if ("*".equals(routePaths[i])) {
                    gongHangLinkFigureBo.setIP1("*");
                    gongHangLinkFigureBo.setIsBuquan(0);
                    gongHangLinkFigureBo.setIsBroken(0);
                    gongHangLinkFigureBo.setIsSpecial(0);
                } else {
                    gongHangLinkFigureBo.setIP1(routePaths[i]);
                }
                gongHangLinkFigureBo.setIsBroken(0);
                gongHangLinkFigureBo.setIsBuquan(0);
                gongHangLinkFigureBo.setProbeIp(false);
                gongHangLinkFigureBo.setLinkId(link.getId());
                gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
                gongHangLinkFigureBo.setDataSource(link.getDataSource());
                if (StringUtils.isNotBlank(degrIp) && degrIp.equals(gongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                if (StringUtils.isNotBlank(loseIp) && loseIp.equals(gongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                //2022-06-28判断是否中断或最远可达
                if (logBrokenEvent != null && null != logBrokenEvent && StringUtils.isNotBlank(logBrokenEvent.getIp()) && StringUtils.isNotBlank(gongHangLinkFigureBo.getIP1()) && logBrokenEvent.getIp().equals(gongHangLinkFigureBo.getIP1())) {
                    /*LogEventRoute eventRoute = peertopeerTopologyMapper.getRouteEventLog(logBrokenEvent.getLogTracertId());*/
                    if (eventRoute != null) {
                        String traceDataText = eventRoute.getTraceData();
                        if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith("[") && traceDataText.endsWith("]")) {
                            JSONArray traceData = JSONArray.parseArray(traceDataText);
                            com.wdkj.plugs.model.to.TraceRouteData traceRoute;
                            for (int index = 0, size = traceData.size(); index < size; index++) {
                                traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), com.wdkj.plugs.model.to.TraceRouteData.class);
                                switch (traceRoute.getType()) {
                                    case 3:
                                        if (index > 0) {
                                            com.wdkj.plugs.model.to.TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(index - 1), TraceRouteData.class);
                                            if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
                                                gongHangLinkFigureBo.setIsBroken(3);
                                                isBroken = true;
                                            } else {
                                                //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
                                                gongHangLinkFigureBo.setIsBroken(1);
                                                isBroken = true;
                                            }
                                        } else {
                                            gongHangLinkFigureBo.setIsBroken(1);
                                            isBroken = true;
                                        }
                                        break;
                                    case 7:
                                        //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
                                        gongHangLinkFigureBo.setIsBroken(7);
                                        isBroken = true;
                                        break;
                                    case 8:
                                        // 中断 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(4);
                                        isBroken = true;
                                        break;
                                    case 9:
                                        // 劣化的 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(2);
                                        isBroken = true;
                                        break;
                                    case 10:
                                        // 中断是最后一个节点
                                        gongHangLinkFigureBo.setIsBroken(0);
                                        isLastIpError = true;
                                        break;
                                    default:
                                        break;
                                }
                            }
                        }
                    }
                }
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(routePaths[i]) == null ? false : true);
                if (null == gongHangLinkFigureBo.getDeviceType()) {
                    if (null != deviceTypeMap.get(gongHangLinkFigureBo.getIP1())) {
                        gongHangLinkFigureBo.setDeviceType(deviceTypeMap.get(gongHangLinkFigureBo.getIP1()));
                    }
                }
                listl.add(gongHangLinkFigureBo);
            }
        }
        if (1 != link.getReachead()) {
            if (routePaths.length == 0 || !destIp.equals(routePaths[routePaths.length - 1])) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                gongHangLinkFigureBo.setIP1(destIp);
                int i = logBrokenEvent != null ? (StringUtils.isNotBlank(logBrokenEvent.getPreFurthestIp()) ? 4 : 1) : 0;
                if (1 != link.getReachead()) {
                    // 这里必须要判断 logBrokenEvent 变量，有可能没得活跃的事件，因此要加个非空的判断
                    if (logBrokenEvent != null && !isBroken) {
                        gongHangLinkFigureBo.setIsBroken(7);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                } else if (1 == link.getReachead()) {
                    if ((logBrokenEvent != null && !isBroken) && isLastIpError) {
                        gongHangLinkFigureBo.setIsBroken(1);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                }
                gongHangLinkFigureBo.setIsBuquan(1);
                gongHangLinkFigureBo.setAvgDelay(null);
                gongHangLinkFigureBo.setAvgLossValue(null);
                gongHangLinkFigureBo.setLinkId(link.getId());
                gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
                gongHangLinkFigureBo.setDataSource(link.getDataSource());
                gongHangLinkFigureBo.setProbeIp(false);
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(destIp) == null ? false : true);
                listl.add(gongHangLinkFigureBo);
            }
        }

        // 拼接上虚拟ip
        if (lastNodeIpDeviceName != null) {
            // 拼接上虚拟i
            GongHangLinkFigureBo destIpTaskRouteTopology = listl.get(listl.size() - 1);
            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
            if (Objects.nonNull(destIpTaskRouteTopology)) {
                // 复制最后一个节点的数据
                BeanUtils.copyProperties(destIpTaskRouteTopology, gongHangLinkFigureBo);
                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                if (Objects.nonNull(destIpTaskRouteTopology.getIsBroken()) && destIpTaskRouteTopology.getIsBroken() == 1) {
                    destIpTaskRouteTopology.setIsBroken(3);
                    destIpTaskRouteTopology.setIsBrokenTemp(3);
                    gongHangLinkFigureBo.setIsBroken(3);
                    gongHangLinkFigureBo.setIsBrokenTemp(3);
                }
            }
            gongHangLinkFigureBo.setDeviceName(org.apache.commons.lang3.StringUtils.defaultIfBlank(lastNodeIpDeviceName.getDeviceName(), ""));
            gongHangLinkFigureBo.setVirtualNode(StatusEnum.STATUS1.code());
            // 重置IP为 *
            gongHangLinkFigureBo.setIP1("*");
            gongHangLinkFigureBo.setIsSpecial(0);
            gongHangLinkFigureBo.setLinkId(link.getId());
            gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
            gongHangLinkFigureBo.setDataSource(link.getDataSource());
            gongHangLinkFigureBo.setProbeIp(false);
            listl.add(listl.size() - 1, gongHangLinkFigureBo);
        }
        List<GongHangLinkFigureBo> resListl = new LinkedList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
        gongHangLinkFigureBo.setIP1(link.getSourceIp());
        gongHangLinkFigureBo.setIsBroken(0);
        gongHangLinkFigureBo.setIsBuquan(0);
        gongHangLinkFigureBo.setIsSpecial(0);
        gongHangLinkFigureBo.setSuspect(false);
        gongHangLinkFigureBo.setLinkId(link.getId());
        gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
        gongHangLinkFigureBo.setDataSource(link.getDataSource());
        gongHangLinkFigureBo.setProbeIp(true);
        resListl.add(gongHangLinkFigureBo);
        resListl.addAll(listl);
        //处理颜色
        handleNodeColor(resListl);
        //给目标节点设置任务的目标类型
        resListl.get(resListl.size() - 1).setDeviceType(link.getDeviceType());
        return resListl;
    }

    /**
     * 处理节点颜色
     *
     * @param resListl
     */
    private void handleNodeColor(List<GongHangLinkFigureBo> resListl) {
        for (int i = 0; i < resListl.size(); i++) {
            if (null != resListl.get(i).getIsBroken()) {
                if (2 == resListl.get(i).getIsBroken()) {
                    for (int j = i - 1; j > 0; j--) {
                        if (("*").equals(resListl.get(j).getIP1())) {
                            resListl.get(j).setNodeColor("y");
                            resListl.get(j).setLineColor("y");
                        } else {
                            break;
                        }
                    }
                    resListl.get(i).setNodeColor("y");
                    resListl.get(i).setLineColor("y");
                } else if (1 == resListl.get(i).getIsBroken() || 3 == resListl.get(i).getIsBroken() || 7 == resListl.get(i).getIsBroken()) {
                    resListl.get(i).setNodeColor("r");
                    resListl.get(i).setLineColor("r");
                    for (int j = i - 1; j > 0; j--) {
                        if (("*").equals(resListl.get(j).getIP1())) {
                            resListl.get(j).setNodeColor("r");
                            resListl.get(j).setLineColor("r");
                        } else {
                            break;
                        }
                    }
                    for (int j = i + 1; j < resListl.size(); j++) {
                        resListl.get(j).setNodeColor("g");
                        resListl.get(j).setLineColor("g");
                        resListl.get(j).setIsBroken(0);
                    }
                    break;
                }
            }
        }
    }

    /**
     * 处理多个路径拼接
     *
     * @param peerToPeerTopologySubtasks
     * @param gongHangLinkFigureBoMap
     * @return
     */
    private List<GongHangLinkFigureBo> newHandleManyRouteMontageGongHangLinkFigureBos
    (List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtasks, Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap) {
        List<GongHangLinkFigureBo> montageGongHangLinkFigureBoList = new ArrayList<>();
        try {
            for (int i = 0; i < peerToPeerTopologySubtasks.size() - 1; i++) {
                PeerToPeerTopologySubtaskVo startPeerToPeerTopologySubtaskVo = peerToPeerTopologySubtasks.get(i);
                PeerToPeerTopologySubtaskVo nextPeerToPeerTopologySubtaskVo = peerToPeerTopologySubtasks.get(i + 1);
                //1获取开始拓扑路径信息和下一个拓扑路径信息
                List<GongHangLinkFigureBo> startGongHangLinkFigureBoList = new ArrayList<>();
                List<GongHangLinkFigureBo> nextGongHangLinkFigureBoList = new ArrayList<>();
                //上一个任务活跃路径根据方向换向
                startGongHangLinkFigureBoList = gongHangLinkFigureBoMap.get(startPeerToPeerTopologySubtaskVo.getSysDialConfigId());
                for (int j = 0; j < startGongHangLinkFigureBoList.size(); j++) {
                    startGongHangLinkFigureBoList.get(j).setDirection(startPeerToPeerTopologySubtaskVo.getDirection());
                }
                if (1 == startPeerToPeerTopologySubtaskVo.getDirection()) {
                    Collections.reverse(startGongHangLinkFigureBoList);
                    //反向之后再把前一个节点状态(和颜色)复制给后一个节点状态(和颜色)
                    List<GongHangLinkFigureBo> newStartGongHangLinkFigureBoList = new ArrayList<>();
                    for (int j = 0; j < startGongHangLinkFigureBoList.size(); j++) {
                        GongHangLinkFigureBo newGongHangLinkFigureBo = (GongHangLinkFigureBo) startGongHangLinkFigureBoList.get(j).clone();
                        if (j > 0) {
                            newGongHangLinkFigureBo.setIsBroken(startGongHangLinkFigureBoList.get(j - 1).getIsBroken());
                            newGongHangLinkFigureBo.setNodeColor(startGongHangLinkFigureBoList.get(j - 1).getNodeColor());
                            newGongHangLinkFigureBo.setLineColor(startGongHangLinkFigureBoList.get(j - 1).getLineColor());
                            newGongHangLinkFigureBo.setLastIp(startGongHangLinkFigureBoList.get(j - 1).getIP1());
                        } else {
                            //处理反向的第一个节点，1当最后一个节点为劣化，反向的时候第一个节点变正常，2当最后节点为中断，反向后第一个节点变灰色，3当最后一个节点是灰色，反向第一个节点也是灰色
                            if (null != newGongHangLinkFigureBo.getIsBroken()) {
                                if (2 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor(null);
                                    newGongHangLinkFigureBo.setLineColor(null);
                                } else if (1 == newGongHangLinkFigureBo.getIsBroken() || 3 == newGongHangLinkFigureBo.getIsBroken() || 7 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor("g");
                                    newGongHangLinkFigureBo.setLineColor("g");
                                }
                            }
                        }
                        newStartGongHangLinkFigureBoList.add(newGongHangLinkFigureBo);
                    }
                    startGongHangLinkFigureBoList = newStartGongHangLinkFigureBoList;
                }
                //下一个任务活跃路径根据方向换向
                nextGongHangLinkFigureBoList = gongHangLinkFigureBoMap.get(nextPeerToPeerTopologySubtaskVo.getSysDialConfigId());
                for (int j = 0; j < nextGongHangLinkFigureBoList.size(); j++) {
                    nextGongHangLinkFigureBoList.get(j).setDirection(nextPeerToPeerTopologySubtaskVo.getDirection());
                    if (j > 0) {
                        nextGongHangLinkFigureBoList.get(j).setLastIp(nextGongHangLinkFigureBoList.get(j - 1).getIP1());
                    }
                }
                if (1 == nextPeerToPeerTopologySubtaskVo.getDirection()) {
                    //反向之后再把前一个节点状态(和颜色)复制给后一个节点状态(和颜色)
                    Collections.reverse(nextGongHangLinkFigureBoList);
                    List<GongHangLinkFigureBo> newNextGongHangLinkFigureBoList = new ArrayList<>();
                    for (int j = 0; j < nextGongHangLinkFigureBoList.size(); j++) {
                        GongHangLinkFigureBo newGongHangLinkFigureBo = (GongHangLinkFigureBo) nextGongHangLinkFigureBoList.get(j).clone();
                        if (j > 0) {
                            newGongHangLinkFigureBo.setIsBroken(nextGongHangLinkFigureBoList.get(j - 1).getIsBroken());
                            newGongHangLinkFigureBo.setNodeColor(nextGongHangLinkFigureBoList.get(j - 1).getNodeColor());
                            newGongHangLinkFigureBo.setLineColor(nextGongHangLinkFigureBoList.get(j - 1).getLineColor());
                            newGongHangLinkFigureBo.setLastIp(nextGongHangLinkFigureBoList.get(j - 1).getIP1());
                        } else {
                            //处理反向的第一个节点，1当最后一个节点为劣化，反向的时候第一个节点变正常，2当最后节点为中断，反向后第一个节点变灰色，3当最后一个节点是灰色，反向第一个节点也是灰色
                            if (null != newGongHangLinkFigureBo.getIsBroken()) {
                                if (2 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor(null);
                                    newGongHangLinkFigureBo.setLineColor(null);
                                } else if (1 == newGongHangLinkFigureBo.getIsBroken() || 3 == newGongHangLinkFigureBo.getIsBroken() || 7 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor("g");
                                    newGongHangLinkFigureBo.setLineColor("g");
                                }
                            }

                        }
                        newNextGongHangLinkFigureBoList.add(newGongHangLinkFigureBo);
                    }
                    nextGongHangLinkFigureBoList = newNextGongHangLinkFigureBoList;
                }
                //2实现节点拼接
                //如果已拼接过了，使用已经拼接的拓扑跟下一个路径进行拼接
                //如果没有拼接过则，使用第一个路径跟第二个路径进行拼接
                if (!CollectionUtils.isEmpty(montageGongHangLinkFigureBoList)) {
                    montageGongHangLinkFigureBoList = startMontage(montageGongHangLinkFigureBoList, nextGongHangLinkFigureBoList);
                } else {
                    montageGongHangLinkFigureBoList = startMontage(startGongHangLinkFigureBoList, nextGongHangLinkFigureBoList);
                }
            }
        } catch (Exception e) {

        }
        return montageGongHangLinkFigureBoList;
    }

    /**
     * 开始拼接
     *
     * @param startGongHangLinkFigureBoList
     * @param nextGongHangLinkFigureBoList
     * @return
     */
    private List<GongHangLinkFigureBo> startMontage
    (List<GongHangLinkFigureBo> startGongHangLinkFigureBoList, List<GongHangLinkFigureBo> nextGongHangLinkFigureBoList) {
        List<GongHangLinkFigureBo> finalGongHangLinkFigureBoList = new ArrayList<>();
        boolean isExistSameIp = false;
        /**
         * 1当一个路径的探针ip跟一个路径的中间节点ip相同时，这个重合ip显示成*号还是那个ip ？答显示具体的ip
         * 2当最后的节点是探针ip是显示具体的ip
         */
        List<GongHangLinkFigureBo> tempNextFinalGongHangLinkFigureBoList = new ArrayList<>();
        Collections.reverse(nextGongHangLinkFigureBoList);
        c:
        for (int m = 0; m < startGongHangLinkFigureBoList.size(); m++) {
            finalGongHangLinkFigureBoList.add(startGongHangLinkFigureBoList.get(m));
            for (int i = 0; i < nextGongHangLinkFigureBoList.size(); i++) {
                if (!("*").equals(startGongHangLinkFigureBoList.get(m).getIP1()) && startGongHangLinkFigureBoList.get(m).getIP1().equals(nextGongHangLinkFigureBoList.get(i).getIP1())) {
                    for (int j = 0; j < i; j++) {
                        tempNextFinalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(j));
                    }
                    if (startGongHangLinkFigureBoList.get(m).getProbeIp() || nextGongHangLinkFigureBoList.get(i).getProbeIp()) {
                        if (!CollectionUtils.isEmpty(tempNextFinalGongHangLinkFigureBoList) && tempNextFinalGongHangLinkFigureBoList.size() >= 1 && !CollectionUtils.isEmpty(finalGongHangLinkFigureBoList) && finalGongHangLinkFigureBoList.size() >= 2) {
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIP1("*");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsStarNodeMontage(1);
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                        }
                    }
                    isExistSameIp = true;
                    break c;
                }
            }
        }


        /**
         * 俩条路径没有重合点拼接得所有可能性
         * 示例1：
         * 任务一：探针1-A-B-C-D（探针→目标）
         * 注意:探针→目标不用反向
         * 任务二：探针2-E-F-G-J（探针→目标）
         * 注意:探针→目标不用反向
         * 拼接后：探针1-A-B-C-D-*-E-F-G-J
         * 注意：-*-E是灰色
         * 示例2：
         * 任务一：探针1-A-B-C-D（目标→探针）
         * 注意:目标→探针反向:D-C-B-A-探针1
         * 任务二：探针2-E-F-G-J（目标→探针）
         * 注意:目标→探针反向:J-G-F-E-探针2
         * 拼接后：:D-C-B-A-*-J-G-F-E-探针2
         * 注意：-*-J都是灰色
         * 示例3：
         * 任务一：探针1-A-B-C-D（目标→探针）
         * 注意:目标→探针反向:D-C-B-A-探针1
         * 任务二：探针2-E-F-G-J（探针→目标）
         * 注意:探针-》目标不反向
         * 拼接后：:D-C-B-A-*-E-F-G-J
         * 注意：-*-E变成灰色
         * 示例4：
         * 任务一：探针1-A-B-C-D（探针→目标）
         * 注意:探针→目标不反向
         * 任务二：探针2-E-F-G-J（目标→探针）
         * 注意:目标→探针反向:J-G-F-E-探针2
         * 拼接后：探针1-A-B-C-D-*-J-G-F-E-探针2
         * 注意：-*-J变成灰色
         */
        if (!isExistSameIp) {
            Collections.reverse(nextGongHangLinkFigureBoList);
            for (int i = 0; i < nextGongHangLinkFigureBoList.size(); i++) {
                if (0 == i) {
                    //第一条路径最后一个节点是探针并且第二条路径第一个节点是探针的情况，俩个探针ip去掉，拼一个灰色*号，并且下一个节点变成灰色
                    if (nextGongHangLinkFigureBoList.get(i).getProbeIp() && finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).getProbeIp()) {
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIP1("*");
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsStarNodeMontage(1);
                        if (nextGongHangLinkFigureBoList.size() > 1) {
                            nextGongHangLinkFigureBoList.get(i + 1).setNodeColor("g");
                            nextGongHangLinkFigureBoList.get(i + 1).setLineColor("g");
                            nextGongHangLinkFigureBoList.get(i + 1).setIsBroken(0);
                            nextGongHangLinkFigureBoList.get(i + 1).setShowDelayAndLossVal(false);
                        }
                        continue;
                    }//第一条路径最后一个节点跟第二条路径第一个节点，都不是探针的情况，俩个拼接节点ip不去掉，中间加一个灰色*号拼接，并且下一个节点变成灰色
                    else if (!nextGongHangLinkFigureBoList.get(i).getProbeIp() && !finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).getProbeIp()) {
                        GongHangLinkFigureBo newGongHangLinkFigureBo = new GongHangLinkFigureBo();
                        newGongHangLinkFigureBo.setIP1("*");
                        newGongHangLinkFigureBo.setIsBroken(0);
                        newGongHangLinkFigureBo.setNodeColor("g");
                        newGongHangLinkFigureBo.setLineColor("g");
                        newGongHangLinkFigureBo.setShowDelayAndLossVal(false);
                        newGongHangLinkFigureBo.setIsStarNodeMontage(1);
                        newGongHangLinkFigureBo.setBizDataId(nextGongHangLinkFigureBoList.get(i).getBizDataId());
                        newGongHangLinkFigureBo.setLinkId(nextGongHangLinkFigureBoList.get(i).getLinkId());
                        finalGongHangLinkFigureBoList.add(newGongHangLinkFigureBo);
                        nextGongHangLinkFigureBoList.get(i).setNodeColor("g");
                        nextGongHangLinkFigureBoList.get(i).setLineColor("g");
                        nextGongHangLinkFigureBoList.get(i).setIsBroken(0);
                        nextGongHangLinkFigureBoList.get(i).setShowDelayAndLossVal(false);
                        finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));
                        continue;
                    } else {//第一条路径最后一个节点是探针跟第二条路径第一个节点不是探针的情况，第一条路径最后一个节点，该探针节点变成灰色*，第二条路径第一个节点变成灰色
                        if (finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).getProbeIp()) {
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIP1("*");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsStarNodeMontage(1);
                            nextGongHangLinkFigureBoList.get(i).setNodeColor("g");
                            nextGongHangLinkFigureBoList.get(i).setLineColor("g");
                            nextGongHangLinkFigureBoList.get(i).setIsBroken(0);
                            nextGongHangLinkFigureBoList.get(i).setShowDelayAndLossVal(false);
                            finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));
                            continue;
                        }
                        //第一条路径最后一个节点不是探针跟第二条路径第一个节点是探针的情况，第二条路径第一个节点，该探针节点变成灰色*，第二条路径第二个节点变成灰色
                        if (nextGongHangLinkFigureBoList.get(i).getProbeIp()) {
                            nextGongHangLinkFigureBoList.get(i).setIP1("*");
                            nextGongHangLinkFigureBoList.get(i).setNodeColor("g");
                            nextGongHangLinkFigureBoList.get(i).setLineColor("g");
                            nextGongHangLinkFigureBoList.get(i).setIsBroken(0);
                            nextGongHangLinkFigureBoList.get(i).setShowDelayAndLossVal(false);
                            nextGongHangLinkFigureBoList.get(i).setIsStarNodeMontage(1);
                            if (nextGongHangLinkFigureBoList.size() > 1) {
                                nextGongHangLinkFigureBoList.get(i + 1).setNodeColor("g");
                                nextGongHangLinkFigureBoList.get(i + 1).setLineColor("g");
                                nextGongHangLinkFigureBoList.get(i + 1).setIsBroken(0);
                                nextGongHangLinkFigureBoList.get(i + 1).setShowDelayAndLossVal(false);
                            }
                            finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));
                            continue;
                        }
                    }
                }
                finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));

            }
        } else {
            if (!CollectionUtils.isEmpty(finalGongHangLinkFigureBoList)) {
                Collections.reverse(tempNextFinalGongHangLinkFigureBoList);
                finalGongHangLinkFigureBoList.addAll(tempNextFinalGongHangLinkFigureBoList);
            }
        }
        return finalGongHangLinkFigureBoList;
    }


    /**
     * 处理拼接后的节点的时延丢包+设备名称+设备类型
     *
     * @param peertopeerMontageTopologyQuery
     * @param gongHangIndexDataVo
     * @param engineRouteMap
     * @param montageGongHangLinkFigureBoList
     */
    private void handleTopoloyNodeGetDelayLossDataAndDeviceInfo(PeertopeerMontageTopologyQuery
                                                                        peertopeerMontageTopologyQuery, GongHangIndexDataVo
                                                                        gongHangIndexDataVo, Map<Integer, Link> engineRouteMap, List<GongHangLinkFigureBo> montageGongHangLinkFigureBoList) {
//        long a = System.currentTimeMillis();
//        GongHangIndexBo queryParam = new GongHangIndexBo();
//        DecimalFormat df = new DecimalFormat("0.00");
//        int index = 0;
//        List<Integer> alreadyQueryTaskId = new ArrayList<>();
//        //所有设备名称
//        Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
//        //所有设备类型
//        Map<String,Integer> linkDeviceTypeMapAll = new HashMap<>();
//        //路径对应的所有节点的时延丢包
//        Map<Integer,Map<String,VData>> routeIdDelayLossMap= new LinkedHashMap<>();
//        Set<Integer> allLinkIdList = new HashSet<>();
//        Set<String> allRoutePaths = new HashSet<>();
//        Set<Integer> allOrgIds = new HashSet<>();
//        for (GongHangLinkFigureBo gongHangLinkFigureBo:montageGongHangLinkFigureBoList) {
//            Link link = engineRouteMap.get(gongHangLinkFigureBo.getBizDataId());
//            allLinkIdList.add(gongHangLinkFigureBo.getLinkId());
//            if(StringUtils.isNotBlank(link.getRoutePathLayer())){
//                String[] routePaths = link.getRoutePathLayer().split(",");
//                allRoutePaths.addAll(Arrays.asList(routePaths));
//            }
//            if(peertopeerMontageTopologyQuery.getOrgIds() != null)
//                allOrgIds.addAll(peertopeerMontageTopologyQuery.getOrgIds());
//        }
//        Map<String,List<NodeIpDeviceName>> resultMap = getDeviceName2(new ArrayList<>(allLinkIdList),new ArrayList<>(allRoutePaths),new ArrayList<>(allOrgIds));
//        List<ProbeAndTask> pList =peertopeerTopologyMapper.queryProbeCodesByTask(new ArrayList<>(allLinkIdList));
//        for (GongHangLinkFigureBo gongHangLinkFigureBo:montageGongHangLinkFigureBoList) {
//            Link link = engineRouteMap.get(gongHangLinkFigureBo.getBizDataId());
//            if(!alreadyQueryTaskId.contains(gongHangLinkFigureBo.getBizDataId())){
//                if (null != link && StringUtils.isNotBlank(link.getRoutePathLayer())) {
////                    String[] routePaths = link.getRoutePathLayer().split(",");
////                    List<NodeIpDeviceName> nodeIpDeviceNames = this.getDeviceName(gongHangLinkFigureBo.getLinkId(), Arrays.asList(routePaths), peertopeerMontageTopologyQuery.getOrgIds());
//                    List<NodeIpDeviceName> nodeIpDeviceNames = findIpDeviceNames(pList,gongHangLinkFigureBo.getLinkId(),resultMap);
//                    if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
//                        for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
//                            nodeIpDeviceNameCacheMap.putIfAbsent(nodeIpDeviceName.getIp()+gongHangLinkFigureBo.getLinkId(), nodeIpDeviceName.getDeviceName());
//                        }
//                    }
//                }
//                //查询TraceRouteData表解析数据
//                linkDeviceTypeMapAll = handleLinkDeviceTypeMapAll(linkDeviceTypeMapAll,gongHangLinkFigureBo.getLinkId());
//                alreadyQueryTaskId.add(gongHangLinkFigureBo.getBizDataId());
//            }
//            // 获取IP对应设备名称
//            if(null == gongHangLinkFigureBo.getVirtualNode() || StatusEnum.STATUS1.code() != gongHangLinkFigureBo.getVirtualNode()){
//                gongHangLinkFigureBo.setDeviceName(nodeIpDeviceNameCacheMap.getOrDefault(gongHangLinkFigureBo.getIP1()+gongHangLinkFigureBo.getLinkId(), ""));
//            }
//            if (null != linkDeviceTypeMapAll && null != linkDeviceTypeMapAll.get(gongHangLinkFigureBo.getIP1()+gongHangLinkFigureBo.getLinkId())) {
//                gongHangLinkFigureBo.setDeviceType(linkDeviceTypeMapAll.get(gongHangLinkFigureBo.getIP1()+gongHangLinkFigureBo.getLinkId()));
//                if(null != gongHangLinkFigureBo.getDeviceType()){
//                    gongHangLinkFigureBo.setTwoDeviceType(gongHangLinkFigureBo.getDeviceType());
//                }
//            }
//            //目标到探针时，时延丢包使用上一节点ip查询时延丢包
//            if(null != gongHangLinkFigureBo.getDirection() && 1 == gongHangLinkFigureBo.getDirection()){
//                if(StringUtils.isNotBlank(gongHangLinkFigureBo.getLastIp()) && !("*").equals(gongHangLinkFigureBo.getLastIp()) && gongHangLinkFigureBo.getShowDelayAndLossVal()){
//                    handleGongHangLinkFigureBoDelayAndLossData(link, queryParam, df, routeIdDelayLossMap, gongHangLinkFigureBo,gongHangLinkFigureBo.getLastIp());
//                }
//            }else{
//                if(StringUtils.isNotBlank(gongHangLinkFigureBo.getIP1()) && !("*").equals(gongHangLinkFigureBo.getIP1()) && gongHangLinkFigureBo.getShowDelayAndLossVal()){
//                    //查询条件获取
//                    handleGongHangLinkFigureBoDelayAndLossData(link, queryParam, df, routeIdDelayLossMap, gongHangLinkFigureBo,gongHangLinkFigureBo.getIP1());
//                }
//            }
//            if(index <= (montageGongHangLinkFigureBoList.size()-2)){
//                String nextIp = "";
//                for (int i = index+1; i < montageGongHangLinkFigureBoList.size(); i++) {
//                    if(!("*").equals(montageGongHangLinkFigureBoList.get(i).getIP1())){
//                        nextIp = montageGongHangLinkFigureBoList.get(i).getIP1();
//                        break;
//                    }
//                }
//                montageGongHangLinkFigureBoList.get(index).setNextIp(nextIp);
//            }
//            index++;
//        }
//        gongHangIndexDataVo.setListl(montageGongHangLinkFigureBoList);
    }

    private void handleGongHangLinkFigureBoDelayAndLossData(Link link, GongHangIndexBo queryParam, DecimalFormat
            df, Map<Integer, Map<String, VData>> routeIdDelayLossMap, GongHangLinkFigureBo gongHangLinkFigureBo, String
                                                                    ip) {
//        if(null == routeIdDelayLossMap.get(gongHangLinkFigureBo.getLinkId())){
//            if(null != link){
//                if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
//                    String[] routePaths = link.getRoutePathLayer().split(",");
//                    //查询条件获取
//                    String tableName = DynamicTableContext.genTraceDataTableName(gongHangLinkFigureBo.getBizDataId(), gongHangLinkFigureBo.getLinkId(), gongHangLinkFigureBo.getDataSource());
//                    queryParam.setLink_id(gongHangLinkFigureBo.getLinkId());
//                    queryParam.setTable(tableName);
//                    List<String> routePathsList = Arrays.asList(routePaths);
//                    queryParam.setCurIpList(routePathsList);
//                    List<VData> datas = peertopeerTopologyClickMapper.selectIndexLinkList(queryParam,routePathsList.size());
//                    Map<String,VData> delayLossMap = new LinkedHashMap<>();
//                    if(!CollectionUtils.isEmpty(datas)){
//                        for (VData vData:datas) {
//                            delayLossMap.put(vData.getCur_ip(),vData);
//                        }
//                    }
//                    VData data = delayLossMap.get(ip);
//                    if (data != null) {
//                        //判断是否中断，补全
//                        if (data.getDelay() != null) {
//                            gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
//                        }
//                        gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
//                    }
//                    routeIdDelayLossMap.put(gongHangLinkFigureBo.getLinkId(),delayLossMap);
//                }
//            }
//        }else{
        Map<String, VData> delayLossMap = routeIdDelayLossMap.get(gongHangLinkFigureBo.getLinkId());
        VData data = delayLossMap.get(ip);
        if (data != null) {
            //判断是否中断，补全
            if (data.getDelay() != null) {
                gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
            }
            gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
        }
    }

    /**
     * @param s
     * @return java.lang.String
     * @Description 剔除 ip 中的 TTL 信息
     * @author: lewis
     * @date 2026/1/23
     **/

    private String delTtl(String s) {
        // 删除 ip 中的 TTL数字 信息
        if (s == null) return null;
        // 使用正则表达式替换：TTL 后跟任意个数字 (\\d+)
        return s.replaceAll("TTL\\d+", "");
    }

    @Override
    public String queryAlarmList(List<Integer> taskIds) {
        return pathTopoServiceExt.queryAlarmList(taskIds);
    }

    @Override
    public String queryAlarmListByGroupIds(List<Integer> groupIds) {
        return pathTopoServiceExt.queryAlarmListByGroupIds(groupIds);
    }

    @Override
    public List<Integer> queryTaskIdByGroupIds(String groupIds) {
        return pathTopoServiceExt.queryTaskIdByGroupIds(groupIds);
    }

    @Override
    public List<Integer> queryTaskIdByTaskIds(String filterTaskId) {
        return pathTopoServiceExt.queryTaskIdByTaskIds(filterTaskId);
    }

    @Override
    public List<Integer> queryTaskIdByPeerToPeerIds(String filterTaskId) {
        return pathTopoServiceExt.queryTaskIdByPeerToPeerIds(filterTaskId);


    }
}
