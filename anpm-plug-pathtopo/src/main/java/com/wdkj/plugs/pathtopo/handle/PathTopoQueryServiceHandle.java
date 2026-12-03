package com.wdkj.plugs.pathtopo.handle;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.model.bo.device.SpecialDataNameQuery;
import com.wdkj.plugs.model.bo.path.RouteDedicatedLineFlow;
import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.bo.path.RoutePathFlow;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.to.LinkRoutePath;
import com.wdkj.plugs.model.vo.VFaultIpVo;
import com.wdkj.plugs.pathtopo.dao.click.IClickPathTopoDao;
import com.wdkj.plugs.pathtopo.dao.mysql.IPathTopoDao;
import com.wdkj.plugs.pathtopo.service.IPathTopoServiceExt;
import com.wdkj.plugs.pathtopo.service.impl.PathTopoServiceExtImpl;
import com.wdkj.plugs.pathtopo.service.impl.PathTopoSpecialDataRestTemplateAware;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.string.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/24
 * 描述：
 */
public class PathTopoQueryServiceHandle {

    private static Logger log = LoggerFactory.getLogger(PathTopoQueryServiceHandle.class);

    private final IPathTopoDao pathTopoDao;
    private final IClickPathTopoDao clickPathTopoDao;
    private final IPathTopoServiceExt pathTopoServiceExt;
    private final ThreadPoolExecutor executor;

    private final ResultObject<RouteParaQuery> linkMap = new ResultObject<>();
    private final ResultObject<RoutePathFlow> flowMap = new ResultObject<>();
    private final ResultObject<RoutePathFlow> dedicatedLineFlowMap = new ResultObject<>();
    private final ResultObject<List<VFaultIpVo>> alarmMap = new ResultObject<>();
    private final ResultObject<List<SpecialDataOperatorCache>> specialDataOperatorList = new ResultObject<>();
    private final ResultObject<Map<String, Integer>> resDeviceTypeMap = new ResultObject<>();
    private QueryCompletableFuture queryPathLinkFuture;
    private QueryCompletableFuture queryPathFlowsFuture;
    private QueryCompletableFuture queryAlarmListFuture;
    private QueryCompletableFuture querySpecialDataOperatorFuture;
    private QueryCompletableFuture queryDeviceTypeFuture;


    public PathTopoQueryServiceHandle(IPathTopoDao pathTopoDao, IClickPathTopoDao clickPathTopoDao, IPathTopoServiceExt pathTopoServiceExt, ThreadPoolExecutor executor) {
        this.pathTopoDao = pathTopoDao;
        this.clickPathTopoDao = clickPathTopoDao;
        this.pathTopoServiceExt = pathTopoServiceExt;
        this.executor = executor;
    }

    public void execOrgIdsQuery(List<Integer> orgIds, List<Integer> linkIds, Integer delayPacketLossFlowQueryHour, List<String> getherCodes) {

        String interruptStr = EnumTypeHandleUtils.getMessage("alarmList.interrupt");
        String delayDegradationStr = EnumTypeHandleUtils.getMessage("alarmList.LatencyDegradation");
        String packetInterruptStr = EnumTypeHandleUtils.getMessage("alarmList.PLD");
        String deterioration = EnumTypeHandleUtils.getMessage("alarmList.interrupt");
        String message = EnumTypeHandleUtils.getMessage("pathtopo.OSLFFD");
        String dayStr = EnumTypeHandleUtils.getMessage("common.day");
        String hourStr = EnumTypeHandleUtils.getMessage("common.hour");
        String minuteStr = EnumTypeHandleUtils.getMessage("common.minutes");
        String secondStr = EnumTypeHandleUtils.getMessage("common.seconds");

        PathTopoServiceExtImpl.AlarmDescObject alarmDescObject = new PathTopoServiceExtImpl.AlarmDescObject();
        alarmDescObject.setDelayDegradationStr(delayDegradationStr);
        alarmDescObject.setInterruptStr(interruptStr);
        alarmDescObject.setPacketInterruptStr(packetInterruptStr);
        alarmDescObject.setDeterioration(deterioration);
        alarmDescObject.setMessage(message);
        alarmDescObject.setDayStr(dayStr);
        alarmDescObject.setHourStr(hourStr);
        alarmDescObject.setMinuteStr(minuteStr);
        alarmDescObject.setSecondStr(secondStr);
        // 开启第二个任务
        this.queryPathFlowsFuture = new QueryCompletableFuture(() -> {
            //1、查询链路参数（流速）
            queryAllPathFlows(orgIds, delayPacketLossFlowQueryHour, getherCodes);
        });

        // 开启第三个任务
        this.queryAlarmListFuture = new QueryCompletableFuture(() -> {
            //1、查询链路参数（告警）
            long a1 = System.currentTimeMillis();
            queryAlarmList(orgIds, linkIds, alarmDescObject);
            long a2 = System.currentTimeMillis();
            log.warn("查询告警数据参数花费时间：{}", a2 - a1);
        });

        // 开启第三个任务
        this.querySpecialDataOperatorFuture = new QueryCompletableFuture(() -> {
            //1、查询专线运营商
            querySpecialDataOperators(orgIds);
        });
        // 开启第四个任务
        this.queryDeviceTypeFuture = new QueryCompletableFuture(() -> {
            //1、查询专线运营商
            queryDeviceTypeMap(orgIds);
        });
    }

    public void execLinkIdsQuery(List<Integer> linkIds, Integer delayPacketLossFlowQueryHour) {
        //开启第一个异步任务
        this.queryPathLinkFuture = new QueryCompletableFuture(() -> {
            //1、查询链路参数（时延、丢包）
            queryPathLinkPara(linkIds, delayPacketLossFlowQueryHour);
        });
    }

    public void execRoutePathListQuery(List<LinkRoutePath> linkRoutePaths, Integer delayPacketLossFlowQueryMinute) {
        //开启第一个异步任务
        this.queryPathLinkFuture = new QueryCompletableFuture(() -> {
            //1、查询链路参数（时延、丢包）
            queryPathLinkRoutePathsPara(linkRoutePaths, delayPacketLossFlowQueryMinute);
        });
    }

    /***
     *  查询链路参数（时延、丢包）
     */
    private void queryPathLinkPara(List<Integer> linkIds, Integer delayPacketLossFlowQueryHour) {
        String endTime = "";
        String startTime = "";
        if (null != delayPacketLossFlowQueryHour) {
            Date now = new Date();
            endTime = DateUtil.getTimeStr(now);
            startTime = DateUtil.currDataAddReduceHMSNum(now, 1, -delayPacketLossFlowQueryHour);
        }
        long a1 = System.currentTimeMillis();
        List<RouteParaQuery> linkDatas = pathTopoDao.getALlPathLinkPara(linkIds, startTime, endTime);
        long a2 = System.currentTimeMillis();
        log.warn("查询链路参数（时延、丢包）参数花费时间：{}", a2 - a1);
        if (CollectionUtils.isEmpty(linkDatas)) {
            linkMap.setData(Maps.newHashMap());
            return;
        }
        Map<String, RouteParaQuery> map = new HashMap<>(linkDatas.size());
        linkDatas.forEach(linkData -> {
            if (linkIds.contains(linkData.getRouteId())) {
                map.put(linkData.getRouteId() + "_" + linkData.getPreIp() + "_" + linkData.getCurIp(), linkData);
            }
        });
        linkMap.setData(map);
    }

    /***
     *  查询链路参数（时延、丢包）
     */
    private void queryPathLinkRoutePathsPara(List<LinkRoutePath> linkRoutePaths, Integer delayPacketLossFlowQueryMinute) {
        /*Long startTimeLong = null;
        Long endTimeLong = null;
        if (null != delayPacketLossFlowQueryMinute) {
            Date now = new Date();
            String endTime = DateUtil.getTimeStr(now);
            String startTime = DateUtil.currDataAddReduceHMSNum(now, 2, -delayPacketLossFlowQueryMinute);
            startTimeLong = DateUtil.dateToStampTwo(startTime);
            endTimeLong = DateUtil.dateToStampTwo(endTime);
        }
        //处理表名
        Map<String, Set<Integer>> tableNameDataMap = new LinkedHashMap<>();
        for (LinkRoutePath taskRouteVo : linkRoutePaths) {
            if (Objects.isNull(taskRouteVo.getTaskId()) || Objects.isNull(taskRouteVo.getLinkId())) {
                continue;
            }
            String tableName = DynamicTableContext.genTraceDataTableName(taskRouteVo.getTaskId(), taskRouteVo.getLinkId(), 0);
            if (StringUtils.isNotEmpty(tableName)) {
                tableNameDataMap.putIfAbsent(tableName, Sets.newHashSet());
                tableNameDataMap.get(tableName).add(taskRouteVo.getLinkId());
            }
        }
        //获取查询结果
        List<RouteParaQuery> linkDataAllList = new LinkedList<>();
        // 构建批次查询参数
        Map<String, Set<Integer>> tableRouteMap = new HashMap<>();
        for (Map.Entry<String, Set<Integer>> entry : tableNameDataMap.entrySet()) {
            String tableName = entry.getKey();
            Set<Integer> routeIds = entry.getValue();
            if (!CollectionUtils.isEmpty(routeIds)) {
                tableRouteMap.put(tableName, routeIds.stream().distinct().collect(Collectors.toSet()));
            }
        }
        // 分批处理，避免SQL过长
        if (!tableRouteMap.isEmpty()) {
            int batchSize = 10; // 每次合并20个表
            List<Map<String, Set<Integer>>> batches = partitionMap(tableRouteMap, batchSize);
            for (Map<String, Set<Integer>> batch : batches) {
                List<RouteParaQuery> batchResult = clickPathTopoDao.getLinkDataListBatch(batch, startTimeLong, endTimeLong);
                if (!CollectionUtils.isEmpty(batchResult)) {
                    linkDataAllList.addAll(batchResult);
                }
            }
        }*/
        //获取查询结果
        List<RouteParaQuery> linkDataAllList = new LinkedList<>();
        Map<Integer,List<RouteParaQuery>> linkDataAllMap = pathTopoServiceExt.queryRouteParaLatestDelayLose();
        if(!CollectionUtils.isEmpty(linkDataAllMap)){
            for (LinkRoutePath taskRouteVo : linkRoutePaths) {
                if (Objects.isNull(taskRouteVo.getTaskId()) || Objects.isNull(taskRouteVo.getLinkId())) {
                    continue;
                }
                List<RouteParaQuery> linkData = linkDataAllMap.get(taskRouteVo.getLinkId());
                if(!CollectionUtils.isEmpty(linkData)){
                    linkDataAllList.addAll(linkData);
                }
            }
        }
        if (CollectionUtils.isEmpty(linkDataAllList)) {
            linkMap.setData(Maps.newHashMap());
            return;
        }
        // 不可信节点
        Set<String> untrustNodeIps = new HashSet<>();
        for (LinkRoutePath engineRoute : linkRoutePaths) {
            String untrustNodes = engineRoute.getUntrustNodes();
            if (untrustNodes != null) {
                String[] nodes = untrustNodes.split(",");
                untrustNodeIps.addAll(Arrays.asList(nodes));
            }
        }
        Map<String, RouteParaQuery> map = new HashMap<>(linkDataAllList.size());
        linkDataAllList.forEach(linkData -> {
            // 不可信节点前的线路时延丢包需要置空
            if (!CollectionUtils.isEmpty(untrustNodeIps) && untrustNodeIps.contains(linkData.getCurIp())) {
                linkData.setDelay("");
                linkData.setLoseRate("");
            } else {
                if (linkData.getDelay() != null) {
                    Float delayVal = Float.parseFloat(linkData.getDelay());
                    linkData.setDelay(delayVal < 0 ? "" : String.format("%.2f", delayVal));
                } else {
                    linkData.setDelay("");
                }
                if (linkData.getLoseRate() != null) {
                    Float loseRateVal = Float.parseFloat(linkData.getLoseRate());
                    String loseRate = loseRateVal < 0 ? "" : String.format("%.2f", loseRateVal / 100);
                    linkData.setLoseRate(loseRate);
                } else {
                    linkData.setLoseRate("");
                }
            }
            map.put(linkData.getRouteId() + "_" + linkData.getPreIp() + "_" + linkData.getCurIp(), linkData);
//            map.put(linkData.getRouteId() + "_" + linkData.getCurIp(), linkData);
        });
        linkMap.setData(map);
    }

    private <K, V> List<Map<K, V>> partitionMap(Map<K, V> map, int batchSize) {
        List<Map<K, V>> batches = new ArrayList<>();
        Map<K, V> currentBatch = new HashMap<>();

        for (Map.Entry<K, V> entry : map.entrySet()) {
            currentBatch.put(entry.getKey(), entry.getValue());

            if (currentBatch.size() >= batchSize) {
                batches.add(currentBatch);
                currentBatch = new HashMap<>();
            }
        }

        if (!currentBatch.isEmpty()) {
            batches.add(currentBatch);
        }

        return batches;
    }


    /***
     *  查询链路参数（流速）
     */
    /*private void queryAllPathFlows(List<Integer> orgIds, Integer delayPacketLossFlowQueryHour) {
        Long startTimeLong = null;
        Long endTimeLong = null;
        if (null != delayPacketLossFlowQueryHour) {
            Date now = new Date();
            String endTime = DateUtil.getTimeStr(now);
            String startTime = DateUtil.currDataAddReduceHMSNum(now, 1, -delayPacketLossFlowQueryHour);
            startTimeLong = DateUtil.dateToStampTwo(startTime);
            endTimeLong = DateUtil.dateToStampTwo(endTime);
        }
        long a = System.currentTimeMillis();
        List<RouteFlowPara> pathTopoFlows = clickPathTopoDao.getAllPathTopoFlows(orgIds, startTimeLong, endTimeLong);
        if (CollectionUtils.isEmpty(pathTopoFlows)) {
            flowMap.setData(Maps.newHashMap());
            return;
        }
        long b = System.currentTimeMillis();
        log.warn("查询接口流量 snmp_flow 数据参数花费时间：{}", b - a);

        a = System.currentTimeMillis();
        Integer lastId = null;
        Map<Integer, List<String>> postDataMap = new HashMap<>(255);
        while (true) {
            List<DevPort> snmpDevPortVos = pathTopoDao.querySnmpDevPortAll(lastId);
            if (CollectionUtils.isEmpty(snmpDevPortVos)) {
                break;
            }
            lastId = snmpDevPortVos.get(snmpDevPortVos.size() - 1).getId();
            snmpDevPortVos.forEach(devPort -> {
                String showIfIp = devPort.getShowIfIp();
                if (StringUtils.isNotBlank(showIfIp)) {
                    postDataMap.put(devPort.getId(),
                            Lists.newArrayList(StringUtils.split(showIfIp, BaseConstant.SEMICOLON)));
                }
            });
        }
        b = System.currentTimeMillis();
        log.warn("查询 snmp_dev_port 接口数据参数花费时间：{}", b - a);
        // 根据interfaceIp -> map
        Map<String, RoutePathFlow> map = new HashMap<>(pathTopoFlows.size());
        pathTopoFlows.forEach(pathTopoFlow -> {
            List<String> ips = postDataMap.get(pathTopoFlow.getInterfaceId());
            if (!CollectionUtils.isEmpty(ips)) {
                RoutePathFlow routePathFlow = new RoutePathFlow(pathTopoFlow.getFlowIntoSpeed(), pathTopoFlow.getFlowOutSpeed());
                // 简写全写 都存一份
                for (String ip : ips) {
                    map.put(pathTopoFlow.getOrgId() + "_" + ip, routePathFlow);
                    map.put(pathTopoFlow.getOrgId() + "_" + IpVerify.getShortIPv6(ip), routePathFlow);
                }
            }
        });

        flowMap.setData(map);
    }*/


    /***
     * 查询专线运营商
     */
    private void querySpecialDataOperators(List<Integer> orgIds) {
        List<SpecialDataOperatorCache> specialDataList = pathTopoServiceExt.querySpecialDataOperators(orgIds);
        if (CollectionUtils.isEmpty(specialDataList)) {
            specialDataOperatorList.setData(Maps.newHashMap());
            return;
        }
        Map<String, List<SpecialDataOperatorCache>> map = new HashMap<>(1);
        map.put("1", specialDataList);
        specialDataOperatorList.setData(map);
    }
    /***
     * 查询专线运营商
     */
    private void queryDeviceTypeMap(List<Integer> orgIds) {
        Map<String, Integer> deviceTypeMap = pathTopoServiceExt.queryDeviceTypeMap(orgIds);
        if (CollectionUtils.isEmpty(deviceTypeMap)) {
            resDeviceTypeMap.setData(Maps.newHashMap());
            return;
        }
        Map<String, Map<String, Integer>> map = new HashMap<>(1);
        map.put("1", deviceTypeMap);
        resDeviceTypeMap.setData(map);
    }

    /***
     * 查询流量数据
     */
    private void queryAllPathFlows(List<Integer> orgIds, Integer delayPacketLossFlowQueryHour, List<String> getherCodes) {
        Long startTimeLong = null;
        Long endTimeLong = null;
        if (null != delayPacketLossFlowQueryHour) {
            Date now = new Date();
            String endTime = DateUtil.getTimeStr(now);
            String startTime = DateUtil.currDataAddReduceHMSNum(now, 2, -delayPacketLossFlowQueryHour);
            startTimeLong = DateUtil.dateToStampTwo(startTime);
            endTimeLong = DateUtil.dateToStampTwo(endTime);
        }
        // 查询
        queryDedicatedLineFlow(orgIds, startTimeLong, endTimeLong);
        queryOtherPathFlows(orgIds, startTimeLong, endTimeLong, getherCodes);
    }

    private void queryOtherPathFlows(List<Integer> orgIds, Long startTimeLong, Long endTimeLong, List<String> getherCodes) {
        long a = System.currentTimeMillis();
        /*List<Device> allDevice = pathTopoDao.finAllDeviceByOrgIds(orgIds);
        if(CollectionUtils.isEmpty(allDevice)){
            return;
        }
        List<String> snmpFlowTableNames = new ArrayList<>();
        allDevice.forEach(item->{
            String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(item.getId());
            if(StringUtils.isNotBlank(snmpFlowTableName) && !snmpFlowTableNames.contains(snmpFlowTableName)){
                snmpFlowTableNames.add(snmpFlowTableName);
            }
        });
        List<RouteFlowPara> pathTopoFlows = new ArrayList<>();
        int snmpFlowTableBatchSize = 5;
        for (int i = 0; i < snmpFlowTableNames.size(); i += snmpFlowTableBatchSize) {
            List<String> snmpFlowTableBatch = snmpFlowTableNames.subList(i, Math.min(i + snmpFlowTableBatchSize, snmpFlowTableNames.size()));
            List<RouteFlowPara>  dbPathTopoFlows = clickPathTopoDao.getAllPathTopoFlowsBySnmpFlowTable(snmpFlowTableBatch,orgIds, startTimeLong, endTimeLong);
            if(!CollectionUtils.isEmpty(dbPathTopoFlows)){
                pathTopoFlows.addAll(dbPathTopoFlows);
            }
        }*/
        List<RouteFlowPara> pathTopoFlows = pathTopoServiceExt.getSnmpFlowsByTables(orgIds);
        if (CollectionUtils.isEmpty(pathTopoFlows)) {
            flowMap.setData(Maps.newHashMap());
            return;
        }
        long b = System.currentTimeMillis();
        log.warn("查询接口流量 snmp_flow 数据参数花费时间：{}", b - a);

        a = System.currentTimeMillis();
        Map<Integer, DevPort> postDataMap = new HashMap<>(255);
        List<DevPort> snmpDevPortVos = pathTopoDao.querySnmpDevPortAndGetherCodeAll(getherCodes);
        if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
            snmpDevPortVos.forEach(devPort -> {
                String showIfIp = devPort.getShowIfIp();
                if (StringUtils.isNotBlank(showIfIp)) {
                    postDataMap.put(devPort.getId(), devPort);
                }
            });
        }
        b = System.currentTimeMillis();
        log.warn("查询 snmp_dev_port 接口数据参数花费时间：{}", b - a);
        // 根据interfaceIp -> map
        Map<String, RoutePathFlow> map = new HashMap<>(pathTopoFlows.size());
        pathTopoFlows.forEach(pathTopoFlow -> {
            DevPort devPort = postDataMap.get(pathTopoFlow.getInterfaceId());
            if (null != devPort) {
                RoutePathFlow routePathFlow = new RoutePathFlow(pathTopoFlow.getFlowIntoSpeed(), pathTopoFlow.getFlowOutSpeed());
                // 简写全写 都存一份
                List<String> ips = Lists.newArrayList(StringUtils.split(devPort.getShowIfIp(), BaseConstant.SEMICOLON));
                List<String> dbGetherCodes = Lists.newArrayList(StringUtils.split(devPort.getGetherCode(), BaseConstant.SEMICOLON));
                for (String ip : ips) {
                    for (String dbGetherCode : dbGetherCodes) {
                        map.put(pathTopoFlow.getOrgId() + "_" + ip + "_" + dbGetherCode, routePathFlow);
                        map.put(pathTopoFlow.getOrgId() + "_" + IpVerify.getShortIPv6(ip) + "_" + dbGetherCode, routePathFlow);
                    }
                }
            }
        });

        flowMap.setData(map);
    }


    private void queryDedicatedLineFlow(List<Integer> orgIds, Long startTimeLong, Long endTimeLong) {
        /*List<Integer> dedicatedLineDataIds = pathTopoServiceExt.queryDedicatedLine(orgIds);
        if (CollectionUtils.isEmpty(dedicatedLineDataIds)) {
            dedicatedLineFlowMap.setData(Maps.newHashMap());
            return;
        }*/
        Integer dedicatedLineDataIds = pathTopoServiceExt.queryDedicatedLineCount(orgIds);
        if (null == dedicatedLineDataIds || dedicatedLineDataIds == 0) {
            dedicatedLineFlowMap.setData(Maps.newHashMap());
            return;
        }
        // 查询 clickhouse 专线流量数据
        List<RouteDedicatedLineFlow> dedicatedLineFlows = clickPathTopoDao.getDedicatedLineFlows(orgIds, startTimeLong, endTimeLong);
        if (CollectionUtils.isEmpty(dedicatedLineFlows)) {
            dedicatedLineFlowMap.setData(Maps.newHashMap());
            return;
        }

        // 根据interfaceIp -> map
        Map<String, RoutePathFlow> map = new HashMap<>(dedicatedLineFlows.size());
        dedicatedLineFlows.forEach(pathTopoFlow -> {
            map.put(String.valueOf(pathTopoFlow.getSpecialId()), new RoutePathFlow(pathTopoFlow.getFlowIntoSpeed(), pathTopoFlow.getFlowOutSpeed()));
        });
        dedicatedLineFlowMap.setData(map);
    }


    private void queryAlarmList(List<Integer> orgIds, List<Integer> linkIds, PathTopoServiceExtImpl.AlarmDescObject alarmDescObject) {
        List<VFaultIpVo> faultIpVos = pathTopoServiceExt.queryAlarmList(orgIds, linkIds, alarmDescObject);
        if (CollectionUtils.isEmpty(faultIpVos)) {
            alarmMap.setData(Maps.newHashMap());
            return;
        }
        Map<String, List<VFaultIpVo>> map = new HashMap<>(1);
        map.put("1", faultIpVos);
        alarmMap.setData(map);
    }

    public Map<String, RouteParaQuery> getLinkMap() {
        if (Objects.nonNull(this.queryPathLinkFuture)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.queryPathLinkFuture.getFuture()).get();
            } catch (Exception e) {
                log.warn("线程执行失败, error =>  ", e);
            }
        }
        return linkMap.getData();
    }


    public Map<String, RoutePathFlow> getFlowMap() {
        if (Objects.nonNull(this.queryPathFlowsFuture)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.queryPathFlowsFuture.getFuture()).get();
            } catch (Exception e) {
                log.warn("线程执行失败, error =>  ", e);
            }
        }
        return flowMap.getData();
    }

    public List<SpecialDataOperatorCache> getSpecialDataOperatorList() {
        if (Objects.nonNull(this.querySpecialDataOperatorFuture)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.querySpecialDataOperatorFuture.getFuture()).get();
            } catch (Exception e) {
                log.warn("线程执行失败, error =>  ", e);
            }
        }
        return specialDataOperatorList.getData().getOrDefault("1", Lists.newArrayList());
    }

    public Map<String, Integer> getDeviceTypeMap() {
        if (Objects.nonNull(this.queryDeviceTypeFuture)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.queryDeviceTypeFuture.getFuture()).get();
            } catch (Exception e) {
                log.warn("线程执行失败, error =>  ", e);
            }
        }
        return resDeviceTypeMap.getData().getOrDefault("1", Maps.newHashMap());
    }

    /***
     *  获取专线流量数据
     */
    public Map<String, RoutePathFlow> getDedicatedLineFlowMap() {
        if (Objects.nonNull(this.queryPathFlowsFuture)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.queryPathFlowsFuture.getFuture()).get();
            } catch (Exception e) {
                log.warn("线程执行失败, error =>  ", e);
            }
        }
        return dedicatedLineFlowMap.getData();
    }


    public List<VFaultIpVo> getAlarmMap() {
        if (Objects.nonNull(this.alarmMap)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.queryAlarmListFuture.getFuture()).get();
            } catch (Exception e) {
                log.warn("线程执行失败, error =>  ", e);
            }
        }
        return alarmMap.getData().getOrDefault("1", Lists.newArrayList());
    }

    public void clear() {
        this.linkMap.getData().clear();
        this.flowMap.getData().clear();
        this.alarmMap.getData().clear();
        this.dedicatedLineFlowMap.getData().clear();
    }


    private class QueryCompletableFuture {

        private final CompletableFuture<Void> future;

        public QueryCompletableFuture(final Runnable runnable) {
            this.future = CompletableFuture.runAsync(runnable, executor);
        }

        public CompletableFuture<Void> getFuture() {
            return future;
        }
    }


    private class ResultObject<T> {

        private Map<String, T> data = new HashMap<>();

        public Map<String, T> getData() {
            return data;
        }

        public void setData(Map<String, T> data) {
            this.data = data;
        }
    }

}
