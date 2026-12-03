package com.wdkj.plugs.specquality.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SpecqualityQuery;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import com.wdkj.plugs.model.vo.VSpecqualityAnalysisInfo;
import com.wdkj.plugs.specquality.dao.click.ISpecqualityClickDao;
import com.wdkj.plugs.specquality.dao.mysql.ISpecqualityDao;
import com.wdkj.plugs.specquality.service.ISpecqualityQualityQueryServiceAdapter;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import org.apache.commons.collections4.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/21
 * 描述：
 */
public class SpecqualityQualityQueryServiceAdapterImpl implements ISpecqualityQualityQueryServiceAdapter {

    private static final SimpleDateFormat SDF = new SimpleDateFormat(DateUtil.YYYYMMDDHHMMSS);

    private static Logger logger = LoggerFactory.getLogger(SpecqualityQualityQueryServiceAdapterImpl.class);

    private final ISpecqualityClickDao specqualityClickDao;
    private final ISpecqualityDao specqualityDao;

    private List<VSpecqualityAnalysisInfo> pages = new ArrayList<>();
    private List<SpecialRunTimeInfoPo> runTimes = new ArrayList<>();


    public SpecqualityQualityQueryServiceAdapterImpl(ISpecqualityClickDao specqualityClickDao, ISpecqualityDao specqualityDao) {
        this.specqualityClickDao = specqualityClickDao;
        this.specqualityDao = specqualityDao;

    }

    /**
     * 模糊搜索
     *
     * @param keyWord
     * @param info
     * @return <if test="query.keyWord != null and query.keyWord != ''">
     * and (sd.special_num like CONCAT('%', #{query.keyWord}, '%')
     * or sd."name" like CONCAT('%', #{query.keyWord}, '%')
     * or sd.special_A_ip like CONCAT('%', #{query.keyWord}, '%')
     * or sd.special_Z_ip like CONCAT('%', #{query.keyWord}, '%')
     * )
     * </if>
     */
    public boolean matchKeyWord(String keyWord, VSpecqualityAnalysisInfo info) {
        if (org.apache.commons.lang3.StringUtils.isNotBlank(keyWord)) {
            List<String> searchKeyWords = new ArrayList<>();
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getSpecialName())) {
                searchKeyWords.add(info.getSpecialName());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getSpecialName())) {
                searchKeyWords.add(info.getSpecialName());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getSpecialAIp())) {
                searchKeyWords.add(info.getSpecialAIp());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getSpecialZIp())) {
                searchKeyWords.add(info.getSpecialZIp());
            }

            boolean isExist = false;
            for (String searchKeyWord : searchKeyWords) {
                if (searchKeyWord.contains(keyWord)) {
                    isExist = true;
                    break;
                }
            }
            if (isExist) {
                return true;
            } else {
                return false;
            }
        }
        return true;
    }


    @Override
    public void execQuery(SpecqualityQuery query) {
        QueryTime queryTime = new QueryTime(query.getStartTime(), query.getEndTime());
        query.setStartTimestamp(queryTime.getStartTime());
        query.setEndTimestamp(queryTime.getEndTime());
        List<Integer> taskIds = query.getTaskIds();
        //异步查询关联任务
        CompletableFuture<List<VSpecqualityAnalysisInfo>> specialDataFuture = CompletableFuture.supplyAsync(() -> {
            List<VSpecqualityAnalysisInfo> qualityInfosTemp =  new LinkedList<>();
            if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
                long a = System.currentTimeMillis();
                //事件 统计角度：1-事件，2-故障
                if (TypeEnum.TYPE1.code() == query.getStatisticalAngle()) {
                    qualityInfosTemp = specqualityClickDao.getSpecialDataTemp(null, query);
                } else {
                    qualityInfosTemp = specqualityClickDao.getSpecialDataTemp(null, query);
                }
                logger.info("当前数据耗时：{}", System.currentTimeMillis() - a);
            }
            return qualityInfosTemp;
        });


        //异步查询关联任务
        CompletableFuture<List<SpecialRunTimeInfoPo>> specialRunTimeFuture = CompletableFuture.supplyAsync(() -> {
            List<SpecialRunTimeInfoPo> runTimeTaskListTemp =  new LinkedList<>();
            if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
                long a = System.currentTimeMillis();
                runTimeTaskListTemp = specqualityClickDao.getRunTimeTaskListTemp(null, query);
                logger.info("当前运行时长数据耗时：{}", System.currentTimeMillis() - a);

            }
            return runTimeTaskListTemp;
        });

        // 等待查询完成
        CompletableFuture.allOf(specialDataFuture, specialRunTimeFuture).join();
        List<VSpecqualityAnalysisInfo> qualityInfos = null;
        List<SpecialRunTimeInfoPo> runTimeTaskList = null;
        try {
            qualityInfos = specialDataFuture.get();
            runTimeTaskList = specialRunTimeFuture.get();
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

        qualityInfos = qualityInfos.stream().
                filter(trt -> null != trt.getSpecialId() && taskIds.contains(trt.getSpecialId())).
                collect(Collectors.toList());

        runTimeTaskList = runTimeTaskList.stream().
                filter(trt -> null != trt.getSpecialId() && taskIds.contains(trt.getSpecialId())).
                collect(Collectors.toList());


        List<SpecialRunTimeInfoPo> runTimeTaskListTemp = runTimeTaskList;
        List<VSpecqualityAnalysisInfo> qualityInfosTemp = qualityInfos;

        //异步查询关联任务
        CompletableFuture<Void> specialOldRunTimeFuture = CompletableFuture.supplyAsync(() -> {
            if (Boolean.TRUE.equals(queryTime.getQueryOld())) {
                // 历史运行时长
                // 旧数据的运行时长
                long startL = System.currentTimeMillis();
                //查询旧数据的总运行时长
                List<SpecialRunTimeInfoPo> oldRunTimeTaskList = specqualityClickDao.getOldRunTimeTaskListTemp(null, queryTime.getOldStartTime(), queryTime.getOldEndTime());
                logger.info("查询旧的运行时长花费 时间：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(oldRunTimeTaskList)) {
                    oldRunTimeTaskList = oldRunTimeTaskList.stream().filter(runTimeDataPo -> {
                        Integer taskId = runTimeDataPo.getSpecialId();
                        if (Objects.nonNull(taskId)) {
                            return taskIds.contains(taskId);
                        }
                        return false;
                    }).collect(Collectors.toList());
                }

                List<SpecialRunTimeInfoPo> newRunTimeList = new ArrayList<>(runTimeTaskListTemp);
                Map<Integer, List<SpecialRunTimeInfoPo>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(SpecialRunTimeInfoPo::getSpecialId));
                for (SpecialRunTimeInfoPo oidRunTimeData : oldRunTimeTaskList) {
                    Integer taskId = oidRunTimeData.getSpecialId();
                    if (!runTimeInfoMap.containsKey(taskId)) {
                        SpecialRunTimeInfoPo newInfo = new SpecialRunTimeInfoPo();
                        newInfo.setSpecialId(taskId);
                        newInfo.setRunTime(0L);
                        newInfo.setCutTime(0L);
                        newInfo.setBusyTime(0L);
                        newInfo.setPowerDownTime(0L);
                        runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                        runTimeTaskListTemp.add(newInfo);
                    }
                    SpecialRunTimeInfoPo info = runTimeInfoMap.get(taskId).get(0);
                    info.setRunTime(info.getRunTime() + oidRunTimeData.getRunTime());
                }

                startL = System.currentTimeMillis();
                //组合数据,主要是把旧数据组合到最新数据中
                List<RunTimeDataPo> runTimeList = specqualityDao.getRunTimeDataList(queryTime.getOldStartTime(), queryTime.getOldEndTime(), TypeEnum.TYPE5.code(), null);
                logger.info("查询旧运行时间数据花费 时间：{}", System.currentTimeMillis() - startL);
                // 过滤掉 不属于 条件的任务，没有放在 SQL 语句中去查， 防止查询数据库的时候，内存溢出了。
                if (!CollectionUtils.isEmpty(runTimeList)) {
                    runTimeList = runTimeList.stream().filter(runTimeDataPo -> {
                        Integer taskId = runTimeDataPo.getDataId();
                        if (Objects.nonNull(taskId)) {
                            return taskIds.contains(taskId);
                        }
                        return false;
                    }).collect(Collectors.toList());
                }
                if (CollectionUtils.isEmpty(runTimeList)) {
                    runTimeList = new ArrayList<>();
                }
                List<VSpecqualityAnalysisInfo> newList = new ArrayList<>(qualityInfosTemp);
                Map<Integer, List<VSpecqualityAnalysisInfo>> infoMap = newList.stream().collect(Collectors.groupingBy(VSpecqualityAnalysisInfo::getSpecialId));
                for (RunTimeDataPo runTimeData : runTimeList) {
                    Integer taskId = runTimeData.getDataId();
                    if (!infoMap.containsKey(taskId)) {
                        VSpecqualityAnalysisInfo newInfo = new VSpecqualityAnalysisInfo();
                        newInfo.setSpecialId(taskId);
                        // 中断
                        newInfo.setBrokenDuration(0L);
                        // 时延劣化
                        newInfo.setDegradationDuration(0L);
                        // 丢包劣化
                        newInfo.setPacketLossDegradationDuration(0L);
                        //总劣化时长
                        newInfo.setTotalDegradationDuration(0L);
                        newInfo.setCutTime(0L);
                        newInfo.setBusyTime(0L);
                        newInfo.setPowerDownTime(0L);
                        infoMap.put(taskId, Lists.newArrayList(newInfo));
                        qualityInfosTemp.add(newInfo);
                    }
                    VSpecqualityAnalysisInfo info = infoMap.get(taskId).get(0);
                    if (TypeEnum.TYPE1.code() == query.getStatisticalAngle()) {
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
                    // 设置数据其他的数据
                    if (runTimeInfoMap.containsKey(taskId)) {
                        SpecialRunTimeInfoPo runTimeInfoPo = runTimeInfoMap.get(taskId).get(0);
                        info.setCutTime((runTimeInfoPo.getCutTime() == null ? 0 : runTimeInfoPo.getCutTime()) + info.getCutTime());
                        info.setBusyTime((runTimeInfoPo.getBusyTime() == null ? 0 : runTimeInfoPo.getBusyTime()) + info.getBusyTime());
                        info.setPowerDownTime((runTimeInfoPo.getPowerDownTime() == null ? 0 : runTimeInfoPo.getPowerDownTime()) + info.getPowerDownTime());
                    }
                }

            }
            return null;
        });

        // 等待查询完成
        CompletableFuture.allOf(specialOldRunTimeFuture).join();
        try {
            specialOldRunTimeFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

//        List<SpecialRunTimeInfoPo> runTimeTaskList = specqualityClickDao.getRunTimeTaskList(query.getTaskIds(), query);
        if (!CollectionUtils.isEmpty(runTimeTaskList)) {
            this.runTimes = runTimeTaskList;
        }

        if (!CollectionUtils.isEmpty(qualityInfos)) {
            this.pages = qualityInfos;
        }
    }

    public List<VSpecqualityAnalysisInfo> getPages() {
        return pages;
    }

    public void setPages(List<VSpecqualityAnalysisInfo> pages) {
        this.pages = pages;
    }

    public List<SpecialRunTimeInfoPo> getRunTimes() {
        return runTimes;
    }

    public void setRunTimes(List<SpecialRunTimeInfoPo> runTimes) {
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
                this.startTime = SDF.parse(startTime).getTime() / 1000;
                this.endTime = SDF.parse(endTime).getTime() / 1000;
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
