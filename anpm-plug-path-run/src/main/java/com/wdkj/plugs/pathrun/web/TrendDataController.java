package com.wdkj.plugs.pathrun.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.GongHangIndexBo;
import com.wdkj.plugs.model.bo.GongHangLinkFigureBo;
import com.wdkj.plugs.model.bo.LogRouteEventObject;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.to.TraceRouteData;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.pathrun.service.ITrendDataService;
import com.wdkj.plugs.pathrun.service.ITrendPortDataService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.trend.TrendUtils;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;

import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_2;

/**
 * Description:
 * Created by liupan ON 2021/4/1
 */
@RestController
@RequestMapping("/trendData")
public class TrendDataController extends MController {

    private static Logger log = LoggerFactory.getLogger(TrendDataController.class);

    private DateTimeFormatter pattern = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private DateTimeFormatter dfHour = DateTimeFormatter.ofPattern("yyyy-MM-dd 00:00:00");

    private Map<String, String> portMap;//端口集合
    private Map<String, String> devNameMap = new HashMap<>(12);//设备名集合
    private int queryDay;

    @Autowired
    private ITrendDataService trendService;
    @Autowired
    private ITrendPortDataService trendPortDataService;
    @Autowired
    private IOrgQueryService orgQueryService;

    @Autowired
    private InternationalizationControlService internationalizationControlService;


    @PostMapping("/getSpecialFlowTrend")

    public Result<?> getSpecialFlowTrend(@RequestBody TrendRequestQuery trendRequestQuery) {
        log.info("trend/getHealthyDataTrend param is：" + JSONObject.toJSONString(trendRequestQuery));
        try {
            int queryLevel = -1;
            Integer levelParam = trendRequestQuery.getLevel();
            if (Objects.isNull(levelParam)) {
                //level 4 秒， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
                TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), TrendUtils.DATA_TREND_TYPE, trendRequestQuery.isHigh());
                queryLevel = level.ordinal();
                trendRequestQuery.setLevel(level.ordinal());
            }
            VTrendEntity<?> trendEntity = null;
            if (Objects.isNull(trendRequestQuery.getQueryObjectType())) {
                trendRequestQuery.setQueryObjectType(AlarmQueryObjectType.SPECIAL.getCode());
            }
            long start = System.currentTimeMillis();
            if (AlarmQueryObjectType.PORT.getCode().equals(trendRequestQuery.getQueryObjectType())) {
                // 查询端口的流量数据
                trendEntity = trendPortDataService.getFlowTrend(trendRequestQuery);
            } else {
                // 查询专线的流量数据
                trendEntity = trendService.getSpecialFlowTrend(trendRequestQuery);
            }
            log.info("时间：{}", System.currentTimeMillis() - start);
            trendEntity.setLevel(queryLevel == -1 ? trendRequestQuery.getLevel() : queryLevel);
            //设置节点名称、端口
            start = System.currentTimeMillis();
            setSnmpInfo(trendEntity, trendRequestQuery.getPreNodeIp(), trendRequestQuery.getNodeIp());
            log.info("时间：{}", System.currentTimeMillis() - start);
            return new Result<>(MessageEnum.SUCCESS, trendEntity);
        } catch (Exception e) {
            log.error("getHealthyDataTrend is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDelayAndLostTrend")

    public Result<?> getDelayAndLostTrend(HttpServletRequest request, @RequestBody TrendRequestQuery trendRequestQuery) {
        log.info("trend/getDelayAndLostTrend param is：" + JSONObject.toJSONString(trendRequestQuery));
        try {
            //validate common parameters
            Result<?> result = validateCommonParams(trendRequestQuery);
            if (result.getCode() == MessageEnum.FAIL.code()) {
                return result;
            }
            if (trendRequestQuery.getQueryType() != TrendRequestQuery.QUERY_LINK && trendRequestQuery.getQueryType() != TrendRequestQuery.QUERY_NODES) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_CLASS_ERROR.lable());
            }
            //get level by duration
            int queryLevel = -1;
            Integer levelParam = trendRequestQuery.getLevel();
            if (levelParam == null) {
                // level 4 秒， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
                TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), TrendUtils.DELAYLOSE_TREND_TYPE, trendRequestQuery.isHigh());
                trendRequestQuery.setLevel(level.ordinal());
                queryLevel = level.ordinal();
            }
            String endTime = trendRequestQuery.getEndTime();
            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
            if (localDateTime.format(dfHour).equals(endTime)) {
                LocalDateTime ld = localDateTime.plusSeconds(1);
                trendRequestQuery.setEndTime(ld.format(pattern));
            }
            VTrendEntity<?> trendEntity = trendService.getDelayAndLostTrend(trendRequestQuery);
            trendEntity.setLevel(queryLevel == -1 ? trendRequestQuery.getLevel() : queryLevel);
            //设置节点名称、端口
            setSnmpInfo(trendEntity, trendRequestQuery.getPreNodeIp(), trendRequestQuery.getNodeIp());

            return new Result<>(MessageEnum.SUCCESS, trendEntity);
        } catch (Exception e) {
            log.error("getDelayAndLostTrend is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    private Result<?> validateCommonParams(TrendRequestQuery trendRequestQuery) {
        if (StringUtils.isEmpty(trendRequestQuery.getNodeIp())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_NODE_IP_ERROR.lable());
        }
        if (StringUtils.isEmpty(trendRequestQuery.getPreNodeIp())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_BF_NODE_IP_ERROR.lable());
        }
        if (StringUtils.isEmpty(trendRequestQuery.getLinkId())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_LINK_ID_ERROR.lable());
        }
        if (StringUtils.isEmpty(trendRequestQuery.getStartTime()) || StringUtils.isEmpty(trendRequestQuery.getEndTime())) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_SEARCH_TIME_ERROR.lable());
        }
//        if(trendRequestQuery.getSnmp() == null){
//        	return new Result<>(MessageEnum.FAIL, MessageEnum.PARAM_SNMP_ERROR.lable());
//        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    //设置节点名称端口信息
    private void setSnmpInfo(VTrendEntity<?> trendEntity, String srcIp, String destIp) {
        long start = System.currentTimeMillis();
        // 这里用缩写的IP去查询
        srcIp = IpVerify.getShortIPv6(srcIp);
        destIp = IpVerify.getShortIPv6(destIp);
        initDeviceInfoMap();
        Map<String, String> nodeNameMap = trendService.getNodesNameMap(srcIp, destIp);
        if (nodeNameMap == null) {
            nodeNameMap = new HashMap<>(12);
        }
        if (devNameMap.containsKey(srcIp)) {
            trendEntity.setPreName(devNameMap.get(srcIp));
            trendEntity.setPrePort(portMap.get(srcIp));
        } else {
            if (nodeNameMap.containsKey(srcIp)) {
                trendEntity.setPreName(nodeNameMap.get(srcIp));
            }
        }
        if (devNameMap.containsKey(destIp)) {
            trendEntity.setName(devNameMap.get(destIp));
            trendEntity.setPort(portMap.get(destIp));
        } else {
            if (nodeNameMap.containsKey(destIp)) {
                trendEntity.setName(nodeNameMap.get(destIp));
            }
        }
    }

    //初始化设备名，端口集合
    private synchronized void initDeviceInfoMap() {
        //get node name
        int day = Calendar.getInstance().get(Calendar.DAY_OF_MONTH);
        if (queryDay != day) {
            synchronized (this) {
                queryDay = day;
                List<Map<String, String>> snmpInfoList = trendService.getIpNamePort();
                devNameMap = new HashMap<>(12);
                portMap = new HashMap<>(12);
                snmpInfoList.forEach(info -> {
                    String ip = info.get("ip");
                    devNameMap.put(ip, info.get("devName"));
                    portMap.put(ip, info.get("devPort"));
                });
            }
        }
    }

    /**
     * 点击指标获得ping数据
     *
     * @param
     * @return
     */
    @PostMapping("/selectGongHangIndexPing")
    public Result<GongHangIndexDataVo> selectGongHangIndexPing(@RequestParam(value = "sysLinkId", required = false) Integer sysLinkId,
                                                               @RequestParam(value = "destIp", required = false, defaultValue = "") String destIp,
                                                               @RequestParam(value = "sourceIp", required = false, defaultValue = "") String sourceIp,
                                                               @RequestParam(value = "configType", required = false, defaultValue = "5") Integer configType,
                                                               HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        if (Objects.isNull(sysLinkId)) {
            sysLinkId = BaseConstant.FIGURE_INVALID;
        }
        return getSelectGongHangIndexPingData(sysLinkId, destIp, sourceIp, configType, orgIds);

    }

    @PostMapping("/selectGongHangIndexPingNoLogin")

    public Result<GongHangIndexDataVo> selectGongHangIndexPingNoLogin(@RequestParam(value = "sysLinkId", required = false) Integer sysLinkId,
                                                                      @RequestParam(value = "destIp", required = false, defaultValue = "") String destIp,
                                                                      @RequestParam(value = "sourceIp", required = false, defaultValue = "") String sourceIp,
                                                                      @RequestParam(value = "configType", required = false, defaultValue = "5") Integer configType,
                                                                      HttpServletRequest request) {

        List<Integer> orgIds = new ArrayList<>();
        return getSelectGongHangIndexPingData(sysLinkId, destIp, sourceIp, configType, orgIds);

    }

    private Result<GongHangIndexDataVo> getSelectGongHangIndexPingData(@RequestParam(value = "sysLinkId", required = false) Integer sysLinkId,
                                                                       @RequestParam(value = "destIp", required = false, defaultValue = "") String destIp,
                                                                       @RequestParam(value = "sourceIp", required = false, defaultValue = "") String sourceIp,
                                                                       @RequestParam(value = "configType", required = false, defaultValue = "5") Integer configType,
                                                                       List<Integer> orgIds) {
        // 这里做个兼容
        // 有些第三方接口调用，可能不传 sysLinkId，
        if (Objects.isNull(sysLinkId) && StringUtils.isAllBlank(destIp, sourceIp)) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        Link link = null;
        //根据链路ID获得相应的链路
        if (Objects.nonNull(sysLinkId)) {
            link = trendService.getLinkById(sysLinkId);
        } else {
            // 可能只传，destIp ，sourceIp
            if (Objects.isNull(configType)) {
                configType = ConfigTypeEnum.ICMP_TRACE.code();
            }
            link = trendService.getLinkByTaskDestIp(IpVerify.getShortIPv6(destIp), IpVerify.getShortIPv6(sourceIp), configType);
            if (link == null) {
                Result result = new Result();
                result.setData(null);
                SysGether gether = trendService.getGetherBySourceIp(IpVerify.getShortIPv6(sourceIp));
                if (gether == null) {
                    result.setMsg("采集器不存在");
                    result.setCode(MessageEnum.GATHER_IS_NULL.code());
                } else {
                    SysDialConfig config = trendService.getTaskByDestIp(IpVerify.getShortIPv6(sourceIp), IpVerify.getShortIPv6(destIp), configType);
                    if (Objects.isNull(config)) {
                        result.setMsg("拨测任务不存在");
                        result.setCode(MessageEnum.IS_NOT_EXIST.code());
                    } else {
                        result.setMsg("正在建立任务并分析数据");
                        result.setCode(MessageEnum.NO_TASK_ERROR.code());
                    }
                }
                return result;
            }
        }
        if (link == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        if (Objects.isNull(sysLinkId)) {
            sysLinkId = link.getId();
        }
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>(12);
        if (link.getUntrustNodes() != null) {
            String[] nodes = link.getUntrustNodes().split(",");
            for (String nodeIp : nodes) {
                untrustNodes.put(nodeIp, true);
            }
        }
        DecimalFormat df = new DecimalFormat("0.00");
        String[] routePaths = {};
        if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
            routePaths = link.getRoutePathLayer().split(",");
        }
        GongHangIndexBo queryParam = new GongHangIndexBo();
        //获得指标链路图数据
        List<GongHangLinkFigureBo> listl = new LinkedList<>();


        String routePathLayer = link.getRoutePathLayer();
        String linkDestIp = link.getDestIp();
        Integer dataSource = link.getDataSource();
        Integer bizDataId = link.getBizDataId();

        Integer finalSysLinkId = sysLinkId;
        String[] finalRoutePaths = routePaths;

        //查询所有事件数据
        CompletableFuture<LogRouteEventObject> logBrokenEventFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            LogRouteEventObject logRouteEventObject = new LogRouteEventObject();
            List<LogBrokenEvent> all = trendService.getEventByLinkId(finalSysLinkId);
            log.info("查询方法 getEventByLinkId 时间：{}", System.currentTimeMillis() - start);
            if (!CollectionUtils.isEmpty(all)) {
                Map<Integer, List<LogBrokenEvent>> eventMap = all.stream().collect(Collectors.groupingBy(LogBrokenEvent::getType));
                // 中断
                LogBrokenEvent logBrokenEvent = getEventLogByIdDesc(eventMap.getOrDefault(BaseConstant.FIGURE_1, Lists.newArrayList()));
                // 2时延:
                Integer degLogTracertId = 0;
                LogBrokenEvent deg = getEventLogByIdDesc(eventMap.getOrDefault(FIGURE_2, Lists.newArrayList()));
                if (deg != null) {
                    logRouteEventObject.setDegrIp(deg.getIp());
                    Integer logTracertId = deg.getLogTracertId();
                }
                // 3:丢包
                Integer loseLogTracertId = 0;
                LogBrokenEvent lose = getEventLogByIdDesc(eventMap.getOrDefault(BaseConstant.FIGURE_3, Lists.newArrayList()));
                if (lose != null) {
                    logRouteEventObject.setLoseIp(lose.getIp());
                    loseLogTracertId = lose.getLogTracertId();
                }

                logRouteEventObject.setLogBrokenEvent(logBrokenEvent);
                Integer logTracertId = Math.max(loseLogTracertId, degLogTracertId);
                if (logTracertId > 0) {
                    LogEventRoute eventRoute = trendService.getRouteEventLog(logTracertId);
                    logRouteEventObject.setDegOrloseLogEventRoute(eventRoute);
                }
            }
            return logRouteEventObject;
        });
        //查询LogEventRoute
//        CompletableFuture<LogEventRoute> logEventRouteFuture = CompletableFuture.supplyAsync(() -> {
//            long start = System.currentTimeMillis();
//            LogEventRoute logEventRoute = trendService.getLogEventRouteByEngineRouteId(finalSysLinkId);
//            log.info("查询方法 getLogEventRouteByEngineRouteId 时间：{}", System.currentTimeMillis() - start);
//            return logEventRoute;
//        });

        //处理是否是专线和专线运营商名称
        CompletableFuture<SpecialDataMatchConfig> specialDataMatchConfigFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndOperatorNameMap(orgIds);
            log.info("查询方法 handleSpecialDataZIpAndOperatorNameMap 时间：{}", System.currentTimeMillis() - start);
            return specialDataMatchConfig;
        });

        // 查询节点名称
        CompletableFuture<Map<String, String>> nodeIpDeviceNameFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
            if (StringUtils.isNotBlank(routePathLayer)) {
                List<String> ipList = Lists.newArrayList(finalRoutePaths);
                if (CollectionUtils.isEmpty(nodeIpDeviceNameCacheMap)) {
                    List<NodeIpDeviceName> nodeIpDeviceNames = trendService.getDeviceName(finalSysLinkId, ipList, orgIds);
                    if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
                        for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
                            nodeIpDeviceNameCacheMap.putIfAbsent(nodeIpDeviceName.getIp().toUpperCase(), nodeIpDeviceName.getDeviceName());
                        }
                    }
                }
            }
            log.info("查询方法 getDeviceName 时间：{}", System.currentTimeMillis() - start);
            return nodeIpDeviceNameCacheMap;
        });

        // 查询虚拟节点信息
        CompletableFuture<NodeIpDeviceName> virtualNodeFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            NodeIpDeviceName lastNodeIpDeviceName = null;
            if (StringUtils.isNotBlank(routePathLayer)) {
                // 最后一条的IP地址
                // 不能取 routePaths 里面的数据 ， 有可能没有到目标。现在直接取 目标节点
                // 最后一条的数据(查询虚拟节点信息)
                lastNodeIpDeviceName = trendService.getVirtualNode(finalSysLinkId, linkDestIp, orgIds);
            }
            log.info("查询方法 getVirtualNode 时间：{}", System.currentTimeMillis() - start);
            return lastNodeIpDeviceName;
        });

        // 处理设备类型
        CompletableFuture<Map<String, Integer>> deviceTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<String, Integer> deviceTypeMap = new LinkedHashMap<>();
            if (StringUtils.isNotBlank(routePathLayer)) {
                List<String> ipList = Lists.newArrayList(finalRoutePaths);
                deviceTypeMap = handleDeviceTypeMap(orgIds, ipList, linkDestIp);
            }
            log.info("查询方法 getVirtualNode 时间：{}", System.currentTimeMillis() - start);
            return deviceTypeMap;
        });


        // 查询二层设备
        CompletableFuture<Map<String, Integer>> linkDeviceTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<String, Integer> linkDeviceTypeMap = new LinkedHashMap<>();
            if (StringUtils.isNotBlank(routePathLayer)) {
                linkDeviceTypeMap = handleLinkDeviceTypeMap(finalSysLinkId);
            }
            log.info("查询方法 handleLinkDeviceTypeMap 时间：{}", System.currentTimeMillis() - start);
            return linkDeviceTypeMap;
        });

        // 查询时延
        CompletableFuture<Map<String, VData>> VDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<String, VData> routeMap = new LinkedHashMap<>();
            if (StringUtils.isNotBlank(routePathLayer)) {
                //查询条件获取
                String tableName = DynamicTableContext.genTraceDataTableName(bizDataId, finalSysLinkId, dataSource);
                queryParam.setLink_id(finalSysLinkId);
                queryParam.setTable(tableName);
//                        queryParam.setCur_ip(routePaths[i]);
                List<VData> vDatas = trendService.selectIndexLinkByLinkId(queryParam);
                if (!CollectionUtils.isEmpty(vDatas)) {
                    vDatas.forEach(vData -> {
                        routeMap.put(vData.getLink_id() + "_" + vData.getCur_ip(), vData);
                    });
                }
            }
            log.info("查询方法 selectIndexLinkByLinkId 时间：{}", System.currentTimeMillis() - start);
            return routeMap;
        });
        LogRouteEventObject routeEventObject = null;
        SpecialDataMatchConfig specialDataMatchConfig = null;
        Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
        // 最后一条的数据
        NodeIpDeviceName lastNodeIpDeviceName = null;
        // 处理设备类型
        Map<String, Integer> deviceTypeMap = null;
        Map<String, VData> routeMap = new LinkedHashMap<>();
        Map<String, Integer> linkDeviceTypeMap = new LinkedHashMap<>();

        // 等待查询完成
        CompletableFuture.allOf(logBrokenEventFuture, virtualNodeFuture, nodeIpDeviceNameFuture,
                specialDataMatchConfigFuture, deviceTypeMapFuture, VDataFuture, linkDeviceTypeMapFuture).join();
        try {
            routeEventObject = logBrokenEventFuture.get();
            specialDataMatchConfig = specialDataMatchConfigFuture.get();
            nodeIpDeviceNameCacheMap = nodeIpDeviceNameFuture.get();
            lastNodeIpDeviceName = virtualNodeFuture.get();
            deviceTypeMap = deviceTypeMapFuture.get();
            routeMap = VDataFuture.get();
            linkDeviceTypeMap = linkDeviceTypeMapFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            log.error("查询执行异常", e);
        }

        String degrIp = routeEventObject.getDegrIp();
        String loseIp = routeEventObject.getLoseIp();
        //查询劣化
        LogBrokenEvent degrEvent = trendService.getDegradationEvent(sysLinkId);
        //查询丢包
        LogBrokenEvent loseEvent = trendService.getLoseDeEvent(sysLinkId);
        String preDegrIp = "";
        String preLoseIp = "";
        if (degrEvent != null) {
            preDegrIp = degrEvent.getPreFurthestIp();
        }
        if (loseEvent != null) {
            preLoseIp = loseEvent.getPreFurthestIp();
        }
        LogBrokenEvent logBrokenEvent = routeEventObject.getLogBrokenEvent();
        LogEventRoute logEventRoute = routeEventObject.getDegOrloseLogEventRoute();

        Map<String, TraceRouteData> traceRouteDataMap = new LinkedHashMap<>();
        if (null != logEventRoute) {
            JSONArray jsonArray = JSON.parseArray(logEventRoute.getTraceData());
            //转换jsonArray
            List<TraceRouteData> traceList = jsonArray.stream().map(it -> JSONObject.toJavaObject((JSONObject) it, TraceRouteData.class)).collect(Collectors.toList());
            TraceRouteData traceRouteData = null;
            for (int i = 0, size = traceList.size(); i < size; i++) {
                traceRouteData = traceList.get(i);
                String ip = traceRouteData.getIp();
                if (ip.equals(loseIp) || ip.equals(degrIp)) {
                    traceRouteDataMap.put(ip + "_" + i, traceRouteData);
                }
//                if (traceRouteData.getType() == 4) {
//                    traceRouteDataMap.put(ip + "_" + i, traceRouteData);
//                } else if (traceRouteData.getType() == 5) {
//                    traceRouteDataMap.put(ip + "_" + i, traceRouteData);
//                }
            }
        }
        //故障是否已标记
        boolean errorIpFlag = false;
        Boolean isBroken = false;
        boolean isLastIpError = false;
        if (link.getRoutePathLayer() != null && !"".equals(link.getRoutePathLayer())) {

//            List<String> ipList = Lists.newArrayList(routePaths);
//            if (CollectionUtils.isEmpty(nodeIpDeviceNameCacheMap)) {
//                List<NodeIpDeviceName> nodeIpDeviceNames = trendService.getDeviceName(sysLinkId, ipList, orgIds);
//                if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
//                    for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
//                        nodeIpDeviceNameCacheMap.putIfAbsent(nodeIpDeviceName.getIp().toUpperCase(), nodeIpDeviceName.getDeviceName());
//                    }
//                }
//            }
//            // 最后一条的IP地址
//            // 不能取 routePaths 里面的数据 ， 有可能没有到目标。现在直接取 目标节点
//            String lastRoutePath = link.getDestIp();
//            //lastRoutePath = routePaths[routePaths.length - 1];
//            // 最后一条的数据(查询虚拟节点信息)
//            lastNodeIpDeviceName = trendService.getVirtualNode(sysLinkId, lastRoutePath, orgIds);
            //处理设备类型
//            Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(orgIds, ipList, link.getDestIp());

//            Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(sysLinkId);

            //查询TraceRouteData表解析数据

            /*Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(sysLinkId);*/
            // 前一个节点
            String preNodeIp = "";
            for (int i = 0, routePathIndex = routePaths.length; i < routePathIndex; i++) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                if (i > 0) {
                    preNodeIp = getPreNodeIp(routePaths, i);
//                    routePaths[i - 1];
                } else if (i == 0) {
                    // 第一条为探针（核心一般不写入route_path 里面）
                    preNodeIp = link.getSourceIp();
                }
                if ("*".equals(routePaths[i])) {
                    gongHangLinkFigureBo.setIP1("*");
                    gongHangLinkFigureBo.setIsBuquan(0);
                    gongHangLinkFigureBo.setIsBroken(0);
                    gongHangLinkFigureBo.setIsSpecial(0);
                } else {

                    gongHangLinkFigureBo.setIP1(routePaths[i]);

                    //判断是否是专线
                    /*gongHangLinkFigureBo.setIsSpecial(specialDataIpList.contains(routePaths[i]) ? 1 : 0);*/
                    // 是否是专线 0：否、1：是
                    SpecialDataMatchVo dataMatchVo =
                            specialDataMatchConfig.getDedicatedLineIdentification(i == 0 ? "" : routePaths[i - 1], routePaths[i]);
                    gongHangLinkFigureBo.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                    gongHangLinkFigureBo.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                    gongHangLinkFigureBo.setSpecialId(dataMatchVo.toSpecialId());

                    // 获取IP对应设备名称
                    gongHangLinkFigureBo.setDeviceName(nodeIpDeviceNameCacheMap.getOrDefault(routePaths[i].toUpperCase(), ""));
                    //查询条件获取

                    VData data = routeMap.get(sysLinkId + "_" + routePaths[i]);
//                    String tableName = DynamicTableContext.genTraceDataTableName(link.getBizDataId(), sysLinkId, link.getDataSource());
//                    queryParam.setLink_id(sysLinkId);
//                    queryParam.setTable(tableName);
//                    queryParam.setCur_ip(routePaths[i]);
//                    VData data = trendService.selectIndexLink(queryParam);
                    if (data != null) {
                        //判断是否中断，补全
                        if (data.getDelay() != null) {
                            gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
                        }
                        gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
                    }
                }
                if (i > 0) {
                    if (null != linkDeviceTypeMap && null != linkDeviceTypeMap.get(routePaths[i] + "_" + routePaths[i - 1])) {
                        gongHangLinkFigureBo.setDeviceType(linkDeviceTypeMap.get(routePaths[i] + "_" + routePaths[i - 1]));
                        if (null != gongHangLinkFigureBo.getDeviceType()) {
                            gongHangLinkFigureBo.setTwoDeviceType(gongHangLinkFigureBo.getDeviceType());
                        }
                    }
                }
                // 设置虚线
                if (i == (routePathIndex - 1)) {
                    gongHangLinkFigureBo.setDestType(link.getReachead());
                }
                gongHangLinkFigureBo.setIsBroken(0);
                gongHangLinkFigureBo.setIsBuquan(0);
                if (StringUtils.isNotBlank(degrIp) && (degrIp.equals(gongHangLinkFigureBo.getIP1()) && StringUtils.equals(preNodeIp, preDegrIp))) {
                    /*gongHangLinkFigureBo.setIsBroken(2);*/
                    if (null != traceRouteDataMap.get(gongHangLinkFigureBo.getIP1() + "_" + i)) {
                        gongHangLinkFigureBo.setIsBroken(2);
                    }
                }
                if (StringUtils.isNotBlank(loseIp) && (loseIp.equals(gongHangLinkFigureBo.getIP1()) && StringUtils.equals(preNodeIp, preLoseIp))) {
                    /*gongHangLinkFigureBo.setIsBroken(2);*/
                    if (null != traceRouteDataMap.get(gongHangLinkFigureBo.getIP1() + "_" + i)) {
                        gongHangLinkFigureBo.setIsBroken(2);
                    }
                }
                //2022-06-28判断是否中断或最远可达
                if (logBrokenEvent != null && logBrokenEvent.getIp().equals(gongHangLinkFigureBo.getIP1()) && !errorIpFlag) {
                    /*errorIpFlag = true;*/
                    LogEventRoute eventRoute = trendService.getRouteEventLog(logBrokenEvent.getLogTracertId());
                    if (eventRoute != null) {
                        String traceDataText = eventRoute.getTraceData();
                        if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith("[") && traceDataText.endsWith("]")) {

                            JSONArray traceData = JSONArray.parseArray(traceDataText);
                            TraceRouteData traceRoute;
                            for (int index = 0, size = traceData.size(); index < size; index++) {
//                            TraceRouteData traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(i), TraceRouteData.class);
                                traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), TraceRouteData.class);
                                if (null != traceRoute && traceRoute.getIp().equals(gongHangLinkFigureBo.getIP1())) {
                                    switch (traceRoute.getType()) {
                                        case 3:
                                            if (i > 0) {
                                                TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(i - 1), TraceRouteData.class);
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
                                            errorIpFlag = true;
                                            break;
                                        case 7:
                                            //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
                                            gongHangLinkFigureBo.setIsBroken(7);
                                            isBroken = true;
                                            errorIpFlag = true;
                                            break;
                                        case 8:
                                            // 中断 '*' 的标志
                                            gongHangLinkFigureBo.setIsBroken(4);
                                            isBroken = true;
                                            errorIpFlag = true;
                                            break;
                                        case 9:
                                            // 劣化的 '*' 的标志
                                            gongHangLinkFigureBo.setIsBroken(2);
                                            isBroken = true;
                                            errorIpFlag = true;
                                            break;
                                        case 10:
                                            // 中断是最后一个节点
                                            gongHangLinkFigureBo.setIsBroken(0);
                                            isLastIpError = true;
                                            errorIpFlag = true;
                                            break;
                                        default:
                                            break;
                                    }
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

            // 换成 IPv6
            String shortDestIp = IpVerify.getShortIPv6(destIp);
            String shortRoutePathLastIp = "";
            if (routePaths.length > 0) {
                shortRoutePathLastIp = IpVerify.getShortIPv6(routePaths[routePaths.length - 1]);
            }

            if (routePaths.length == 0 || !shortDestIp.equals(shortRoutePathLastIp)) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                // 获取IP对应设备名称
                String deviceName = trendService.getDeviceName(sysLinkId, shortDestIp, orgIds);
                gongHangLinkFigureBo.setDeviceName(deviceName);
                /*gongHangLinkFigureBo.setIP1(destIp);*/
                gongHangLinkFigureBo.setIP1(link.getShowDestIp());
                gongHangLinkFigureBo.setDestType(link.getReachead());
                if (1 != link.getReachead()) {
                    // 这里必须要判断 logBrokenEvent 变量，有可能没得活跃的事件，因此要加个非空的判断
                    if (logBrokenEvent != null && !isBroken) {
                        if (StringUtils.isBlank(link.getRoutePathLayer())) {
                            // RoutePathLayer 等于空，说明是 一开始不通的。这里只判断 源Ip 是否一致就行了
                            // 判断数据的探针是否是一致，防止 路径的是 ipv4，事件的ip是 ipv6
                            if (StringUtils.equals(link.getSourceIp(), logBrokenEvent.getPreFurthestIp())) {
                                gongHangLinkFigureBo.setIsBroken(7);
                            } else {
                                gongHangLinkFigureBo.setIsBroken(0);
                            }
                        } else {
                            gongHangLinkFigureBo.setIsBroken(7);
                        }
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
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(destIp) == null ? false : true);
                // 设置专线标识
                SpecialDataMatchVo dataMatchVo =
                        specialDataMatchConfig.getDedicatedLineIdentification(shortRoutePathLastIp, shortDestIp);
                gongHangLinkFigureBo.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                gongHangLinkFigureBo.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                gongHangLinkFigureBo.setSpecialId(dataMatchVo.toSpecialId());

                listl.add(gongHangLinkFigureBo);
            }
        } else {
            // 处理特殊情况
            if ((logBrokenEvent != null && !isBroken) && isLastIpError) {
                String shortDestIp = IpVerify.getShortIPv6(destIp);
                GongHangLinkFigureBo gongHangLinkFigureBo = listl.get(listl.size() - 1);
                if (StringUtils.equals(shortDestIp, IpVerify.getShortIPv6(gongHangLinkFigureBo.getIP1()))) {
                    gongHangLinkFigureBo.setIsBroken(1);
                }
            }
        }
        // lastNodeIpDeviceNames
        // 拼接上虚拟ip
        if (lastNodeIpDeviceName != null) {
            // 拼接上虚拟i
            GongHangLinkFigureBo destIpGongHangLinkFigureBo1 = listl.get(listl.size() - 1);
            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
            if (Objects.nonNull(destIpGongHangLinkFigureBo1)) {
                // 复制最后一个节点的数据
                BeanUtils.copyProperties(destIpGongHangLinkFigureBo1, gongHangLinkFigureBo);
                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                if (Objects.nonNull(destIpGongHangLinkFigureBo1.getIsBroken()) && destIpGongHangLinkFigureBo1.getIsBroken() == 1) {
                    destIpGongHangLinkFigureBo1.setIsBroken(3);
                    gongHangLinkFigureBo.setIsBroken(3);
                }
            }

            gongHangLinkFigureBo.setDeviceName(StringUtils.defaultIfBlank(lastNodeIpDeviceName.getDeviceName(), ""));
            gongHangLinkFigureBo.setVirtualNode(StatusEnum.STATUS1.code());
            // 重置IP为 *
            gongHangLinkFigureBo.setIP1("*");
            gongHangLinkFigureBo.setIsSpecial(0);
            listl.add(listl.size() - 1, gongHangLinkFigureBo);
        }

        GongHangIndexDataVo gongHangIndexDataVo = new GongHangIndexDataVo();
        if (!CollectionUtils.isEmpty(listl)) {

            listl.get(listl.size() - 1).setIP1(link.getShowDestIp());
            listl.get(listl.size() - 1).setDeviceType(link.getDeviceType());

            // 探针和第一个节点之间的专线匹配逻辑,判断下数据库长度，防止报错了。
            if (listl.size() >= FIGURE_2) {
                // 探针和第一个节点之间的专线匹配逻辑
                SpecialDataMatchVo dataMatchVo = specialDataMatchConfig.getDedicatedLineIdentification(IpVerify.getShortIPv6(listl.get(0).getIP1()), IpVerify.getShortIPv6(listl.get(1).getIP1()));
                listl.get(1).setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                listl.get(1).setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                listl.get(1).setSpecialId(dataMatchVo.toSpecialId());
            }
        }
        if (null != link) {
            if (null != link.getReachead() && !CollectionUtils.isEmpty(listl)) {
                listl.get(listl.size() - 1).setReachead(link.getReachead());
            }
        }
        gongHangIndexDataVo.setListl(listl);
        // 探针IP，真实路径上报的 ip , 不是采集器的IP
        gongHangIndexDataVo.setSourceIp(link.getShowSourceIp());
        return new Result<>(MessageEnum.SUCCESS, gongHangIndexDataVo);
    }

    private String getPreNodeIp(String[] routePaths, int curIndex) {
        String ip = "";
        for (int i = curIndex - 1; i >= 0; i--) {
            String routePath = routePaths[i];
            if (!"*".equals(routePath)) {
                ip = routePath;
                break;
            }
        }
        return ip;
    }



//    private Result<GongHangIndexDataVo> getSelectGongHangIndexPingData(@RequestParam(value = "sysLinkId", required = false) Integer sysLinkId,
//                                                                       @RequestParam(value = "destIp", required = false, defaultValue = "") String destIp,
//                                                                       @RequestParam(value = "sourceIp", required = false, defaultValue = "") String sourceIp,
//                                                                       @RequestParam(value = "configType", required = false, defaultValue = "5") Integer configType,
//                                                                       List<Integer> orgIds) {
//        // 这里做个兼容
//        // 有些第三方接口调用，可能不传 sysLinkId，
//        if (Objects.isNull(sysLinkId) && StringUtils.isAllBlank(destIp, sourceIp)) {
//            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
//        }
//        Link link = null;
//        //根据链路ID获得相应的链路
//        if (Objects.nonNull(sysLinkId)) {
//            link = trendService.getLinkById(sysLinkId);
//        } else {
//            // 可能只传，destIp ，sourceIp
//            if (Objects.isNull(configType)) {
//                configType = ConfigTypeEnum.ICMP_TRACE.code();
//            }
//            link = trendService.getLinkByTaskDestIp(IpVerify.getShortIPv6(destIp), IpVerify.getShortIPv6(sourceIp), configType);
//            if (link == null) {
//                Result result = new Result();
//                result.setData(null);
//                SysGether gether = trendService.getGetherBySourceIp(IpVerify.getShortIPv6(sourceIp));
//                if (gether == null) {
//                    result.setMsg("采集器不存在");
//                    result.setCode(MessageEnum.GATHER_IS_NULL.code());
//                } else {
//                    SysDialConfig config = trendService.getTaskByDestIp(IpVerify.getShortIPv6(sourceIp), IpVerify.getShortIPv6(destIp), configType);
//                    if (Objects.isNull(config)) {
//                        result.setMsg("拨测任务不存在");
//                        result.setCode(MessageEnum.IS_NOT_EXIST.code());
//                    } else {
//                        result.setMsg("正在建立任务并分析数据");
//                        result.setCode(MessageEnum.NO_TASK_ERROR.code());
//                    }
//                }
//                return result;
//            }
//        }
//        if (link == null) {
//            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
//        }
//        if (Objects.isNull(sysLinkId)) {
//            sysLinkId = link.getId();
//        }
//        //不可信节点
//        Map<String, Boolean> untrustNodes = new HashMap<>(12);
//        if (link.getUntrustNodes() != null) {
//            String[] nodes = link.getUntrustNodes().split(",");
//            for (String nodeIp : nodes) {
//                untrustNodes.put(nodeIp, true);
//            }
//        }
//        DecimalFormat df = new DecimalFormat("0.00");
//        String[] routePaths = {};
//        if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
//            routePaths = link.getRoutePathLayer().split(",");
//        }
//        GongHangIndexBo queryParam = new GongHangIndexBo();
//        //获得指标链路图数据
//        List<GongHangLinkFigureBo> listl = new LinkedList<>();
//        //判断是否中断
//        LogBrokenEvent logBrokenEvent = trendService.getBroken(sysLinkId);
//        //查询劣化
//        String degrIp = trendService.getDegradationIp(sysLinkId);
//        //查询丢包
//        String loseIp = trendService.getLoseDeEventIp(sysLinkId);
//
//        LogEventRoute logEventRoute = trendService.getLogEventRouteByEngineRouteId(sysLinkId);
//        Map<String, TraceRouteData> traceRouteDataMap = new HashMap<>();
//        if (null != logEventRoute) {
//            JSONArray jsonArray = JSON.parseArray(logEventRoute.getTraceData());
//            //转换jsonArray
//            List<TraceRouteData> traceList = jsonArray.stream().map(it -> JSONObject.toJavaObject((JSONObject) it, TraceRouteData.class)).collect(Collectors.toList());
//            TraceRouteData traceRouteData = null;
//            for (int i = 0, size = traceList.size(); i < size; i++) {
//                traceRouteData = traceList.get(i);
//                String ip = traceRouteData.getIp();
//                if (ip.equals(loseIp) || ip.equals(degrIp)) {
//                    traceRouteDataMap.put(ip + "_" + i, traceRouteData);
//                }
////                if (traceRouteData.getType() == 4) {
////                    traceRouteDataMap.put(ip + "_" + i, traceRouteData);
////                } else if (traceRouteData.getType() == 5) {
////                    traceRouteDataMap.put(ip + "_" + i, traceRouteData);
////                }
//            }
//        }
//        //故障是否已标记
//        boolean errorIpFlag = false;
//        // 最后一条的数据
//        NodeIpDeviceName lastNodeIpDeviceName = null;
//        //处理是否是专线和专线运营商名称
//        SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndOperatorNameMap(orgIds);
//        Boolean isBroken = false;
//        boolean isLastIpError = false;
//        if (link.getRoutePathLayer() != null && !"".equals(link.getRoutePathLayer())) {
//
//            Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
//            List<String> ipList = Lists.newArrayList(routePaths);
//            if (CollectionUtils.isEmpty(nodeIpDeviceNameCacheMap)) {
//                List<NodeIpDeviceName> nodeIpDeviceNames = trendService.getDeviceName(sysLinkId, ipList, orgIds);
//                if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
//                    for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
//                        nodeIpDeviceNameCacheMap.putIfAbsent(nodeIpDeviceName.getIp().toUpperCase(), nodeIpDeviceName.getDeviceName());
//                    }
//                }
//            }
//            // 最后一条的IP地址
//            // 不能取 routePaths 里面的数据 ， 有可能没有到目标。现在直接取 目标节点
//            String lastRoutePath = link.getDestIp();
//            //lastRoutePath = routePaths[routePaths.length - 1];
//            // 最后一条的数据(查询虚拟节点信息)
//            lastNodeIpDeviceName = trendService.getVirtualNode(sysLinkId, lastRoutePath, orgIds);
//            //处理设备类型
//            Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(orgIds,ipList,link.getDestIp());
//            //查询TraceRouteData表解析数据
//
//            Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(sysLinkId);
//            for (int i = 0, routePathIndex = routePaths.length; i < routePathIndex; i++) {
//                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
//                if ("*".equals(routePaths[i])) {
//                    gongHangLinkFigureBo.setIP1("*");
//                    gongHangLinkFigureBo.setIsBuquan(0);
//                    gongHangLinkFigureBo.setIsBroken(0);
//                    gongHangLinkFigureBo.setIsSpecial(0);
//                } else {
//
//                    gongHangLinkFigureBo.setIP1(routePaths[i]);
//
//                    //判断是否是专线
//                    /*gongHangLinkFigureBo.setIsSpecial(specialDataIpList.contains(routePaths[i]) ? 1 : 0);*/
//                    // 是否是专线 0：否、1：是
//                    SpecialDataMatchVo dataMatchVo =
//                            specialDataMatchConfig.getDedicatedLineIdentification(i == 0 ? "" : routePaths[i - 1], routePaths[i]);
//                    gongHangLinkFigureBo.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
//                    gongHangLinkFigureBo.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
//                    gongHangLinkFigureBo.setSpecialId(dataMatchVo.toSpecialId());
//
//                    // 获取IP对应设备名称
//                    gongHangLinkFigureBo.setDeviceName(nodeIpDeviceNameCacheMap.getOrDefault(routePaths[i].toUpperCase(), ""));
//                    //查询条件获取
//                    String tableName = DynamicTableContext.genTraceDataTableName(link.getBizDataId(), sysLinkId, link.getDataSource());
//                    queryParam.setLink_id(sysLinkId);
//                    queryParam.setTable(tableName);
//                    queryParam.setCur_ip(routePaths[i]);
//                    VData data = trendService.selectIndexLink(queryParam);
//                    if (data != null) {
//                        //判断是否中断，补全
//                        if (data.getDelay() != null) {
//                            gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
//                        }
//                        gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
//                    }
//                }
//                if (i > 0) {
//                    if (null != linkDeviceTypeMap && null != linkDeviceTypeMap.get(routePaths[i] + "_" + routePaths[i - 1])) {
//                        gongHangLinkFigureBo.setDeviceType(linkDeviceTypeMap.get(routePaths[i] + "_" + routePaths[i - 1]));
//                        if (null != gongHangLinkFigureBo.getDeviceType()) {
//                            gongHangLinkFigureBo.setTwoDeviceType(gongHangLinkFigureBo.getDeviceType());
//                        }
//                    }
//                }
//                // 设置虚线
//                if (i == (routePathIndex - 1)) {
//                    gongHangLinkFigureBo.setDestType(link.getReachead());
//                }
//                gongHangLinkFigureBo.setIsBroken(0);
//                gongHangLinkFigureBo.setIsBuquan(0);
//                if (StringUtils.isNotBlank(degrIp) && degrIp.equals(gongHangLinkFigureBo.getIP1())) {
//                    /*gongHangLinkFigureBo.setIsBroken(2);*/
//                    if (null != traceRouteDataMap.get(gongHangLinkFigureBo.getIP1() + "_" + i)) {
//                        gongHangLinkFigureBo.setIsBroken(2);
//                    }
//                }
//                if (StringUtils.isNotBlank(loseIp) && loseIp.equals(gongHangLinkFigureBo.getIP1())) {
//                    /*gongHangLinkFigureBo.setIsBroken(2);*/
//                    if (null != traceRouteDataMap.get(gongHangLinkFigureBo.getIP1() + "_" + i)) {
//                        gongHangLinkFigureBo.setIsBroken(2);
//                    }
//                }
//                //2022-06-28判断是否中断或最远可达
//                if (logBrokenEvent != null && logBrokenEvent.getIp().equals(gongHangLinkFigureBo.getIP1()) && !errorIpFlag) {
//                    /*errorIpFlag = true;*/
//                    LogEventRoute eventRoute = trendService.getRouteEventLog(logBrokenEvent.getLogTracertId());
//                    if (eventRoute != null) {
//                        String traceDataText = eventRoute.getTraceData();
//                        if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith("[") && traceDataText.endsWith("]")) {
//                            JSONArray traceData = JSONArray.parseArray(traceDataText);
//                            TraceRouteData traceRoute;
//                            for (int index = 0, size = traceData.size(); index < size; index++) {
////                            TraceRouteData traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(i), TraceRouteData.class);
//                                traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), TraceRouteData.class);
//                                if(null != traceRoute && traceRoute.getIp().equals(gongHangLinkFigureBo.getIP1())){
//                                    switch (traceRoute.getType()) {
//                                        case 3:
//                                            if (i > 0) {
//                                                TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(i - 1), TraceRouteData.class);
//                                                if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
//                                                    gongHangLinkFigureBo.setIsBroken(3);
//                                                    isBroken = true;
//                                                } else {
//                                                    //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
//                                                    gongHangLinkFigureBo.setIsBroken(1);
//                                                    isBroken = true;
//                                                }
//                                            } else {
//                                                gongHangLinkFigureBo.setIsBroken(1);
//                                                isBroken = true;
//                                            }
//                                            errorIpFlag = true;
//                                            break;
//                                        case 7:
//                                            //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
//                                            gongHangLinkFigureBo.setIsBroken(7);
//                                            isBroken = true;
//                                            errorIpFlag = true;
//                                            break;
//                                        case 8:
//                                            // 中断 '*' 的标志
//                                            gongHangLinkFigureBo.setIsBroken(4);
//                                            isBroken = true;
//                                            errorIpFlag = true;
//                                            break;
//                                        case 9:
//                                            // 劣化的 '*' 的标志
//                                            gongHangLinkFigureBo.setIsBroken(2);
//                                            isBroken = true;
//                                            errorIpFlag = true;
//                                            break;
//                                        case 10:
//                                            // 中断是最后一个节点
//                                            gongHangLinkFigureBo.setIsBroken(0);
//                                            isLastIpError = true;
//                                            errorIpFlag = true;
//                                            break;
//                                        default:
//                                            break;
//                                    }
//                                }
//                            }
//                        }
//                    }
//                }
//                gongHangLinkFigureBo.setSuspect(untrustNodes.get(routePaths[i]) == null ? false : true);
//                if (null == gongHangLinkFigureBo.getDeviceType()) {
//                    if (null != deviceTypeMap.get(gongHangLinkFigureBo.getIP1())) {
//                        gongHangLinkFigureBo.setDeviceType(deviceTypeMap.get(gongHangLinkFigureBo.getIP1()));
//                    }
//                }
//                listl.add(gongHangLinkFigureBo);
//            }
//        }
//
//        if (1 != link.getReachead()) {
//
//            // 换成 IPv6
//            String shortDestIp = IpVerify.getShortIPv6(destIp);
//            String shortRoutePathLastIp = "";
//            if (routePaths.length > 0) {
//                shortRoutePathLastIp = IpVerify.getShortIPv6(routePaths[routePaths.length - 1]);
//            }
//
//            if (routePaths.length == 0 || !shortDestIp.equals(shortRoutePathLastIp)) {
//                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
//                // 获取IP对应设备名称
//                String deviceName = trendService.getDeviceName(sysLinkId, shortDestIp, orgIds);
//                gongHangLinkFigureBo.setDeviceName(deviceName);
//                /*gongHangLinkFigureBo.setIP1(destIp);*/
//                gongHangLinkFigureBo.setIP1(link.getShowDestIp());
//                gongHangLinkFigureBo.setDestType(link.getReachead());
//                if (1 != link.getReachead()) {
//                    // 这里必须要判断 logBrokenEvent 变量，有可能没得活跃的事件，因此要加个非空的判断
//                    if (logBrokenEvent != null && !isBroken) {
//                        gongHangLinkFigureBo.setIsBroken(7);
//                    } else {
//                        gongHangLinkFigureBo.setIsBroken(0);
//                    }
//                } else if (1 == link.getReachead()) {
//                    if ((logBrokenEvent != null && !isBroken) && isLastIpError) {
//                        gongHangLinkFigureBo.setIsBroken(1);
//                    } else {
//                        gongHangLinkFigureBo.setIsBroken(0);
//                    }
//                }
//                gongHangLinkFigureBo.setIsBuquan(1);
//                gongHangLinkFigureBo.setAvgDelay(null);
//                gongHangLinkFigureBo.setAvgLossValue(null);
//                gongHangLinkFigureBo.setSuspect(untrustNodes.get(destIp) == null ? false : true);
//                // 设置专线标识
//                SpecialDataMatchVo dataMatchVo =
//                        specialDataMatchConfig.getDedicatedLineIdentification(shortRoutePathLastIp, shortDestIp);
//                gongHangLinkFigureBo.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
//                gongHangLinkFigureBo.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
//                gongHangLinkFigureBo.setSpecialId(dataMatchVo.toSpecialId());
//
//                listl.add(gongHangLinkFigureBo);
//            }
//        }
//        // lastNodeIpDeviceNames
//        // 拼接上虚拟ip
//        if (lastNodeIpDeviceName != null) {
//            // 拼接上虚拟i
//            GongHangLinkFigureBo destIpGongHangLinkFigureBo1 = listl.get(listl.size() - 1);
//            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
//            if (Objects.nonNull(destIpGongHangLinkFigureBo1)) {
//                // 复制最后一个节点的数据
//                BeanUtils.copyProperties(destIpGongHangLinkFigureBo1, gongHangLinkFigureBo);
//                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
//                if (Objects.nonNull(destIpGongHangLinkFigureBo1.getIsBroken()) && destIpGongHangLinkFigureBo1.getIsBroken() == 1) {
//                    destIpGongHangLinkFigureBo1.setIsBroken(3);
//                    gongHangLinkFigureBo.setIsBroken(3);
//                }
//            }
//
//            gongHangLinkFigureBo.setDeviceName(StringUtils.defaultIfBlank(lastNodeIpDeviceName.getDeviceName(), ""));
//            gongHangLinkFigureBo.setVirtualNode(StatusEnum.STATUS1.code());
//            // 重置IP为 *
//            gongHangLinkFigureBo.setIP1("*");
//            gongHangLinkFigureBo.setIsSpecial(0);
//            listl.add(listl.size() - 1, gongHangLinkFigureBo);
//        }
//        GongHangIndexDataVo gongHangIndexDataVo = new GongHangIndexDataVo();
//        if (!CollectionUtils.isEmpty(listl)) {
//
//            listl.get(listl.size() - 1).setIP1(link.getShowDestIp());
//            listl.get(listl.size() - 1).setDeviceType(link.getDeviceType());
//
//            // 探针和第一个节点之间的专线匹配逻辑,判断下数据库长度，防止报错了。
//            if (listl.size() >= FIGURE_2) {
//                // 探针和第一个节点之间的专线匹配逻辑
//                SpecialDataMatchVo dataMatchVo = specialDataMatchConfig.getDedicatedLineIdentification(IpVerify.getShortIPv6(listl.get(0).getIP1()), IpVerify.getShortIPv6(listl.get(1).getIP1()));
//                listl.get(1).setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
//                listl.get(1).setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
//                listl.get(1).setSpecialId(dataMatchVo.toSpecialId());
//            }
//        }
//        if(null != link){
//            if(null != link.getReachead() && !CollectionUtils.isEmpty(listl)){
//                listl.get(listl.size()-1).setReachead(link.getReachead());
//            }
//        }
//        gongHangIndexDataVo.setListl(listl);
//        // 探针IP，真实路径上报的 ip , 不是采集器的IP
//        gongHangIndexDataVo.setSourceIp(link.getShowSourceIp());
//        return new Result<>(MessageEnum.SUCCESS, gongHangIndexDataVo);
//    }

    private LogBrokenEvent getEventLogByIdDesc(List<LogBrokenEvent> logBrokenEvents) {
        if (CollectionUtils.isEmpty(logBrokenEvents)) {
            return null;
        }
        Collections.sort(logBrokenEvents, (o1, o2) -> {
            Long id1 = o1.getId();
            Long id2 = o2.getId();
            return id2.compareTo(id1);
        });
        LogBrokenEvent logBrokenEvent = logBrokenEvents.get(0);
        return logBrokenEvent;
    }


    /**
     * 处理是否是专线和专线运营商名称
     *
     * @param orgIds
     * @return
     */
    private SpecialDataMatchConfig handleSpecialDataZIpAndOperatorNameMap(List<Integer> orgIds) {

        SpecialDataMatchConfig specialDataMatchConfig = new SpecialDataMatchConfig();

        Map<String, String> specialDataIpMap = new HashMap<>();
        specialDataMatchConfig.setSpecialDataIpMap(specialDataIpMap);
        PathDedicatedLineMatchRuleType type = trendService.queryPathDedicatedLineMatchRules();
        specialDataMatchConfig.setType(type);
        List<SpecialData> specialDataList = trendService.getSpecialDataList(orgIds);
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

    /**
     * 处理获取设备类型
     *
     * @param orgIds
     * @return
     */
    private Map<String, Integer> handleDeviceTypeMap(List<Integer> orgIds, List<String> ipList, String destIp) {
        List<String> ipListAll = new LinkedList<>();
        if (!CollectionUtils.isEmpty(ipList)) {
            ipListAll.addAll(ipList);
        }
        if (StringUtils.isNotBlank(destIp)) {
            ipListAll.add(destIp);
        }
        Map<String, Integer> deviceTypeMap = new LinkedHashMap<>();
        List<Device> allDevice = trendService.finAllDeviceByOrgIds(orgIds, ipListAll);
        if (!CollectionUtils.isEmpty(allDevice)) {
            for (Device device : allDevice) {
                deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
            }
            List<Integer> devIds = allDevice.stream().map(d -> d.getId()).collect(Collectors.toList());
            List<Device> snmpDevPortVos = trendService.finAllDeviceByDevIds(devIds, ipListAll);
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


    /**
     * 路径拓扑图处理二层补全设备类型
     *
     * @param routeId
     * @return
     */
    private Map<String, Integer> handleLinkDeviceTypeMap(Integer routeId) {

        List<EngineLinkRouteResultPo> linkRoutePos = trendService.queryEngineLinkRouteResultDataByRouteId(routeId);
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return Collections.EMPTY_MAP;
        }

        // 链路linkId 和 设备ID 对应关系
        Map<String, Integer> linkRouteIpMap = new LinkedHashMap<>();
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            linkRouteIpMap.putIfAbsent(linkRoutePo.getIp() + "_" + linkRoutePo.getCurrIp(), linkRoutePo.getDevId());
        }

        List<Device> devices = trendService.findDevicesByIds(linkRouteIpMap.values().stream().distinct().collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return Collections.EMPTY_MAP;
        }

        Map<String, Integer> linkDeviceTypeMap = new HashMap<>(12);

        Map<Integer, Integer> deviceDataCacheMap = new LinkedHashMap<>();
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });

        for (Map.Entry<String, Integer> entry : linkRouteIpMap.entrySet()) {
            Integer deviceType = deviceDataCacheMap.get(entry.getValue());
            if (Objects.nonNull(deviceType)) {
                linkDeviceTypeMap.put(entry.getKey(), deviceType);
            }
        }

        return linkDeviceTypeMap;
    }

}
