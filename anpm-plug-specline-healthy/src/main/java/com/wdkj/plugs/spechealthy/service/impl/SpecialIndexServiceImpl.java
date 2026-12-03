package com.wdkj.plugs.spechealthy.service.impl;

import com.google.common.collect.ArrayListMultimap;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Multimap;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.spechealthy.dao.click.ISpecialIndexClickDao;
import com.wdkj.plugs.spechealthy.dao.click.ISpecialIndexClickExtMapper;
import com.wdkj.plugs.spechealthy.dao.mysql.ISpecialIndexDao;
import com.wdkj.plugs.spechealthy.service.ISpecialIndexService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.OperatorsEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.percent.GoodRateUtil;
import com.wdkj.plugs.utils.sql.TrendSqlTool;
import com.wdkj.plugs.utils.sql.TrendSqlUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @ClassName SpecialIndexServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2020/1/14 15:43
 */
@Service
public class SpecialIndexServiceImpl implements ISpecialIndexService {
    private static Logger logger = LoggerFactory.getLogger(SpecialIndexServiceImpl.class);
    @Resource
    private ISpecialIndexDao specialIndexMapper;
    @Resource
    private ISpecialIndexClickDao specialIndexClickMapper;

    @Resource
    public ISpecialIndexClickExtMapper specialIndexClickExtMapper;

    private final Integer specialDataSource = 5;

    private final String DEFAULT_LINK_ID = "-1";

    @Resource
    private InternationalizationControlService internationalizationControlService;

    @Override
    public Map<String, List<Map<String, Object>>> getOptExtractNrGoodRate(SpecialIndexQuery specialIndexQuery) {
        //查询专线,过滤未关联的
        List<VSpecialExOperator> snmpSpecialOpt = specialIndexMapper.getSpecialOptNewDev(specialIndexQuery);
        if (CollectionUtils.isEmpty(snmpSpecialOpt)) {
            return Collections.EMPTY_MAP;
        }
        specialIndexQuery.setIdList(snmpSpecialOpt.stream().map(VSpecialExOperator::getSpecialId).collect(Collectors.toList()));

//        Map<Integer, Integer> snmpSpecialOperatorCacheMap = snmpSpecialOpt.stream().collect(Collectors.toMap(VSpecialExOperator::getSpecialId, VSpecialExOperator::getOperator));
//        //查询数据
//        List<VSpecialExOperator> probeSpecialOpt = specialIndexClickMapper.getProbeSpecialOpt(specialIndexQuery);
//        if (CollectionUtils.isEmpty(probeSpecialOpt)) {
//            probeSpecialOpt = Lists.newLinkedList();
//        }
//        probeSpecialOpt.forEach(probeSpecial -> {
//            probeSpecial.setOperator(snmpSpecialOperatorCacheMap.getOrDefault(probeSpecial.getSpecialId(), null));
//        });

        // 专用查询类
        final SpecialIndexQueryServiceProcessor specialIndexQueryService = new SpecialIndexQueryServiceProcessor(specialIndexClickExtMapper, specialIndexClickMapper);
        specialIndexQueryService.execRateQuery(specialIndexQuery);

        Map<String, List<Map<String, Object>>> result = getOptExtractNrGoodRate(snmpSpecialOpt, specialIndexQueryService);
        return result;
    }

    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(List<Integer> taskIds, SpecialIndexQuery specialIndexQuery) {
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = Maps.newHashMap();
        if (!CollectionUtils.isEmpty(taskIds)) {
            /*List<VNodeQualityEventInfo> allEngineEvent =
                    specialIndexMapper.findAllEngineEventByIds(taskIds, specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());*/
            Long startTimeLong = DateUtil.dateToStampTwo(specialIndexQuery.getStartTime());
            Long endTimeLong = DateUtil.dateToStampTwo(specialIndexQuery.getEndTime());
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            //异步查询
            CompletableFuture<List<VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
                long a = System.currentTimeMillis();
                List<VNodeQualityEventInfo> dbAllEngineEventOne = specialIndexMapper.findNewAllEngineEventByIds(null, startTimeLong, endTimeLong);
                logger.info("findNewAllEngineEventByIds -- 耗时 :{}", (System.currentTimeMillis() - a));
                List<VNodeQualityEventInfo> allEngineEventOne = new LinkedList<>();
                if (!CollectionUtils.isEmpty(dbAllEngineEventOne)) {
                    allEngineEventOne = dbAllEngineEventOne.stream().filter(nqe -> taskIds.contains(nqe.getBizDataId())).collect(Collectors.toList());
                }
                return allEngineEventOne;
            });
            //异步查询
            CompletableFuture<List<VNodeQualityEventInfo>> historyEngineEventFuture = CompletableFuture.supplyAsync(() -> {
                long a = System.currentTimeMillis();
                List<VNodeQualityEventInfo> dbAllEngineEventTwo = specialIndexMapper.findHistoryAllEngineEventByIds(null, startTimeLong, endTimeLong);
                logger.info("findHistoryAllEngineEventByIds -- 耗时 :{}", (System.currentTimeMillis() - a));
                List<VNodeQualityEventInfo> allEngineEventTwo = new LinkedList<>();
                if (!CollectionUtils.isEmpty(dbAllEngineEventTwo)) {
                    allEngineEventTwo = dbAllEngineEventTwo.stream().filter(nqe -> taskIds.contains(nqe.getBizDataId())).collect(Collectors.toList());
                }
                return allEngineEventTwo;
            });

            // 等待查询完成
            CompletableFuture.allOf(engineEventFuture, historyEngineEventFuture).join();
            List<VNodeQualityEventInfo> allEngineEventOne;
            List<VNodeQualityEventInfo> allEngineEventTwo;
            try {
                allEngineEventOne = engineEventFuture.get();
                allEngineEventTwo = historyEngineEventFuture.get();
            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }

            if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                allEngineEvent.addAll(allEngineEventOne);
            }
            if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                allEngineEvent.addAll(allEngineEventTwo);
            }
            if (!CollectionUtils.isEmpty(allEngineEvent)) {
                try {
                    for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                        vNodeQualityEventInfo.setStartTs(DateUtil.timeToStr(vNodeQualityEventInfo.getStartLongTs() * 1000));
                        if (Objects.nonNull(vNodeQualityEventInfo.getLastActiveLongTs())) {
                            vNodeQualityEventInfo.setLastActiveTs(DateUtil.timeToStr(vNodeQualityEventInfo.getLastActiveLongTs() * 1000));
                        }
                        int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                        vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                        vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                        // 不存在就添加，存在就不管
                        allEngineEventMap.putIfAbsent(vNodeQualityEventInfo.getBizDataId(), Lists.newArrayList());
                        allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId()).add(vNodeQualityEventInfo);
                    }
                } catch (Exception e) {
                    logger.error("查询报错error->", e);
                }
            }
        }
        return allEngineEventMap;
    }


    private Map<String, List<Map<String, Object>>> getOptExtractNrGoodRate(List<VSpecialExOperator> snmpSpecialOpt,
                                                                           SpecialIndexQueryServiceProcessor specialIndexQueryService) {

        // 专用查询类
        Map<Integer, SpecialEventInfoPo> specialClickHouseCacheMap = specialIndexQueryService.getSpecialClickHouseCacheMap();
        Map<Integer, Long> specialRunTimeInfoCacheMap = specialIndexQueryService.getSpecialRunTimeInfoCacheMap();

        SpecialEventInfoPo clickData = null;
        Long runTimeLong = null;
        for (VSpecialExOperator item : snmpSpecialOpt) {

            runTimeLong = specialRunTimeInfoCacheMap.get(item.getSpecialId());
            if (Objects.nonNull(runTimeLong)) {
                item.setRunTime(runTimeLong);
            }
            clickData = specialClickHouseCacheMap.get(item.getSpecialId());
            if (Objects.nonNull(clickData)) {
                item.setBrokenTime(clickData.getBrokenTime());
                // 时延劣化时长
                item.setDegradationTime(clickData.getDegradationTime());
                // 丢包劣化时长
                item.setLrDegradationTime(clickData.getPacketLossDegradationDuration());
                Long degradationTime = clickData.getDegradationTime();
                if (Objects.isNull(degradationTime)) {
                    degradationTime = 0L;
                }
                if (Objects.nonNull(clickData.getPacketLossDegradationDuration())) {
                    degradationTime += clickData.getPacketLossDegradationDuration();
                }
                // 总劣化时长
                item.setTotalDegradationTime(degradationTime);
                item.setCutTime(clickData.getCutTime());
                item.setPowerDownTime(clickData.getPowerDownTime());
                item.setBusyTime(clickData.getBusyTime());
            }

        }

        //组装成同运营商的map数据
        Multimap<Integer, VSpecialExOperator> multimap = getOptGoodRate(snmpSpecialOpt);
        List<Map<String, Object>> nrGoodRateList = Lists.newLinkedList();
        List<Map<String, Object>> nrUseRateList = Lists.newLinkedList();
        DecimalFormat df = new DecimalFormat("0.00");
        Map<String, String> operNameDataMap = queryOperChName();
        // 已存在的运营商
        List<String> operatorList = Lists.newLinkedList();
        //组装运营商数据
        double nrGoodRate = 0;
        double nrUseRate = 0;
        Set<Map.Entry<Integer, Collection<VSpecialExOperator>>> entries = multimap.asMap().entrySet();

        for (Map.Entry<Integer, Collection<VSpecialExOperator>> entry : entries) {
            nrGoodRate = 0;
            nrUseRate = 0;

            Collection<VSpecialExOperator> value = entry.getValue();

            for (VSpecialExOperator operatorBo : value) {
                if (operatorBo.getNrGoodRate() != null) {
                    nrGoodRate += operatorBo.getNrGoodRate();
                }
                if (operatorBo.getNrUseRate() != null) {
                    nrUseRate += operatorBo.getNrUseRate();
                }
            }
            int size = value.size();
            String operChName = getOperChName(entry.getKey(), operNameDataMap);
            operatorList.add(operChName);

            Map<String, Object> goodRatemap = Maps.newHashMap();
            Map<String, Object> useRatemap = Maps.newHashMap();

            String avgNrGoodRate = df.format(nrGoodRate / size);
            String avgNrUserRate = df.format(nrUseRate / size);

            goodRatemap.put("operator", operChName);
            goodRatemap.put("nrGoodRate", "0.00".equals(avgNrGoodRate) ? "0" : avgNrGoodRate);
            useRatemap.put("operator", operChName);
            useRatemap.put("nrUseRate", "0.00".equals(avgNrUserRate) ? "0" : avgNrUserRate);

            nrGoodRateList.add(goodRatemap);
            nrUseRateList.add(useRatemap);
        }

        //补位
        List<Map<String, Object>> goodRateList = Lists.newLinkedList();
        List<Map<String, Object>> useRateList = Lists.newLinkedList();
        Collection<String> optList = operNameDataMap.values();
        for (String opt : optList) {
            // 不存在才补数据
            if (!operatorList.contains(opt)) {
                HashMap<String, Object> goodRatemap = new HashMap<>(3);
                HashMap<String, Object> useRatemap = new HashMap<>(3);
                goodRatemap.put("operator", opt);
                goodRatemap.put("nrGoodRate", null);
                useRatemap.put("operator", opt);
                useRatemap.put("nrUseRate", null);
                goodRateList.add(goodRatemap);
                useRateList.add(useRatemap);
            }
        }
        nrGoodRateList.addAll(goodRateList);
        nrUseRateList.addAll(useRateList);

        Map<String, List<Map<String, Object>>> result = new HashMap<>(2);
        //封装数据
        result.put("nrGoodRateList", nrGoodRateList);
        result.put("nrUseRateList", nrUseRateList);
        return result;
    }

    private Map<String, String> queryOperChName() {
        Map<String, String> stringStringMap = new LinkedHashMap<>(10);
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                stringStringMap.put(dataTable.getValue(), dataTable.getLable());
            }
        }
        return stringStringMap;
    }

    @Override
    public Map<String, Object> getSpecialExtractIndexList(SpecialIndexQuery specialIndexQuery, User user) {
        Map<String, Object> pages = new HashMap<>(12);
        pages.put("total", 0);
        pages.put("size", specialIndexQuery.getPageSize());
        pages.put("pages", specialIndexQuery.getPageNo());
        pages.put("current", specialIndexQuery.getPageNo());
        pages.put("records", Lists.newLinkedList());
        pages.put("rate", Maps.newLinkedHashMap());

        // 这里不能做分页查询，因为数据来自于多张表的
        List<Integer> orgIds = null;
        Integer userId = null;
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                userId = user.getId();
            }
        }
        /*if (!CollectionUtils.isEmpty(specialIndexQuery.getGroupIds())) {
            List<Integer> specialIds = specialIndexMapper.selectSpecialIdByGroupIds(specialIndexQuery.getGroupIds());
            if (CollectionUtils.isEmpty(specialIds)) {
                specialIndexQuery.setSpecialIdList(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            } else {
                specialIndexQuery.setSpecialIdList(specialIds);
            }
        }*/
        // 查询满足条件的列表数据
        /*List<VSpecialIndexSortInfo> specialIndexList = specialIndexMapper.getSnmpSpecialDataNewDev(orgIds, userId, specialIndexQuery);*/
        // 异步执行
        //查询中继信息
        List<Integer> finalOrgIds = orgIds;
        Integer finalUserId = userId;
        Long startTimeLong = DateUtil.dateToStampTwo(specialIndexQuery.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(specialIndexQuery.getEndTime());
        CompletableFuture<List<VSpecialIndexSortInfo>> specialIndexListFuture = CompletableFuture.supplyAsync(() -> {
            long startB = System.currentTimeMillis();
            List<VSpecialIndexSortInfo> specialIndexList = specialIndexMapper.getSnmpSpecialDataNewDevTemp(finalOrgIds, finalUserId, specialIndexQuery);
            logger.info("B查询专线资料数据耗时=" + (System.currentTimeMillis() - startB));
            if (!CollectionUtils.isEmpty(specialIndexList)) {
                return specialIndexList;
            }
            return Collections.emptyList();
        });
        //异步查询组织信息
        CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
            long startBB = System.currentTimeMillis();
            List<OrgVo> orgVos = specialIndexMapper.findSysOrgByOrgIds(finalOrgIds);
            logger.info("BB查询组织耗时=" + (System.currentTimeMillis() - startBB));
            if (!CollectionUtils.isEmpty(orgVos)) {
                return orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
            }
            return Collections.emptyMap();
        });
        //异步查询关联中继任务
        CompletableFuture<Map<Integer, String>> snmpRepeatMapFuture = CompletableFuture.supplyAsync(() -> {
            long startBBB = System.currentTimeMillis();
            List<SnmpRepeat> snmpRepeats = specialIndexMapper.findSnmpRepeat(finalOrgIds);
            logger.info("BBB查询关联中继耗时=" + (System.currentTimeMillis() - startBBB));
            if (!CollectionUtils.isEmpty(snmpRepeats)) {
                return snmpRepeats.stream().collect(Collectors.toMap(snmpRepeat -> snmpRepeat.getId().intValue(), SnmpRepeat::getDevIp));
            }
            return Collections.emptyMap();
        });
        //异步查询关联路径
        CompletableFuture<Map<Integer, Integer>> engineRoutesMapFuture = CompletableFuture.supplyAsync(() -> {
            long startBBBB = System.currentTimeMillis();
            List<EngineRoute> engineRoutes = specialIndexMapper.findEngineRouteTemp(finalOrgIds,startTimeLong,endTimeLong,specialIndexQuery);
            logger.info("BBBB查询关联路径耗时=" + (System.currentTimeMillis() - startBBBB));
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
            extractDialQualityDatas = specialIndexMapper.findEventExtractDialQualityData(startTimeLong, endTimeLong);
            logger.info("查询事件表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return extractDialQualityDatas;
        });

        // 等待查询完成
        /*CompletableFuture.allOf(specialIndexListFuture, orgMapFuture, snmpRepeatMapFuture, engineRoutesMapFuture).join();*/
        CompletableFuture.allOf(specialIndexListFuture, orgMapFuture, snmpRepeatMapFuture, engineRoutesMapFuture,extractFuture).join();
        List<VSpecialIndexSortInfo> specialIndexList;
        Map<Integer, String> orgNameMap;
        Map<Integer, String> snmpRepeatMap;
        Map<Integer, Integer> engineRoutesMap;
        List<ExtractDialQualityData> extractDialQualityDatas;
        try {
            specialIndexList = specialIndexListFuture.get();
            orgNameMap = orgMapFuture.get();
            snmpRepeatMap = snmpRepeatMapFuture.get();
            engineRoutesMap = engineRoutesMapFuture.get();
            extractDialQualityDatas = extractFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        if (CollectionUtils.isEmpty(specialIndexList)) {
            specialIndexList = Lists.newArrayList();
        }

        Set<Integer> ids = new HashSet<>();

        specialIndexList.forEach(item -> {
            ids.add(item.getId());
            item.setOrgName(orgNameMap.getOrDefault(item.getOrgId(), ""));
            item.setDevIp(snmpRepeatMap.getOrDefault(item.getSnmpRepeatId(), ""));
            Integer routeId = engineRoutesMap.getOrDefault(item.getId(), null);
            if (null != routeId) {
                item.setLinkIds(String.valueOf(routeId));
            }
        });

        // 查询排行榜数据
        List<VSpecialExOperator> snmpSpecialOpt = Lists.newLinkedList();
        if (Objects.isNull(specialIndexQuery.getExportAll())) {
            // 查询趋势图信息数据
            List<VSpecialExOperator> snmpSpecialOptTemp = specialIndexMapper.getSpecialOptNewDev(specialIndexQuery);
            if (!CollectionUtils.isEmpty(snmpSpecialOptTemp)) {
                snmpSpecialOpt.addAll(snmpSpecialOptTemp);
                ids.addAll(snmpSpecialOptTemp.stream().map(VSpecialExOperator::getSpecialId).collect(Collectors.toSet()));
            }
        }

        specialIndexQuery.setIdList(Lists.newArrayList(ids));
        long a = System.currentTimeMillis();
        // 专用查询类
        final SpecialIndexQueryServiceProcessor specialIndexQueryService =
                new SpecialIndexQueryServiceProcessor(specialIndexClickExtMapper, specialIndexClickMapper);
        specialIndexQueryService.setSpecialIndexDao(specialIndexMapper);
        specialIndexQueryService.execQuery(specialIndexQuery);
        logger.info("execQuery---耗时：{}", (System.currentTimeMillis() - a));
        /*if (!CollectionUtils.isEmpty(specialIndexQueryService.getSpecialClickHouseCacheMap())) {
            Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(Lists.newLinkedList(specialIndexQueryService.getSpecialClickHouseCacheMap().keySet()), specialIndexQuery);
            //处理获取所有得事件和告警事件数据
            specialIndexQueryService.setAllEngineEventMap(allEngineEventMap);
        }*/
        Map<Integer, ExtractDialQualityData> nodeMap = getExtractDialQualityDataMap(extractDialQualityDatas);

        CompletableFuture<Void> optExtractNrGoodRateFuture = CompletableFuture.supplyAsync(() -> {
            // 导出不需要查询这个数据
            if (Objects.isNull(specialIndexQuery.getExportAll())) {
                // 趋势图信息
                long a1 = System.currentTimeMillis();
                Map<String, List<Map<String, Object>>> optExtractNrGoodRate = getOptExtractNrGoodRate(snmpSpecialOpt, specialIndexQueryService);
                logger.info("getOptExtractNrGoodRate--耗时:{}", (System.currentTimeMillis() - a1));
                pages.put("rate", optExtractNrGoodRate);
            }
            return null;
        });

        final List<VSpecialIndexSortInfo> specialIndexListAll = specialIndexList;
        CompletableFuture<SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject> sortVRouteInfoFuture = CompletableFuture.supplyAsync(() -> {
            long a1 = System.currentTimeMillis();
            // 列表数据
            SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject sortVRouteInfo = getSpecialExtractIndexListTemp(specialIndexQuery, specialIndexListAll, specialIndexQueryService,nodeMap);
            logger.info("专线排序总耗时：{}", (System.currentTimeMillis() - a1));
            return sortVRouteInfo;
        });

        CompletableFuture.allOf(optExtractNrGoodRateFuture, sortVRouteInfoFuture).join();
        SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject sortVRouteInfo;
        try {
            sortVRouteInfo = sortVRouteInfoFuture.get();
            optExtractNrGoodRateFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        pages.put("total", sortVRouteInfo.getTotal());
        pages.put("records", sortVRouteInfo.getData());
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

    private SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject getSpecialExtractIndexList(SpecialIndexQuery specialIndexQuery,
                                                                                                 List<VSpecialIndexSortInfo> specialIndexList,
                                                                                                 SpecialIndexQueryServiceProcessor specialIndexQueryService) {

        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = specialIndexQueryService.getAllEngineEventMap();
        Map<Integer, SpecialEventInfoPo> specialClickHouseCacheMap = specialIndexQueryService.getSpecialClickHouseCacheMap();
        Map<Integer, SpecialFlowInfoPo> specialFlowSpeedCacheMap = specialIndexQueryService.getSpecialFlowSpeedCacheMap();
        Map<Integer, Long> specialRunTimeInfoCacheMap = specialIndexQueryService.getSpecialRunTimeInfoCacheMap();
        Map<Integer, SpecialExtractInfoPo> specialExtractInfoCacheMap = specialIndexQueryService.getSpecialExtractInfoCacheMap();

        if (CollectionUtils.isEmpty(allEngineEventMap)) {
            allEngineEventMap = Maps.newHashMap();
        }

        Map<Integer, String> groupInfosMap = new LinkedHashMap<>();
        List<SpecialTaskGroupPo> groupList = specialIndexMapper.selectGroupAll();
        if (!CollectionUtils.isEmpty(groupList)) {
            groupList.stream().collect(Collectors.groupingBy(SpecialTaskGroupPo::getTaskId)).forEach((taskId, specialTaskGroupPos) -> {
                groupInfosMap.put(taskId, specialTaskGroupPos.stream().map(m -> m.getGroupName()).collect(Collectors.joining(",")));
            });
        }

        SpecialEventInfoPo clickData = null;
        SpecialFlowInfoPo flowSpeed = null;
        Long runTimeLong = null;
        SpecialExtractInfoPo specialExtractInfoPo = null;

        for (VSpecialIndexSortInfo item : specialIndexList) {

            // 转换属性
            item.copyAttribute();
            // 设置分组信息
            item.setGroupNames(groupInfosMap.getOrDefault(item.getId(), ""));

            runTimeLong = specialRunTimeInfoCacheMap.get(item.getId());
            if (Objects.nonNull(runTimeLong)) {
                item.getSpecialFault().setRunTime(runTimeLong);
            }

            specialExtractInfoPo = specialExtractInfoCacheMap.get(item.getId());
            if (Objects.nonNull(specialExtractInfoPo)) {

                item.setAvgDelay(specialExtractInfoPo.getAvgDelay());
                item.setMaxDelay(specialExtractInfoPo.getMaxDelay());
                item.setMinDelay(specialExtractInfoPo.getMinDelay());
                if (specialExtractInfoPo.getAvgLoseRate() == null || specialExtractInfoPo.getAvgLoseRate() < 0) {
                    item.setAvgLoseRate(null);
                    item.setMaxLoseRate(null);
                    item.setMinLoseRate(null);
                } else {
                    item.setAvgLoseRate(specialExtractInfoPo.getAvgLoseRate());
                    item.setMaxLoseRate(specialExtractInfoPo.getMaxLoseRate());
                    item.setMinLoseRate(specialExtractInfoPo.getMinLoseRate());
                }
            }

            clickData = specialClickHouseCacheMap.get(item.getId());

            if (Objects.nonNull(clickData)) {

                item.getSpecialFault().setBrokenTime(clickData.getBrokenTime());
                // 时延劣化总时长
                item.getSpecialFault().setDegradationTime(clickData.getDegradationTime());
                item.getSpecialFault().setLrDegradationTime(clickData.getPacketLossDegradationDuration());
                // 总时长（主要用于后天计算）
                item.getSpecialFault().setTotalDegradationTime(clickData.getTotalDegradationTime());
                item.getSpecialFault().setCutTime(clickData.getCutTime());
                item.getSpecialFault().setPowerDownTime(clickData.getPowerDownTime());
                item.getSpecialFault().setBusyTime(clickData.getBusyTime());

                List<VNodeQualityEventInfo> vNodeQualityEventInfos = allEngineEventMap.getOrDefault(item.getId(), Lists.newArrayList());

                VSpecialFaultTime specialFault = item.getSpecialFault();
                //中断事件
                List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
                //劣化事件
                List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
                //丢包劣化事件
                List<VNodeQualityEventInfo> packetLossDegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());
                //中断次数
                specialFault.setBrokenCount(CollectionUtils.isEmpty(brokenEvens) ? 0 : brokenEvens.size());

                // 时延劣化
                if (Objects.isNull(specialFault.getTotalDegradationTime()) || specialFault.getTotalDegradationTime() == 0) {
                    specialFault.setDegradationCount(0);//劣化次数
                } else {
                    specialFault.setDegradationCount(CollectionUtils.isEmpty(degradationEvens) ? 0 : degradationEvens.size());//劣化次数
                }
                // 丢包劣化事件
                if (Objects.isNull(specialFault.getLrDegradationTime()) || specialFault.getLrDegradationTime() == 0) {
                    specialFault.setLoseDeCount(0);//劣化次数
                } else {
                    specialFault.setLoseDeCount(CollectionUtils.isEmpty(packetLossDegradationEvens) ? 0 : packetLossDegradationEvens.size());
                }

                // 时延劣化
                if (null != specialFault.getDegradationTime()) {
                    specialFault.setDegradationAvgTime(specialFault.getDegradationCount() > 0 ? (specialFault.getDegradationTime() / specialFault.getDegradationCount()) : 0D);
                }
                // 中断
                if (null != specialFault.getBrokenTime()) {
                    specialFault.setBrokenAvgTime(specialFault.getBrokenCount() > 0 ? (specialFault.getBrokenTime() / specialFault.getBrokenCount()) : 0D);
                }
                // 丢包劣化
                if (null != specialFault.getLrDegradationTime()) {
                    specialFault.setAvgPacketLossDegradationTime(specialFault.getLoseDeCount() > 0 ? (specialFault.getLrDegradationTime() / specialFault.getLoseDeCount()) : 0D);
                }
            } else {
                // 默认给个初始值
//                item.setLinkIds(DEFAULT_LINK_ID);
            }

            flowSpeed = specialFlowSpeedCacheMap.get(item.getId());

            if (Objects.nonNull(flowSpeed)) {
                item.setDevIp(flowSpeed.getDevIp());
                item.setInterfaceIp(flowSpeed.getInterfaceIp());
                specialExtractMap(flowSpeed, item);
            } else {
                // ck 里面没得数据，流量 也没得数据的话，就直接返回空。
                if (Objects.equals(DEFAULT_LINK_ID, item.getLinkIds())) {
//                    item.setLinkIds(null);
                }
            }

            //计算优良率
            Long runTime = item.getSpecialFault().getRunTime();
            if (item.getAvgDelay() != null && runTime == null) {
                item.setGoodRate(100.0);
                item.setUseRate(100.0);
                item.setNrGoodRate(100.0);
                item.setNrUseRate(100.0);
                continue;
            }
            if (item.getGoodRate() != null && item.getGoodRate() < 0) {
                item.setGoodRate(0.00);
            }
            if (item.getUseRate() != null && item.getUseRate() < 0) {
                item.setUseRate(0.00);
            }

            // 下面的代码主要用于后端排序使用
            item.setDegradationCount(item.getSpecialFault().getDegradationCount());
            item.setDegradationTime(item.getSpecialFault().getTotalDegradationTime());
            item.setDegradationAvgTime(item.getSpecialFault().getDegradationAvgTime());

            item.setBrokenCount(item.getSpecialFault().getBrokenCount());
            item.setBrokenTime(item.getSpecialFault().getBrokenTime());
            item.setBrokenAvgTime(item.getSpecialFault().getBrokenAvgTime());

            item.setLoseDeCount(item.getSpecialFault().getLoseDeCount());
            item.setLrDegradationTime(item.getSpecialFault().getLrDegradationTime());
            item.setAvgPacketLossDegradationTime(item.getSpecialFault().getAvgPacketLossDegradationTime());

            Long brokenTime = item.getSpecialFault().getBrokenTime();
            Long totalDegradationTime = item.getSpecialFault().getTotalDegradationTime();
            Long cutTime = item.getSpecialFault().getCutTime();
            Long powerDownTime = item.getSpecialFault().getPowerDownTime();
            Long busyTime = item.getSpecialFault().getBusyTime();
            item.setGoodRate(RateUtils.processRate(GoodRateUtil.getGoodRate(runTime, brokenTime, totalDegradationTime)));
            item.setUseRate(RateUtils.processRate(GoodRateUtil.getUseRate(runTime, brokenTime)));
            item.setNrGoodRate(GoodRateUtil.getNrGoodRate(runTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime));
            item.setNrUseRate(GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime));
        }

        SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject sortVRouteInfo = specialIndexQueryService.sortVRouteInfo(specialIndexQuery, specialIndexList);
        return sortVRouteInfo;
    }

    private SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject getSpecialExtractIndexListTemp(SpecialIndexQuery specialIndexQuery,
                                                                                                 List<VSpecialIndexSortInfo> specialIndexList,
                                                                                                 SpecialIndexQueryServiceProcessor specialIndexQueryService,
                                                                                                 Map<Integer, ExtractDialQualityData> nodeMap) {

        /*Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = specialIndexQueryService.getAllEngineEventMap();*/
        Map<Integer, SpecialEventInfoPo> specialClickHouseCacheMap = specialIndexQueryService.getSpecialClickHouseCacheMap();
        Map<Integer, SpecialFlowInfoPo> specialFlowSpeedCacheMap = specialIndexQueryService.getSpecialFlowSpeedCacheMap();
        Map<Integer, Long> specialRunTimeInfoCacheMap = specialIndexQueryService.getSpecialRunTimeInfoCacheMap();
        Map<Integer, SpecialExtractInfoPo> specialExtractInfoCacheMap = specialIndexQueryService.getSpecialExtractInfoCacheMap();

        /*if (CollectionUtils.isEmpty(allEngineEventMap)) {
            allEngineEventMap = Maps.newHashMap();
        }*/

        Map<Integer, String> groupInfosMap = new LinkedHashMap<>();
        List<SpecialTaskGroupPo> groupList = specialIndexMapper.selectGroupAll();
        if (!CollectionUtils.isEmpty(groupList)) {
            groupList.stream().collect(Collectors.groupingBy(SpecialTaskGroupPo::getTaskId)).forEach((taskId, specialTaskGroupPos) -> {
                groupInfosMap.put(taskId, specialTaskGroupPos.stream().map(m -> m.getGroupName()).collect(Collectors.joining(",")));
            });
        }

        SpecialEventInfoPo clickData = null;
        SpecialFlowInfoPo flowSpeed = null;
        Long runTimeLong = null;
        SpecialExtractInfoPo specialExtractInfoPo = null;

        for (VSpecialIndexSortInfo item : specialIndexList) {

            // 转换属性
            item.copyAttribute();
            // 设置分组信息
            item.setGroupNames(groupInfosMap.getOrDefault(item.getId(), ""));

            runTimeLong = specialRunTimeInfoCacheMap.get(item.getId());
            if (Objects.nonNull(runTimeLong)) {
                item.getSpecialFault().setRunTime(runTimeLong);
            }

            specialExtractInfoPo = specialExtractInfoCacheMap.get(item.getId());
            if (Objects.nonNull(specialExtractInfoPo)) {

                item.setAvgDelay(specialExtractInfoPo.getAvgDelay());
                item.setMaxDelay(specialExtractInfoPo.getMaxDelay());
                item.setMinDelay(specialExtractInfoPo.getMinDelay());
                if (specialExtractInfoPo.getAvgLoseRate() == null || specialExtractInfoPo.getAvgLoseRate() < 0) {
                    item.setAvgLoseRate(null);
                    item.setMaxLoseRate(null);
                    item.setMinLoseRate(null);
                } else {
                    item.setAvgLoseRate(specialExtractInfoPo.getAvgLoseRate());
                    item.setMaxLoseRate(specialExtractInfoPo.getMaxLoseRate());
                    item.setMinLoseRate(specialExtractInfoPo.getMinLoseRate());
                }
            }

            clickData = specialClickHouseCacheMap.get(item.getId());

            if (Objects.nonNull(clickData)) {

                item.getSpecialFault().setBrokenTime(clickData.getBrokenTime());
                // 时延劣化总时长
                item.getSpecialFault().setDegradationTime(clickData.getDegradationTime());
                item.getSpecialFault().setLrDegradationTime(clickData.getPacketLossDegradationDuration());
                // 总时长（主要用于后天计算）
                item.getSpecialFault().setTotalDegradationTime(clickData.getTotalDegradationTime());
                item.getSpecialFault().setCutTime(clickData.getCutTime());
                item.getSpecialFault().setPowerDownTime(clickData.getPowerDownTime());
                item.getSpecialFault().setBusyTime(clickData.getBusyTime());
                VSpecialFaultTime specialFault = item.getSpecialFault();
                /*List<VNodeQualityEventInfo> vNodeQualityEventInfos = allEngineEventMap.getOrDefault(item.getId(), Lists.newArrayList());
                //中断事件
                List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
                //劣化事件
                List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
                //丢包劣化事件
                List<VNodeQualityEventInfo> packetLossDegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());
                */

                ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(item.getId(),null);
                specialFault.setBrokenCount(0);
                // 时延劣化
                if (Objects.isNull(specialFault.getTotalDegradationTime()) || specialFault.getTotalDegradationTime() == 0) {
                    specialFault.setDegradationCount(0);//劣化次数
                }
                // 丢包劣化事件
                if (Objects.isNull(specialFault.getLrDegradationTime()) || specialFault.getLrDegradationTime() == 0) {
                    specialFault.setLoseDeCount(0);//劣化次数
                }
                if(null != extractDialQualityData){
                    //中断次数
                    if (!CollectionUtils.isEmpty(extractDialQualityData.getBreakIds())) {
                        Long brokenCount = extractDialQualityData.getBreakIds().stream().distinct().count();
                        specialFault.setBrokenCount(brokenCount.intValue());
                    }
                    // 时延劣化次数
                    if (!CollectionUtils.isEmpty(extractDialQualityData.getDegIds())) {
                        Long degCount = extractDialQualityData.getDegIds().stream().distinct().count();
                        specialFault.setDegradationCount(degCount.intValue());
                    }
                    //丢包劣化次数
                    if (!CollectionUtils.isEmpty(extractDialQualityData.getLoseIds())) {
                        Long loseCount = extractDialQualityData.getLoseIds().stream().distinct().count();
                        specialFault.setLoseDeCount(loseCount.intValue());
                    }
                }
                /*
                //中断次数
                specialFault.setBrokenCount(CollectionUtils.isEmpty(brokenEvens) ? 0 : brokenEvens.size());
                // 时延劣化
                if (Objects.isNull(specialFault.getTotalDegradationTime()) || specialFault.getTotalDegradationTime() == 0) {
                    specialFault.setDegradationCount(0);//劣化次数
                } else {
                    specialFault.setDegradationCount(CollectionUtils.isEmpty(degradationEvens) ? 0 : degradationEvens.size());//劣化次数
                }
                // 丢包劣化事件
                if (Objects.isNull(specialFault.getLrDegradationTime()) || specialFault.getLrDegradationTime() == 0) {
                    specialFault.setLoseDeCount(0);//劣化次数
                } else {
                    specialFault.setLoseDeCount(CollectionUtils.isEmpty(packetLossDegradationEvens) ? 0 : packetLossDegradationEvens.size());
                }*/

                // 时延劣化
                if (null != specialFault.getDegradationTime()) {
                    if(null == specialFault.getDegradationCount()){
                        specialFault.setDegradationCount(0);
                    }
                    specialFault.setDegradationAvgTime(specialFault.getDegradationCount() > 0 ? (specialFault.getDegradationTime() / specialFault.getDegradationCount()) : 0D);
                }
                // 中断
                if (null != specialFault.getBrokenTime()) {
                    if (null == specialFault.getBrokenCount()) {
                        specialFault.setBrokenCount(0);
                    }
                    specialFault.setBrokenAvgTime(specialFault.getBrokenCount() > 0 ? (specialFault.getBrokenTime() / specialFault.getBrokenCount()) : 0D);
                }
                // 丢包劣化
                if (null != specialFault.getLrDegradationTime()) {
                    if(null == specialFault.getLoseDeCount()){
                        specialFault.setLoseDeCount(0);
                    }
                    specialFault.setAvgPacketLossDegradationTime(specialFault.getLoseDeCount() > 0 ? (specialFault.getLrDegradationTime() / specialFault.getLoseDeCount()) : 0D);
                }
            } else {
                // 默认给个初始值
//                item.setLinkIds(DEFAULT_LINK_ID);
            }

            flowSpeed = specialFlowSpeedCacheMap.get(item.getId());

            if (Objects.nonNull(flowSpeed)) {
                item.setDevIp(flowSpeed.getDevIp());
                item.setInterfaceIp(flowSpeed.getInterfaceIp());
                specialExtractMap(flowSpeed, item);
            } else {
                // ck 里面没得数据，流量 也没得数据的话，就直接返回空。
                if (Objects.equals(DEFAULT_LINK_ID, item.getLinkIds())) {
//                    item.setLinkIds(null);
                }
            }

            //计算优良率
            Long runTime = item.getSpecialFault().getRunTime();
            if (item.getAvgDelay() != null && runTime == null) {
                item.setGoodRate(100.0);
                item.setUseRate(100.0);
                item.setNrGoodRate(100.0);
                item.setNrUseRate(100.0);
                continue;
            }
            if (item.getGoodRate() != null && item.getGoodRate() < 0) {
                item.setGoodRate(0.00);
            }
            if (item.getUseRate() != null && item.getUseRate() < 0) {
                item.setUseRate(0.00);
            }

            // 下面的代码主要用于后端排序使用
            item.setDegradationCount(item.getSpecialFault().getDegradationCount());
            item.setDegradationTime(item.getSpecialFault().getTotalDegradationTime());
            item.setDegradationAvgTime(item.getSpecialFault().getDegradationAvgTime());

            item.setBrokenCount(item.getSpecialFault().getBrokenCount());
            item.setBrokenTime(item.getSpecialFault().getBrokenTime());
            item.setBrokenAvgTime(item.getSpecialFault().getBrokenAvgTime());

            item.setLoseDeCount(item.getSpecialFault().getLoseDeCount());
            item.setLrDegradationTime(item.getSpecialFault().getLrDegradationTime());
            item.setAvgPacketLossDegradationTime(item.getSpecialFault().getAvgPacketLossDegradationTime());

            Long brokenTime = item.getSpecialFault().getBrokenTime();
            Long totalDegradationTime = item.getSpecialFault().getTotalDegradationTime();
            Long cutTime = item.getSpecialFault().getCutTime();
            Long powerDownTime = item.getSpecialFault().getPowerDownTime();
            Long busyTime = item.getSpecialFault().getBusyTime();
            item.setGoodRate(RateUtils.processRate(GoodRateUtil.getGoodRate(runTime, brokenTime, totalDegradationTime)));
            item.setUseRate(RateUtils.processRate(GoodRateUtil.getUseRate(runTime, brokenTime)));
            item.setNrGoodRate(GoodRateUtil.getNrGoodRate(runTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime));
            item.setNrUseRate(GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime));
        }

        SpecialIndexQueryServiceProcessor.SpecialIndexQueryObject sortVRouteInfo = specialIndexQueryService.sortVRouteInfo(specialIndexQuery, specialIndexList);
        return sortVRouteInfo;
    }

    @Override
    public Map<String, Object> getSpecialExtractIndexListNew(SpecialIndexQuery specialIndexQuery, User user) {
        return getSpecialExtractIndexList(specialIndexQuery, user);
    }

    @Override
    public List<VSpecialIndexSortInfo> querySpecialExportIndexList(SpecialIndexQuery specialIndexQuery, User user) {
        specialIndexQuery.setExportAll(1);
        Map<String, Object> specialExtractIndexList = getSpecialExtractIndexList(specialIndexQuery, user);
        if (!CollectionUtils.isEmpty(specialExtractIndexList)) {
            return (List<VSpecialIndexSortInfo>) specialExtractIndexList.getOrDefault("records", Lists.newArrayList());
        }
        return Collections.EMPTY_LIST;
    }

    private void specialExtractMap(SpecialFlowInfoPo flowSpeed, VSpecialIndexSortInfo data) {
        data = (VSpecialIndexSortInfo) specialExtractMap(flowSpeed, (VSpecialIndex) data);
        data.setAvgFlowIntoSpeedLong(flowSpeed.getAvgFlowIntoSpeed());
        data.setMaxFlowIntoSpeedLong(flowSpeed.getMaxFlowIntoSpeed());
        data.setAvgFlowOutSpeedLong(flowSpeed.getAvgFlowOutSpeed());
        data.setMaxFlowOutSpeedLong(flowSpeed.getMaxFlowOutSpeed());
        data.setFlowIntoUseLong(flowSpeed.getIntoBandwithRate());
        data.setFlowOutUseLong(flowSpeed.getOutBandwithRate());
    }


    private VSpecialIndex specialExtractMap(SpecialFlowInfoPo flowSpeed, VSpecialIndex data) {
        if (Objects.nonNull(flowSpeed.getAvgFlowIntoSpeed())) {
            data.setAvgFlowIntoSpeed(this.Gpd(flowSpeed.getAvgFlowIntoSpeed().doubleValue()));
        } else {
            data.setAvgFlowIntoSpeed(null);
        }

        if (Objects.nonNull(flowSpeed.getMaxFlowIntoSpeed())) {
            data.setMaxFlowIntoSpeed(this.Gpd(flowSpeed.getMaxFlowIntoSpeed().doubleValue()));
        } else {
            data.setMaxFlowIntoSpeed(null);
        }


        if (Objects.nonNull(flowSpeed.getAvgFlowOutSpeed())) {
            data.setAvgFlowOutSpeed(this.Gpd(flowSpeed.getAvgFlowOutSpeed().doubleValue()));
        } else {
            data.setAvgFlowOutSpeed(null);
        }

        if (Objects.nonNull(flowSpeed.getMaxFlowOutSpeed())) {
            data.setMaxFlowOutSpeed(this.Gpd(flowSpeed.getMaxFlowOutSpeed().doubleValue()));
        } else {
            data.setMaxFlowOutSpeed(null);
        }

        if (Objects.nonNull(flowSpeed.getIntoBandwithRate())) {
            data.setFlowIntoUse(flowSpeed.getIntoBandwithRate().toPlainString());
        } else {
            data.setFlowIntoUse(null);
        }

        if (Objects.nonNull(flowSpeed.getOutBandwithRate())) {
            data.setFlowOutUse(flowSpeed.getOutBandwithRate().toPlainString());
        } else {
            data.setFlowOutUse(null);
        }

        return data;
    }

    @Override
    public List<VSpecialIndex> getSpecialExtractMap(SpecialIndexQuery specialIndexQuery, User user) throws Exception {
        List<Integer> orgIds = null;
        Integer userId = null;
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                userId = user.getId();
            }
        }
        List<String> provinceCodes = new ArrayList<>();
        if (!"100000".equals(specialIndexQuery.getProvinceCode()) && StringUtils.isNotEmpty(specialIndexQuery.getProvinceCode())) {
            provinceCodes = Arrays.asList(specialIndexQuery.getProvinceCode().split(","));
        }
        List<VSpecialIndex> specialIndexList = specialIndexMapper.getMapSpecialDataNewDev(orgIds, userId, specialIndexQuery, provinceCodes);
        if (CollectionUtils.isEmpty(specialIndexList)) {
            return Collections.EMPTY_LIST;
        }

        specialIndexQuery.setIdList(specialIndexList.stream().map(VSpecialIndex::getId).distinct().collect(Collectors.toList()));
        specialIndexQuery.setSpecialIds(org.apache.commons.lang3.StringUtils.join(specialIndexQuery.getIdList(), ","));


        Map<String, List<SpecialFaultAndId>> specialFaultDataCacheMap = new LinkedHashMap<>();

        List<SpecialFaultAndId> faultList = specialIndexMapper.finFaultBySpeIds(specialIndexQuery.getIdList(), specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        if (!CollectionUtils.isEmpty(faultList)) {
            faultList.forEach(specialFaultAndId -> {
                specialFaultDataCacheMap.putIfAbsent(specialFaultAndId.getId(), Lists.newLinkedList());
                specialFaultDataCacheMap.get(specialFaultAndId.getId()).add(specialFaultAndId);
            });
        }

        Map<Integer, SpecialFlowInfoPo> specialFlowSpeedListCacheMap = new LinkedHashMap<>();
        List<SpecialFlowInfoPo> flowSpeedList = specialIndexClickMapper.getFlowSpeeds(specialIndexQuery.getIdList(), specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        if (!CollectionUtils.isEmpty(flowSpeedList)) {
            specialFlowSpeedListCacheMap = flowSpeedList.stream().collect(Collectors.toMap(SpecialFlowInfoPo::getSpecialId, t -> t));
        }


        for (VSpecialIndex item : specialIndexList) {

            item.copyAttribute();
            item.setHealthyStatus(0);
            String specialId = String.valueOf(item.getId());

            SpecialFlowInfoPo flowSpeed = specialFlowSpeedListCacheMap.get(item.getId());
            if (flowSpeed != null) {
                item.setDevIp(flowSpeed.getDevIp());
                item.setInterfaceIp(flowSpeed.getInterfaceIp());
                specialExtractMap(flowSpeed, item);
            }

            if (StringUtils.isNotEmpty(item.getSpecialIp()) && StringUtils.isNotEmpty(item.getLinkIds())) {

                // 处理SQL语句
                List<TrendSqlTool> sqlTools = new LinkedList<>();
                // 查询 表名称
                List<Integer> linkIds = ListUtils.StringToList(item.getLinkIds());
                for (Integer linkId : linkIds) {
                    TrendSqlTool tool = new TrendSqlTool();
                    String tableName = DynamicTableContext.genTraceDataTableName(item.getId(), linkId, specialDataSource);
                    tool.setTableName(tableName);
                    tool.setLinkIds(Lists.newArrayList(linkId));
                    tool.setEndTime(specialIndexQuery.getEndTime());
                    tool.setStartTime(specialIndexQuery.getStartTime());
                    sqlTools.add(tool);
                }
                // 拼接 SQL 语句
                String delaySql = TrendSqlUtils.getDelaySql(sqlTools);
                specialIndexQuery.setSql(delaySql);
                Map<String, Object> delayLoss = specialIndexClickMapper.getSpecialIndexDelayLoss(specialIndexQuery);
                Double avgDelay = null;
                Double avgLoseRate = null;
                if (!CollectionUtils.isEmpty(delayLoss)) {
                    Object avDelay = delayLoss.getOrDefault("avgDelay", null);
                    if (Objects.nonNull(avDelay)) {
                        avgDelay = Double.parseDouble(avDelay.toString());
                    }
                    Object aLoseRate = delayLoss.getOrDefault("avgLoseRate", null);
                    if (Objects.nonNull(aLoseRate)) {
                        avgLoseRate = Double.parseDouble(aLoseRate.toString());
                    }
                }

                item.setAvgDelay(avgDelay);
                item.setAvgLoseRate(avgLoseRate);

                if (!this.targetIsNull(item)) {
                    //未匹配
                    item.setHealthyStatus(3);
                    continue;
                }
                List<SpecialFaultAndId> specialFaultAndIds = specialFaultDataCacheMap.get(specialId);
                if (!CollectionUtils.isEmpty(specialFaultAndIds)) {
                    specialFaultAndIds.forEach(faults -> {
                        Integer type = Integer.parseInt(faults.getType());
                        if (type == 1) {
                            item.setHealthyStatus(1);//中断
                        } else if (type == 2 || type == 3) {
                            item.setHealthyStatus(2);//劣化
                        } else if (type == 9) {
                            item.setHealthyStatus(9);//拥塞
                        } else {
                            item.setHealthyStatus(0);//健康
                        }
                    });

                }
            }
        }
        return specialIndexList;
    }


    @Override
    public Map<String, Map<String, String>> getDevMap() throws Exception {
        List<SnmpRepeat> snmpRepeatList = specialIndexMapper.getSnmpReatInfo();
        if (!CollectionUtils.isEmpty(snmpRepeatList)) {
            snmpRepeatList.forEach(SnmpRepeat::copyAttribute);
        }
        Map<String, Map<String, String>> map = new HashMap<>(12);
        for (SnmpRepeat snmpRepeat : snmpRepeatList) {
            Map<String, String> devInfo = new HashMap<>(12);
            devInfo.put("ip", snmpRepeat.getSrcIp().trim());
            devInfo.put("dev_ip", snmpRepeat.getDevIp());
            devInfo.put("dev", snmpRepeat.getDevName());
            devInfo.put("name", snmpRepeat.getSrcName());
            devInfo.put("factory", snmpRepeat.getDevFactory());
            devInfo.put("port", snmpRepeat.getDevPort());
            this.setDevMap(map, devInfo);

            Map<String, String> peerInfo = new HashMap<>(12);
            peerInfo.put("ip", snmpRepeat.getDestIp().trim());
            peerInfo.put("dev_ip", snmpRepeat.getPeerIp());
            peerInfo.put("dev", snmpRepeat.getPeerName());
            peerInfo.put("name", snmpRepeat.getDestName());
            peerInfo.put("factory", snmpRepeat.getPeerFactory());
            peerInfo.put("port", snmpRepeat.getPeerPort());
            this.setDevMap(map, peerInfo);
        }

        List<Map<String, String>> dialconfigList = specialIndexMapper.getDialConfig();
        for (Map<String, String> sysDialConfig : dialconfigList) {
            if (Objects.isNull(sysDialConfig)) {
                continue;
            }
            this.setDevMap(map, sysDialConfig);
        }

        return map;
    }


    @Override
    public Map<String, Object> getGoodRateTrend(SpecialIndexQuery specialIndexQuery) throws Exception {
        if (StringUtils.isBlank(specialIndexQuery.getLinkIds())) {
            return Collections.EMPTY_MAP;
        }
        if (Objects.equals(specialIndexQuery.getLinkId(), DEFAULT_LINK_ID)) {
            return Collections.EMPTY_MAP;
        }
        logger.info("SpecialIndexServiceImpl 专线查询可用率和优良率趋势图请求参数：{}", JsonUtils.obj2json(specialIndexQuery));
        Map<String, Object> resultMap = new HashMap<>(10);

        //封装查询参数
//        Map<String, Object> map = new HashMap<>(6);
//        map.put("specialZIp", specialIndexQuery.getSpecialZIp());
//        map.put("specialAIp", specialIndexQuery.getSpecialAIp());
//        map.put("startTime", specialIndexQuery.getStartTime());
//        map.put("endTime", specialIndexQuery.getEndTime());
//        map.put("linkIds", specialIndexQuery.getLinkIds());
//        map.put("specialId", specialIndexQuery.getSpecialId());
        int level = 1;
        if (Objects.isNull(specialIndexQuery.getLevel())) {
            //获取图形粒度
            // level： 4 秒 ， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime(), TrendUtils.RATE_TREND_TYPE, false).ordinal();
        } else {
            level = specialIndexQuery.getLevel();
        }
        //1:小时，0：天
        specialIndexQuery.setLevel(level);
        specialIndexQuery.setSpecialIdList(Lists.newArrayList(specialIndexQuery.getSpecialId()));
        resultMap.put("level", level);
        //1:小时，0：天
        List<String> dateList = null;
        if (level == 0) {
            dateList = DateUtil.getDateList(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        } else {
            // 小时
            dateList = DateUtil.getDateTimeList(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime(), 3, 1);
        }


        SpecialIndexGoodUsableQueryServiceAdapterImpl goodQueryServiceAdapter
                = new SpecialIndexGoodUsableQueryServiceAdapterImpl(specialIndexClickMapper, specialIndexMapper);

        goodQueryServiceAdapter.execGoodUsableQuery(specialIndexQuery);
        // 计算可用率、优良率
        List<List<String>> useRateList = new LinkedList<>();
        List<List<String>> goodRateList = new LinkedList<>();
        List<List<String>> nrGoodRateList = new LinkedList<>();
        List<List<String>> nrUseRateList = new LinkedList<>();
        // 查询数据上报时间
        Map<String, Long> runTimeDataMap = Maps.newHashMap();
        List<VRunTime> specialDataTime = goodQueryServiceAdapter.getRunTimes();
        if (!CollectionUtils.isEmpty(specialDataTime)) {
            specialDataTime.forEach(vRunTime -> {
                runTimeDataMap.put(vRunTime.getDataTime(), vRunTime.getRunTime());
            });
        }
        // 事件
        Map<String, VSpecialFaultTime> specialDataMap = Maps.newHashMap();
        List<VSpecialFaultTime> list = goodQueryServiceAdapter.getPages();
        if (!CollectionUtils.isEmpty(list)) {
            list.forEach(vRunTime -> {
                specialDataMap.put(vRunTime.getDataTime(), vRunTime);
            });
        }

        for (String date : dateList) {

            List<String> useRateArray = new LinkedList<>();
            List<String> goodRateArray = new LinkedList<>();
            List<String> nrUseRateArray = new LinkedList<>();
            List<String> nrGoodRateArray = new LinkedList<>();
            useRateArray.add(date);
            goodRateArray.add(date);
            nrUseRateArray.add(date);
            nrGoodRateArray.add(date);

            Long runTime = runTimeDataMap.get(date);
            if (runTime != null) {
                VSpecialFaultTime faultTimeBo = specialDataMap.get(date);
                if (faultTimeBo == null) {
                    useRateArray.add("100.0");
                    goodRateArray.add("100.0");
                    nrUseRateArray.add("100.0");
                    nrGoodRateArray.add("100.0");
                } else {
                    Long brokenTime = faultTimeBo.getBrokenTime();
                    Long cutTime = faultTimeBo.getCutTime();
                    Long powerDownTime = faultTimeBo.getPowerDownTime();
                    Long busyTime = faultTimeBo.getBusyTime();
                    Long totalDegradationTime = faultTimeBo.getTotalDegradationTime();

                    Double useRate = GoodRateUtil.getUseRate(runTime, brokenTime);
                    Double goodRate = GoodRateUtil.getGoodRate(runTime, brokenTime, totalDegradationTime);
                    Double nrUseRate = GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime);
                    Double nrGoodRate = GoodRateUtil.getNrGoodRate(runTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime);

                    useRateArray.add(useRate == null ? "" : useRate + "");
                    goodRateArray.add(goodRate == null ? "" : goodRate + "");
                    nrUseRateArray.add(nrUseRate == null ? "" : nrUseRate + "");
                    nrGoodRateArray.add(nrGoodRate == null ? "" : nrGoodRate + "");
                }
            } else {
                useRateArray.add("");
                goodRateArray.add("");
                nrUseRateArray.add("");
                nrGoodRateArray.add("");
            }
            useRateList.add(useRateArray);
            goodRateList.add(goodRateArray);
            nrUseRateList.add(nrUseRateArray);
            nrGoodRateList.add(nrGoodRateArray);
        }

        resultMap.put("useRateList", useRateList);
        resultMap.put("goodRateList", goodRateList);
        resultMap.put("nrGoodRateList", nrGoodRateList);
        resultMap.put("nrUseRateList", nrUseRateList);
        return resultMap;
    }


    public Map<String, Object> getGoodRateTrendOid(SpecialIndexQuery specialIndexQuery) throws Exception {
        if (org.apache.commons.lang3.StringUtils.isBlank(specialIndexQuery.getLinkIds())) {
            return Collections.EMPTY_MAP;
        }
        if (Objects.equals(specialIndexQuery.getLinkId(), DEFAULT_LINK_ID)) {
            return Collections.EMPTY_MAP;
        }
        logger.info("SpecialIndexServiceImpl 专线查询可用率和优良率趋势图请求参数：{}", JsonUtils.obj2json(specialIndexQuery));
        Map<String, Object> resultMap = new HashMap<>(10);

        //封装查询参数
        Map<String, Object> map = new HashMap<>(6);
//        map.put("specialZIp", specialIndexQuery.getSpecialZIp());
//        map.put("specialAIp", specialIndexQuery.getSpecialAIp());
        map.put("startTime", specialIndexQuery.getStartTime());
        map.put("endTime", specialIndexQuery.getEndTime());
        map.put("linkIds", specialIndexQuery.getLinkIds());
        map.put("specialId", specialIndexQuery.getSpecialId());
        int level = 1;
        if (Objects.isNull(specialIndexQuery.getLevel())) {
            //获取图形粒度
            // level： 4 秒 ， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime(), TrendUtils.RATE_TREND_TYPE, false).ordinal();
        } else {
            level = specialIndexQuery.getLevel();
        }
        //1:小时，0：天
        map.put("level", level);
        resultMap.put("level", level);
        List<String> dateList = null;
        if (level == 0) {
            dateList = DateUtil.getDateList(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        } else {
            // 小时
            dateList = DateUtil.getDateTimeList(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime(), 3, 1);
        }

        //计算可用率、优良率
        List<List<String>> useRateList = new LinkedList<>();
        List<List<String>> goodRateList = new LinkedList<>();
        List<List<String>> nrGoodRateList = new LinkedList<>();
        List<List<String>> nrUseRateList = new LinkedList<>();

        List<VSpecialFaultTime> list = specialIndexClickMapper.getSpecialData(map);
        if (CollectionUtils.isEmpty(list)) {
            return resultMap;
        }
        Map<String, VSpecialFaultTime> faultTimeCacheMap = new HashMap<>(12);
        if (!CollectionUtils.isEmpty(list)) {
            faultTimeCacheMap = list.stream().collect(Collectors.toMap(VSpecialFaultTime::getDataTime, t -> t));
        }

        //获取运行时长
        Map<String, VSpecialFaultTime> runTimeMap = new LinkedHashMap<>();
        List<VSpecialFaultTime> runTimeList = specialIndexClickMapper.getSpecialRunTime(map);
        if (!CollectionUtils.isEmpty(runTimeList)) {
            runTimeList.forEach(runTime -> {
                runTimeMap.put(runTime.getDataTime(), runTime);
            });
        }


        VSpecialFaultTime faultTimeBo = null;
        for (String date : dateList) {

            List<String> useRateArray = new LinkedList<>();
            List<String> goodRateArray = new LinkedList<>();
            List<String> nrUseRateArray = new LinkedList<>();
            List<String> nrGoodRateArray = new LinkedList<>();

            useRateArray.add(date);
            goodRateArray.add(date);
            nrUseRateArray.add(date);
            nrGoodRateArray.add(date);

            // 是否存在
            VSpecialFaultTime runTimeBo = runTimeMap.get(date);
            if (runTimeBo != null) {
                faultTimeBo = faultTimeCacheMap.get(date);
                if (faultTimeBo != null) {

                    Long brokenTime = faultTimeBo.getBrokenTime();
                    Long degradationTime = faultTimeBo.getDegradationTime();
                    Long cutTime = faultTimeBo.getCutTime();
                    Long powerDownTime = faultTimeBo.getPowerDownTime();
                    Long busyTime = faultTimeBo.getBusyTime();

                    if (brokenTime == null && degradationTime == null) {
                        useRateArray.add(100 + "");
                        goodRateArray.add(100 + "");
                        nrUseRateArray.add(100 + "");
                        nrGoodRateArray.add(100 + "");
                    } else {
                        Long runTime = runTimeBo.getRunTime();

                        Double useRate = getUseRate(runTime, brokenTime);
                        Double goodRate = getGoodRate(runTime, brokenTime, degradationTime);
                        Double nrUseRate = GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime);
                        Double nrGoodRate = GoodRateUtil.getNrGoodRate(runTime, brokenTime, degradationTime, cutTime, powerDownTime, busyTime);

                        useRateArray.add(useRate == null ? "" : useRate + "");
                        goodRateArray.add(goodRate == null ? "" : goodRate + "");
                        nrUseRateArray.add(nrUseRate == null ? "" : nrUseRate + "");
                        nrGoodRateArray.add(nrGoodRate == null ? "" : nrGoodRate + "");
                    }

                } else {
                    useRateArray.add(100 + "");
                    goodRateArray.add(100 + "");
                    nrUseRateArray.add(100 + "");
                    nrGoodRateArray.add(100 + "");
                }
            } else {
                useRateArray.add("");
                goodRateArray.add("");
                nrUseRateArray.add("");
                nrGoodRateArray.add("");
            }
            useRateList.add(useRateArray);
            goodRateList.add(goodRateArray);
            nrUseRateList.add(nrUseRateArray);
            nrGoodRateList.add(nrGoodRateArray);
        }


        resultMap.put("useRateList", useRateList);
        resultMap.put("goodRateList", goodRateList);
        resultMap.put("nrGoodRateList", nrGoodRateList);
        resultMap.put("nrUseRateList", nrUseRateList);
        return resultMap;
    }

    public static Double getUseRate(Long totalTime, Long broTime) {
        if (totalTime == null) {
            return null;
        }
        if (totalTime != null && broTime == null) {
            broTime = 0L;
        }
        if (broTime < 0) {
            broTime = 0L;
        }
        if (totalTime == 0) {
            return 0D;
        }
        Double d = (double) (totalTime - broTime) / totalTime * 100;
        BigDecimal b = BigDecimal.valueOf(d);
        double useRate = b.setScale(2, RoundingMode.HALF_UP).doubleValue();
        if (useRate < 0) {
            useRate = 0;
        } else if (useRate > FIGURE_100) {
            useRate = 100;
        }
        return useRate;
    }

    //获取运营商优良率或可用率
    private Multimap<Integer, VSpecialExOperator> getOptGoodRate(List<VSpecialExOperator> optProbeSpecial) {

        Multimap<Integer, VSpecialExOperator> multimap = ArrayListMultimap.create();

        for (VSpecialExOperator operatorBo : optProbeSpecial) {

            Long totalTime = operatorBo.getRunTime();
            if (totalTime == null) {
                //如果该条专线没有故障，则优良率和可用率为100
                operatorBo.setNrGoodRate(100.0);
                operatorBo.setNrUseRate(100.0);
                multimap.put(operatorBo.getOperator(), operatorBo);
                continue;
            }
            Long brokenTime = operatorBo.getBrokenTime();
            Long totalDegradationTime = operatorBo.getTotalDegradationTime();
            Long cutTime = operatorBo.getCutTime();
            Long powerDownTime = operatorBo.getPowerDownTime();
            Long busyTime = operatorBo.getBusyTime();
            //获取运营商优良率
            Double nrGoodRate = GoodRateUtil.getNrGoodRate(totalTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime);
            //获取运营商可用率
            Double nrUseRate = GoodRateUtil.getNrUseRate(totalTime, brokenTime, cutTime, powerDownTime);
            operatorBo.setNrGoodRate(nrGoodRate);
            operatorBo.setNrUseRate(nrUseRate);
            multimap.put(operatorBo.getOperator(), operatorBo);
        }

        return multimap;
    }

    public static Double getGoodRate(Long totalTime, Long broTime, Long degrTime) {
        if (totalTime == null) {
            return null;
        } else {
            if (totalTime == 0) {
                return 0D;
            }
            if (broTime == null) {
                broTime = 0L;
            }

            if (degrTime == null) {
                degrTime = 0L;
            }

            double d = (double) (totalTime - broTime - degrTime) / (double) totalTime * 100.0D;
            BigDecimal b = new BigDecimal(d);
            double goodRate = b.setScale(2, RoundingMode.HALF_UP).doubleValue();
            if (goodRate < 0.0D) {
                goodRate = 0.0D;
            } else if (goodRate > 100.0D) {
                goodRate = 100.0D;
            }

            return goodRate;
        }
    }

    private String Gpd(Double flowSpeed) {
        return flowSpeed < 1000 ?
                String.format("%.2f", flowSpeed).concat("bps") : flowSpeed / 1000 < 1000 ?
                String.format("%.2f", flowSpeed / 1000).concat("Kbps") : flowSpeed / 1000 / 1000 < 1000 ?
                String.format("%.2f", flowSpeed / 1000 / 1000).concat("Mbps") : String.format("%.2f", flowSpeed / 1000 / 1000 / 1000).concat("Gbps");
    }

    private boolean targetIsNull(VSpecialIndex vSpecialIndex) {
        if (vSpecialIndex.getAvgDelay() == null
                && vSpecialIndex.getAvgLoseRate() == null
                && vSpecialIndex.getAvgFlowIntoSpeed() == null
                && vSpecialIndex.getAvgFlowOutSpeed() == null
                && vSpecialIndex.getFlowIntoUse() == null
                && vSpecialIndex.getFlowOutUse() == null) {
            return false;
        }
        return true;
    }

    private String getOperChName(Integer operator, Map<String, String> operNameDataMap) {
        if (operator == null) {
            return "";
        }
        String other = operNameDataMap.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
        String operatorStr = String.valueOf(operator);
        return operNameDataMap.getOrDefault(operatorStr, other);
    }

    private void setDevMap(Map<String, Map<String, String>> devMap, Map<String, String> devInfo) {
        Map<String, String> dev = devMap.get(devInfo.get("ip"));

        if (dev == null) {
            dev = new HashMap<>(12);
        }

        if (StringUtils.isEmpty(dev.get(DEV_IP2))) {
            dev.put("dev_ip", StringUtils.isEmpty(devInfo.get("dev_ip")) ? "" : devInfo.get("dev_ip"));
        }
        if (StringUtils.isEmpty(dev.get(DEV))) {
            dev.put("dev", StringUtils.isEmpty(devInfo.get("dev")) ? "" : devInfo.get("dev"));
        }
        if (StringUtils.isEmpty(dev.get(NAME))) {
            dev.put("name", StringUtils.isEmpty(devInfo.get("name")) ? "" : devInfo.get("name"));
        }
        if (StringUtils.isEmpty(dev.get(FACTORY))) {
            dev.put("factory", StringUtils.isEmpty(devInfo.get("factory")) ? "" : devInfo.get("factory"));
        }
        if (StringUtils.isEmpty(dev.get(PORT))) {
            dev.put("port", StringUtils.isEmpty(devInfo.get("port")) ? "" : devInfo.get("port"));
        }
        devMap.put(devInfo.get("ip"), dev);

    }


}
