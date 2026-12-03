package com.wdkj.plugs.rphealthy.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SnmpHealthQuery;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.SnmpHealthEventInfoData;
import com.wdkj.plugs.model.po.SnmpHealthExtractInfoData;
import com.wdkj.plugs.model.po.SnmpHealthRunTimeData;
import com.wdkj.plugs.model.vo.VSnmpHealthData;
import com.wdkj.plugs.rphealthy.dao.click.ISnmpHealthClickDao;
import com.wdkj.plugs.rphealthy.dao.mysql.ISnmpHealthDao;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.percent.GoodRateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/6
 * 描述：
 */
public class SnmpHealthQueryServiceProcessor {

    private static Logger logger = LoggerFactory.getLogger(SnmpHealthQueryServiceProcessor.class);

    private Map<Integer, SnmpHealthEventInfoData> specialClickHouseCacheMap = new LinkedHashMap<>();
    private Map<Integer, Long> snmpRunTimeInfoCacheMap = new LinkedHashMap<>();
    private Map<Integer, SnmpHealthExtractInfoData> snmpExtractInfoCacheMap = new LinkedHashMap<>();

    private final ISnmpHealthClickDao snmpHealthClickDao;
    private final ISnmpHealthDao snmpHealthMapper;

    public SnmpHealthQueryServiceProcessor(ISnmpHealthClickDao snmpHealthClickDao, ISnmpHealthDao snmpHealthMapper) {
        this.snmpHealthClickDao = snmpHealthClickDao;
        this.snmpHealthMapper = snmpHealthMapper;
    }


    /***
     * 执行查询操作
     */
    public void execQuery(SnmpHealthQuery healthQuery) {

        SnmpHealthQuery snmpHealthQueryTemp = new SnmpHealthQuery();
        BeanUtils.copyProperties(healthQuery, snmpHealthQueryTemp);
        //异步查询
        CompletableFuture<Void> snmpRunTimeFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询运行时间数据
            querySnmpRunTimeData(snmpHealthQueryTemp);
            logger.info("SnmpHealthServiceProcessor-querySnmpRunTimeData query time:{}", System.currentTimeMillis() - start);
            return null;
        });
        //异步查询
        CompletableFuture<Void> snmpExtractFuture = CompletableFuture.supplyAsync(() -> {
            // 查询抽取数据
            long start = System.currentTimeMillis();
            querySnmpExtractData(snmpHealthQueryTemp);
            logger.info("SnmpHealthServiceProcessor-querySnmpExtractData query time:{}", System.currentTimeMillis() - start);
            return null;
        });
        //异步查询
        CompletableFuture<Void> snmpEventFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询事件数据
            querySnmpEventData(snmpHealthQueryTemp);
            logger.info("SnmpHealthServiceProcessor-querySnmpEventData query time:{}", System.currentTimeMillis() - start);
            return null;
        });

        // 等待查询完成
        CompletableFuture.allOf(snmpRunTimeFuture, snmpExtractFuture, snmpEventFuture).join();

        try {
            snmpRunTimeFuture.get();
            snmpExtractFuture.get();
            snmpEventFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }

    /***
     * 查询事件数据
     */
    private void querySnmpEventData(SnmpHealthQuery healthQuery) {

        SnmpHealthQuery snmpHealthQueryTemp = new SnmpHealthQuery();
        BeanUtils.copyProperties(healthQuery, snmpHealthQueryTemp);
        snmpHealthQueryTemp.setTaskIds(null);
        QueryTime queryTime = new QueryTime(healthQuery.getStartTime(), healthQuery.getEndTime());
        snmpHealthQueryTemp.setStartTimeLong(queryTime.getStartTime().intValue());
        snmpHealthQueryTemp.setEndTimeLong(queryTime.getEndTime().intValue());
        List<SnmpHealthEventInfoData> snmpEventInfoAll = null;

        List<Integer> idList = Lists.newArrayList(healthQuery.getTaskIds());
        // 默认为事件维度
        int typ = 1;
        // 新数据
        if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
            snmpEventInfoAll = snmpHealthClickDao.querySnmpEventDataTemp(null, snmpHealthQueryTemp);
        }

        if (CollectionUtils.isEmpty(snmpEventInfoAll)) {
            snmpEventInfoAll = new ArrayList<>();
        }

        snmpEventInfoAll = snmpEventInfoAll.stream().filter(trt -> null != trt.getId() && idList.contains(trt.getId())).collect(Collectors.toList());

        if (Boolean.TRUE.equals(queryTime.getQueryOld())) {

            //组合数据,主要是把旧数据组合到最新数据中
            List<RunTimeDataPo> runTimeList = snmpHealthMapper.getRunTimeDataList(queryTime.getOldStartTime(), queryTime.getOldEndTime(), TypeEnum.TYPE1.code(), null);
            // 过滤掉 不属于 条件的任务，没有放在 SQL 语句中去查， 防止查询数据库的时候，内存溢出了。
            if (!CollectionUtils.isEmpty(runTimeList)) {
                runTimeList = runTimeList.stream().filter(runTimeDataPo -> {
                    Integer taskId = runTimeDataPo.getDataId();
                    if (Objects.nonNull(taskId)) {
                        return idList.contains(taskId);
                    }
                    return false;
                }).collect(Collectors.toList());
            }
            if (CollectionUtils.isEmpty(runTimeList)) {
                runTimeList = new ArrayList<>();
            }
            List<SnmpHealthEventInfoData> newList = new ArrayList<>(snmpEventInfoAll);
            Map<Integer, List<SnmpHealthEventInfoData>> infoMap = newList.stream().collect(Collectors.groupingBy(SnmpHealthEventInfoData::getId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    SnmpHealthEventInfoData newInfo = new SnmpHealthEventInfoData();
                    newInfo.setId(taskId);
                    // 中断
                    newInfo.setBrokenDuration(0L);
                    // 时延劣化
                    newInfo.setDegradationDuration(0L);
                    // 丢包劣化
                    newInfo.setPacketLossDegradationDuration(0L);
                    //总劣化时长
                    newInfo.setTotalDegradationDuration(0L);
                    infoMap.put(taskId, Lists.newArrayList(newInfo));
                    snmpEventInfoAll.add(newInfo);
                }
                SnmpHealthEventInfoData info = infoMap.get(taskId).get(0);
                if (TypeEnum.TYPE1.code() == typ) {
                    // 中断
                    info.setBrokenDuration(null == info.getBrokenDuration() ? 0 : info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                    info.setDegradationDuration(null == info.getDegradationDuration() ? 0 : info.getDegradationDuration() + runTimeData.getDelayDuration().intValue());
                    info.setPacketLossDegradationDuration(null == info.getPacketLossDegradationDuration() ? 0 : info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationDuration()) {
                        info.setTotalDegradationDuration(0L);
                    }
                    info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getDegradationDuration());

                } else {
                    // 故障
                    info.setBrokenDuration((info.getBrokenDuration() == null ? 0 : info.getBrokenDuration()) + runTimeData.getAlarmBrokenDuration().intValue());
                    info.setDegradationDuration((info.getDegradationDuration() == null ? 0 : info.getDegradationDuration()) + runTimeData.getAlarmDelayDuration().intValue());
                    info.setPacketLossDegradationDuration((info.getPacketLossDegradationDuration() == null ? 0 : info.getPacketLossDegradationDuration()) + runTimeData.getAlarmPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationDuration()) {
                        info.setTotalDegradationDuration(0L);
                    }
                    info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getAlarmDegradationDuration());

                }
            }

        }

        if (!CollectionUtils.isEmpty(snmpEventInfoAll)) {
            specialClickHouseCacheMap = snmpEventInfoAll.stream().collect(Collectors.toMap(SnmpHealthEventInfoData::getId, t -> t));
        }
    }

    /***
     *  查询运行时长数据
     */
    private void querySnmpRunTimeData(SnmpHealthQuery healthQuery) {

        SnmpHealthQuery snmpHealthQueryTemp = new SnmpHealthQuery();
        BeanUtils.copyProperties(healthQuery, snmpHealthQueryTemp);
        snmpHealthQueryTemp.setTaskIds(null);
        QueryTime queryTime = new QueryTime(healthQuery.getStartTime(), healthQuery.getEndTime());
        snmpHealthQueryTemp.setStartTimeLong(queryTime.getStartTime().intValue());
        snmpHealthQueryTemp.setEndTimeLong(queryTime.getEndTime().intValue());
        List<SnmpHealthRunTimeData> runTimeTaskList = null;

        List<Integer> taskIds = Lists.newArrayList(healthQuery.getTaskIds());


        if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
            runTimeTaskList = snmpHealthClickDao.queryRunTimeDataTemp(null, snmpHealthQueryTemp);
        }

        if (CollectionUtils.isEmpty(runTimeTaskList)) {
            runTimeTaskList = new ArrayList<>();
        }


        runTimeTaskList = runTimeTaskList.stream().filter(trt -> null != trt.getId() && taskIds.contains(trt.getId())).collect(Collectors.toList());

        if (Boolean.TRUE.equals(queryTime.getQueryOld())) {
            // 历史运行时长
            // 旧数据的运行时长
            long startL = System.currentTimeMillis();
            //查询旧数据的总运行时长
            List<SnmpHealthRunTimeData> oldRunTimeTaskList = snmpHealthClickDao.getOldRunTimeTaskListTemp(null, queryTime.getOldStartTime(), queryTime.getOldEndTime());
            logger.info("查询旧的运行时长花费 时间：{}", System.currentTimeMillis() - startL);
            if (!CollectionUtils.isEmpty(oldRunTimeTaskList)) {
                oldRunTimeTaskList = oldRunTimeTaskList.stream().filter(runTimeDataPo -> {
                    Integer taskId = runTimeDataPo.getId();
                    if (Objects.nonNull(taskId)) {
                        return taskIds.contains(taskId);
                    }
                    return false;
                }).collect(Collectors.toList());
            }

            List<SnmpHealthRunTimeData> newRunTimeList = new ArrayList<>(runTimeTaskList);
            Map<Integer, List<SnmpHealthRunTimeData>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(SnmpHealthRunTimeData::getId));
            for (SnmpHealthRunTimeData oidRunTimeData : oldRunTimeTaskList) {
                Integer taskId = oidRunTimeData.getId();
                if (!runTimeInfoMap.containsKey(taskId)) {
                    SnmpHealthRunTimeData newInfo = new SnmpHealthRunTimeData();
                    newInfo.setId(taskId);
                    newInfo.setRunTime(0L);
                    runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                    runTimeTaskList.add(newInfo);
                }
                SnmpHealthRunTimeData info = runTimeInfoMap.get(taskId).get(0);
                info.setRunTime(info.getRunTime() + oidRunTimeData.getRunTime());
            }

        }
        if (!CollectionUtils.isEmpty(runTimeTaskList)) {
            snmpRunTimeInfoCacheMap = runTimeTaskList.stream().collect(Collectors.toMap(SnmpHealthRunTimeData::getId, SnmpHealthRunTimeData::getRunTime));
        }
    }

    /***
     * 查询抽取数据
     */
    private void querySnmpExtractData(SnmpHealthQuery healthQuery) {
        SnmpHealthQuery snmpHealthQueryTemp = new SnmpHealthQuery();
        BeanUtils.copyProperties(healthQuery, snmpHealthQueryTemp);
        snmpHealthQueryTemp.setTaskIds(null);

        List<Integer> taskIds = healthQuery.getTaskIds();
        List<SnmpHealthExtractInfoData> snmpHealthExtractInfoData = snmpHealthClickDao.querySnmpExtractData(snmpHealthQueryTemp);
        if (CollectionUtils.isEmpty(snmpHealthExtractInfoData)) {
            return;
        }
        snmpExtractInfoCacheMap = snmpHealthExtractInfoData.stream().filter(infoData -> {
            return taskIds.contains(infoData.getId());
        }).collect(Collectors.toMap(SnmpHealthExtractInfoData::getId, t -> t));
    }


    public Map<Integer, VSnmpHealthData> getSnmpHealthData(SnmpHealthQuery healthQuery) {
        List<Integer> taskIds = healthQuery.getTaskIds();
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_MAP;
        }

//        List<VSnmpHealthData> dataList = new ArrayList<>(taskIds.size());

        Map<Integer, VSnmpHealthData> dataMap = new LinkedHashMap<>();

        SnmpHealthExtractInfoData extractInfoData = null;
        Long runTime = null;
        SnmpHealthEventInfoData eventInfoData = null;
        VSnmpHealthData healthData = null;

        // 具体的SQL 请参见方法 com.wdkj.plugs.rphealthy.dao.click.ISnmpHealthClickDao.getHealthPathData
        for (Integer taskId : taskIds) {

            // 获取抽取数据信息
            extractInfoData = snmpExtractInfoCacheMap.getOrDefault(taskId, null);
            if (Objects.isNull(extractInfoData)) {
                continue;
            }

            healthData = new VSnmpHealthData();
            healthData.setId(taskId);

            healthData.setMaxDelay(extractInfoData.getMaxDelay());
            healthData.setMaxLossRate(extractInfoData.getMaxLoseRate());
            healthData.setMaxInDataTraffic(extractInfoData.getMaxFlowIntoSpeed());
            healthData.setMaxOutDataTraffic(extractInfoData.getMaxFlowOutSpeed());
            healthData.setAvgInDataTraffic(extractInfoData.getAvgFlowIntoSpeed());
            healthData.setAvgOutDataTraffic(extractInfoData.getAvgFlowOutSpeed());
            healthData.setAvgDelay(extractInfoData.getDelay());
            healthData.setAvgLossRate(extractInfoData.getLoseRate());


            // 运行时间
            runTime = snmpRunTimeInfoCacheMap.getOrDefault(taskId, null);
            if (Objects.nonNull(runTime)) {
                healthData.setRunTime(runTime);
            }

            // 计算事件数据
            eventInfoData = specialClickHouseCacheMap.getOrDefault(taskId, null);
            if (Objects.nonNull(eventInfoData)) {
                healthData.setBrokenDuration(eventInfoData.getBrokenDuration());
                healthData.setDegradationDuration(eventInfoData.getDegradationDuration());
                healthData.setPacketLossDegradationDuration(eventInfoData.getPacketLossDegradationDuration());
                Long brokenDuration = eventInfoData.getBrokenDuration();
                Long degradationDuration = eventInfoData.getTotalDegradationDuration();
                if (null == runTime || null == brokenDuration || degradationDuration == null) {
                    healthData.setGoodRate(100D);
                    healthData.setUsableRate(100D);
                } else {
                    // 优良率
                    Double rate = GoodRateUtil.getGoodRate(runTime, brokenDuration, degradationDuration);
                    healthData.setGoodRate(rate);

                    // 可用率
                    rate = GoodRateUtil.getUseRate(runTime, brokenDuration);
                    healthData.setUsableRate(rate);
                }
            } else {
                healthData.setBrokenDuration(0L);
                healthData.setDegradationDuration(0L);
                healthData.setPacketLossDegradationDuration(0L);
                healthData.setGoodRate(100D);
                healthData.setUsableRate(100D);
            }

//            dataList.add(healthData);
            dataMap.put(taskId, healthData);
        }
        /***
         *   <if test="healthQuery.goodRate !=null">
         *                 and #{healthQuery.goodRate} >= da.goodRate
         *             </if>
         *             <if test="healthQuery.usableRate !=null">
         *                 and #{healthQuery.usableRate} >= da.usableRate
         *             </if>
         */
        /*Double compareTo = Double.valueOf("100");
        // 前端传了参数值
        Double usableRate = healthQuery.getUsableRate() == null ? 100d : healthQuery.getUsableRate();
        Double goodRate = healthQuery.getGoodRate() == null ? 100d : healthQuery.getGoodRate();
        List<VSnmpHealthData> result = null;
        if (compareTo.compareTo(usableRate) == 0 && compareTo.compareTo(goodRate) == 0) {
            result = Lists.newArrayList(dataList);
        } else {
            result = dataList.stream().filter(vSnmpHealthData -> {
                Double usaRate = vSnmpHealthData.getUsableRate();
                Double gooRate = vSnmpHealthData.getGoodRate();
                if (null == usaRate) {
                    usaRate = -1D;
                }
                if (null == gooRate) {
                    gooRate = -1D;
                }
                return usaRate.compareTo(usableRate) <= 0 && gooRate.compareTo(goodRate) <= 0;
            }).collect(Collectors.toList());
        }*/

        return dataMap;
//        return dataList.stream().collect(Collectors.toMap(VSnmpHealthData::getId, t -> t));
    }


    private class QueryTime {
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
