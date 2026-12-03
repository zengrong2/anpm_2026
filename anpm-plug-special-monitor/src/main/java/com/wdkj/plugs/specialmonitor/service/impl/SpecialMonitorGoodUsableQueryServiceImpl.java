package com.wdkj.plugs.specialmonitor.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.model.bo.SpecialMonitorQuery;
import com.wdkj.plugs.model.vo.VRunTime;
import com.wdkj.plugs.model.vo.VSpecialFaultTime;
import com.wdkj.plugs.specialmonitor.dao.click.ISpecialMonitorDao;
import com.wdkj.plugs.specialmonitor.dao.mysql.ISpecialDataMapper;
import com.wdkj.plugs.specialmonitor.service.ISpecialMonitorGoodUsableQueryService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.percent.GoodRateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.util.CollectionUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/21
 * 描述：
 */
public class SpecialMonitorGoodUsableQueryServiceImpl implements ISpecialMonitorGoodUsableQueryService {

    private static Logger logger = LoggerFactory.getLogger(SpecialMonitorGoodUsableQueryServiceImpl.class);

    private final ISpecialDataMapper specialDataMapper;
    private final ISpecialMonitorDao specialMonitorDao;


    private List<VSpecialFaultTime> pages = new ArrayList<>();
    private List<VRunTime> runTimes = new ArrayList<>();

    public SpecialMonitorGoodUsableQueryServiceImpl(ISpecialMonitorDao specialMonitorDao, ISpecialDataMapper specialDataMapper) {
        this.specialMonitorDao = specialMonitorDao;
        this.specialDataMapper = specialDataMapper;

    }

    public List<Map<String, Object>> getGoodUsableDataMap() {
//        新的计算规则：
//        优良率免责： （有效运行时长-（中断累计时长+劣化累计时长-停电时长-割接时长-拥塞导致的劣化时长））/有效运行时长 *100
//        可用率免责： （有效运行时长-中断累计时长+停电时长+割接时长）/有效运行时长 *100
        // useRate 、fineRate、fineRateRelief、useRateRelief

        // 查询数据上报时间
        Map<String, Long> runTimeDataMap = Maps.newHashMap();
        List<VRunTime> specialDataTime = getRunTimes();
        if (!CollectionUtils.isEmpty(specialDataTime)) {
            specialDataTime.forEach(vRunTime -> {
                runTimeDataMap.put(vRunTime.getDataTime(), vRunTime.getRunTime());
            });
        }
        // 事件
        Map<String, VSpecialFaultTime> specialDataMap = Maps.newHashMap();
        List<VSpecialFaultTime> list = getPages();
        if (!CollectionUtils.isEmpty(list)) {
            list.forEach(vRunTime -> {
                specialDataMap.put(vRunTime.getDataTime(), vRunTime);
            });
        }

        List<Map<String, Object>> resultMap = Lists.newArrayList();
        Double useRate = 0.0d, fineRate = 0.0d, fineRateRelief = 0.0d, useRateRelief = 0.0d;
        // 运行时长
        for (Map.Entry<String, Long> entry : runTimeDataMap.entrySet()) {
            Map<String, Object> data = Maps.newHashMap();
            String date = entry.getKey();
            Long runTime = entry.getValue();
            if (runTime == 0) {
                useRate = 0.0d;
                fineRate = 0.0d;
                fineRateRelief = 0.0d;
                useRateRelief = 0.0d;
            } else {

                VSpecialFaultTime faultTimeBo = specialDataMap.get(date);
                if (faultTimeBo == null) {
                    useRate = 100d;
                    fineRate = 100d;
                    fineRateRelief = 100d;
                    useRateRelief = 100d;
                } else {
                    Long brokenTime = faultTimeBo.getBrokenTime();
                    Long cutTime = faultTimeBo.getCutTime();
                    Long powerDownTime = faultTimeBo.getPowerDownTime();
                    Long busyTime = faultTimeBo.getBusyTime();
                    Long totalDegradationTime = faultTimeBo.getTotalDegradationTime();

                    useRate = GoodRateUtil.getUseRate(runTime, brokenTime);
                    fineRate = GoodRateUtil.getGoodRate(runTime, brokenTime, totalDegradationTime);
                    useRateRelief = GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime);
                    fineRateRelief = GoodRateUtil.getNrGoodRate(runTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime);
                }
            }

            data.put("dateTime", date);
            data.put("useRate", useRate);
            data.put("fineRate", fineRate);
            data.put("fineRateRelief", fineRateRelief);
            data.put("useRateRelief", useRateRelief);
            resultMap.add(data);
        }
        return resultMap;
    }

    @Override
    public void execGoodUsableQuery(SpecialMonitorQuery query) {

        QueryTime queryTime = new QueryTime(query.getStartTime(), query.getEndTime());
        query.setStartTimeLong(queryTime.getStartTime());
        query.setEndTimeLong(queryTime.getEndTime());

        //异步查询任务
        CompletableFuture<List<VSpecialFaultTime>> qualityInfoFuture = CompletableFuture.supplyAsync(() -> {
            List<VSpecialFaultTime> qualityInfosTemp = new ArrayList<>();
            long startTime = System.currentTimeMillis();
            if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
                qualityInfosTemp = specialMonitorDao.getSpecialGoodUsable(query);
            }
            logger.info("getSpecialGoodUsable--花费时间：{}", System.currentTimeMillis() - startTime);
            return qualityInfosTemp;

        });

        CompletableFuture<List<VRunTime>> runTimeFuture = CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            List<VRunTime> runTimeTaskListTemp = new ArrayList<>();
            if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
                runTimeTaskListTemp = specialMonitorDao.getSpecialRunDataTime(query);
            }
            logger.info("getSpecialRunDataTime--花费时间：{}", System.currentTimeMillis() - startTime);
            return runTimeTaskListTemp;

        });

        // 等待查询完成
        CompletableFuture.allOf(qualityInfoFuture, runTimeFuture).join();

        List<VSpecialFaultTime> qualityInfos = null;
        List<VRunTime> runTimeTaskList = null;
        try {
            qualityInfos = qualityInfoFuture.get();
            runTimeTaskList = runTimeFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        if (CollectionUtils.isEmpty(qualityInfos)) {
            qualityInfos = new ArrayList<>();
        }

        if (CollectionUtils.isEmpty(runTimeTaskList)) {
            runTimeTaskList = new ArrayList<>();
        }


        final List<VRunTime> runTimeTaskListTemp = runTimeTaskList;
        final List<VSpecialFaultTime> qualityInfosTemp = qualityInfos;
        CompletableFuture<List<VRunTime>> oldRunTimeFuture = CompletableFuture.supplyAsync(() -> {

            if (Boolean.TRUE.equals(queryTime.getQueryOld())) {

                //组合数据,主要是把旧数据组合到最新数据中
                SpecialMonitorQuery queryOld = new SpecialMonitorQuery();
                BeanUtils.copyProperties(query, queryOld);

                queryOld.setStartTimeLong(queryTime.getOldStartTime());
                queryOld.setEndTimeLong(queryTime.getOldEndTime());

                long startTime = System.currentTimeMillis();
                List<VRunTime> oldRunTimeList = specialMonitorDao.getOldRunTimeDataList(queryOld);
                logger.info("getOldRunTimeDataList--花费时间：{}", System.currentTimeMillis() - startTime);
                if (CollectionUtils.isEmpty(oldRunTimeList)) {
                    oldRunTimeList = new ArrayList<>();
                }

                List<VRunTime> newRunTimeList = new ArrayList<>(runTimeTaskListTemp);
                Map<String, List<VRunTime>> infoMap = newRunTimeList.stream().collect(Collectors.groupingBy(VRunTime::getDataTime));
                for (VRunTime runTimeData : oldRunTimeList) {
                    String dataTime = runTimeData.getDataTime();
                    if (!infoMap.containsKey(dataTime)) {
                        VRunTime newInfo = new VRunTime();
                        newInfo.setDataTime(dataTime);
                        // 时长
                        newInfo.setRunTime(0L);
                        infoMap.put(dataTime, Lists.newArrayList(newInfo));
                        runTimeTaskListTemp.add(newInfo);
                    }
                    VRunTime info = infoMap.get(dataTime).get(0);
                    info.setRunTime(info.getRunTime() + runTimeData.getRunTime());
                }

                startTime = System.currentTimeMillis();
                List<VSpecialFaultTime> oldQualityInfos = specialMonitorDao.getOldGoodUsablePointsHourTemp(queryOld);
                logger.info("getOldGoodUsablePointsHourTemp--花费时间：{}", System.currentTimeMillis() - startTime);
                if (CollectionUtils.isEmpty(oldQualityInfos)) {
                    oldQualityInfos = new ArrayList<>();
                }

                List<VSpecialFaultTime> newList = new ArrayList<>(qualityInfosTemp);
                Map<String, List<VSpecialFaultTime>> oldInfoMap = newList.stream().collect(Collectors.groupingBy(VSpecialFaultTime::getDataTime));
                for (VSpecialFaultTime usablePointInfo : oldQualityInfos) {
                    String time = usablePointInfo.getDataTime();
                    if (!oldInfoMap.containsKey(time)) {
                        VSpecialFaultTime newInfo = new VSpecialFaultTime();
                        newInfo.setDataTime(time);
                        // 中断
                        newInfo.setBrokenTime(0L);
                        // 丢包劣化
                        newInfo.setTotalDegradationTime(0L);
                        newInfo.setCutTime(0L);
                        newInfo.setPowerDownTime(0L);
                        newInfo.setBusyTime(0L);

                        oldInfoMap.put(time, Lists.newArrayList(newInfo));
                        qualityInfosTemp.add(newInfo);
                    }
                    VSpecialFaultTime info = oldInfoMap.get(time).get(0);
                    info.setBrokenTime(null == info.getBrokenTime() ? 0 : info.getBrokenTime() + usablePointInfo.getBrokenTime());
                    info.setTotalDegradationTime(null == info.getTotalDegradationTime() ? 0 : info.getTotalDegradationTime() + usablePointInfo.getTotalDegradationTime());
                    info.setCutTime(null == info.getCutTime() ? 0 : info.getCutTime() + usablePointInfo.getCutTime().intValue());
                    info.setPowerDownTime(null == info.getPowerDownTime() ? 0 : info.getPowerDownTime() + usablePointInfo.getPowerDownTime().intValue());
                    info.setBusyTime(null == info.getBusyTime() ? 0 : info.getBusyTime() + usablePointInfo.getBusyTime().intValue());
                }
            }

            return null;

        });

        // 等待查询完成
        CompletableFuture.allOf(oldRunTimeFuture).join();

        try {
            oldRunTimeFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        if (!CollectionUtils.isEmpty(runTimeTaskList)) {
            this.runTimes = runTimeTaskList;
        }

        if (!CollectionUtils.isEmpty(qualityInfos)) {
            this.pages = qualityInfos;
        }
    }

    public List<VSpecialFaultTime> getPages() {
        return pages;
    }

    public void setPages(List<VSpecialFaultTime> pages) {
        this.pages = pages;
    }

    public List<VRunTime> getRunTimes() {
        return runTimes;
    }

    public void setRunTimes(List<VRunTime> runTimes) {
        this.runTimes = runTimes;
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
