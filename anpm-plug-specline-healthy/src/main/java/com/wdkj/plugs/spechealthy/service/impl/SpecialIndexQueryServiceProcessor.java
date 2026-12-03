package com.wdkj.plugs.spechealthy.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.model.vo.VSpecialIndexSortInfo;
import com.wdkj.plugs.spechealthy.dao.click.ISpecialIndexClickDao;
import com.wdkj.plugs.spechealthy.dao.click.ISpecialIndexClickExtMapper;
import com.wdkj.plugs.spechealthy.dao.mysql.ISpecialIndexDao;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.enu.sort.SpecialSortFieldEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.ASC;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/2
 * 描述：
 */
public class SpecialIndexQueryServiceProcessor {

    private static Logger logger = LoggerFactory.getLogger(SpecialIndexQueryServiceProcessor.class);

    private List<SpecialRunTimeInfoPo> runTimeInfoPos = new ArrayList<>();
    private final Map<Integer, SpecialEventInfoPo> specialClickHouseCacheMap = Maps.newLinkedHashMap();
    private final Map<Integer, SpecialFlowInfoPo> specialFlowSpeedCacheMap = Maps.newLinkedHashMap();
    private final Map<Integer, Long> specialRunTimeInfoCacheMap = Maps.newLinkedHashMap();
    private final Map<Integer, SpecialExtractInfoPo> specialExtractInfoCacheMap = Maps.newLinkedHashMap();
    private Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = Maps.newLinkedHashMap();

    public final ISpecialIndexClickExtMapper specialIndexClickExtMapper;
    public final ISpecialIndexClickDao specialIndexClickMapper;
    private ISpecialIndexDao specialIndexDao;

    public SpecialIndexQueryServiceProcessor(ISpecialIndexClickExtMapper specialIndexClickExtMapper,
                                             ISpecialIndexClickDao specialIndexClickMapper) {
        this.specialIndexClickExtMapper = specialIndexClickExtMapper;
        this.specialIndexClickMapper = specialIndexClickMapper;
    }

    public void execRateQuery(SpecialIndexQuery specialIndexQuery) {
        CompletableFuture<Void> specialRunTimeDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询运行时间
            querySpecialRunTimeData(specialIndexQuery);
            logger.info("execRateQuery-querySpecialRunTimeData 查询1：{}", System.currentTimeMillis() - start);
            return null;
        });
        CompletableFuture<Void> specialEventDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询事件数据
            querySpecialEventData(specialIndexQuery);
            logger.info("execRateQuery-querySpecialRunTimeData 查询1：{}", System.currentTimeMillis() - start);
            return null;
        });

        // 等待查询完成
        CompletableFuture.allOf(specialRunTimeDataFuture, specialEventDataFuture).join();
        try {
            specialRunTimeDataFuture.get();
            specialEventDataFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }

    public void execQuery(SpecialIndexQuery specialIndexQuery) {
        // 查询运行时间
        CompletableFuture<Void> specialRunTimeDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            querySpecialRunTimeData(specialIndexQuery);
            logger.info("SpecialIndexQueryServiceProcessor-querySpecialRunTimeData 查询1：{}", System.currentTimeMillis() - start);
            return null;
        });

        CompletableFuture<Void> specialFlowDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 流速信息
            querySpecialFlowSpeedData(specialIndexQuery);
            logger.info("SpecialIndexQueryServiceProcessor-querySpecialFlowSpeedData 查询2：{}", System.currentTimeMillis() - start);
            return null;
        });
        CompletableFuture<Void> specialEventDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询事件数据
            querySpecialEventData(specialIndexQuery);
            logger.info("SpecialIndexQueryServiceProcessor-querySpecialEventData 查询3：{}", System.currentTimeMillis() - start);
            return null;
        });
        CompletableFuture<Void> specialExtractDataFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询抽取数据
            querySpecialExtractData(specialIndexQuery);
            logger.info("SpecialIndexQueryServiceProcessor-querySpecialExtractData 查询4：{}", System.currentTimeMillis() - start);
            return null;
        });

        // 等待查询完成
        CompletableFuture.allOf(specialRunTimeDataFuture, specialFlowDataFuture, specialEventDataFuture, specialExtractDataFuture).join();
        try {
            specialRunTimeDataFuture.get();
            specialFlowDataFuture.get();
            specialEventDataFuture.get();
            specialExtractDataFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }

    /***
     *  查询专线运行时长数据
     * @author zxq(956607644 @ qq.com)
     * @date 2025/9/29 16:47
     * @param specialIndexQuery

     * @return void
     */
    private void querySpecialRunTimeData(SpecialIndexQuery specialIndexQuery) {
        QueryTime queryTime = new QueryTime(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        specialIndexQuery.setStartTimeStamp(queryTime.getStartTime());
        specialIndexQuery.setEndTimeStamp(queryTime.getEndTime());
        List<SpecialRunTimeInfoPo> runTimeTaskList = null;

        List<Integer> idList = specialIndexQuery.getIdList();

        if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
            runTimeTaskList = specialIndexClickExtMapper.getRunTimeTaskListTemp(null, specialIndexQuery);
        }

        if (CollectionUtils.isEmpty(runTimeTaskList)) {
            runTimeTaskList = new ArrayList<>();
        }


        runTimeTaskList = runTimeTaskList.stream().filter(trt -> null != trt.getSpecialId() && idList.contains(trt.getSpecialId())).collect(Collectors.toList());

        if (Boolean.TRUE.equals(queryTime.getQueryOld())) {
            // 历史运行时长
            // 旧数据的运行时长
            long startL = System.currentTimeMillis();
            //查询旧数据的总运行时长
            List<SpecialRunTimeInfoPo> oldRunTimeTaskList = specialIndexClickExtMapper.getOldRunTimeTaskListTemp(null, queryTime.getOldStartTime(), queryTime.getOldEndTime());
            logger.info("查询旧的运行时长花费 时间：{}", System.currentTimeMillis() - startL);
            if (!CollectionUtils.isEmpty(oldRunTimeTaskList)) {
                oldRunTimeTaskList = oldRunTimeTaskList.stream().filter(runTimeDataPo -> {
                    Integer taskId = runTimeDataPo.getSpecialId();
                    if (Objects.nonNull(taskId)) {
                        return idList.contains(taskId);
                    }
                    return false;
                }).collect(Collectors.toList());
            }

            List<SpecialRunTimeInfoPo> newRunTimeList = new ArrayList<>(runTimeTaskList);
            Map<Integer, List<SpecialRunTimeInfoPo>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(SpecialRunTimeInfoPo::getSpecialId));
            for (SpecialRunTimeInfoPo oidRunTimeData : oldRunTimeTaskList) {
                Integer taskId = oidRunTimeData.getSpecialId();
                if (!runTimeInfoMap.containsKey(taskId)) {
                    SpecialRunTimeInfoPo newInfo = new SpecialRunTimeInfoPo();
                    newInfo.setSpecialId(taskId);
                    newInfo.setRunTime(0L);
                    newInfo.setBusyTime(0L);
                    newInfo.setPowerDownTime(0L);
                    newInfo.setCutTime(0L);
                    runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                    runTimeTaskList.add(newInfo);
                }
                SpecialRunTimeInfoPo info = runTimeInfoMap.get(taskId).get(0);
                info.setRunTime(info.getRunTime() + oidRunTimeData.getRunTime());
            }

        }

        if (!CollectionUtils.isEmpty(runTimeTaskList)) {
            this.runTimeInfoPos = runTimeTaskList;
            // 处理运行时间
            runTimeTaskList.forEach(specialRunTimeInfoPo -> {
                specialRunTimeInfoCacheMap.put(specialRunTimeInfoPo.getSpecialId(), specialRunTimeInfoPo.getRunTime());
            });
        }
    }

    private void querySpecialFlowSpeedData(SpecialIndexQuery specialIndexQuery) {
        List<Integer> idList = specialIndexQuery.getIdList();
        if (CollectionUtils.isEmpty(idList)) {
            return;
        }
        // 流速信息
        List<SpecialFlowInfoPo> dbFlowSpeedList = specialIndexClickMapper.getFlowSpeeds(null, specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        if (CollectionUtils.isEmpty(dbFlowSpeedList)) {
            return;
        }
        List<SpecialFlowInfoPo> flowSpeedList = dbFlowSpeedList.stream().filter(fsl -> idList.contains(fsl.getSpecialId())).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(flowSpeedList)) {
            return;
        }
        List<SpecialMatchFlow> dbSpecialMatchFlows = specialIndexDao.querySpecialMatchFlow(null);
        if (CollectionUtils.isEmpty(dbSpecialMatchFlows)) {
            dbSpecialMatchFlows = Lists.newArrayList();
        }
        List<SpecialMatchFlow> specialMatchFlows = dbSpecialMatchFlows.stream().filter(smf -> idList.contains(smf.getSpecialId())).collect(Collectors.toList());
        Map<Integer, SpecialMatchFlow> specialMatchFlowMap = new HashMap<>(specialMatchFlows.size());
        // 设置设备Ip和接口Ip
        for (SpecialMatchFlow specialMatchFlow : specialMatchFlows) {
            specialMatchFlowMap.put(specialMatchFlow.getSpecialId(), specialMatchFlow);
        }

        flowSpeedList.stream().forEach(specialFlowInfoPo -> {

            SpecialMatchFlow matchFlow = specialMatchFlowMap.getOrDefault(specialFlowInfoPo.getSpecialId(), null);
            if (Objects.nonNull(matchFlow)) {
                specialFlowInfoPo.setDevIp(matchFlow.getDevIp());
                specialFlowInfoPo.setInterfaceIp(matchFlow.getInterfaceIp());
            } else {
                // 专线没有匹配流量端口
                specialFlowInfoPo.setAvgFlowIntoSpeed(null);
                specialFlowInfoPo.setAvgFlowOutSpeed(null);
                specialFlowInfoPo.setIntoBandwithRate(null);
                specialFlowInfoPo.setOutBandwithRate(null);
                specialFlowInfoPo.setMaxFlowIntoSpeed(null);
                specialFlowInfoPo.setMaxFlowOutSpeed(null);
            }

            // 翻入map集合中
            specialFlowSpeedCacheMap.put(specialFlowInfoPo.getSpecialId(), specialFlowInfoPo);
        });
    }

    private void querySpecialEventData(SpecialIndexQuery specialIndexQuery) {
        List<Integer> idList = specialIndexQuery.getIdList();
        if (CollectionUtils.isEmpty(idList)) {
            return;
        }
        // 默认为事件维度
        int typ = 1;
        QueryTime queryTime = new QueryTime(specialIndexQuery.getStartTime(), specialIndexQuery.getEndTime());
        specialIndexQuery.setStartTimeStamp(queryTime.getStartTime());
        specialIndexQuery.setEndTimeStamp(queryTime.getEndTime());
        List<SpecialEventInfoPo> specialEventInfoAll = null;

        // 新数据
        if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
            specialEventInfoAll = specialIndexClickExtMapper.querySpecialEventDataTemp(null, specialIndexQuery);
        }

        if (CollectionUtils.isEmpty(specialEventInfoAll)) {
            specialEventInfoAll = new ArrayList<>();
        }

        specialEventInfoAll = specialEventInfoAll.stream().filter(trt -> null != trt.getSpecialId() && idList.contains(trt.getSpecialId())).collect(Collectors.toList());

        if (Boolean.TRUE.equals(queryTime.getQueryOld())) {


            // 获取   cutTime ，powerDownTime ， busyTime 值
            Map<Integer, List<SpecialRunTimeInfoPo>> runTimeDataMap = runTimeInfoPos.stream().collect(Collectors.groupingBy(SpecialRunTimeInfoPo::getSpecialId));
            if (CollectionUtils.isEmpty(runTimeDataMap)) {
                runTimeDataMap = Maps.newHashMap();
            }

            //组合数据,主要是把旧数据组合到最新数据中
            List<RunTimeDataPo> runTimeList = specialIndexDao.getRunTimeDataList(queryTime.getOldStartTime(), queryTime.getOldEndTime(), TypeEnum.TYPE5.code(), null);
            // 过滤掉 不属于 条件的任务，没有放在 SQL 语句中去查， 防止查询数据库的时候，内存溢出了。
            if (!CollectionUtils.isEmpty(runTimeList)) {
                runTimeList = runTimeList.stream().filter(runTimeDataPo -> {
                    return idList.contains(runTimeDataPo.getDataId());
                }).collect(Collectors.toList());
            }
            if (CollectionUtils.isEmpty(runTimeList)) {
                runTimeList = new ArrayList<>();
            }
            List<SpecialEventInfoPo> newList = new ArrayList<>(specialEventInfoAll);
            Map<Integer, List<SpecialEventInfoPo>> infoMap = newList.stream().collect(Collectors.groupingBy(SpecialEventInfoPo::getSpecialId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    SpecialEventInfoPo newInfo = new SpecialEventInfoPo();
                    newInfo.setSpecialId(taskId);
                    // 中断
                    newInfo.setBrokenTime(0L);
                    // 时延劣化
                    newInfo.setDegradationTime(0L);
                    // 丢包劣化
                    newInfo.setPacketLossDegradationDuration(0L);
                    //总劣化时长
                    newInfo.setTotalDegradationTime(0L);
                    newInfo.setCutTime(0L);
                    newInfo.setBusyTime(0L);
                    newInfo.setPowerDownTime(0L);
                    infoMap.put(taskId, Lists.newArrayList(newInfo));
                    specialEventInfoAll.add(newInfo);
                }
                SpecialEventInfoPo info = infoMap.get(taskId).get(0);
                if (TypeEnum.TYPE1.code() == typ) {
                    // 中断
                    info.setBrokenTime(null == info.getBrokenTime() ? 0 : info.getBrokenTime() + runTimeData.getBrokenDuration().intValue());
                    info.setDegradationTime(null == info.getDegradationTime() ? 0 : info.getDegradationTime() + runTimeData.getDelayDuration().intValue());
                    info.setPacketLossDegradationDuration(null == info.getPacketLossDegradationDuration() ? 0 : info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationTime()) {
                        info.setTotalDegradationTime(0L);
                    }
                    info.setTotalDegradationTime(info.getTotalDegradationTime() + runTimeData.getDegradationDuration());

                } else {
                    // 故障
                    info.setBrokenTime((info.getBrokenTime() == null ? 0 : info.getBrokenTime()) + runTimeData.getAlarmBrokenDuration().intValue());
                    info.setDegradationTime((info.getDegradationTime() == null ? 0 : info.getDegradationTime()) + runTimeData.getAlarmDelayDuration().intValue());
                    info.setPacketLossDegradationDuration((info.getPacketLossDegradationDuration() == null ? 0 : info.getPacketLossDegradationDuration()) + runTimeData.getAlarmPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationTime()) {
                        info.setTotalDegradationTime(0L);
                    }
                    info.setTotalDegradationTime(info.getTotalDegradationTime() + runTimeData.getAlarmDegradationDuration());

                }
                // 设置数据其他的数据
                if (runTimeDataMap.containsKey(taskId)) {
                    SpecialRunTimeInfoPo runTimeInfoPo = runTimeDataMap.get(taskId).get(0);
                    info.setCutTime((runTimeInfoPo.getCutTime() == null ? 0 : runTimeInfoPo.getCutTime()) + info.getCutTime());
                    info.setBusyTime((runTimeInfoPo.getBusyTime() == null ? 0 : runTimeInfoPo.getBusyTime()) + info.getBusyTime());
                    info.setPowerDownTime((runTimeInfoPo.getPowerDownTime() == null ? 0 : runTimeInfoPo.getPowerDownTime()) + info.getPowerDownTime());
                }
            }

        }


        if (!CollectionUtils.isEmpty(specialEventInfoAll)) {
            specialClickHouseCacheMap.putAll(specialEventInfoAll.stream().collect(Collectors.toMap(SpecialEventInfoPo::getSpecialId, t -> t)));
        }
    }


    private void querySpecialExtractData(SpecialIndexQuery specialIndexQuery) {
        List<Integer> idList = specialIndexQuery.getIdList();
        if (CollectionUtils.isEmpty(idList)) {
            return;
        }
        SpecialIndexQuery specialIndexQueryTemp = new SpecialIndexQuery();
        BeanUtils.copyProperties(specialIndexQuery, specialIndexQueryTemp);
        specialIndexQueryTemp.setIdList(null);
        List<SpecialExtractInfoPo> dbSpecialExtractInfoAll = specialIndexClickExtMapper.querySpecialExtractData(specialIndexQueryTemp);
        if (CollectionUtils.isEmpty(dbSpecialExtractInfoAll)) {
            return;
        }
        List<SpecialExtractInfoPo> specialExtractInfoAll = dbSpecialExtractInfoAll.stream().filter(sei -> idList.contains(sei.getSpecialId())).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(specialExtractInfoAll)) {
            specialExtractInfoCacheMap.putAll(specialExtractInfoAll.stream().collect(Collectors.toMap(SpecialExtractInfoPo::getSpecialId, t -> t)));
        }
    }

    public Map<Integer, SpecialEventInfoPo> getSpecialClickHouseCacheMap() {
        return specialClickHouseCacheMap;
    }

    public Map<Integer, SpecialFlowInfoPo> getSpecialFlowSpeedCacheMap() {
        return specialFlowSpeedCacheMap;
    }

    public Map<Integer, Long> getSpecialRunTimeInfoCacheMap() {
        return specialRunTimeInfoCacheMap;
    }

    public Map<Integer, SpecialExtractInfoPo> getSpecialExtractInfoCacheMap() {
        return specialExtractInfoCacheMap;
    }

    public Map<Integer, List<VNodeQualityEventInfo>> getAllEngineEventMap() {
        return allEngineEventMap;
    }

    public ISpecialIndexDao getSpecialIndexDao() {
        return specialIndexDao;
    }

    public void setSpecialIndexDao(ISpecialIndexDao specialIndexDao) {
        this.specialIndexDao = specialIndexDao;
    }

    public void setAllEngineEventMap(Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap) {
        this.allEngineEventMap = allEngineEventMap;
    }

    class SpecialIndexQueryObject {
        private final int total;
        private final List<VSpecialIndexSortInfo> data;

        public SpecialIndexQueryObject(int total, List<VSpecialIndexSortInfo> data) {
            this.total = total;
            this.data = data;
        }

        public int getTotal() {
            return total;
        }

        public List<VSpecialIndexSortInfo> getData() {
            return data;
        }
    }

    private List<VSpecialIndexSortInfo> goodRateAndUseRate(Double good, Double use, List<VSpecialIndexSortInfo> tasks) {
        // 处理可用率优良率为空的情形
        good = (good == null ? 100d : good);
        use = (use == null ? 100d : good);

        final Double aDouble = Double.parseDouble("100");

        if (good.compareTo(aDouble) == 0 && use.compareTo(aDouble) == 0) {
            return tasks;
        }
        final Double goodRate = good;
        final Double useRate = use;
        return tasks.stream()
                .filter(item -> {
                    if (item != null && item.getNrGoodRate() != null) {
                        return item.getNrGoodRate() <= goodRate;
                    } else {
                        return true;
                    }
                })
                .filter(item -> {
                    if (item != null && item.getNrUseRate() != null) {
                        return item.getNrUseRate() <= useRate;
                    } else {
                        return true;
                    }
                })
                .collect(Collectors.toList());
    }

    /***
     *   排序处理
     * @author zxq(956607644 @ qq.com)
     * @date 2023/11/2 17:22
     * @param specialIndexQuery
     * @param tasks
     * @return java.util.List<com.wdkj.plugs.model.vo.VSpecialIndex>
     */
    public SpecialIndexQueryObject sortVRouteInfo(SpecialIndexQuery specialIndexQuery, List<VSpecialIndexSortInfo> tasks) {

        String fieldName = specialIndexQuery.getFieldName();
        String orderBy = specialIndexQuery.getOrderBy();

        tasks = goodRateAndUseRate(specialIndexQuery.getGoodRate(), specialIndexQuery.getUseRate(), tasks);
        if (CollectionUtils.isEmpty(tasks)) {
            return new SpecialIndexQueryObject(0, Collections.EMPTY_LIST);
        }
        List<VSpecialIndexSortInfo> resTasks = null;
        if (StringUtils.isBlank(specialIndexQuery.getFieldName())) {
            resTasks = tasks;
        } else {
            SpecialSortFieldEnum fieldEnum = null;
            // TODO 书写排序
            Comparator<VSpecialIndexSortInfo> comparator = null;
            switch (fieldName) {
                case "useRate":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getUseRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "goodRate":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getGoodRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "nrGoodRate":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getNrGoodRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "nrUseRate":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getNrUseRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "flowIntoUse":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getFlowIntoUseLong, Comparator.nullsFirst(BigDecimal::compareTo));
                    break;
                case "flowOutUse":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getFlowOutUseLong, Comparator.nullsFirst(BigDecimal::compareTo));
                    break;
                case "maxDelay":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getMaxDelay, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgDelay":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getAvgDelay, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgLoseRate":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getAvgLoseRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "maxLoseRate":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getMaxLoseRate, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "avgFlowIntoSpeed":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getAvgFlowIntoSpeedLong, Comparator.nullsFirst(BigDecimal::compareTo));
                    break;
                case "maxFlowIntoSpeed":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getMaxFlowIntoSpeedLong, Comparator.nullsFirst(BigDecimal::compareTo));
                    break;
                case "avgFlowOutSpeed":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getAvgFlowOutSpeedLong, Comparator.nullsFirst(BigDecimal::compareTo));
                    break;
                case "maxFlowOutSpeed":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getMaxFlowOutSpeedLong, Comparator.nullsFirst(BigDecimal::compareTo));
                    break;
                case "degradationCount":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getDegradationCount, Comparator.nullsFirst(Integer::compareTo));
                    break;
                case "degradationTime":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getDegradationTime, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "degradationAvgTime":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getDegradationAvgTime, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "brokenCount":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getBrokenCount, Comparator.nullsFirst(Integer::compareTo));
                    break;
                case "brokenTime":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getBrokenTime, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "brokenAvgTime":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getBrokenAvgTime, Comparator.nullsFirst(Double::compareTo));
                    break;
                case "loseDeCount":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getLoseDeCount, Comparator.nullsFirst(Integer::compareTo));
                    break;
                case "lrDegradationTime":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getLrDegradationTime, Comparator.nullsFirst(Long::compareTo));
                    break;
                case "avgPacketLossDegradationTime":
                    comparator = Comparator.comparing(VSpecialIndexSortInfo::getAvgPacketLossDegradationTime, Comparator.nullsFirst(Double::compareTo));
                    break;
            }
            if (Objects.nonNull(comparator)) {
                if (ASC.equals(orderBy)) {
                    resTasks = tasks.stream().sorted(comparator).collect(Collectors.toList());
                } else {
                    resTasks = tasks.stream().sorted(comparator.reversed()).collect(Collectors.toList());
                }
            }
        }

        // 导出操作，不是导出的话，ExportAll 为 null
        if (Objects.nonNull(specialIndexQuery.getExportAll())) {
            return new SpecialIndexQueryObject(resTasks.size(), resTasks);
        }
        List<VSpecialIndexSortInfo> infos = null;
        // 分段操作
        List<List<VSpecialIndexSortInfo>> partition = Lists.partition(resTasks, specialIndexQuery.getPageSize());
        if (specialIndexQuery.getPageNo() > partition.size()) {
            infos = Collections.EMPTY_LIST;
        } else {
            infos = partition.get(specialIndexQuery.getPageNo() - 1);
        }
        return new SpecialIndexQueryObject(resTasks.size(), infos);
    }


    private static class QueryTime {
        private Long oldStartTime = 0L;
        private Long oldEndTime = 0L;
        private Long startTime = 0L;
        private Long endTime = 0L;
        private Boolean queryOld;
        private Boolean queryNew;

        public QueryTime(String startTime, String endTime) {
            try {
                this.startTime = DateUtil.formatTime(startTime, DateUtil.YYYYMMDDHHMMSS).getTime() / 1000;
                this.endTime = DateUtil.formatTime(endTime, DateUtil.YYYYMMDDHHMMSS).getTime() / 1000;
            } catch (Exception e) {
                logger.error("时间转换失败 error->", e);
            }

            //获取两天前的0点
            Calendar calendar = Calendar.getInstance();
            calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
            long tDaysTime = calendar.getTimeInMillis() / 1000;
            this.queryOld = this.startTime < tDaysTime;
            this.queryNew = this.endTime > tDaysTime;
            if (queryOld) {
                this.oldStartTime = this.startTime;
            }
            if (this.endTime > tDaysTime && this.startTime < tDaysTime) {
                this.startTime = tDaysTime;
            }
            this.oldEndTime = Math.min(tDaysTime, this.endTime);
        }

        public Long getOldStartTime() {
            return oldStartTime;
        }

        public void setOldStartTime(Long oldStartTime) {
            this.oldStartTime = oldStartTime;
        }

        public Long getOldEndTime() {
            return oldEndTime;
        }

        public void setOldEndTime(Long oldEndTime) {
            this.oldEndTime = oldEndTime;
        }

        public Long getStartTime() {
            return startTime;
        }

        public void setStartTime(Long startTime) {
            this.startTime = startTime;
        }

        public Long getEndTime() {
            return endTime;
        }

        public void setEndTime(Long endTime) {
            this.endTime = endTime;
        }

        public Boolean getQueryOld() {
            return queryOld;
        }

        public void setQueryOld(Boolean queryOld) {
            this.queryOld = queryOld;
        }

        public Boolean getQueryNew() {
            return queryNew;
        }

        public void setQueryNew(Boolean queryNew) {
            this.queryNew = queryNew;
        }
    }
}
