package com.wdkj.plugs.rpquality.service.impl;

import cn.hutool.core.map.MapUtil;
import com.alibaba.excel.EasyExcel;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.excel.MyWriteHandler;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.po.ExtractDialQualityData;
import com.wdkj.plugs.model.po.VSnmpRunTime;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.excel.InterruptEventExport;
import com.wdkj.plugs.model.vo.excel.InterruptFaultExport;
import com.wdkj.plugs.rpquality.dao.click.IClickSnmpQualityDao;
import com.wdkj.plugs.rpquality.dao.mysql.ISnmpQualityDao;
import com.wdkj.plugs.rpquality.service.ISnmpQualityHandleService;
import com.wdkj.plugs.rpquality.service.ISnmpQualityService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.ExportEnum;
import com.wdkj.plugs.utils.enu.SnmpEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.excel.AbstractExcelExporter;
import com.wdkj.plugs.utils.excel.ExportEntity;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
public class SnmpQualityServiceImpl implements ISnmpQualityService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SnmpQualityServiceImpl.class);
    @Autowired
    private ISnmpQualityDao snmpQualityMapper;
    @Autowired
    private IClickSnmpQualityDao clickSnmpQualityDao;

    @Resource
    private ISnmpQualityHandleService snmpQualityHandleService;

    private static NumberFormat numberFormat = NumberFormat.getInstance();
    //时间类型1：中断，2:劣化
    final Integer brokenType = 1;
    final Integer degradationType = 2;//统计图

    @Override
    public VSnmpQualityMap selectDatas(SnmpQualityQuery snmpQualityQuery) throws ParseException {
        VSnmpQualityMap vSnmpQualityMap = new VSnmpQualityMap();
        vSnmpQualityMap.setSnmpGraph(this.getSnmpNumber(snmpQualityQuery));
        vSnmpQualityMap.setSnmpBrokenTOPN(this.findSnmpBrokenTop(snmpQualityQuery));
        vSnmpQualityMap.setSnmpDegradationTOPN(this.findSnmpDegradationTop(snmpQualityQuery));
        return vSnmpQualityMap;
    }


    /**
     * 2.查询中继统计指标
     */
    @Override
    public VSnmpQualityMap selectLinkCountIndexData(Integer pageNo, Integer pageSize, SnmpQualityQuery snmpQualityQuery) throws ParseException {


        VSnmpQualityMap resultMap = new VSnmpQualityMap();
        resultMap.setPages(Collections.EMPTY_LIST);
        resultMap.setSnmpBrokenTOPN(Collections.EMPTY_LIST);
        resultMap.setSnmpDegradationTOPN(Collections.EMPTY_LIST);
        resultMap.setSnmpGraph(new VSnmpGraph());

        //根据条件获取拨测任务
        if (null != snmpQualityQuery.getGroupId()) {
            snmpQualityQuery.setGroupIdStr(String.valueOf(snmpQualityQuery.getGroupId()));
        }

        snmpQualityQuery.setQueryStartTimeLong(DateUtil.dateToStampTwo(snmpQualityQuery.getStartTime()));
        snmpQualityQuery.setQueryEndTimeLong(DateUtil.dateToStampTwo(snmpQualityQuery.getEndTime()));

        //异步查询根据条件获取中继任务
        CompletableFuture<List<Map<String, Object>>> taskSnmpQualityFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Map<String, Object>> tasks = snmpQualityMapper.getSnmpAndLink2Temp(snmpQualityQuery);
            logger.info("中继信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(tasks)) {
                return tasks;
            }
            return Collections.emptyList();
        });

        //异步查询组织信息
        CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<OrgVo> orgVos = snmpQualityMapper.findSysOrgByOrgIds(null);
            logger.info("中继信息组织信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(orgVos)) {
                return orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
            }
            return Collections.emptyMap();
        });
        /**
         * 查询抽取的事件/告警数据
         */
        CompletableFuture<List<ExtractDialQualityData>>  extractFuture = CompletableFuture.supplyAsync(() -> {
            List<ExtractDialQualityData> extractDialQualityDatas = new LinkedList<>();
            Long startTimeLong = DateUtil.dateToStampTwo(snmpQualityQuery.getStartTime());
            Long endTimeLong = DateUtil.dateToStampTwo(snmpQualityQuery.getEndTime());
            if (TypeEnum.TYPE1.code() == snmpQualityQuery.getType()) {//事件
                extractDialQualityDatas = snmpQualityMapper.findEventExtractDialQualityData(startTimeLong, endTimeLong);
            } else {
                extractDialQualityDatas = snmpQualityMapper.findAlarmExtractDialQualityData(startTimeLong, endTimeLong);
            }
            return extractDialQualityDatas;
        });

        // 等待查询完成
        CompletableFuture.allOf(taskSnmpQualityFuture, orgMapFuture,extractFuture).join();
        List<Map<String, Object>> taskListTemp;
        Map<Integer, String> orgMap;
        List<ExtractDialQualityData> extractDialQualityDatas;
        try {
            taskListTemp = taskSnmpQualityFuture.get();
            orgMap = orgMapFuture.get();
            extractDialQualityDatas = extractFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        if (CollectionUtils.isEmpty(taskListTemp)) {
            return resultMap;
        }

        Map<Integer, Map<String, Object>> taskCacheMap = new LinkedHashMap<>(taskListTemp.size());
        taskListTemp.forEach(item -> {
            Integer id = MapUtil.getInt(item, "id", -1);
            Integer orgId = MapUtil.getInt(item, "orgId", -1);
            item.put("orgName", orgMap.getOrDefault(orgId, null));
            taskCacheMap.put(id, item);
        });

        snmpQualityQuery.setTaskIds(Lists.newArrayList(taskCacheMap.keySet()));

        String fieldName = "";
        if (StringUtils.isNotEmpty(snmpQualityQuery.getFieldName())) {
            fieldName = snmpQualityQuery.getFieldName();
            snmpQualityQuery.setFieldName(null);
        }

        SnmpQualityQueryServiceAdapterImpl queryService = new SnmpQualityQueryServiceAdapterImpl(snmpQualityMapper, clickSnmpQualityDao);
        long start = System.currentTimeMillis();
        queryService.execQuery(snmpQualityQuery);
        logger.info("中继信息路径信息信息查询耗时 -- execQuery :{} ,", (System.currentTimeMillis() - start));

        List<VSnmpQualityInfo> pages = queryService.getPages();
        //异步查询
        /*CompletableFuture<Map<Integer, List<VNodeQualityEventInfo>>> engineEventMapFuture = CompletableFuture.supplyAsync(() -> {
            //处理获取所有得事件和告警事件数据
            List<Integer> allIds = pages.stream().map(da -> da.getId()).distinct().collect(Collectors.toList());
            if (CollectionUtils.isEmpty(allIds)) {
                return Collections.EMPTY_MAP;
            }
            long startT = System.currentTimeMillis();
            Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(snmpQualityQuery.getType(), allIds, snmpQualityQuery.getStartTime(), snmpQualityQuery.getEndTime());
            logger.info("中继信息路径信息信息--- handleAllEngineEventMap 查询耗时 , {}", (System.currentTimeMillis() - startT));
            return allEngineEventMap;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineEventMapFuture).join();
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap;
        try {
            allEngineEventMap = engineEventMapFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }*/
        Map<Integer, ExtractDialQualityData> nodeMap = getExtractDialQualityDataMap(extractDialQualityDatas);

        List<VSnmpRunTime> runTimes = queryService.getRunTimes();
        Map<Integer, VSnmpRunTime> runTimeTaskMap = runTimes.stream().collect(Collectors.toMap(VSnmpRunTime::getTaskId, t -> t));

        for (VSnmpQualityInfo info : pages) {
            Integer id = info.getId();
            //处理事件/故障次数
            /*List<VNodeQualityEventInfo> vNodeQualityEventInfos = allEngineEventMap.getOrDefault(info.getId(), Lists.newArrayList());
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            //时延劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
            //丢包劣化
            List<VNodeQualityEventInfo> packetLossDegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());

            //中断次数
            info.setBrokenCount(null == brokenEvens ? 0 : brokenEvens.size());

            //时延劣化次数
            if (0 == info.getInferTimeCountNum()) {
                info.setTotalDegrCount(0);
            } else {
                //劣化次数
                info.setTotalDegrCount(null == degradationEvens ? 0 : degradationEvens.size());
            }
            //丢包劣化次数
            if (0 == info.getPacketLossDegradationDuration()) {
                info.setPacketLossDegradationCount(0);
            } else {
                //丢包劣化次数
                info.setPacketLossDegradationCount(null == packetLossDegradationEvens ? 0 : packetLossDegradationEvens.size());
            }*/
            ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(info.getId(),null);
            info.setBrokenCount(0);
            // 时延劣化次数
            if (0 == info.getInferTimeCountNum()) {
                info.setTotalDegrCount(0);
            }
            // 丢包劣化次数
            if (0 == info.getPacketLossDegradationDuration()) {
                info.setPacketLossDegradationCount(0);
            }
            if(null != extractDialQualityData){
                //中断次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getBreakIds())) {
                    Long brokenCount = extractDialQualityData.getBreakIds().stream().distinct().count();
                    info.setBrokenCount(brokenCount.intValue());
                }
                // 时延劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getDegIds())) {
                    Long degCount = extractDialQualityData.getDegIds().stream().distinct().count();
                    info.setTotalDegrCount(degCount.intValue());
                }
                //丢包劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getLoseIds())) {
                    Long loseCount = extractDialQualityData.getLoseIds().stream().distinct().count();
                    info.setPacketLossDegradationCount(loseCount.intValue());
                }

            }
            //处理事件/故障次数为0时，时长也为0
            //中继
            if (null == info.getBrokenCount() || 0 == info.getBrokenCount()) {
                info.setInterruptTimeCountNum(0);
                info.setAvgBrokenLongTime(0L);
            }
            //时延劣化
            if (null == info.getTotalDegrCount() || 0 == info.getTotalDegrCount()) {
                info.setInferTimeCountNum(0);
                info.setAvgDegrLongTime(0L);
            }
            //丢包劣化
            if (null == info.getPacketLossDegradationCount() || 0 == info.getPacketLossDegradationCount()) {
                info.setPacketLossDegradationDuration(0L);
                info.setAvgPacketLossDegradationTime(0L);
            }
            // 设置运行时长、优良率、可用率
            VSnmpRunTime runTimeTask = runTimeTaskMap.get(id);
            if (null != runTimeTask) {
                double runTime = null != runTimeTask.getRunTime() ? runTimeTask.getRunTime().doubleValue() : 0d;
                // 中断
                double brokenDuration = null != info.getInterruptTimeCountNum() ? info.getInterruptTimeCountNum().doubleValue() : 0d;
                // 时延劣化
                /*double degradationDuration = null != info.getInferTimeCountNum() ? info.getInferTimeCountNum().doubleValue() : 0d;
                // 丢包劣化
                double packetLossDegradation = null != info.getPacketLossDegradationDuration() ? info.getPacketLossDegradationDuration().doubleValue() : 0d;*/

                double totalInferTimeCountNum = null != info.getTotalInferTimeCountNum() ? info.getTotalInferTimeCountNum().doubleValue() : 0d;

                double goodRateValue = ((runTime - brokenDuration - totalInferTimeCountNum) / runTime) * 100d;
                double useableRateValue = ((runTime - brokenDuration) / runTime) * 100d;
                //优良率
                BigDecimal goodRateBigDecimal = new BigDecimal(goodRateValue);
                double goodRate = goodRateBigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                //可用率
                BigDecimal useableRateBigDecimal = new BigDecimal(useableRateValue);
                double useableRate = useableRateBigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();

                info.setGoodRateSort(RateUtils.processRate(goodRate));
                info.setUsableRateSort(RateUtils.processRate(useableRate));
                info.setGoodRate(info.getGoodRateSort() == null ? null : info.getGoodRateSort().toString());
                info.setUsableRate(info.getUsableRateSort() == null ? null : info.getUsableRateSort().toString());

            }


            // 设置其他的数据
            Map<String, Object> taskMap = taskCacheMap.getOrDefault(id, null);
            if (Objects.nonNull(taskMap)) {
                info.setLinkId(taskMap.get("linkId") == null ? null : Integer.parseInt(taskMap.get("linkId") + ""));
                info.setSourceName(taskMap.get("repeatName") == null ? null : taskMap.get("repeatName") + "");
                // 替换用户输入的值
                info.setDevIp(taskMap.get("showDevIp") == null ? null : taskMap.get("showDevIp") + "");
                info.setSourceIp(taskMap.get("showSourceIp") == null ? null : taskMap.get("showSourceIp") + "");
                info.setDestIp(taskMap.get("showDestIp") == null ? null : taskMap.get("showDestIp") + "");
                info.setDestDevIp(taskMap.get("showPeerIp") == null ? null : taskMap.get("showPeerIp").toString());

                info.setDestName(taskMap.get("destName") == null ? null : taskMap.get("destName") + "");
                info.setOrgName(taskMap.get("orgName") == null ? null : taskMap.get("orgName") + "");
                info.setOrgId(taskMap.get("orgId") == null ? null : Integer.parseInt(taskMap.get("orgId").toString()));
                info.setDevName(taskMap.get("devName") == null ? null : taskMap.get("devName").toString());
                info.setDestDevName(taskMap.get("peerName") == null ? null : taskMap.get("peerName").toString());
                info.setDevFactory(taskMap.get("devFactory") == null ? null : taskMap.get("devFactory").toString());
                info.setDestDevFactory(taskMap.get("peerFactory") == null ? null : taskMap.get("peerFactory").toString());
                info.setDevPort(taskMap.get("devPort") == null ? null : taskMap.get("devPort").toString());
                info.setDestDevPort(taskMap.get("peerPort") == null ? null : taskMap.get("peerPort").toString());
                info.setSrcName(taskMap.get("srcName") == null ? null : taskMap.get("srcName").toString());
            }

            if (null != info.getInterruptTimeCountNum()) {
                if(null == info.getBrokenCount()){
                    info.setBrokenCount(0);
                }
                info.setAvgBrokenLongTime((long) (info.getBrokenCount() > 0 ? (info.getInterruptTimeCountNum() / info.getBrokenCount()) : 0));
                if (info.getInterruptTimeCountNum() > 0) {
                    info.setBrokenNumTaskId(info.getId());
                }
            }
            if (null != info.getInferTimeCountNum()) {
                if(null == info.getTotalDegrCount()){
                    info.setTotalDegrCount(0);
                }
                info.setAvgDegrLongTime((long) (info.getTotalDegrCount() > 0 ? (info.getInferTimeCountNum() / info.getTotalDegrCount()) : 0));
                if (info.getInferTimeCountNum() > 0) {
                    info.setDegradationNumTaskId(info.getId());
                }
            }

            if (null != info.getPacketLossDegradationDuration()) {
                if(null == info.getPacketLossDegradationCount()){
                    info.setPacketLossDegradationCount(0);
                }
                info.setAvgPacketLossDegradationTime((long) (info.getPacketLossDegradationCount() > 0 ? (info.getPacketLossDegradationDuration() / info.getPacketLossDegradationCount()) : 0));
                if (info.getPacketLossDegradationDuration() > 0) {
                    info.setPacketLossDegradationNumTaskId(info.getId());
                }
            }

            // 故障类型查询:1：中断 2：时延劣化 3：丢包劣化 ，4 时延丢包劣化
            Integer faultType = snmpQualityQuery.getFaultType();
            if (Objects.nonNull(faultType)) {
                Long faultTypeResult = null;
                if (TypeEnum.TYPE1.code() == faultType) {
                    faultTypeResult = Long.valueOf(info.getInterruptTimeCountNum());
                } else if (TypeEnum.TYPE2.code() == faultType) {
                    faultTypeResult = Long.valueOf(info.getInferTimeCountNum());
                } else if (TypeEnum.TYPE3.code() == faultType) {
                    faultTypeResult = info.getPacketLossDegradationDuration();
                }
                // 等于空，就直接不返回到前端
                if (Objects.isNull(faultTypeResult) || faultTypeResult == 0) {
                    continue;
                }
            }
            // 判断查询条件
            // 是否符合条件(是否包含关键字)
            if (queryService.matchKeyWord(snmpQualityQuery.getKeyword(), info)) {
                info.setKeywordQuery(true);
            }
            ;
        }

        // 当中断时长和劣化时长同时为0或者为空时过滤掉
        List<VSnmpQualityInfo> pageData = pages.stream().filter(info -> {
            return Objects.nonNull(info.getBrokenNumTaskId()) ||
                    Objects.nonNull(info.getDegradationNumTaskId()) ||
                    Objects.nonNull(info.getPacketLossDegradationNumTaskId());
        }).filter(info -> info.isKeywordQuery()).collect(Collectors.toList());

        List<VSnmpQualityInfo> lists = sortVnodeQualityInfo(fieldName, snmpQualityQuery.getOrderBy(), pageData);
        if (!snmpQualityQuery.isExportState()) {
            List<Integer> ids = Lists.newArrayList(taskCacheMap.keySet());
            handleTopAndStatistic(snmpQualityQuery, resultMap, ids, pages);
        }
        List<VSnmpQualityInfo> resultList = CollectionUtils.isEmpty(lists) ? Collections.EMPTY_LIST : lists.stream().skip((pageNo - 1) * pageSize).limit(pageSize).collect(Collectors.toList());

        Paginator paginator = new Paginator(pageNo, pageSize, lists.size());

        MyPage myPage = new MyPage();
        myPage.setCurrent(paginator.getPage());
        myPage.setPages(paginator.getTotalPages());
        myPage.setRecords(resultList);
        myPage.setSize(pageSize);
        myPage.setTotal(paginator.getTotalCount());

        resultMap.setPages(myPage);

        return resultMap;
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
    /**
     * 处理top和环形统计数据
     *
     * @param query
     * @param qualityMap
     * @param ids
     * @param resPagesList
     */
    private void handleTopAndStatistic(SnmpQualityQuery query,
                                       VSnmpQualityMap qualityMap,
                                       List<Integer> ids,
                                       List<VSnmpQualityInfo> resPagesList) {


        List<VSnmpQualityInfo> vSnmpQualityInfos = Lists.newArrayList(resPagesList);

        Set<Integer> brokenNumTaskIds = new HashSet<>(resPagesList.size());
        Set<Integer> degradationNumTaskIds = new HashSet<>(resPagesList.size());
        // 劣化吧 时延劣化 和 丢包劣化 加起来。
        vSnmpQualityInfos.forEach(vSnmpQualityInfo -> {

            Integer inferTimeCountNum = Objects.isNull(vSnmpQualityInfo.getInferTimeCountNum()) ? 0 : vSnmpQualityInfo.getInferTimeCountNum();
            Integer totalDegrCount = Objects.isNull(vSnmpQualityInfo.getTotalDegrCount()) ? 0 : vSnmpQualityInfo.getTotalDegrCount();

            Long packetLossDegradationDuration = Objects.isNull(vSnmpQualityInfo.getPacketLossDegradationDuration()) ? 0 : vSnmpQualityInfo.getPacketLossDegradationDuration();
            Integer packetLossDegradationCount = Objects.isNull(vSnmpQualityInfo.getPacketLossDegradationCount()) ? 0 : vSnmpQualityInfo.getPacketLossDegradationCount();

            // 加上劣化次数
            vSnmpQualityInfo.setTotalInferCount(totalDegrCount + packetLossDegradationCount);
            if (null == vSnmpQualityInfo.getTotalInferCount() || 0 == vSnmpQualityInfo.getTotalInferCount()) {
                vSnmpQualityInfo.setTotalInferTimeCountNum(0);
            }
            // 加上劣化时长
            /*vSnmpQualityInfo.setTotalInferTimeCountNum(inferTimeCountNum + packetLossDegradationDuration.intValue());*/

            Integer brokenNumTaskId = vSnmpQualityInfo.getBrokenNumTaskId();
            if (Objects.nonNull(brokenNumTaskId)) {
                brokenNumTaskIds.add(brokenNumTaskId);
            }

            Integer degradationNumTaskId = vSnmpQualityInfo.getDegradationNumTaskId();
            if (Objects.nonNull(degradationNumTaskId)) {
                degradationNumTaskIds.add(degradationNumTaskId);
            }

            Integer packetLossDegradationNumTaskId = vSnmpQualityInfo.getPacketLossDegradationNumTaskId();
            if (Objects.nonNull(packetLossDegradationNumTaskId)) {
                degradationNumTaskIds.add(packetLossDegradationNumTaskId);
            }
        });

        // 中断的统计
        List<VSnmpQualityInfo> brokenVTaskAnalysisInfoList = vSnmpQualityInfos.stream()
                .filter(top -> null != top.getInterruptTimeCountNum() && top.getInterruptTimeCountNum() > 0)
                .sorted(Comparator.comparing(VSnmpQualityInfo::getInterruptTimeCountNum,
                        Comparator.nullsFirst(Integer::compareTo)).reversed().thenComparing(VSnmpQualityInfo::getId)
                ).limit(5).collect(Collectors.toList());

        List<VSnmpBrokenTOPN> brokenVTaskAnalysisTopList = new ArrayList<>();
        List<VSnmpDegradationTOPN> degradationVTaskAnalysisTopList = new ArrayList<>();
        for (VSnmpQualityInfo brokenVTaskAnalysisInfo : brokenVTaskAnalysisInfoList) {

            VSnmpBrokenTOPN newVTaskAnalysisTop = new VSnmpBrokenTOPN();
            newVTaskAnalysisTop.setDestName(brokenVTaskAnalysisInfo.getDestName());
            newVTaskAnalysisTop.setSourceName(brokenVTaskAnalysisInfo.getSourceName());
            newVTaskAnalysisTop.setDestIp(brokenVTaskAnalysisInfo.getDestIp());
            newVTaskAnalysisTop.setId(brokenVTaskAnalysisInfo.getId());
            newVTaskAnalysisTop.setSourceIp(brokenVTaskAnalysisInfo.getSourceIp());
            newVTaskAnalysisTop.setInterruptCount(brokenVTaskAnalysisInfo.getBrokenCount());
            newVTaskAnalysisTop.setInterruptTimeCountNum(null != brokenVTaskAnalysisInfo.getInterruptTimeCountNum() ? brokenVTaskAnalysisInfo.getInterruptTimeCountNum().intValue() : 0);
            //总中断次数为0时，时长也设置成0
            if (null == newVTaskAnalysisTop.getInterruptCount() || 0 == newVTaskAnalysisTop.getInterruptCount()) {
                newVTaskAnalysisTop.setInterruptTimeCountNum(0);
            }
            newVTaskAnalysisTop.setLinkId(brokenVTaskAnalysisInfo.getLinkId());
            newVTaskAnalysisTop.setOrgId(brokenVTaskAnalysisInfo.getOrgId());
            newVTaskAnalysisTop.setDevIp(brokenVTaskAnalysisInfo.getDevIp());
            newVTaskAnalysisTop.setDestIp(brokenVTaskAnalysisInfo.getDestIp());
            newVTaskAnalysisTop.setDestName(brokenVTaskAnalysisInfo.getDestName());
            Long timel = Long.parseLong((null != brokenVTaskAnalysisInfo.getInterruptTimeCountNum() ? brokenVTaskAnalysisInfo.getInterruptTimeCountNum() : 0) + "");
            newVTaskAnalysisTop.setInterruptTimeCount(DateUtil.secondToTime(timel < 0 ? 0 : timel));
            brokenVTaskAnalysisTopList.add(newVTaskAnalysisTop);
        }

        // 劣化
        List<VSnmpQualityInfo> degradationVTaskAnalysisInfoList = vSnmpQualityInfos.stream()
                .filter(top -> null != top.getTotalInferTimeCountNum() && top.getTotalInferTimeCountNum() > 0)
                .sorted(Comparator.comparing(VSnmpQualityInfo::getTotalInferTimeCountNum,
                        Comparator.nullsFirst(Integer::compareTo)).reversed()
                        .thenComparing(VSnmpQualityInfo::getId)).limit(5).collect(Collectors.toList());

        for (VSnmpQualityInfo degradationVNodeQualityInfo : degradationVTaskAnalysisInfoList) {
            VSnmpDegradationTOPN newVVTaskAnalysisTop = new VSnmpDegradationTOPN();
            newVVTaskAnalysisTop.setSourceName(degradationVNodeQualityInfo.getSourceName());
            newVVTaskAnalysisTop.setDestName(degradationVNodeQualityInfo.getDestName());
            newVVTaskAnalysisTop.setDestIp(degradationVNodeQualityInfo.getDestIp());
            newVVTaskAnalysisTop.setSourceIp(degradationVNodeQualityInfo.getSourceIp());
            // 总的劣化次数
            newVVTaskAnalysisTop.setInferCount(degradationVNodeQualityInfo.getTotalInferCount());
            newVVTaskAnalysisTop.setInferTimeCountNum(degradationVNodeQualityInfo.getTotalInferTimeCountNum());
            newVVTaskAnalysisTop.setId(degradationVNodeQualityInfo.getId());
            newVVTaskAnalysisTop.setLinkId(degradationVNodeQualityInfo.getLinkId());
            newVVTaskAnalysisTop.setOrgId(degradationVNodeQualityInfo.getOrgId());
            newVVTaskAnalysisTop.setDevIp(degradationVNodeQualityInfo.getDevIp());
            newVVTaskAnalysisTop.setDestIp(degradationVNodeQualityInfo.getDestIp());
            newVVTaskAnalysisTop.setDestName(degradationVNodeQualityInfo.getDestName());

            // 总的劣化次数
            Long timel = Long.parseLong((null != degradationVNodeQualityInfo.getTotalInferTimeCountNum() ? degradationVNodeQualityInfo.getTotalInferTimeCountNum() : 0) + "");
            newVVTaskAnalysisTop.setInferTimeCount(DateUtil.secondToTime(timel < 0 ? 0 : timel));
            //总劣化次数为0时，时长也设置成0
            if (null == newVVTaskAnalysisTop.getInferCount() || 0 == newVVTaskAnalysisTop.getInferCount()) {
                newVVTaskAnalysisTop.setInferTimeCountNum(0);
            }
            degradationVTaskAnalysisTopList.add(newVVTaskAnalysisTop);
        }

        qualityMap.setSnmpBrokenTOPN(brokenVTaskAnalysisTopList);
        qualityMap.setSnmpDegradationTOPN(degradationVTaskAnalysisTopList);

        VSnmpGraph vSnmpGraph = new VSnmpGraph();

        SnmpQualityQuery snmpQualityQuery = new SnmpQualityQuery();
        snmpQualityQuery.setOrgs(query.getOrgs());
        snmpQualityQuery.setOrgIds(query.getOrgIds());
        snmpQualityQuery.setGroupId(query.getGroupId());
        snmpQualityQuery.setUserId(query.getUserId());

        List<Integer> tasksAll = snmpQualityMapper.getSnmpNumber(snmpQualityQuery);

        vSnmpGraph.setTotal(tasksAll == null ? 0 : tasksAll.size());

        vSnmpGraph.setInterruptCount(brokenNumTaskIds.size());
        vSnmpGraph.setInferCount(degradationNumTaskIds.size());

        List<Integer> allErroeLinkIds = new ArrayList<>();
        if (null != brokenNumTaskIds && brokenNumTaskIds.size() > 0) {
            allErroeLinkIds.addAll(Lists.newArrayList(brokenNumTaskIds));
        }
        if (null != degradationNumTaskIds && degradationNumTaskIds.size() > 0) {
            allErroeLinkIds.addAll(Lists.newArrayList(degradationNumTaskIds));
        }
        Long errorNodeNum = allErroeLinkIds.stream().distinct().count();
        vSnmpGraph.setNormalCount((ids.size() - errorNodeNum.intValue()) < 0 ? 0 : (ids.size() - errorNodeNum.intValue()));
        //计算百分比
        vSnmpGraph.setTotal(ids.size());
        Integer total = vSnmpGraph.getTotal();
        total = total == null ? 0 : total;

        if (vSnmpGraph.getInterruptCount() != null) {
            vSnmpGraph.setInterruptPercent(PercentUtils.getPercent(vSnmpGraph.getInterruptCount(), total));
        }

        if (vSnmpGraph.getInferCount() != null) {
            vSnmpGraph.setInferPercent(PercentUtils.getPercent(vSnmpGraph.getInferCount(), total));
        }

        if (vSnmpGraph.getNormalCount() != null) {
            vSnmpGraph.setNormalPercent(PercentUtils.getPercent(vSnmpGraph.getNormalCount(), total));
        } else {
            vSnmpGraph.setNormalPercent("0");
        }

        qualityMap.setSnmpGraph(vSnmpGraph);
    }


    /**
     * 排序
     *
     * @param fieldName
     * @param orderBy
     * @param tasks
     * @return
     */
    private List<VSnmpQualityInfo> sortVnodeQualityInfo(String fieldName, String orderBy, List<VSnmpQualityInfo> tasks) {

        List<VSnmpQualityInfo> resTasks = new ArrayList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_GOOD_RATE:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getGoodRateSort, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getGoodRateSort, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_USEABLE_RATE:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getUsableRateSort, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getUsableRateSort, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_COUNT:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getBrokenCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getBrokenCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.SNMP_ANALYSIS_TABLE_SORT_FIELD_BROKEN_DURATION:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getInterruptTimeCountNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getInterruptTimeCountNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.SNMP_ANALYSIS_TABLE_SORT_FIELD_AVG_DEGRADATION_TIME:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getAvgBrokenLongTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getAvgBrokenLongTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "totalDegrCount":
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getTotalDegrCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getTotalDegrCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case "avgDegrLongTime":
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getAvgDegrLongTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getAvgDegrLongTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.SNMP_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getInferTimeCountNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getInferTimeCountNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_COUNT:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getPacketLossDegradationCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getPacketLossDegradationCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_PACKET_LOSS_DEGRADATION_TIME:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getAvgPacketLossDegradationTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getAvgPacketLossDegradationTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_DURATION:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getPacketLossDegradationDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSnmpQualityInfo::getPacketLossDegradationDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                default:
                    resTasks = tasks;
                    break;
            }
        } else {
            resTasks = tasks;
        }
        return resTasks;
    }

    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(Integer type, List<Integer> taskIds, String startTime, String endTime) {
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_MAP;
        }
        List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = Maps.newLinkedHashMap();
        Long startTimeLong = DateUtil.dateToStampTwo(startTime);
        Long endTimeLong = DateUtil.dateToStampTwo(endTime);
        if (TypeEnum.TYPE1.code() == type) {
            // 事件
            //异步查询
            CompletableFuture<List<VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventOne = snmpQualityMapper.findNewAllEngineEventByIds(null, startTimeLong, endTimeLong);
                if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                    allEngineEventOne = allEngineEventOne.stream().filter(vNodeQualityEventInfo -> {
                        return taskIds.contains(vNodeQualityEventInfo.getBizDataId());
                    }).collect(Collectors.toList());
                }
                logger.info("中继信息路径信息信息查询耗时 -- findNewAllEngineEventByIds :{} ,", (System.currentTimeMillis() - start));
                return allEngineEventOne;
            });

            //异步查询
            CompletableFuture<List<VNodeQualityEventInfo>> historyEngineEventFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventTwo = snmpQualityMapper.findHistoryAllEngineEventByIds(null, startTimeLong, endTimeLong);
                if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                    allEngineEventTwo = allEngineEventTwo.stream().filter(vNodeQualityEventInfo -> {
                        return taskIds.contains(vNodeQualityEventInfo.getBizDataId());
                    }).collect(Collectors.toList());
                }
                logger.info("中继信息路径信息信息查询耗时 -- findHistoryAllEngineEventByIds :{} ,", (System.currentTimeMillis() - start));
                return allEngineEventTwo;
            });

            // 等待查询完成
            CompletableFuture.allOf(engineEventFuture, historyEngineEventFuture).join();

            try {
                List<VNodeQualityEventInfo> allEngineEventOne = engineEventFuture.get();
                List<VNodeQualityEventInfo> allEngineEventTwo = historyEngineEventFuture.get();
                if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                    allEngineEvent.addAll(allEngineEventOne);
                }
                if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                    allEngineEvent.addAll(allEngineEventTwo);
                }
            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }

        } else {
            // 故障

            //第一步根据时间查询产生的事件表engine_event
            //异步查询
            CompletableFuture<List<VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventOne = snmpQualityMapper.findEngineEventData(null, startTimeLong, endTimeLong);
                if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                    allEngineEventOne = allEngineEventOne.stream().filter(vNodeQualityEventInfo -> {
                        return taskIds.contains(vNodeQualityEventInfo.getBizDataId());
                    }).collect(Collectors.toList());
                }
                logger.info("中继信息路径信息信息查询耗时 -- findEngineEventData :{} ,", (System.currentTimeMillis() - start));
                return allEngineEventOne;
            });

            //异步查询
            CompletableFuture<List<VNodeQualityEventInfo>> historyEngineEventFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventTwo = snmpQualityMapper.findHistoryEngineEventData(null, startTimeLong, endTimeLong);
                if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                    allEngineEventTwo = allEngineEventTwo.stream().filter(vNodeQualityEventInfo -> {
                        return taskIds.contains(vNodeQualityEventInfo.getBizDataId());
                    }).collect(Collectors.toList());
                }
                logger.info("中继信息路径信息信息查询耗时 -- findHistoryEngineEventData :{} ,", (System.currentTimeMillis() - start));
                return allEngineEventTwo;
            });


            // 等待查询完成
            CompletableFuture.allOf(engineEventFuture, historyEngineEventFuture).join();
            Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap = Maps.newLinkedHashMap();
            try {
                List<VNodeQualityEventInfo> allEngineEventData = engineEventFuture.get();
                List<VNodeQualityEventInfo> allEngineEventDataHistory = historyEngineEventFuture.get();
                if (!CollectionUtils.isEmpty(allEngineEventData)) {
                    for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEventData) {
                        engineEventDataAllMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
                    }
                }
                if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
                    for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEventDataHistory) {
                        engineEventDataAllMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
                    }
                }
            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }

            if (CollectionUtils.isEmpty(engineEventDataAllMap)) {
                return Collections.EMPTY_MAP;
            }
            List<Integer> eventIds = Lists.newArrayList(engineEventDataAllMap.keySet());
            //第二步根据事件类型查询告警故障表engine_alarm_derive
            //事件
            List<String> eventIdDataMap = new LinkedList<>();
            Lists.partition(eventIds, FIGURE_3600).forEach(ids -> {
                String eventIdStr = org.apache.commons.lang3.StringUtils.join(ids, ",");
                eventIdDataMap.add(eventIdStr);
            });

            // 查询故障
            CompletableFuture<List<VNodeQualityEventInfo>> engineAlarmFuture = CompletableFuture.supplyAsync(() -> {
                List<VNodeQualityEventInfo> allEngineAlarmDeriveDataTemp = new LinkedList<>();
                eventIdDataMap.forEach(eventIdAll -> {
                    long start = System.currentTimeMillis();
                    List<VNodeQualityEventInfo> allEngineAlarmDeriveData = snmpQualityMapper.findEngineAlarmDeriveDataByEventStr(eventIdAll);
                    if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
                        allEngineAlarmDeriveDataTemp.addAll(allEngineAlarmDeriveData);
                    }
                    logger.info("中继信息查询耗时 -- findEngineAlarmDeriveData :{} ,", (System.currentTimeMillis() - start));
                });
                return allEngineAlarmDeriveDataTemp;
            });

            CompletableFuture<List<VNodeQualityEventInfo>> historyEngineAlarmFuture = CompletableFuture.supplyAsync(() -> {
                List<VNodeQualityEventInfo> allEngineAlarmDeriveDataTemp = new LinkedList<>();
                eventIdDataMap.forEach(eventIdAll -> {
                    long start = System.currentTimeMillis();
                    List<VNodeQualityEventInfo> allEngineAlarmDeriveData = snmpQualityMapper.findHistoryEngineAlarmDeriveDataByEventStr(eventIdAll);
                    if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
                        allEngineAlarmDeriveDataTemp.addAll(allEngineAlarmDeriveData);
                    }
                    logger.info("中继信息查询耗时 -- findHistoryEngineAlarmDeriveData :{} ,", (System.currentTimeMillis() - start));
                });
                return allEngineAlarmDeriveDataTemp;
            });

            // 等待查询完成
            CompletableFuture.allOf(engineAlarmFuture, historyEngineAlarmFuture).join();
            try {
                List<VNodeQualityEventInfo> allEngineAlarmDeriveData = engineAlarmFuture.get();
                List<VNodeQualityEventInfo> allEngineAlarmDeriveDataHistory = historyEngineAlarmFuture.get();

                if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
                    VNodeQualityEventInfo newVNodeQualityEventInfo = null;
                    for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineAlarmDeriveData) {
                        newVNodeQualityEventInfo = engineEventDataAllMap.get(vNodeQualityEventInfo.getEventId());
                        if (null != newVNodeQualityEventInfo) {
                            newVNodeQualityEventInfo.setId(vNodeQualityEventInfo.getId());
                            newVNodeQualityEventInfo.setBizDataId(vNodeQualityEventInfo.getBizDataId());
                            allEngineEvent.add(newVNodeQualityEventInfo);
                        }
                    }
                }

                if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
                    VNodeQualityEventInfo newVNodeQualityEventInfo = null;
                    for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineAlarmDeriveDataHistory) {
                        newVNodeQualityEventInfo = engineEventDataAllMap.get(vNodeQualityEventInfo.getEventId());
                        if (null != newVNodeQualityEventInfo) {
                            newVNodeQualityEventInfo.setId(vNodeQualityEventInfo.getId());
                            newVNodeQualityEventInfo.setBizDataId(vNodeQualityEventInfo.getBizDataId());
                            allEngineEvent.add(newVNodeQualityEventInfo);
                        }
                    }
                }
            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }
        }
        if (!CollectionUtils.isEmpty(allEngineEvent)) {
            for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                try {
                    vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                } catch (Exception e) {

                }
                vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                if (null == allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId())) {
                    List<VNodeQualityEventInfo> list = new ArrayList<>();
                    list.add(vNodeQualityEventInfo);
                    allEngineEventMap.put(vNodeQualityEventInfo.getBizDataId(), list);
                } else {
                    allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId()).add(vNodeQualityEventInfo);
                }
            }
        }
        return allEngineEventMap;
    }

    /**
     * 中断事件时间求合并时间段，比如中断1是4到10分钟，中断2是3到9分钟，中断时间合并为3到10分钟
     *
     * @param nodeQualityEventInfos
     * @return
     * @throws ParseException
     */
    public static List<VNodeQualityEventInfo> handleBrokenStartAndEndTime(List<VNodeQualityEventInfo> nodeQualityEventInfos) throws ParseException {
        if (null == nodeQualityEventInfos || nodeQualityEventInfos.size() == 0) {
            return null;
        }
        nodeQualityEventInfos = nodeQualityEventInfos.stream().sorted(Comparator.comparing(VNodeQualityEventInfo::getStartTsStamp)).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> groupMap = nodeQualityEventInfos.stream().collect(Collectors.groupingBy(p -> 0));
        List<VNodeQualityEventInfo> resNodeQualityEventInfos = new ArrayList<>();
        groupMap.forEach((linkId, list) -> {
            Map dateMap = new ConcurrentSkipListMap<>();
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            for (VNodeQualityEventInfo vNodeQualityEventInfo : list) {
                Date startTime = null;
                Date endTime = null;
                try {
                    startTime = simpleDateFormat.parse(vNodeQualityEventInfo.getStartTs());
                    endTime = simpleDateFormat.parse(vNodeQualityEventInfo.getLastActiveTs());
                } catch (ParseException e) {
                    e.printStackTrace();
                }
                if (startTime.after(endTime)) continue;
                if (null == dateMap || dateMap.size() == 0) {
                    dateMap.put(startTime, endTime);
                    continue;
                }
                //TreeMap能自动根据Key排序，只需要合并交集
                //1、有交集则合并
                //2、没有交集则添加
                Iterator iterator = dateMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry entry = (Map.Entry) iterator.next();
                    Date start = (Date) entry.getKey();
                    Date end = (Date) entry.getValue();
                    if (startTime.before(start) && (endTime.after(start) ||
                            endTime.equals(start)) && (endTime.before(end) || endTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(startTime, end);
                    } else if (startTime.before(start) && endTime.after(end)) {
                        iterator.remove();
                        dateMap.put(startTime, endTime);
                    } else if (endTime.after(end) && (startTime.after(start) ||
                            startTime.equals(start)) && (startTime.before(end) || startTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(start, endTime);
                    } else if (endTime.before(start) || startTime.after(end)) {
                        if (!iterator.hasNext())
                            dateMap.put(startTime, endTime);
                    }
                }
            }
            Iterator<Map.Entry<Date, Date>> entries = dateMap.entrySet().iterator();
            List<VNodeQualityEventInfo> mixedNodeQualityEventInfos = new ArrayList<>();
            while (entries.hasNext()) {
                Map.Entry<Date, Date> entry = entries.next();
                Date mapKey = entry.getKey();
                Date mapValue = entry.getValue();
                VNodeQualityEventInfo vNodeQualityEventInfo = new VNodeQualityEventInfo();
                vNodeQualityEventInfo.setStartTs(simpleDateFormat.format(mapKey));
                vNodeQualityEventInfo.setLastActiveTs(simpleDateFormat.format(mapValue));
                vNodeQualityEventInfo.setLinkId(linkId);
                mixedNodeQualityEventInfos.add(vNodeQualityEventInfo);
            }
            resNodeQualityEventInfos.addAll(mixedNodeQualityEventInfos);
        });

        return resNodeQualityEventInfos;
    }

    @Override
    public void exportTaskEventList(SnmpQualityQuery taskEventListQuery, HttpServletResponse response) throws IOException {
        TaskExcelExporter taskExcelExporter = new TaskExcelExporter(taskEventListQuery, response);
        taskExcelExporter.export();
    }

    public class TaskExcelExporter extends AbstractExcelExporter<SnmpQualityQuery, PageList<VSnmpEventInfo>> {

        TaskExcelExporter(SnmpQualityQuery query, HttpServletResponse response) {
            super(query, response);
        }

        @Override
        public SnmpQualityQuery prepareData(SnmpQualityQuery entity) {
            entity.setPageNo(1);
            entity.setPageSize(10000);
            return entity;
        }

        @Override
        public PageList<VSnmpEventInfo> queryData(SnmpQualityQuery query) {
            PageList<VSnmpEventInfo> taskEventList = null;
            try {
                taskEventList = (PageList<VSnmpEventInfo>) selectEventData(query.getPageNo(), query.getPageSize(), query, query.getTaskId()).getRecords();
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("获取列表结果集错误=>", e);
            }
            return taskEventList;
        }

        @Override
        public List<? extends ExportEntity> afterData(PageList<VSnmpEventInfo> entity) {
            SnmpQualityQuery query = getQuery();
            Integer type = query.getType();
            boolean isEmpty = false;
            List<ExportEntity> obj = new ArrayList<>();
            if (type == 1) {
                if (!ObjectUtils.isEmpty(entity)) {
                    for (VSnmpEventInfo record : entity) {
                        // 事件
                        InterruptEventExport taskEventExport = new InterruptEventExport();
                        taskEventExport.setStartTs(record.getStartEventTime());
                        taskEventExport.setDurationOfTime(record.getTakeTimeSecond());
                        // 已恢复才设置恢复时间
                        if (record.getEndTime() != null && record.getEventState() != 1) {
                            taskEventExport.setLastActiveTs(String.valueOf(record.getEndTime()));
                        } else {
                            taskEventExport.setLastActiveTs(null);
                        }
                        taskEventExport.setEventTypeName(record.getType());
                        taskEventExport.setRecoveryType(record.getRecoveryType());
                        taskEventExport.setStatus(record.getState());
                        obj.add(taskEventExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new InterruptEventExport());
                    isEmpty = true;
                }
            } else {
                if (!ObjectUtils.isEmpty(entity)) {
                    for (VSnmpEventInfo record : entity) {
                        // 故障
                        InterruptFaultExport taskFaultExport = new InterruptFaultExport();
                        taskFaultExport.setStartTs(record.getStartEventTime());
                        taskFaultExport.setDurationOfTime(record.getTakeTimeSecond());
//                        taskFaultExport.setLastActiveTs(record.getLastActiveTs());
                        // 已恢复才设置恢复时间
                        if (record.getEndTime() != null && record.getEventState() != 1) {
                            taskFaultExport.setLastActiveTs(String.valueOf(record.getEndTime()));
                        } else {
                            taskFaultExport.setLastActiveTs(null);
                        }
                        taskFaultExport.setEventTypeName(record.getType());
                        taskFaultExport.setRecoveryType(record.getRecoveryType());
                        taskFaultExport.setStatus(record.getState());
                        obj.add(taskFaultExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new InterruptFaultExport());
                    isEmpty = true;
                }
            }
            if (!ObjectUtils.isEmpty(obj) && !isEmpty) {
                for (ExportEntity page1 : obj) {
                    if (page1 instanceof InterruptFaultExport) {
                        InterruptFaultExport page = (InterruptFaultExport) page1;
                        if (!ObjectUtils.isEmpty(page.getDurationOfTime())) {
                            page.setDurationTime(timeFormat(page.getDurationOfTime()));
                        }
                        String recoveryType = page.getRecoveryType();
                        if ("0".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_UPGRADE.lable());
                        } else if ("1".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_DOWN.lable());
                        } else if ("2".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_SWITCHING.lable());
                        } else if ("3".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_RECOVERY.lable());
                        } else if ("4".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_OTHER.lable());
                        } else if ("5".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_FAILED_LINK_RECOVERY.lable());
                        }
                        // 转换时间戳
                        if (!ObjectUtils.isEmpty(page.getLastActiveTs())) {
                            String formattedDateTime = convertTimestamp(page.getLastActiveTs());
                            page.setLastActiveTs(formattedDateTime);
                        }
                    } else if (page1 instanceof InterruptEventExport) {
                        InterruptEventExport page = (InterruptEventExport) page1;
                        if (!ObjectUtils.isEmpty(page.getDurationOfTime())) {
                            page.setDurationTime(timeFormat(page.getDurationOfTime()));
                        }
                        String recoveryType = page.getRecoveryType();
                        if ("0".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_UPGRADE.lable());
                        } else if ("1".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_DOWN.lable());
                        } else if ("2".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_SWITCHING.lable());
                        } else if ("3".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_RECOVERY.lable());
                        } else if ("4".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_OTHER.lable());
                        } else if ("5".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_FAILED_LINK_RECOVERY.lable());
                        }
                        // 转换时间戳
                        if (!ObjectUtils.isEmpty(page.getLastActiveTs())) {
                            String formattedDateTime = convertTimestamp(page.getLastActiveTs());
                            page.setLastActiveTs(formattedDateTime);
                        }
                    }
                }
            }
            return obj;
        }

        private String convertTimestamp(String lastActiveTs) {
            Long timestamp = Long.parseLong(lastActiveTs);
            Instant instant = Instant.ofEpochMilli(timestamp * 1000L);
            LocalDateTime localDateTime = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            return localDateTime.format(formatter);
        }

        public String timeFormat(Object scound) {
            Integer seconds = (int) Math.round(Double.parseDouble(scound.toString()));

            if (seconds <= 0) return "";

            long d = seconds / (24 * 3600); // 计算天数
            seconds %= (24 * 3600); // 求余得到剩余秒数

            int h = (int) (seconds / 3600); // 剩余秒数转换为小时
            seconds %= 3600; // 求余得到剩余秒数

            int m = (int) (seconds / 60); // 剩余秒数转换为分钟
            int s = (int) seconds % 60; // 最后剩余的秒数

            if (d != 0) {
                return d + localeMessage.getMessage("common.day") +
                        h + localeMessage.getMessage("analysis.hour") +
                        m + localeMessage.getMessage("nodeQuality.minute") +
                        s + localeMessage.getMessage("common.seconds");
            }
            if (h != 0) {
                return h + localeMessage.getMessage("analysis.hour") +
                        m + localeMessage.getMessage("nodeQuality.minute") +
                        s + localeMessage.getMessage("common.seconds");
            } else if (m != 0) {
                return m + localeMessage.getMessage("nodeQuality.minute") + s + localeMessage.getMessage("common.seconds");
            } else {
                return s + localeMessage.getMessage("common.seconds");
            }
        }


        @Override
        public void writeToFile(List<? extends ExportEntity> entity, HttpServletResponse response) throws IOException {
            // 使用EasyExcel生成Excel文件并将其写入到输出流
            if (entity.get(0) instanceof InterruptEventExport) {
                EasyExcel.write(response.getOutputStream(), InterruptEventExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage))
                        .sheet("Sheet 1")
                        .doWrite((Collection<?>) entity);
            } else if (entity.get(0) instanceof InterruptFaultExport) {
                EasyExcel.write(response.getOutputStream(), InterruptFaultExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite((Collection<?>) entity);
            }
        }


    }


    /**
     * 4.获取单个链路的事件列表
     *
     * @throws Exception
     */
    @Override
    public MyPage<VSnmpEventInfo> selectEventData(Integer pageNo, Integer pageSize,
                                                  SnmpQualityQuery snmpQualityQuery, String taskId) throws Exception {
        if (START_EVENT_TIME.equals(snmpQualityQuery.getFieldName())) {
            snmpQualityQuery.setFieldName("\"startTime\"");
        }
        if (TAKE_TIME_SECOND.equals(snmpQualityQuery.getFieldName())) {
            snmpQualityQuery.setFieldName("\"takeTime\"");
        }
        MyPage<VSnmpEventInfo> myPage = new MyPage<>();
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        //获取初始时间
        String startTimeStr = snmpQualityQuery.getStartTime();
        String endTimeStr = snmpQualityQuery.getEndTime();

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<VSnmpEventInfo> eventInfos;
        //事件
        if (snmpQualityQuery.getType() == 1) {
            eventInfos = snmpQualityHandleService.getEventInfos(pageBounds, taskId, startTimeStr, endTimeStr, snmpQualityQuery.getUserId(), snmpQualityQuery);
            //故障
        } else {
            eventInfos = snmpQualityHandleService.getEventInfosFault(pageBounds, taskId, startTimeStr, endTimeStr, snmpQualityQuery.getUserId(), snmpQualityQuery);
        }

        // 这里的时长 durationOfTime 值，不能查询openGauss的时长，现在查询clickhouse。
        if (!CollectionUtils.isEmpty(eventInfos)) {
            snmpQualityHandleService.durationOfTimeHandle(snmpQualityQuery, eventInfos);
        }

        myPage.setCurrent(eventInfos.getPaginator().getPage());
        myPage.setPages(eventInfos.getPaginator().getTotalPages());
        myPage.setSize(pageSize);
        myPage.setTotal(eventInfos.getPaginator().getTotalCount());

        String dayStr = EnumTypeHandleUtils.getMessage("common.day");
        String hourStr = EnumTypeHandleUtils.getMessage("common.hour");
        String minuteStr = EnumTypeHandleUtils.getMessage("common.minutes");
        String secondStr = EnumTypeHandleUtils.getMessage("common.seconds");

        for (VSnmpEventInfo info : eventInfos) {
            //设置id
            info.setId(info.getEventId() + info.getType());
            //设置事件发生时间
            String startEventTime = changeDate(info.getStartTime());
            info.setStartEventTime(startEventTime);
            String sEventTime = "";
            if (info.getEndTime() == null) {
                sEventTime = simpleDateFormat.format(new Date());
            } else {
                sEventTime = changeDate(info.getEndTime());
            }
            info.setEndEventTime(sEventTime);
            //获取历时时间
            int durationTime = StringUtils.isNotEmpty(info.getTakeTime()) ? Integer.parseInt(info.getTakeTime()) : 0;
            String takeTime = DateUtil.secondToTime(Long.valueOf(durationTime), dayStr, hourStr, minuteStr, secondStr);
            info.setTakeTimeSecond(durationTime);
            info.setTakeTime(takeTime);
            // 导出要使用
            info.setEventState(Integer.valueOf(info.getState()));
            //设置状态和类型
            String linkState = info.getState();
            if ("0".equals(linkState)) {
                info.setState(SnmpEnum.LINK_STATE_RECOVERED.lable());
            } else if ("1".equals(linkState)) {
                info.setState(SnmpEnum.LINK_STATE_FAULT.lable());
            } else if ("2".equals(linkState)) {
                info.setState(SnmpEnum.LINK_STATE_CLEARED.lable());
            }
            String linkType = info.getType();
            if ("1".equals(linkType)) {
                info.setType(SnmpEnum.EVENT_TYPE_BROKEN.lable());
            } else if ("2".equals(linkType)) {
                info.setType(SnmpEnum.EVENT_TYPE_DELAY.lable());
            } else if ("3".equals(linkType)) {
                info.setType(SnmpEnum.EVENT_TYPE_LOSE.lable());
            }
        }
        myPage.setRecords(eventInfos);
        return myPage;
    }

    /**
     * 把秒转换成时间字符串
     *
     * @return
     */
    public String changeDate(Integer time) {
        return DateUtil.secondToDate(time);
    }

    /**
     * 中继统计数量
     *
     * @param snmpQualityQuery
     * @return
     */
    public VSnmpGraph getSnmpNumber(SnmpQualityQuery snmpQualityQuery) {

        VSnmpGraph sumGraph = new VSnmpGraph();
        //所有任务数
        List<Integer> snmps = snmpQualityMapper.getSnmpNumber(snmpQualityQuery);
        sumGraph.setTotal(snmps == null ? 0 : snmps.size());
        //当前时间任务数，用于计算当前正常任务
        List<Integer> tasks = snmpQualityMapper.getSnmpNumberByDate(snmpQualityQuery);
        if (tasks == null || tasks.size() == 0) {
            sumGraph.setInterruptCount(0);
            sumGraph.setInferCount(0);
            sumGraph.setNormalCount(0);
            sumGraph.setInterruptPercent("0");
            sumGraph.setInferPercent("0");
            sumGraph.setNormalPercent("0");
            return sumGraph;
        }
        List<Integer> snmpIds = snmps;
        sumGraph.setTotal(snmps.size());
        List<Integer> allErrorTaskIds = new ArrayList<>();
        //中断任务数量
        List<Integer> brokenNumTaskIds = clickSnmpQualityDao.getBrokenOrDegradTaskNum(snmpQualityQuery, snmpIds, brokenType);
        Integer brokenNum = 0;
        if (null != brokenNumTaskIds && brokenNumTaskIds.size() > 0) {
            brokenNum = brokenNumTaskIds.size();
            allErrorTaskIds.addAll(brokenNumTaskIds);
        }
        sumGraph.setInterruptCount(brokenNum);
        //劣化任务数量
        List<Integer> degradationNumTaskIds = clickSnmpQualityDao.getBrokenOrDegradTaskNum(snmpQualityQuery, snmpIds, degradationType);
        Integer degradationNum = 0;
        if (null != degradationNumTaskIds && degradationNumTaskIds.size() > 0) {
            degradationNum = degradationNumTaskIds.size();
            allErrorTaskIds.addAll(degradationNumTaskIds);
        }
        sumGraph.setInferCount(degradationNum);
        //非正常任务数量
        Integer errorTaskNum = 0;
        if (null != allErrorTaskIds && allErrorTaskIds.size() > 0) {
            long errorTaskNumLong = allErrorTaskIds.stream().distinct().count();
            errorTaskNum = Integer.parseInt(String.valueOf(errorTaskNumLong));
        }
        Integer normal = tasks.size() - errorTaskNum;
        if (normal == null) {
            sumGraph.setNormalCount(0);
        } else {
            sumGraph.setNormalCount(normal < 0 ? 0 : normal);
        }

        //计算百分比
        Integer total = snmps.size();
        if (sumGraph.getInterruptCount() != null) {
            sumGraph.setInterruptPercent(PercentUtils.getPercent(sumGraph.getInterruptCount(), total));
        }
        if (sumGraph.getInferCount() != null) {
            sumGraph.setInferPercent(PercentUtils.getPercent(sumGraph.getInferCount(), total));
        }
        if (sumGraph.getNormalCount() != null) {
            sumGraph.setNormalPercent(PercentUtils.getPercent(sumGraph.getNormalCount(), total));
        } else {
            sumGraph.setNormalPercent("0");
        }
        return sumGraph;
    }

    /**
     * 中继统计劣化top5
     *
     * @param snmpQualityQuery
     * @return
     */
    @Deprecated
    private List<VSnmpDegradationTOPN> findSnmpDegradationTop(SnmpQualityQuery snmpQualityQuery) throws ParseException {
        List<VSnmpDegradationTOPN> dataList = new ArrayList<VSnmpDegradationTOPN>();
        //根据条件获取中继任务
        snmpQualityQuery.setKeyword(null);
        List<Map<String, Object>> tasks = snmpQualityMapper.getSnmpAndLink(snmpQualityQuery);
        if (tasks.size() == 0) {
            return dataList;
        }
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < tasks.size(); i++) {
            ids.add(tasks.get(i).get("id") + "");
        }
//		SnmpQualityQuery extractTime =clickSnmpQualityDao.getExtractTime(snmpQualityQuery,ids);
//		if(extractTime!=null&&extractTime.getEndTime()!=null&&extractTime.getStartTime()!=null) {
////            healthQuery.setStartTime(DateUtil.secondToDate(Long.parseLong(extractTime.getStartTime())));
//			snmpQualityQuery.setEndTime(DateUtil.secondToDate(Long.parseLong(extractTime.getEndTime())));
//		}
//        获取事件及故障中断数据
        if (snmpQualityQuery.getType() == TypeEnum.TYPE1.code()) {//事件
            dataList = clickSnmpQualityDao.getDegradSnmpTop(ids, snmpQualityQuery, degradationType, null);
        } else if (snmpQualityQuery.getType() == TypeEnum.TYPE2.code()) {//故障
            dataList = clickSnmpQualityDao.getDegradSnmpTop(ids, snmpQualityQuery, degradationType, 1);
        }
        //处理获取所有得事件和告警事件数据
        List<Integer> allIds = dataList.stream().map(da -> da.getId()).distinct().collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(snmpQualityQuery.getType(), allIds, snmpQualityQuery.getStartTime(), snmpQualityQuery.getEndTime());

//    	根据id拼接数据
        for (int i = 0; i < dataList.size(); i++) {
            for (int j = 0; j < tasks.size(); j++) {
                if (dataList.get(i).getId() == Integer.parseInt(tasks.get(j).get("id") + "")) {
                    dataList.get(i).setLinkId(tasks.get(j).get("linkId") == null ? null : Integer.parseInt(tasks.get(j).get("linkId") + ""));
                    dataList.get(i).setSourceName(tasks.get(j).get("repeatName") == null ? null : tasks.get(j).get("repeatName") + "");
                    dataList.get(i).setDevIp(tasks.get(j).get("devIp") == null ? null : tasks.get(j).get("devIp") + "");
                    dataList.get(i).setSourceIp(tasks.get(j).get("sourceIp") == null ? null : tasks.get(j).get("sourceIp") + "");
                    dataList.get(i).setDestIp(tasks.get(j).get("destIp") == null ? null : tasks.get(j).get("destIp") + "");
                    dataList.get(i).setDestName(tasks.get(j).get("destName") == null ? null : tasks.get(j).get("destName") + "");
                    dataList.get(i).setOrgId(tasks.get(j).get("orgId") == null ? null : Integer.parseInt(tasks.get(j).get("orgId").toString()));
                    Long timel = Long.parseLong((null != dataList.get(i).getInferTimeCount() ? dataList.get(i).getInferTimeCount() : 0) + "");
                    dataList.get(i).setInferTimeCount(DateUtil.secondToTime(timel < 0 ? 0 : timel));
                    break;
                }
            }
            List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
            if (null != allEngineEventMap && allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(dataList.get(i).getId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            //劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType() || 3 == node.getEventType()).collect(Collectors.toList());
            /*List<VNodeQualityEventInfo> vNodeQualityBrokenMixedEventInfos= handleBrokenStartAndEndTime(brokenEvens);*/
            if (1 == degradationType) {
                dataList.get(i).setInferCount(null == brokenEvens ? 0 : brokenEvens.size());//中断次数
            } else {
                /*int degradationCount = handleDegradationCount(vNodeQualityBrokenMixedEventInfos,degradationEvens);*/
                if (StringUtils.isEmpty(dataList.get(i).getInferTimeCount())) {
                    dataList.get(i).setInferCount(0);//劣化次数
                } else {
                    dataList.get(i).setInferCount(null == degradationEvens ? 0 : degradationEvens.size());//劣化次数
                }
            }
        }
        return dataList;
    }

    /**
     * 中继统计中断top5
     *
     * @param snmpQualityQuery
     * @return
     */
    @Deprecated
    private List<VSnmpBrokenTOPN> findSnmpBrokenTop(SnmpQualityQuery snmpQualityQuery) throws ParseException {
        snmpQualityQuery.setKeyword(null);
        List<VSnmpBrokenTOPN> dataList = new ArrayList<VSnmpBrokenTOPN>();
        //根据条件获取中继任务
        List<Map<String, Object>> tasks = snmpQualityMapper.getSnmpAndLink(snmpQualityQuery);
        if (tasks.size() == 0) {
            return dataList;
        }
        List<String> ids = new ArrayList<>();
        for (int i = 0; i < tasks.size(); i++) {
            ids.add(tasks.get(i).get("id") + "");
        }
//		SnmpQualityQuery extractTime =clickSnmpQualityDao.getExtractTime(snmpQualityQuery,ids);
//		if(extractTime!=null&&extractTime.getEndTime()!=null&&extractTime.getStartTime()!=null) {
////            healthQuery.setStartTime(DateUtil.secondToDate(Long.parseLong(extractTime.getStartTime())));
//			snmpQualityQuery.setEndTime(DateUtil.secondToDate(Long.parseLong(extractTime.getEndTime())));
//		}
//        获取事件及故障中断数据
        if (snmpQualityQuery.getType() == TypeEnum.TYPE1.code()) {//事件
            dataList = clickSnmpQualityDao.getBrokenSnmpTop(ids, snmpQualityQuery, brokenType, null);
        } else if (snmpQualityQuery.getType() == TypeEnum.TYPE2.code()) {//故障
            dataList = clickSnmpQualityDao.getBrokenSnmpTop(ids, snmpQualityQuery, brokenType, 1);
        }
        //处理获取所有得事件和告警事件数据
        List<Integer> allIds = dataList.stream().map(da -> da.getId()).distinct().collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(snmpQualityQuery.getType(), allIds, snmpQualityQuery.getStartTime(), snmpQualityQuery.getEndTime());
//    	根据id拼接数据
        for (int i = 0; i < dataList.size(); i++) {
            for (int j = 0; j < tasks.size(); j++) {
                if (dataList.get(i).getId() == Integer.parseInt(tasks.get(j).get("id") + "")) {
                    dataList.get(i).setLinkId(tasks.get(j).get("linkId") == null ? null : Integer.parseInt(tasks.get(j).get("linkId") + ""));
                    dataList.get(i).setSourceName(tasks.get(j).get("repeatName") == null ? null : tasks.get(j).get("repeatName") + "");
                    dataList.get(i).setDevIp(tasks.get(j).get("devIp") == null ? null : tasks.get(j).get("devIp") + "");
                    dataList.get(i).setSourceIp(tasks.get(j).get("sourceIp") == null ? null : tasks.get(j).get("sourceIp") + "");
                    dataList.get(i).setDestIp(tasks.get(j).get("destIp") == null ? null : tasks.get(j).get("destIp") + "");
                    dataList.get(i).setDestName(tasks.get(j).get("destName") == null ? null : tasks.get(j).get("destName") + "");
                    dataList.get(i).setOrgId(tasks.get(j).get("orgId") == null ? null : Integer.parseInt(tasks.get(j).get("orgId").toString()));
                    Long timel = Long.parseLong((null != dataList.get(i).getInterruptTimeCount() ? dataList.get(i).getInterruptTimeCount() : 0) + "");
                    dataList.get(i).setInterruptTimeCount(DateUtil.secondToTime(timel < 0 ? 0 : timel));
                    break;
                }
            }
            List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
            if (null != allEngineEventMap && allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(dataList.get(i).getId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            //劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType() || 3 == node.getEventType()).collect(Collectors.toList());
            /*List<VNodeQualityEventInfo> vNodeQualityBrokenMixedEventInfos= handleBrokenStartAndEndTime(brokenEvens);*/
            if (1 == brokenType) {
                dataList.get(i).setInterruptCount(null == brokenEvens ? 0 : brokenEvens.size());//中断次数
            } else {
                /*int degradationCount = handleDegradationCount(vNodeQualityBrokenMixedEventInfos,degradationEvens);*/
                if (StringUtils.isEmpty(dataList.get(i).getInterruptTimeCount())) {
                    dataList.get(i).setInterruptCount(0);//劣化次数
                } else {
                    dataList.get(i).setInterruptCount(null == degradationEvens ? 0 : degradationEvens.size());//劣化次数
                }
            }
        }
        return dataList;
    }
}
