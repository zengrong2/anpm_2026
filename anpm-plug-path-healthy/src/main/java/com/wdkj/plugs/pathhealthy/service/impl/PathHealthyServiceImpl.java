package com.wdkj.plugs.pathhealthy.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.RouteQuery;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.po.BizIpRPort;
import com.wdkj.plugs.model.po.ExtractDialQualityData;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.SysDailConfigTrend;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.pathhealthy.dao.click.IPathHealthyClickDao;
import com.wdkj.plugs.pathhealthy.dao.mysql.IPathHealthyDao;
import com.wdkj.plugs.pathhealthy.service.IPathHealthyService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.enu.sort.PathSortFieldEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * Description:
 * Created by zoujian ON 2021/1/21.
 */
@Service("routeService")
public class PathHealthyServiceImpl implements IPathHealthyService {
    private static Logger logger = LoggerFactory.getLogger(PathHealthyServiceImpl.class);
    //是否是科来接口
    @Value("${kelai.enable:false}")
    boolean isKelai;

    @Autowired
    private IPathHealthyDao routeMapper;

    @Autowired
    private IPathHealthyClickDao routeClickMapper;

    @Autowired
    private IOrgQueryService orgQueryService;

    @Autowired
    private TrendRestTemplateHealthyApi trendRestTemplateApi;


    private long getTwoDaysBeforeTime() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        return calendar.getTimeInMillis() / 1000;
    }

    private long parseTimeToMillis(String time) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat(DateUtil.YYYYMMDDHHMMSS);
            return sdf.parse(time).getTime() / 1000;
        } catch (ParseException e) {
            return 0L;
        }
    }

    @Override
    public Map<String, Object> getRouteList(RouteQuery routeQuery) throws ParseException {
        Map<String, Object> pages = new HashMap<>(12);
        pages.put("total", 0);
        pages.put("size", routeQuery.getPageSize());
        pages.put("pages", routeQuery.getPageNo());
        pages.put("current", routeQuery.getPageNo());
        pages.put("records", new ArrayList<>());
        //根据条件获取拨测任务
        long a = System.currentTimeMillis();
        String searchKeys = routeQuery.getSearchKeys();
        if (StringUtils.isNotBlank(searchKeys)) {
            routeQuery.setSearchKeys(null);
        }

        List<VRouteInfo> taskList = routeMapper.getTaskIdAndLink(routeQuery);
        if (CollectionUtils.isEmpty(taskList)) {
            return pages;
        }

        List<Org> orgs = orgQueryService.queryAllOrg();
        Map<Integer, String> orgNames = orgs.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
        Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(taskList.stream().map(VRouteInfo::getTaskId).collect(Collectors.toList()));
        // 设置目标名称，输定过滤数据
        taskList = taskList.stream().filter(vRouteInfo -> {
            vRouteInfo.setDestName(destIpNameDataMap.getOrDefault(vRouteInfo.getTaskId(), ""));
            vRouteInfo.setOrgName(orgNames.get(vRouteInfo.getOrgId()));
            if (StringUtils.isBlank(searchKeys)) {
                return true;
            }
            return com.wdkj.plugs.utils.string.StringUtils.matchKeyWord(searchKeys,
                    vRouteInfo.getDisplayId(), vRouteInfo.getSourceIp(), vRouteInfo.getDestIp(), vRouteInfo.getDestName());
        }).collect(Collectors.toList());

        long b = System.currentTimeMillis();
        logger.info("pathHealthy-根据条件获取拨测任务耗时：" + (b - a));
        String fieldName = routeQuery.getFieldName();
        if (StringUtils.isNotBlank(routeQuery.getFieldName())) {
            if (BROKEN_COUNT.equals(routeQuery.getFieldName()) || DEGRADATION_COUNT.equals(routeQuery.getFieldName()) ||
                    BROKENAVG.equals(routeQuery.getFieldName()) || DEGRADATIONAVG.equals(routeQuery.getFieldName()) ||
                    PathSortFieldEnum.AVGPACKETLOSSDEGRADATIONTIME.lable().equals(routeQuery.getFieldName()) ||
                    PathSortFieldEnum.PACKETLOSSDEGRADATIONCOUNT.lable().equals(routeQuery.getFieldName()) ||
                    PathSortFieldEnum.PACKETLOSSDEGRADATIONDURATION.lable().equals(routeQuery.getFieldName())) {
                fieldName = routeQuery.getFieldName();
                routeQuery.setFieldName(null);
            }
        }


        // 处理时间逻辑
        long tDaysTime = getTwoDaysBeforeTime();
        long startTime = parseTimeToMillis(routeQuery.getStartTime());
        long endTime = parseTimeToMillis(routeQuery.getEndTime());

        long oldStartTime = 0;
        long oldEndTime;

        // 判断是否需要查询历史数据
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;

        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);

        // 查询数据
        List<VRouteInfo> taskDataError = queryNew ? routeClickMapper.getPathDataTempError(startTime, endTime) : new ArrayList<>();
        if (CollectionUtils.isEmpty(taskDataError)) {
            taskDataError = new ArrayList<>();
        }
        if (queryOld) {
            //组合数据,主要是把旧数据组合到最新数据中
            List<RunTimeDataPo> runTimeList = routeMapper.getRunTimeDataList(oldStartTime, oldEndTime, TypeEnum.TYPE0.code(), routeQuery.getGroupId());
            Map<Integer, List<VRouteInfo>> infoMap = Lists.newArrayList(taskDataError).stream().collect(Collectors.groupingBy(VRouteInfo::getTaskId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    VRouteInfo newInfo = new VRouteInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setBrokenDuration(0L);
                    newInfo.setDegradationDuration(0L);
                    // 丢包劣化
                    newInfo.setPacketLossDegradationDuration(0L);
                    newInfo.setTotalDegradationDuration(0L);
                    infoMap.put(taskId, Lists.newArrayList(newInfo));
                    taskDataError.add(newInfo);
                }
                VRouteInfo info = infoMap.get(taskId).get(0);
                info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDelayDuration().intValue());
                info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                //计算总劣化时长
                if (null == info.getTotalDegradationDuration()) {
                    info.setTotalDegradationDuration(0L);
                }
                info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getDegradationDuration());
            }
        }


        // 获取任务数据
        long ya = System.currentTimeMillis();
        PageList<VRouteInfo> taskData = routeClickMapper.getPathDataTemp(routeQuery);
        System.out.println("时间：" + (System.currentTimeMillis() - ya));
        Map<Integer, VRouteInfo> taskMap = Maps.newLinkedHashMap();
        for (VRouteInfo vRouteInfo : taskData) {
            vRouteInfo.setUseRate(vRouteInfo.getRunDuration() > 0 ? 100.0 : 0);
            vRouteInfo.setGoodRate(vRouteInfo.getRunDuration() > 0 ? 100.0 : 0);
            taskMap.put(vRouteInfo.getTaskId(), vRouteInfo);
        }

        for (VRouteInfo eTask : taskDataError) {

            Integer taskId = eTask.getTaskId();
            VRouteInfo task = taskMap.getOrDefault(taskId, null);
            if (task == null) {
                continue;
            }
            task.setBrokenDuration(eTask.getBrokenDuration());
            task.setDegradationDuration(eTask.getDegradationDuration());
            task.setPacketLossDegradationDuration(eTask.getPacketLossDegradationDuration());
            if (task.getRunDuration() != null && task.getRunDuration() > 0) {
                long resultTime = (task.getRunDuration() - eTask.getBrokenDuration() - (eTask.getTotalDegradationDuration()));
                double goodRate = ((double) resultTime / task.getRunDuration()) * 100;
                goodRate = Double.parseDouble(String.format("%.2f", goodRate));
                task.setGoodRate(goodRate);
                long resultTime2 = task.getRunDuration() - eTask.getBrokenDuration();
                double goodRate2 = ((double) resultTime2 / task.getRunDuration()) * 100;
                goodRate2 = Double.parseDouble(String.format("%.2f", goodRate2));
                task.setUseRate(goodRate2);
            }
        }

        long c = System.currentTimeMillis();
        logger.info("pathHealthy-获取抽取表信息耗时：" + (c - b));
        //处理获取所有得事件和告警事件数据
        ya = System.currentTimeMillis();
        Long startTimeLong = DateUtil.dateToStampTwo(routeQuery.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(routeQuery.getEndTime());
        List<VEventCount> eventCountList = routeMapper.findEventCount(startTimeLong, endTimeLong);
        Map<String, Long> countMap = Maps.newLinkedHashMap();
        for (VEventCount vEventCount : eventCountList) {
            countMap.put(vEventCount.getTaskId() + "-" + vEventCount.getType(), vEventCount.getCount());
        }
        System.out.println("时间：" + (System.currentTimeMillis() - ya));
        logger.info("pathHealthy-获取抽取表信息耗时2：" + (System.currentTimeMillis() - c));
        c = System.currentTimeMillis();
        taskList.forEach(item -> {

            VRouteInfo item2 = taskMap.get(item.getTaskId());

            if (null != item2) {
                if ((item2.getGoodRate() != null && item2.getUseRate() != null) && (item2.getGoodRate() < 0 || item2.getUseRate() < 0)) {
                    logger.debug("--优良率/可用率小于0--优良率：" + item2.getGoodRate() + ",可用率：" + item2.getUseRate() + "--拨测健康档案--getRouteList--");
                }
                item.setGoodRate(RateUtils.processRate(item2.getGoodRate()));
                item.setUseRate(RateUtils.processRate(item2.getUseRate()));

                item.setDegradationCount(item2.getDegradationCount());
                item.setBrokenCount(item2.getBrokenCount());
                item.setPacketLossDegradationCount(item2.getPacketLossDegradationCount());

                item.setDegradationDuration(item2.getDegradationDuration());
                item.setBrokenDuration(item2.getBrokenDuration());
                item.setPacketLossDegradationDuration(item2.getPacketLossDegradationDuration());

                item.setAvgDelay(item2.getAvgDelay());
                item.setRunDuration(item2.getRunDuration());
                item.setAvgLossRate(item2.getAvgLossRate());
                item.setMaxDelay(item2.getMaxDelay());
                item.setMaxLossRate(item2.getMaxLossRate());

                item.setBrokenCount(countMap.getOrDefault(item2.getTaskId() + "-1", 0L));
                // 时延劣化事件
                if (0 == item.getDegradationDuration()) {
                    item.setDegradationCount(0L);
                } else {
                    item.setDegradationCount(countMap.getOrDefault(item2.getTaskId() + "-2", 0L));
                }
                // 丢包劣化事件
                if (0 == item.getPacketLossDegradationDuration()) {
                    item.setPacketLossDegradationCount(0);
                } else {
                    item.setPacketLossDegradationCount(countMap.getOrDefault(item2.getTaskId() + "-3", 0L).intValue());
                }

                if (null != item.getBrokenDuration()) {
                    item.setBrokenavg(item.getBrokenCount() > 0 ? (item.getBrokenDuration() / item.getBrokenCount()) : 0);
                }
                if (null != item.getDegradationDuration()) {
                    item.setDegradationavg(item.getDegradationCount() > 0 ? (item.getDegradationDuration() / item.getDegradationCount()) : 0);
                }
                if (null != item.getPacketLossDegradationDuration()) {
                    item.setAvgPacketLossDegradationTime(item.getPacketLossDegradationCount() > 0 ? (item.getPacketLossDegradationDuration() / item.getPacketLossDegradationCount()) : 0);
                }
            }
        });
        logger.info("pathHealthy-封装数据耗时1：" + (System.currentTimeMillis() - c));
        List<VRouteInfo> tasks = filterTasks(taskList, routeQuery);
        logger.info("pathHealthy-封装数据耗时2：" + (System.currentTimeMillis() - c));
        // 排序
        List<VRouteInfo> resTask = sortVRouteInfo(fieldName, routeQuery.getOrderBy(), tasks);
        int size = resTask.size();

        resTask = paginateResults(resTask, routeQuery);
        populateRouteInfo(resTask);

        pages.put("total", size);
        pages.put("records", resTask);
        return pages;
    }


    @Override
    public Map<String, Object> getRouteListTemp(RouteQuery routeQuery) throws ParseException {
        Map<String, Object> pages = new HashMap<>(12);
        pages.put("total", 0);
        pages.put("size", routeQuery.getPageSize());
        pages.put("pages", routeQuery.getPageNo());
        pages.put("current", routeQuery.getPageNo());
        pages.put("records", new ArrayList<>());
        //根据条件获取拨测任务
        String searchKeys = routeQuery.getSearchKeys();
        if (StringUtils.isNotBlank(searchKeys)) {
            routeQuery.setSearchKeys(null);
        }
        // 处理时间逻辑
        long tDaysTime = getTwoDaysBeforeTime();
        long startTime = parseTimeToMillis(routeQuery.getStartTime());
        long endTime = parseTimeToMillis(routeQuery.getEndTime());

        long oldStartTime = 0;
        long oldEndTime;

        // 判断是否需要查询历史数据
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;

        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        //处理排序字段
        String fieldName = routeQuery.getFieldName();
        if (StringUtils.isNotBlank(routeQuery.getFieldName())) {
            if (BROKEN_COUNT.equals(routeQuery.getFieldName()) || DEGRADATION_COUNT.equals(routeQuery.getFieldName()) ||
                    BROKENAVG.equals(routeQuery.getFieldName()) || DEGRADATIONAVG.equals(routeQuery.getFieldName()) ||
                    PathSortFieldEnum.AVGPACKETLOSSDEGRADATIONTIME.lable().equals(routeQuery.getFieldName()) ||
                    PathSortFieldEnum.PACKETLOSSDEGRADATIONCOUNT.lable().equals(routeQuery.getFieldName()) ||
                    PathSortFieldEnum.PACKETLOSSDEGRADATIONDURATION.lable().equals(routeQuery.getFieldName())) {
                fieldName = routeQuery.getFieldName();
                routeQuery.setFieldName(null);
            }
        }
        //处理获取所有得事件和告警事件数据
        Long startTimeLong = DateUtil.dateToStampTwo(routeQuery.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(routeQuery.getEndTime());
        // 异步执行
        //查询拨测任务信息
        CompletableFuture<List<VRouteInfo>> taskListFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VRouteInfo> taskList = routeMapper.getTaskIdAndLink(routeQuery);
            logger.info("拨测列表查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(taskList)) {
                return taskList;
            }
            return Collections.emptyList();
        });
        //查询组织机构信息
        CompletableFuture<Map<Integer, String>> orgNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Org> orgs = orgQueryService.queryAllOrg();
            logger.info("组织机构列表查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(orgs)) {
                return orgs.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
            }
            return Collections.emptyMap();
        });
        //查询ck实时数据,实时新数据
        long finalStartTime = startTime;
        CompletableFuture<List<VRouteInfo>> taskDataErrorFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VRouteInfo> taskDataError = Lists.newArrayList();
            if (queryNew) {
                taskDataError = routeClickMapper.getPathDataTempError(finalStartTime, endTime);
            }
            logger.info("查询ck实时数据耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(taskDataError)) {
                return taskDataError;
            }
            return taskDataError;
        });
        //查询总运行时长,实时新数据
        CompletableFuture<List<VRouteInfo>> taskDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VRouteInfo> taskDataOne = Lists.newArrayList();
            if (queryNew) {
                taskDataOne = routeClickMapper.getPathDataTempOneTemp(finalStartTime, endTime);
            }
            logger.info("查询总运行时长耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(taskDataOne)) {
                return taskDataOne;
            }
            return taskDataOne;
        });
        //查询平均最大时延丢包数据
        CompletableFuture<Map<Integer, VRouteInfo>> taskDataTwoFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            PageList<VRouteInfo> taskDataTwo = routeClickMapper.getPathDataTempTwo(routeQuery);
            logger.info("查询平均最大时延丢包数据耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(taskDataTwo)) {
                return taskDataTwo.stream().collect(Collectors.toMap(VRouteInfo::getTaskId, vRouteInfo -> vRouteInfo));
            }
            return Collections.emptyMap();
        });
        //查询产生事件次数
        /*CompletableFuture<Map<String, Long>> countMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VEventCount> eventCountList = routeMapper.findEventCount(startTimeLong, endTimeLong);
            logger.info("查询产生事件次数耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(eventCountList)) {
                Map<String, Long> countMap = Maps.newLinkedHashMap();
                for (VEventCount vEventCount : eventCountList) {
                    countMap.put(vEventCount.getTaskId() + "-" + vEventCount.getType(), vEventCount.getCount());
                }
                return countMap;
            }
            return Collections.emptyMap();
        });*/
        /**
         * 查询抽取的事件/告警数据
         */
        CompletableFuture<List<ExtractDialQualityData>>  extractFuture = CompletableFuture.supplyAsync(() -> {
            List<ExtractDialQualityData> extractDialQualityDatas = new LinkedList<>();
            long start = System.currentTimeMillis();
            extractDialQualityDatas = routeMapper.findEventExtractDialQualityData(startTimeLong, endTimeLong);
            logger.info("查询事件表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return extractDialQualityDatas;
        });
        // 等待查询完成
        /*CompletableFuture.allOf(taskListFuture, orgNamesFuture, taskDataErrorFuture, taskDataFuture, taskDataTwoFuture, countMapFuture).join();*/
        CompletableFuture.allOf(taskListFuture, orgNamesFuture, taskDataErrorFuture, taskDataFuture, taskDataTwoFuture, extractFuture).join();
        List<VRouteInfo> taskList;
        Map<Integer, String> orgNames;
        List<VRouteInfo> taskDataError;
        List<VRouteInfo> taskData;
        Map<Integer, VRouteInfo> taskDataTwo;
        List<ExtractDialQualityData> extractDialQualityDatas;
        /*Map<String, Long> countMap;*/
        try {
            taskList = taskListFuture.get();
            orgNames = orgNamesFuture.get();
            taskDataError = taskDataErrorFuture.get();
            taskData = taskDataFuture.get();
            taskDataTwo = taskDataTwoFuture.get();
            extractDialQualityDatas = extractFuture.get();
            /*countMap = countMapFuture.get();*/
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        if (!CollectionUtils.isEmpty(taskData)) {
            for (VRouteInfo vRouteInfo : taskData) {
                VRouteInfo dbVRouteInfo = taskDataTwo.get(vRouteInfo.getTaskId());
                if (null != dbVRouteInfo) {
                    vRouteInfo.setAvgDelay(dbVRouteInfo.getAvgDelay());
                    vRouteInfo.setMaxDelay(dbVRouteInfo.getMaxDelay());
                    vRouteInfo.setAvgLossRate(dbVRouteInfo.getAvgLossRate());
                    vRouteInfo.setMaxLossRate(dbVRouteInfo.getMaxLossRate());
                }
            }
        }
        //查询任务目标名称
        Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(taskList.stream().map(VRouteInfo::getTaskId).collect(Collectors.toList()));
        // 设置目标名称，输定过滤数据
        taskList = taskList.stream().filter(vRouteInfo -> {
            vRouteInfo.setDestName(destIpNameDataMap.getOrDefault(vRouteInfo.getTaskId(), ""));
            vRouteInfo.setOrgName(orgNames.get(vRouteInfo.getOrgId()));
            if (StringUtils.isBlank(searchKeys)) {
                return true;
            }
            return com.wdkj.plugs.utils.string.StringUtils.matchKeyWord(searchKeys,
                    vRouteInfo.getDisplayId(), vRouteInfo.getSourceIp(), vRouteInfo.getDestIp(), vRouteInfo.getDestName());
        }).collect(Collectors.toList());
        //判断是否查询之前时间的数据
        if (queryOld) {

            // 要查询旧的运行时长数据
            long startL = System.currentTimeMillis();
            //查询旧数据的总运行时长
            List<VRouteInfo> oldRunTimeTaskAnalysisListTemp = routeClickMapper.getOldRunTimeListTemp(null, oldStartTime, oldEndTime);
            logger.info("查询时间：{}", System.currentTimeMillis() - startL);
            if (CollectionUtils.isEmpty(oldRunTimeTaskAnalysisListTemp)) {
                oldRunTimeTaskAnalysisListTemp = Lists.newArrayList();
            }
            List<VRouteInfo> newRunTimeList = new ArrayList<>(taskData);
            Map<Integer, List<VRouteInfo>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(VRouteInfo::getTaskId));
            for (VRouteInfo oidRunTimeData : oldRunTimeTaskAnalysisListTemp) {
                Integer taskId = oidRunTimeData.getTaskId();
                if (!runTimeInfoMap.containsKey(taskId)) {
                    VRouteInfo newInfo = new VRouteInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setRunDuration(0L);
                    runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                    taskData.add(newInfo);
                }
                VRouteInfo info = runTimeInfoMap.get(taskId).get(0);
                info.setRunDuration(info.getRunDuration() + oidRunTimeData.getRunDuration());
            }


            //组合数据,主要是把旧数据组合到最新数据中
            List<RunTimeDataPo> runTimeList = routeMapper.getRunTimeDataList(oldStartTime, oldEndTime, TypeEnum.TYPE0.code(), routeQuery.getGroupId());
            Map<Integer, List<VRouteInfo>> infoMap = Lists.newArrayList(taskDataError).stream().collect(Collectors.groupingBy(VRouteInfo::getTaskId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    VRouteInfo newInfo = new VRouteInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setBrokenDuration(0L);
                    newInfo.setDegradationDuration(0L);
                    // 丢包劣化
                    newInfo.setPacketLossDegradationDuration(0L);
                    newInfo.setTotalDegradationDuration(0L);
                    infoMap.put(taskId, Lists.newArrayList(newInfo));
                    taskDataError.add(newInfo);
                }
                VRouteInfo info = infoMap.get(taskId).get(0);
                info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDelayDuration().intValue());
                info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                //计算总劣化时长
                if (null == info.getTotalDegradationDuration()) {
                    info.setTotalDegradationDuration(0L);
                }
                info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getDegradationDuration());
            }
        }

        Map<Integer, ExtractDialQualityData> nodeMap = getExtractDialQualityDataMap(extractDialQualityDatas);
        // 获取任务数据
        /*PageList<VRouteInfo> taskData = routeClickMapper.getPathDataTemp(routeQuery);*/
        Map<Integer, VRouteInfo> taskMap = Maps.newLinkedHashMap();
        for (VRouteInfo vRouteInfo : taskData) {
            vRouteInfo.setUseRate(vRouteInfo.getRunDuration() > 0 ? 100.0 : 0);
            vRouteInfo.setGoodRate(vRouteInfo.getRunDuration() > 0 ? 100.0 : 0);
            taskMap.put(vRouteInfo.getTaskId(), vRouteInfo);
        }
        for (VRouteInfo eTask : taskDataError) {
            Integer taskId = eTask.getTaskId();
            VRouteInfo task = taskMap.getOrDefault(taskId, null);
            if (task == null) {
                continue;
            }
            task.setBrokenDuration(eTask.getBrokenDuration());
            task.setDegradationDuration(eTask.getDegradationDuration());
            task.setPacketLossDegradationDuration(eTask.getPacketLossDegradationDuration());
            if (task.getRunDuration() != null && task.getRunDuration() > 0) {
                long resultTime = (task.getRunDuration() - eTask.getBrokenDuration() - (eTask.getTotalDegradationDuration()));
                double goodRate = ((double) resultTime / task.getRunDuration()) * 100;
                goodRate = Double.parseDouble(String.format("%.2f", goodRate));
                task.setGoodRate(goodRate);
                long resultTime2 = task.getRunDuration() - eTask.getBrokenDuration();
                double goodRate2 = ((double) resultTime2 / task.getRunDuration()) * 100;
                goodRate2 = Double.parseDouble(String.format("%.2f", goodRate2));
                task.setUseRate(goodRate2);
            }
        }
        /*//处理获取所有得事件和告警事件数据
        Long startTimeLong = DateUtil.dateToStampTwo(routeQuery.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(routeQuery.getEndTime());
        List<VEventCount> eventCountList = routeMapper.findEventCount(startTimeLong, endTimeLong);
        Map<String, Long> countMap = Maps.newLinkedHashMap();
        for (VEventCount vEventCount : eventCountList) {
            countMap.put(vEventCount.getTaskId() + "-" + vEventCount.getType(), vEventCount.getCount());
        }*/
        taskList.forEach(item -> {
            VRouteInfo item2 = taskMap.get(item.getTaskId());
            if (null != item2) {
                if ((item2.getGoodRate() != null && item2.getUseRate() != null) && (item2.getGoodRate() < 0 || item2.getUseRate() < 0)) {
                    logger.debug("--优良率/可用率小于0--优良率：" + item2.getGoodRate() + ",可用率：" + item2.getUseRate() + "--拨测健康档案--getRouteList--");
                }
                item.setGoodRate(RateUtils.processRate(item2.getGoodRate()));
                item.setUseRate(RateUtils.processRate(item2.getUseRate()));

                item.setDegradationCount(item2.getDegradationCount());
                item.setBrokenCount(item2.getBrokenCount());
                item.setPacketLossDegradationCount(item2.getPacketLossDegradationCount());

                item.setDegradationDuration(item2.getDegradationDuration());
                item.setBrokenDuration(item2.getBrokenDuration());
                item.setPacketLossDegradationDuration(item2.getPacketLossDegradationDuration());

                item.setAvgDelay(item2.getAvgDelay());
                item.setRunDuration(item2.getRunDuration());
                item.setAvgLossRate(item2.getAvgLossRate());
                item.setMaxDelay(item2.getMaxDelay());
                item.setMaxLossRate(item2.getMaxLossRate());

                ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(item2.getTaskId(),null);
                item.setBrokenCount(0l);
                // 时延劣化事件
                if (0 == item.getDegradationDuration()) {
                    item.setDegradationCount(0L);
                }
                // 丢包劣化事件
                if (0 == item.getPacketLossDegradationDuration()) {
                    item.setPacketLossDegradationCount(0);
                }
                if(null != extractDialQualityData){
                    //中断次数
                    if (!CollectionUtils.isEmpty(extractDialQualityData.getBreakIds())) {
                        Long brokenCount = extractDialQualityData.getBreakIds().stream().distinct().count();
                        item.setBrokenCount(brokenCount);
                    }
                    // 时延劣化次数
                    if (!CollectionUtils.isEmpty(extractDialQualityData.getDegIds())) {
                        Long degCount = extractDialQualityData.getDegIds().stream().distinct().count();
                        item.setDegradationCount(degCount);
                    }
                    //丢包劣化次数
                    if (!CollectionUtils.isEmpty(extractDialQualityData.getLoseIds())) {
                        Long loseCount = extractDialQualityData.getLoseIds().stream().distinct().count();
                        item.setPacketLossDegradationCount(loseCount.intValue());
                    }
                }

                /*item.setBrokenCount(countMap.getOrDefault(item2.getTaskId() + "-1", 0L));
                // 时延劣化事件
                if (0 == item.getDegradationDuration()) {
                    item.setDegradationCount(0L);
                } else {
                    item.setDegradationCount(countMap.getOrDefault(item2.getTaskId() + "-2", 0L));
                }
                // 丢包劣化事件
                if (0 == item.getPacketLossDegradationDuration()) {
                    item.setPacketLossDegradationCount(0);
                } else {
                    item.setPacketLossDegradationCount(countMap.getOrDefault(item2.getTaskId() + "-3", 0L).intValue());
                }*/

                if (null != item.getBrokenDuration()) {
                    if(null == item.getBrokenCount()){
                        item.setBrokenCount(0l);
                    }
                    item.setBrokenavg(item.getBrokenCount() > 0 ? (item.getBrokenDuration() / item.getBrokenCount()) : 0);
                }
                if (null != item.getDegradationDuration()) {
                    if(null == item.getDegradationCount()){
                        item.setDegradationCount(0l);
                    }
                    item.setDegradationavg(item.getDegradationCount() > 0 ? (item.getDegradationDuration() / item.getDegradationCount()) : 0);
                }
                if (null != item.getPacketLossDegradationDuration()) {
                    if(null == item.getPacketLossDegradationCount()){
                        item.setPacketLossDegradationCount(0);
                    }
                    item.setAvgPacketLossDegradationTime(item.getPacketLossDegradationCount() > 0 ? (item.getPacketLossDegradationDuration() / item.getPacketLossDegradationCount()) : 0);
                }
            }
        });
        List<VRouteInfo> tasks = filterTasks(taskList, routeQuery);
        // 排序
        List<VRouteInfo> resTask = sortVRouteInfo(fieldName, routeQuery.getOrderBy(), tasks);
        int size = resTask.size();

        resTask = paginateResults(resTask, routeQuery);
        populateRouteInfo(resTask);

        pages.put("total", size);
        pages.put("records", resTask);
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
                    if(com.wdkj.plugs.utils.string.StringUtils.isNotBlank(newBreakIdsStr)){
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
                    if(com.wdkj.plugs.utils.string.StringUtils.isNotBlank(newDegIdsStr)){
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
                    if(com.wdkj.plugs.utils.string.StringUtils.isNotBlank(newLoseIdsStr)){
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
                    if(com.wdkj.plugs.utils.string.StringUtils.isNotBlank(newBreakIdsStr)){
                        newExtractDialQualityData.setBreakIds(Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    //时延劣化ids
                    String newDegIdsStr = data.getDegIdsStr();
                    if(com.wdkj.plugs.utils.string.StringUtils.isNotBlank(newDegIdsStr)){
                        newExtractDialQualityData.setDegIds(Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    //丢包劣化ids
                    String newLoseIdsStr = data.getLoseIdsStr();
                    if(com.wdkj.plugs.utils.string.StringUtils.isNotBlank(newLoseIdsStr)){
                        newExtractDialQualityData.setLoseIds(Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    nodeMap.put(data.getTaskId(),newExtractDialQualityData);
                }
            });
        }
        return nodeMap;
    }

    // 过滤任务的方法
    private List<VRouteInfo> filterTasks(List<VRouteInfo> taskList, RouteQuery routeQuery) {
        return taskList.stream()
                .filter(item -> (item.getGoodRate() == null || routeQuery.getGoodRate() == null || item.getGoodRate() <= routeQuery.getGoodRate())
                        && (item.getUseRate() == null || routeQuery.getUseRate() == null || item.getUseRate() <= routeQuery.getUseRate()))
                .collect(Collectors.toList());
    }

    // 分页的方法
    private List<VRouteInfo> paginateResults(List<VRouteInfo> resTask, RouteQuery routeQuery) {
        return resTask.stream()
                .skip((long) (routeQuery.getPageNo() - 1) * routeQuery.getPageSize())
                .limit(routeQuery.getPageSize())
                .collect(Collectors.toList());
    }

    // 填充路由信息的方法
    private void populateRouteInfo(List<VRouteInfo> resTask) {
        if (CollectionUtils.isEmpty(resTask)) {
            return;
        }
        List<VTaskRouteInfo> routeInfoList = routeMapper.getRouteIdMap(resTask.stream().map(VRouteInfo::getTaskId).collect(Collectors.toList()));
        Map<Integer, List<VTaskRouteInfo>> routeInfoMap = routeInfoList.stream().collect(Collectors.groupingBy(VTaskRouteInfo::getTaskId));

        resTask.forEach(vRouteInfo -> {
            List<VTaskRouteInfo> taskRouteInfoList = routeInfoMap.get(vRouteInfo.getTaskId());
            if (taskRouteInfoList != null && !taskRouteInfoList.isEmpty()) {
                vRouteInfo.setLinkIds(taskRouteInfoList.get(0).getRouteIds());
            }
        });
    }


    /**
     * 处理拨测任务目标ip名称
     *
     * @param taskIds
     */
    public Map<Integer, String> queryDialConfigVoDestIpName(List<Integer> taskIds) {
        DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
        query.setTaskIds(taskIds);
        List<NodeIpDeviceName> dataList = trendRestTemplateApi.findTaskDestIpNameByTaskId(query);
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_MAP;
        }
        return dataList.stream().filter(t -> StringUtils.isNotBlank(t.getDeviceName())).collect(Collectors.toMap(NodeIpDeviceName::getTaskId, NodeIpDeviceName::getDeviceName));
    }

    /**
     * 排序
     *
     * @param fieldName
     * @param orderBy
     * @param tasks
     * @return
     */
    private List<VRouteInfo> sortVRouteInfo(String fieldName, String orderBy, List<VRouteInfo> tasks) {
        List<VRouteInfo> resTasks = new ArrayList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case "brokenCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getBrokenCount, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getBrokenCount, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getBrokenDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getBrokenDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getDegradationCount, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getDegradationCount, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenavg":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getBrokenavg, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getBrokenavg, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationavg":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getDegradationavg, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getDegradationavg, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "packetLossDegradationCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getPacketLossDegradationCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getPacketLossDegradationCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "avgPacketLossDegradationTime":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getAvgPacketLossDegradationTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getAvgPacketLossDegradationTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "packetLossDegradationDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getPacketLossDegradationDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getPacketLossDegradationDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "useRate":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getUseRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getUseRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "goodRate":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getGoodRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getGoodRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "maxDelay":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getMaxDelay, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getMaxDelay, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "avgDelay":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getAvgDelay, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getAvgDelay, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "maxLossRate":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getMaxLossRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getMaxLossRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "avgLossRate":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getAvgLossRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VRouteInfo::getAvgLossRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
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


    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(List<Integer> taskIds, String startTime, String endTime) {
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = new HashMap<>(12);
        if (null != taskIds && taskIds.size() > 0) {
            List<VNodeQualityEventInfo> allEngineEvent = new ArrayList<>();
            Long startTimeLong = DateUtil.dateToStampTwo(startTime);
            Long endTimeLong = DateUtil.dateToStampTwo(endTime);
            /*allEngineEvent = routeMapper.findAllEngineEventByIds(taskIds.stream().distinct().collect(Collectors.toList()),startTime,endTime);*/
            List<VNodeQualityEventInfo> allEngineEventOne = routeMapper.findNewAllEngineEventByIds(startTimeLong, endTimeLong);
            List<VNodeQualityEventInfo> allEngineEventTwo = routeMapper.findHistoryAllEngineEventByIds(startTimeLong, endTimeLong);
            if (null != allEngineEventOne && allEngineEventOne.size() > 0) {
                allEngineEvent.addAll(allEngineEventOne);
            }
            if (null != allEngineEventTwo && allEngineEventTwo.size() > 0) {
                allEngineEvent.addAll(allEngineEventTwo);
            }
            if (null != allEngineEvent && allEngineEvent.size() > 0) {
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
    public Map<String, Object> getLinkRouteList(RouteQuery routeQuery) {
        Map<String, Object> pages = new HashMap<>(12);
        pages.put("total", 0);
        pages.put("size", routeQuery.getPageSize());
        pages.put("pages", routeQuery.getPageNo());
        pages.put("current", routeQuery.getPageNo());
        pages.put("records", new ArrayList<>());
        if (routeQuery.getPageNo() < 1) {
            routeQuery.setPageNo(1);
        }
        if (routeQuery.getPageSize() < 0) {
            routeQuery.setPageSize(10);
        }
        int current = (routeQuery.getPageNo() - 1) * routeQuery.getPageSize();
        routeQuery.setCurrent(current);

        //根据条件获取拨测任务
        long a = System.currentTimeMillis();
        List<VRouteInfo> taskList = routeMapper.getTaskIdAndLinkByTaskId(routeQuery);
        if (taskList.size() == 0) {
            return pages;
        }
        long b = System.currentTimeMillis();
        logger.debug("pathHealthy-根据条件获取拨测任务耗时：" + (b - a));
        //遍历获取ids
//        List<Integer> ids = taskList.stream().map(item -> item.getTaskId()).collect(Collectors.toList());
//        //获取抽取表信息
//        List<VRouteInfo> taskData = routeClickMapper.getPathData(routeQuery, ids);
        PageList<VRouteInfo> taskData = routeClickMapper.getPathData(routeQuery);

        long c = System.currentTimeMillis();
        logger.debug("pathHealthy-获取抽取表信息耗时：" + (c - b));
        taskList.stream().forEach(item -> {
            taskData.stream().forEach(item2 -> {
                if (item.getTaskId().equals(item2.getTaskId())) {
                    item.setDegradationavg(item2.getDegradationCount() == 0 || item2.getDegradationCount() == null ? 0 : item2.getDegradationDuration() / item2.getDegradationCount());
                    item.setBrokenavg(item2.getBrokenCount() == 0 || item2.getBrokenCount() == null ? 0 : item2.getBrokenDuration() / item2.getBrokenCount());
                    if ((item2.getGoodRate() != null && item2.getUseRate() != null) && (item2.getGoodRate() < 0 || item2.getUseRate() < 0))
                        logger.debug("--优良率/可用率小于0--优良率：" + item2.getGoodRate() + ",可用率：" + item2.getUseRate() + "--拨测健康档案--getRouteList--");
                    item.setGoodRate(RateUtils.processRate(item2.getGoodRate()));
                    item.setUseRate(RateUtils.processRate(item2.getUseRate()));
                    item.setDegradationCount(item2.getDegradationCount());
                    item.setBrokenCount(item2.getBrokenCount());
                    item.setDegradationDuration(item2.getDegradationDuration());
                    item.setBrokenDuration(item2.getBrokenDuration());
                    item.setAvgDelay(item2.getAvgDelay());
                    item.setRunDuration(item2.getRunDuration());
                    item.setAvgLossRate(item2.getAvgLossRate());
                    item.setMaxDelay(item2.getMaxDelay());
                    item.setMaxLossRate(item2.getMaxLossRate());
                }
            });
        });

        taskList.forEach(item -> {
            String ss = item.getLinkIds();
            if (StringUtils.isNotEmpty(ss)) {
                List<Integer> linkIdList = Arrays.stream(ss.split(",")).map(Integer::parseInt).collect(Collectors.toList());
                routeQuery.setLinkIdList(linkIdList);
                //clickHouse数据
                List<VRouteInfo> clickLinkList = routeClickMapper.getLinkPathData(routeQuery);
                //原始数据
                List<VRouteInfo> liskList = routeMapper.getLinkDataById(ss);

                for (VRouteInfo linkData : liskList) {
                    linkData.setDestIp(IPPoolUtil.int2ip(Long.parseLong(linkData.getDestIp())));
                    linkData.setSourceIp(IPPoolUtil.int2ip(Long.parseLong(linkData.getSourceIp())));
                    linkData.setTaskId(item.getTaskId());
                    linkData.setCreateTime(item.getCreateTime());
                    for (VRouteInfo lisk : clickLinkList) {
                        if (isKelai) {
                            logger.debug("链路原始信息: {}", linkData);
                            logger.debug("本次循环-clickhouse链路信息: {}", lisk);
                        }
                        if (lisk != null) {
                            if (linkData.getLinkId().equals(lisk.getLinkId())) {
                                linkData.setDegradationavg(lisk.getDegradationCount() == 0 || lisk.getDegradationCount() == null ? 0 : lisk.getDegradationDuration() / lisk.getDegradationCount());
                                linkData.setBrokenavg(lisk.getBrokenCount() == 0 || lisk.getBrokenCount() == null ? 0 : lisk.getBrokenDuration() / lisk.getBrokenCount());
                                linkData.setBrokenCount(lisk.getBrokenCount());
                                linkData.setDegradationCount(lisk.getDegradationCount());
                                linkData.setGoodRate(RateUtils.processRate(lisk.getGoodRate()));
                                linkData.setUseRate(RateUtils.processRate(lisk.getUseRate()));
                                linkData.setBrokenDuration(lisk.getBrokenDuration());
                                linkData.setDegradationDuration(lisk.getDegradationDuration());
                                linkData.setAvgDelay(lisk.getAvgDelay());
                                linkData.setMaxDelay(lisk.getMaxDelay());
                                linkData.setAvgLossRate(lisk.getAvgLossRate());
                                linkData.setMaxLossRate(lisk.getMaxLossRate());
                            }
                        }
                    }
                }
                item.setLinkList(liskList);
            }
        });


//        pages.put("current",taskList.size()%routeQuery.getPageNo()==0?taskList.size()/routeQuery.getPageNo():(taskList.size()/routeQuery.getPageNo())+1);
        pages.put("total", taskList.size());
        pages.put("records", taskList);
        return pages;
    }


    //计算两数百分比
    private Double getPercent(Long numerator, Long denominator) {
        if (numerator == null || numerator == null) {
            return null;
        }
        if (numerator < 0) {
            return 0.00;
        }
        BigDecimal numeratorBD = new BigDecimal(numerator);
        BigDecimal denominatorBD = new BigDecimal(denominator);
        if (denominatorBD.compareTo(new BigDecimal(0)) < 1) {
            return null;
        }
        if (numeratorBD.compareTo(denominatorBD) >= 1) {
            return 100.00;
        }
        numeratorBD = numeratorBD.multiply(new BigDecimal(100));
        Double percentResult = numeratorBD.divide(denominatorBD, 2, RoundingMode.FLOOR).doubleValue();
        return percentResult;
    }

    //获取节点名称集合
    private Map<String, String> getNodesNameMap() {
        List<BizIpRPort> specialNodeNameList = routeMapper.getNodesName();
        Map<String, String> nodesNameMap = new HashMap<>(12);
        specialNodeNameList.forEach(nodeNameMap -> {
            if (nodeNameMap != null) {
                nodesNameMap.put(nodeNameMap.getIp(), nodeNameMap.getAlias());
            }
        });
        return nodesNameMap;
    }

    @Override
    public VRouteTrendVo getDelayLossTrend(RouteQuery routeQuery) {
        VRouteTrendVo routeTrendVo = new VRouteTrendVo();
        String sql = getSql(routeQuery, routeTrendVo);
        routeQuery.setSql(sql);
        List<SysDailConfigTrend> sysDailConfigTrend = routeClickMapper.getDelayLossTrend(routeQuery);
        List<String[]> delays = routeTrendVo.getLineOne();
        List<String[]> lossRates = routeTrendVo.getLineTwo();
        for (SysDailConfigTrend trend : sysDailConfigTrend) {
            String createTs = trend.getCreateTs();
            Double delay = trend.getDelay();
            Double lossRate = trend.getLoseRate();
            delays.add(new String[]{createTs, String.valueOf(delay)});
            lossRates.add(new String[]{createTs, String.valueOf(lossRate)});
        }
        return routeTrendVo;
    }

    public String getSql(RouteQuery routeQuery, VRouteTrendVo routeTrendVo) {
        StringBuilder sb = new StringBuilder();
        String[] linkIdArr = routeQuery.getLinkIds().split(",");
        for (int i = 0; i < linkIdArr.length; i++) {
            String s = linkIdArr[i];
            String tableName = getDelayTableName(routeQuery, Integer.parseInt(s), routeTrendVo);
            String sql = "SELECT\n" +
                    "\tcur_ip,\n" +
                    "\tdelay,\n" +
                    "\tlose_rate,\n" +
                    "\tlose_rate_substract,\n" +
                    "\tcreate_ts\n" +
                    "FROM\n" +
                    "\t" + tableName + " \n" +
                    "WHERE\n" +
                    "\tcur_ip = " + IPPoolUtil.ip2int(routeQuery.getDestIp()) + "\n" +
                    "\tAND link_id = " + s + "\n" +
                    "\tAND create_ts > toUnixTimestamp('" + routeQuery.getStartTime() + "') \n" +
                    "\tAND create_ts <= toUnixTimestamp('" + routeQuery.getEndTime() + "')";
            sb.append(sql);
            if (i < linkIdArr.length - 1) {
                sb.append("\n union all \n");
            }
        }
        return sb.toString();
    }

    private String getDelayTableName(RouteQuery routeQuery, Integer linkId, VRouteTrendVo routeTrendVo) {
        routeTrendVo.setLevel(routeQuery.getLevel());
        if (routeQuery.getLevel() == null) {
            //获取丢包时延表名
            String endTime = routeQuery.getEndTime();
            String startTime = routeQuery.getStartTime();
            int level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DELAYLOSE_TREND_TYPE, false).ordinal();
            routeTrendVo.setLevel(level);
            return DynamicTableContext.genTraceDataTableName(routeQuery.getDestIp(), linkId, level, routeQuery.isHigh());
        }
        return DynamicTableContext.genTraceDataTableName(routeQuery.getDestIp(), linkId, routeQuery.getLevel(), routeQuery.isHigh());
    }

}
