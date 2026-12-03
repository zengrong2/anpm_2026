package com.wdkj.plugs.rphealthy.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.model.bo.SnmpHealthQuery;
import com.wdkj.plugs.model.po.EngineRoute;
import com.wdkj.plugs.model.po.ExtractDialQualityData;
import com.wdkj.plugs.model.vo.OrgVo;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.model.vo.VSnmpHealthData;
import com.wdkj.plugs.rphealthy.dao.click.ISnmpHealthClickDao;
import com.wdkj.plugs.rphealthy.dao.mysql.ISnmpHealthDao;
import com.wdkj.plugs.rphealthy.service.ISnmpHealthService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.ASC;

/**
 * Description:
 * Created by zoujian ON 2020/8/20.
 */
@Service("snmpHealthService")
public class SnmpHealthServiceImpl implements ISnmpHealthService {

    private static Logger logger = LoggerFactory.getLogger(SnmpHealthServiceImpl.class);

    @Resource
    private ISnmpHealthDao snmpHealthMapper;

    @Resource
    private ISnmpHealthClickDao snmpHealthClickMapper;

    @Override
    public Map<String, Object> getSnmpHealthDataPage(SnmpHealthQuery healthQuery) {

        Map<String, Object> pages = new HashMap<>(12);
        pages.put("total", 0);
        pages.put("size", healthQuery.getPageSize());
        pages.put("pages", healthQuery.getPageNo());
        pages.put("current", healthQuery.getPageNo());
        pages.put("records", Collections.EMPTY_LIST);
        /*handleSelectGroupId(healthQuery);*/
        //根据条件获取中继任务
        /*List<VSnmpHealthData> taskListTemp = snmpHealthMapper.getSnmpIdAndLink(healthQuery);
        if (CollectionUtils.isEmpty(taskListTemp)) {
            return pages;
        }*/
        //异步查询根据条件获取中继任务
        CompletableFuture<List<VSnmpHealthData>> taskListTempFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VSnmpHealthData> taskListTemp = snmpHealthMapper.getSnmpIdAndLink(healthQuery);
            logger.info("中继信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(taskListTemp)) {
                return taskListTemp;
            }
            return Collections.emptyList();
        });
        //异步查询组织信息
        CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<OrgVo> orgVos = snmpHealthMapper.findSysOrgByOrgIds(null);
            logger.info("中继信息组织信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(orgVos)) {
                return orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
            }
            return Collections.emptyMap();
        });
        //异步查询路径id
        CompletableFuture<Map<Integer, Integer>> engineRouteMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<EngineRoute> engineRoutes = snmpHealthMapper.queryEngineRoutes(null);
            logger.info("中继信息路径信息信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(engineRoutes)) {
                return engineRoutes.stream().collect(Collectors.toMap(EngineRoute::getBizDataId, EngineRoute::getId));
            }
            return Collections.emptyMap();
        });
        /**
         * 查询抽取的事件/告警数据
         */
        CompletableFuture<List<ExtractDialQualityData>>  extractFuture = CompletableFuture.supplyAsync(() -> {
            List<ExtractDialQualityData> extractDialQualityDatas = new LinkedList<>();
            long start = System.currentTimeMillis();
            Long startTimeLong = DateUtil.dateToStampTwo(healthQuery.getStartTime());
            Long endTimeLong = DateUtil.dateToStampTwo(healthQuery.getEndTime());
            extractDialQualityDatas = snmpHealthMapper.findEventExtractDialQualityData(startTimeLong, endTimeLong);
            logger.info("查询事件表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return extractDialQualityDatas;
        });

        // 等待查询完成
        CompletableFuture.allOf(taskListTempFuture, orgMapFuture, engineRouteMapFuture, extractFuture).join();
        List<VSnmpHealthData> taskListTemp;
        Map<Integer, String> orgMap;
        Map<Integer, Integer> engineRouteMap;
        List<ExtractDialQualityData> extractDialQualityDatas;
        try {
            taskListTemp = taskListTempFuture.get();
            orgMap = orgMapFuture.get();
            engineRouteMap = engineRouteMapFuture.get();
            extractDialQualityDatas = extractFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        taskListTemp.forEach(item -> {
            if (null != orgMap.get(item.getClientId())) {
                item.setClientName(orgMap.get(item.getClientId()));
            }
            if (null != engineRouteMap.get(item.getId())) {
                item.setLinkId(engineRouteMap.get(item.getId()));
            }
        });
        // 设置任务ID
        List<Integer> ids = taskListTemp.stream().map(VSnmpHealthData::getId).collect(Collectors.toList());
        healthQuery.setTaskIds(ids);

        Map<Integer, ExtractDialQualityData> nodeMap = getExtractDialQualityDataMap(extractDialQualityDatas);
        // 查询处理类
        SnmpHealthQueryServiceProcessor snmpHealthQueryServiceProcessor = new SnmpHealthQueryServiceProcessor(snmpHealthClickMapper, snmpHealthMapper);
        long start = System.currentTimeMillis();
        snmpHealthQueryServiceProcessor.execQuery(healthQuery);
        logger.info("execQuery:{}", (System.currentTimeMillis() - start));


        Map<Integer, VSnmpHealthData> map = snmpHealthQueryServiceProcessor.getSnmpHealthData(healthQuery);
        //处理获取所有得事件和告警事件数据
        List<Integer> allIds = Lists.newArrayList(map.keySet());
        //Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(1, allIds, healthQuery.getStartTime(), healthQuery.getEndTime());

        List<VSnmpHealthData> taskList = Lists.newLinkedList();

        taskListTemp.stream().forEach(item -> {

            // 替换用户输入的值
            item.copyAttribute();

            VSnmpHealthData item2 = map.get(item.getId());
            if (item2 != null) {
                logger.info("--中继健康档案--getSnmpHealthDataPage--优良率：{} ,可用率：{}", item2.getGoodRate(), item2.getUsableRate());
                item.setGoodRate(RateUtils.processRate(item2.getGoodRate()));
                item.setUsableRate(RateUtils.processRate(item2.getUsableRate()));

                item.setTotalDegradationCount(item2.getTotalDegradationCount());
                item.setBrokenCount(item2.getBrokenCount());
                item.setPacketLossDegradationCount(item2.getPacketLossDegradationCount());

                item.setDegradationDuration(item2.getDegradationDuration() == null ? 0 : item2.getDegradationDuration());
                item.setPacketLossDegradationDuration(item2.getPacketLossDegradationDuration() == null ? 0 : item2.getPacketLossDegradationDuration());
                item.setBrokenDuration(item2.getBrokenDuration() == null ? 0 : item2.getBrokenDuration());

                item.setAvgBrokenTime(item2.getAvgBrokenTime() == null ? 0 : item2.getAvgBrokenTime());
                item.setAvgDegradationTime(item2.getAvgDegradationTime() == null ? 0 : item2.getAvgDegradationTime());
                item.setAvgPacketLossDegradationTime(item2.getAvgPacketLossDegradationTime() == null ? 0 : item2.getAvgPacketLossDegradationTime());

                item.setAvgDelay(NumberUtils.formatToDouble(item2.getAvgDelay()));
                if (null == item2.getAvgLossRate() || item2.getAvgLossRate() < 0) {
                    item.setAvgLossRate(null);
                    item.setMaxLossRate(null);
                } else {
                    item.setAvgLossRate(NumberUtils.formatToDouble(item2.getAvgLossRate()));
                    item.setMaxLossRate(NumberUtils.formatToDouble(item2.getMaxLossRate()));
                }
                item.setMaxDelay(NumberUtils.formatToDouble(item2.getMaxDelay()));
                item.setMaxInDataTraffic(NumberUtils.formatToDouble(item2.getMaxInDataTraffic()));
                item.setAvgInDataTraffic(NumberUtils.formatToDouble(item2.getAvgInDataTraffic()));
                item.setMaxOutDataTraffic(NumberUtils.formatToDouble(item2.getMaxOutDataTraffic()));
                item.setAvgOutDataTraffic(NumberUtils.formatToDouble(item2.getAvgOutDataTraffic()));

            }

            /*List<VNodeQualityEventInfo> vNodeQualityEventInfos = allEngineEventMap.getOrDefault(item.getId(), Lists.newArrayList());
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            // 时延劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
            // 丢包劣化
            List<VNodeQualityEventInfo> packetLossdegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());
            */

            ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(item.getId(),null);
            item.setBrokenCount(0);
            // 时延劣化事件
            if (null == item.getDegradationDuration() || 0 == item.getDegradationDuration()) {
                item.setTotalDegradationCount(0);
            }
            // 丢包劣化
            if (null == item.getPacketLossDegradationDuration() || 0 == item.getPacketLossDegradationDuration()) {
                item.setPacketLossDegradationCount(0);
            }
            if(null != extractDialQualityData){
                //中断次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getBreakIds())) {
                    Long brokenCount = extractDialQualityData.getBreakIds().stream().distinct().count();
                    item.setBrokenCount(brokenCount.intValue());
                }
                // 时延劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getDegIds())) {
                    Long degCount = extractDialQualityData.getDegIds().stream().distinct().count();
                    item.setTotalDegradationCount(degCount.intValue());
                }
                //丢包劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getLoseIds())) {
                    Long loseCount = extractDialQualityData.getLoseIds().stream().distinct().count();
                    item.setPacketLossDegradationCount(loseCount.intValue());
                }
            }
            /*//中断次数
            item.setBrokenCount(null == brokenEvens ? 0 : brokenEvens.size());

            // 时延劣化事件
            if (null == item.getDegradationDuration() || 0 == item.getDegradationDuration()) {
                item.setTotalDegradationCount(0);
            } else {
                item.setTotalDegradationCount(null == degradationEvens ? 0 : degradationEvens.size());
            }

            // 丢包劣化
            if (null == item.getPacketLossDegradationDuration() || 0 == item.getPacketLossDegradationDuration()) {
                item.setPacketLossDegradationCount(0);
            } else {
                //劣化次数
                item.setPacketLossDegradationCount(null == packetLossdegradationEvens ? 0 : packetLossdegradationEvens.size());
            }*/

            if (null != item.getBrokenDuration()) {
                if(null == item.getBrokenCount()){
                    item.setBrokenCount(0);
                }
                item.setAvgBrokenTime((item.getBrokenCount() > 0 ? (item.getBrokenDuration() / item.getBrokenCount()) : 0));
            }
            // 时延劣化
            if (null != item.getDegradationDuration()) {
                if (null == item.getTotalDegradationCount()) {
                    item.setTotalDegradationCount(0);
                }
                item.setAvgDegradationTime((item.getTotalDegradationCount() > 0 ? (item.getDegradationDuration() / item.getTotalDegradationCount()) : 0));
            }
            // 丢包劣化
            if (null != item.getPacketLossDegradationDuration()) {
                if(null == item.getPacketLossDegradationCount()){
                    item.setPacketLossDegradationCount(0);
                }
                item.setAvgPacketLossDegradationTime((item.getPacketLossDegradationCount() > 0 ? (item.getPacketLossDegradationDuration() / item.getPacketLossDegradationCount()) : 0));
            }
            Double usableRate = healthQuery.getUsableRate() == null ? 100d : healthQuery.getUsableRate();
            Double goodRate = healthQuery.getGoodRate() == null ? 100d : healthQuery.getGoodRate();
            if (100d == usableRate && 100d == goodRate) {
                taskList.add(item);
            } else {
                if (item.getUsableRate().compareTo(usableRate) <= 0 && item.getGoodRate().compareTo(goodRate) <= 0) {
                    taskList.add(item);
                }
            }
        });

        List<VSnmpHealthData> resPagesList = sortVSnmpHealthData(healthQuery.getFieldName(), healthQuery.getOrderBy(), taskList);
        if (CollectionUtils.isEmpty(resPagesList)) {
            pages.put("total", 0);
            pages.put("records", Collections.EMPTY_LIST);
        } else {
            pages.put("total", resPagesList.size());
            pages.put("records", resPagesList.stream().skip((healthQuery.getPageNo() - 1) * healthQuery.getPageSize()).limit(healthQuery.getPageSize()).collect(Collectors.toList()));
        }
        return pages;
    }

    /**
     * 处理抽取的事件/告警数据，进行去重合并
     * @param extractDialQualityDatas
     * @return
     */
    private static Map<Integer, ExtractDialQualityData> getExtractDialQualityDataMap(List<ExtractDialQualityData> extractDialQualityDatas) {
        Map<Integer,ExtractDialQualityData> nodeMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(extractDialQualityDatas)){
            extractDialQualityDatas.forEach(data->{
                ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(data.getTaskId(), null);
                if(null != extractDialQualityData){
                    //中断ids
                    String newBreakIdsStr = data.getBreakIdsStr();
                    List<Integer> breakIds = extractDialQualityData.getBreakIds();
                    if(StringUtils.isNotBlank(newBreakIdsStr)){
                        if(!CollectionUtils.isEmpty(breakIds)){
                            List<Integer> newBreakIds = Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                            breakIds.addAll(newBreakIds);
                        }else{
                            breakIds = Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                        }
                        extractDialQualityData.setBreakIds(breakIds);
                    }
                    //时延劣化ids
                    String newDegIdsStr = data.getDegIdsStr();
                    List<Integer> degIds = extractDialQualityData.getDegIds();
                    if(StringUtils.isNotBlank(newDegIdsStr)){
                        if(!CollectionUtils.isEmpty(degIds)){
                            List<Integer> newDegIds = Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                            degIds.addAll(newDegIds);
                        }else{
                            degIds = Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                        }
                        extractDialQualityData.setDegIds(degIds);
                    }
                    //丢包劣化ids
                    String newLoseIdsStr = data.getLoseIdsStr();
                    List<Integer> loseIds = extractDialQualityData.getLoseIds();
                    if(StringUtils.isNotBlank(newLoseIdsStr)){
                        if(!CollectionUtils.isEmpty(loseIds)){
                            List<Integer> newLoseIds = Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                            loseIds.addAll(newLoseIds);
                        }else{
                            loseIds = Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                        }
                        extractDialQualityData.setLoseIds(loseIds);
                    }

                    nodeMap.put(data.getTaskId(),extractDialQualityData);
                }else{
                    ExtractDialQualityData newExtractDialQualityData = new ExtractDialQualityData();
                    newExtractDialQualityData.setTaskId(data.getTaskId());
                    //中断ids
                    String newBreakIdsStr = data.getBreakIdsStr();
                    if(StringUtils.isNotBlank(newBreakIdsStr)){
                        newExtractDialQualityData.setBreakIds(Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    //时延劣化ids
                    String newDegIdsStr = data.getDegIdsStr();
                    if(StringUtils.isNotBlank(newDegIdsStr)){
                        newExtractDialQualityData.setDegIds(Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    //丢包劣化ids
                    String newLoseIdsStr = data.getLoseIdsStr();
                    if(StringUtils.isNotBlank(newLoseIdsStr)){
                        newExtractDialQualityData.setLoseIds(Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    nodeMap.put(data.getTaskId(),newExtractDialQualityData);
                }
            });
        }
        return nodeMap;
    }

    private List<VSnmpHealthData> sortVSnmpHealthData(String fieldName, String orderBy, List<VSnmpHealthData> tasks) {
        List<VSnmpHealthData> resTasks = new LinkedList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            Comparator<VSnmpHealthData> comparator = null;
            switch (fieldName) {
                case "usableRate":
                    comparator = Comparator.comparing(VSnmpHealthData::getUsableRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "goodRate":
                    comparator = Comparator.comparing(VSnmpHealthData::getGoodRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "maxDelay":
                    comparator = Comparator.comparing(VSnmpHealthData::getMaxDelay, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgDelay":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgDelay, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "maxLossRate":
                    comparator = Comparator.comparing(VSnmpHealthData::getMaxLossRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgLossRate":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgLossRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "maxInDataTraffic":
                    comparator = Comparator.comparing(VSnmpHealthData::getMaxInDataTraffic, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgInDataTraffic":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgInDataTraffic, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "maxOutDataTraffic":
                    comparator = Comparator.comparing(VSnmpHealthData::getMaxOutDataTraffic, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgOutDataTraffic":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgOutDataTraffic, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "brokenCount":
                    comparator = Comparator.comparing(VSnmpHealthData::getBrokenCount, Comparator.nullsFirst(Integer::compareTo));
                    break;
                case "brokenDuration":
                    comparator = Comparator.comparing(VSnmpHealthData::getBrokenDuration, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "avgBrokenTime":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgBrokenTime, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "totalDegradationCount":
                    comparator = Comparator.comparing(VSnmpHealthData::getTotalDegradationCount, Comparator.nullsFirst(Integer::compareTo));
                    break;
                case "degradationDuration":
                    comparator = Comparator.comparing(VSnmpHealthData::getDegradationDuration, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "avgDegradationTime":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgDegradationTime, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "packetLossDegradationDuration":
                    comparator = Comparator.comparing(VSnmpHealthData::getPacketLossDegradationDuration, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "packetLossDegradationCount":
                    comparator = Comparator.comparing(VSnmpHealthData::getPacketLossDegradationCount, Comparator.nullsFirst(Integer::compareTo));
                    break;
                case "avgPacketLossDegradationTime":
                    comparator = Comparator.comparing(VSnmpHealthData::getAvgPacketLossDegradationTime, Comparator.nullsFirst(Long::compareTo));
                    break;
            }
            if (Objects.nonNull(comparator)) {
                if (ASC.equals(orderBy)) {
                    resTasks = tasks.stream().sorted(comparator).collect(Collectors.toList());
                } else {
                    resTasks = tasks.stream().sorted(comparator.reversed()).collect(Collectors.toList());
                }
            }
        } else {
            resTasks = tasks;
        }
        return resTasks;
    }

    /**
     * 处理分组
     *
     * @param healthQuery
     */
    private void handleSelectGroupId(SnmpHealthQuery healthQuery) {
        if (healthQuery.getGroupId() != null && healthQuery.getGroupId() > 0) {
            List<Map<Integer, String>> devIdsMap = snmpHealthMapper.getDevIdsByGroupId();
            if (null != devIdsMap && devIdsMap.size() > 0) {
                List<Integer> devIds = new ArrayList<>();
                for (Map<Integer, String> map : devIdsMap) {
                    if (null != map.get("groupIds")) {
                        String[] groupIdsArr = map.get("groupIds").split(",");
                        List<String> groupIds = Arrays.asList(groupIdsArr);
                        if (groupIds.contains(String.valueOf(healthQuery.getGroupId()))) {
                            devIds.add(Integer.parseInt(String.valueOf(map.get("devId"))));
                        }
                    }
                }
                // 防止为空，查询所有的数据记录
                if (CollectionUtils.isEmpty(devIds)) {
                    devIds.add(BaseConstant.FIGURE_INVALID);
                }
                healthQuery.setDevIds(devIds.stream().distinct().collect(Collectors.toList()));
            }
        }
    }

    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(Integer type, List<Integer> taskIds, String startTime, String endTime) {
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_MAP;
        }
        Long startTimeLong = DateUtil.dateToStampTwo(startTime);
        Long endTimeLong = DateUtil.dateToStampTwo(endTime);

        //异步查询路径id
        CompletableFuture<List<VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VNodeQualityEventInfo> allEngineEventOne = snmpHealthMapper.findNewAllEngineEventByIds(null, startTimeLong, endTimeLong);
            if (CollectionUtils.isEmpty(allEngineEventOne)) {
                return Collections.EMPTY_LIST;
            }
            allEngineEventOne = allEngineEventOne.stream().filter(vNodeQualityEventInfo -> {
                return taskIds.contains(vNodeQualityEventInfo.getBizDataId());
            }).collect(Collectors.toList());
            logger.info("findNewAllEngineEventByIds--花费时间：{}", System.currentTimeMillis() - start);
            return allEngineEventOne;
        });

        //异步查询路径id
        CompletableFuture<List<VNodeQualityEventInfo>> engineHistoryEventFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VNodeQualityEventInfo> allEngineEventTwo = snmpHealthMapper.findHistoryAllEngineEventByIds(null, startTimeLong, endTimeLong);
            if (CollectionUtils.isEmpty(allEngineEventTwo)) {
                return Collections.EMPTY_LIST;
            }
            allEngineEventTwo = allEngineEventTwo.stream().filter(vNodeQualityEventInfo -> {
                return taskIds.contains(vNodeQualityEventInfo.getBizDataId());
            }).collect(Collectors.toList());
            logger.info("findHistoryAllEngineEventByIds--花费时间：{}", System.currentTimeMillis() - start);
            return allEngineEventTwo;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineEventFuture, engineHistoryEventFuture).join();

        List<VNodeQualityEventInfo> allEngineEventTwo;
        List<VNodeQualityEventInfo> allEngineEventOne;
        try {
            allEngineEventOne = engineEventFuture.get();
            allEngineEventTwo = engineHistoryEventFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        List<VNodeQualityEventInfo> allEngineEvent = Lists.newLinkedList();

        if (!CollectionUtils.isEmpty(allEngineEventOne)) {
            allEngineEvent.addAll(allEngineEventOne);
        }
        if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
            allEngineEvent.addAll(allEngineEventTwo);
        }

        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = Maps.newLinkedHashMap();

        if (!CollectionUtils.isEmpty(allEngineEvent)) {
            for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                try {
                    vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                } catch (Exception e) {

                }
                vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                allEngineEventMap.putIfAbsent(vNodeQualityEventInfo.getBizDataId(), Lists.newLinkedList());
                allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId()).add(vNodeQualityEventInfo);
            }
        }
        return allEngineEventMap;
    }
}
