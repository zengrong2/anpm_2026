package com.wdkj.plugs.rpquality.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.VSnmpRunTime;
import com.wdkj.plugs.model.vo.VSnmpQualityInfo;
import com.wdkj.plugs.rpquality.dao.click.IClickSnmpQualityDao;
import com.wdkj.plugs.rpquality.dao.mysql.ISnmpQualityDao;
import com.wdkj.plugs.rpquality.service.ISnmpQualityQueryServiceAdapter;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.CollectionUtils;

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
public class SnmpQualityQueryServiceAdapterImpl implements ISnmpQualityQueryServiceAdapter {

    private static final SimpleDateFormat SDF = new SimpleDateFormat(DateUtil.YYYYMMDDHHMMSS);

    private static Logger logger = LoggerFactory.getLogger(SnmpQualityQueryServiceAdapterImpl.class);

    private final IClickSnmpQualityDao clickSnmpQualityDao;
    private final ISnmpQualityDao snmpQualityMapper;

    private List<VSnmpQualityInfo> pages = new LinkedList<>();
    private List<VSnmpRunTime> runTimes = new LinkedList<>();


    public SnmpQualityQueryServiceAdapterImpl(ISnmpQualityDao snmpQualityMapper, IClickSnmpQualityDao clickSnmpQualityDao) {
        this.clickSnmpQualityDao = clickSnmpQualityDao;
        this.snmpQualityMapper = snmpQualityMapper;

    }

    /**
     * 模糊搜索
     *
     * @param keyWord
     * @param info
     * @return AND ( sr.dev_ip LIKE CONCAT('%',#{snmpQualityQuery.keyword},'%')
     * OR sr.src_ip LIKE CONCAT('%',#{snmpQualityQuery.keyword},'%')
     * OR sr.dest_ip LIKE CONCAT('%',#{snmpQualityQuery.keyword},'%')
     * OR sr.repeat_name LIKE CONCAT('%',#{snmpQualityQuery.keyword},'%')
     * OR sr.dest_name LIKE CONCAT('%',#{snmpQualityQuery.keyword},'%'))
     */
    public boolean matchKeyWord(String keyWord, VSnmpQualityInfo info) {
        if (org.apache.commons.lang3.StringUtils.isNotBlank(keyWord)) {
            List<String> searchKeyWords = new ArrayList<>();
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getDevIp())) {
                searchKeyWords.add(info.getDevIp());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getSourceIp())) {
                searchKeyWords.add(info.getSourceIp());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getDestIp())) {
                searchKeyWords.add(info.getDestIp());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getSourceName())) {
                searchKeyWords.add(info.getSourceName());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(info.getDestName())) {
                searchKeyWords.add(info.getDestName());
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
    public void execQuery(SnmpQualityQuery query) {
        QueryTime queryTime = new QueryTime(query.getStartTime(), query.getEndTime());
        query.setStartTimeLong(queryTime.getStartTime());
        query.setEndTimeLong(queryTime.getEndTime());

        // 临时用的变量
        query.setQueryStartTimeLong(queryTime.getStartTime());
        query.setQueryEndTimeLong(queryTime.getEndTime());

        List<Integer> taskIds = query.getTaskIds();

        //异步查询任务
        CompletableFuture<List<VSnmpQualityInfo>> taskDataFuture = CompletableFuture.supplyAsync(() -> {
            List<VSnmpQualityInfo> qualityInfosTemp = new LinkedList<>();
            if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
                //事件
                if (TypeEnum.TYPE1.code() == query.getType()) {
                    qualityInfosTemp = clickSnmpQualityDao.getSnmpCountIndexDataTemp(null, query, 0);
                } else {
                    qualityInfosTemp = clickSnmpQualityDao.getSnmpCountIndexDataTemp(null, query, 1);
                }
            }
            if (!CollectionUtils.isEmpty(qualityInfosTemp)) {
                qualityInfosTemp = qualityInfosTemp.stream().filter(trt -> null != trt.getId() && taskIds.contains(trt.getId())).collect(Collectors.toList());
            }
            return qualityInfosTemp;
        });


        //异步查询任务
        CompletableFuture<List<VSnmpRunTime>> taskRunTimeFuture = CompletableFuture.supplyAsync(() -> {
            List<VSnmpRunTime> runTimeTaskListTemp = new LinkedList<>();
            if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
                // 查询最近的运行时长
                runTimeTaskListTemp = clickSnmpQualityDao.getRunTimeTaskListTemp(null, query);
            }
            if (!CollectionUtils.isEmpty(runTimeTaskListTemp)) {
                runTimeTaskListTemp = runTimeTaskListTemp.stream().filter(trt -> null != trt.getTaskId() && taskIds.contains(trt.getTaskId())).collect(Collectors.toList());
            }
            return runTimeTaskListTemp;
        });

        // 等待查询完成
        CompletableFuture.allOf(taskDataFuture, taskRunTimeFuture).join();
        List<VSnmpQualityInfo> qualityInfos = null;
        List<VSnmpRunTime> runTimeTaskList = null;
        try {
            qualityInfos = taskDataFuture.get();
            runTimeTaskList = taskRunTimeFuture.get();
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

        final List<VSnmpQualityInfo> qualityInfosTemp = qualityInfos;
        final List<VSnmpRunTime> runTimeTaskListTemp = runTimeTaskList;
        //异步查询任务
        CompletableFuture<List<VSnmpQualityInfo>> oldRunTimeDataFuture = CompletableFuture.supplyAsync(() -> {

            if (Boolean.TRUE.equals(queryTime.getQueryOld())) {

                // 旧数据的运行时长
                long startL = System.currentTimeMillis();
                //查询旧数据的总运行时长
                List<VSnmpRunTime> oldRunTimeTaskList = clickSnmpQualityDao.getOldRunTimeTaskListTemp(null, queryTime.getOldStartTime(), queryTime.getOldEndTime());
                logger.info("查询旧的运行时长花费 时间：{}", System.currentTimeMillis() - startL);

                if (!CollectionUtils.isEmpty(oldRunTimeTaskList)) {
                    oldRunTimeTaskList = oldRunTimeTaskList.stream().filter(runTimeDataPo -> {
                        return taskIds.contains(runTimeDataPo.getTaskId());
                    }).collect(Collectors.toList());
                }
                List<VSnmpRunTime> newRunTimeList = new ArrayList<>(runTimeTaskListTemp);
                Map<Integer, List<VSnmpRunTime>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(VSnmpRunTime::getTaskId));
                for (VSnmpRunTime oidRunTimeData : oldRunTimeTaskList) {
                    Integer taskId = oidRunTimeData.getTaskId();
                    if (!runTimeInfoMap.containsKey(taskId)) {
                        VSnmpRunTime newInfo = new VSnmpRunTime();
                        newInfo.setTaskId(taskId);
                        newInfo.setRunTime(0L);
                        runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                        runTimeTaskListTemp.add(newInfo);
                    }
                    VSnmpRunTime info = runTimeInfoMap.get(taskId).get(0);
                    info.setRunTime(info.getRunTime() + oidRunTimeData.getRunTime());
                }

                //组合数据,主要是把旧数据组合到最新数据中
                List<RunTimeDataPo> runTimeList = snmpQualityMapper.getRunTimeDataList(queryTime.getOldStartTime(), queryTime.getOldEndTime(), TypeEnum.TYPE1.code(), null);
                // 过滤掉 不属于 条件的任务，没有放在 SQL 语句中去查， 防止查询数据库的时候，内存溢出了。
                if (!CollectionUtils.isEmpty(runTimeList)) {
                    runTimeList = runTimeList.stream().filter(runTimeDataPo -> {
                        Integer taskId = runTimeDataPo.getDataId();
                        return taskIds.contains(taskId);
                    }).collect(Collectors.toList());
                }
                if (CollectionUtils.isEmpty(runTimeList)) {
                    runTimeList = new ArrayList<>();
                }
                List<VSnmpQualityInfo> newList = new ArrayList<>(qualityInfosTemp);
                Map<Integer, List<VSnmpQualityInfo>> infoMap = newList.stream().collect(Collectors.groupingBy(VSnmpQualityInfo::getId));
                for (RunTimeDataPo runTimeData : runTimeList) {
                    Integer taskId = runTimeData.getDataId();
                    if (!infoMap.containsKey(taskId)) {
                        VSnmpQualityInfo newInfo = new VSnmpQualityInfo();
                        newInfo.setId(taskId);
                        // 中断
                        newInfo.setInterruptTimeCountNum(0);
                        // 时延劣化
                        newInfo.setInferTimeCountNum(0);
                        // 丢包劣化
                        newInfo.setPacketLossDegradationDuration(0L);
                        //总劣化时长
                        newInfo.setTotalInferTimeCountNum(0);
                        infoMap.put(taskId, Lists.newArrayList(newInfo));
                        qualityInfosTemp.add(newInfo);
                    }
                    VSnmpQualityInfo info = infoMap.get(taskId).get(0);
                    if (TypeEnum.TYPE1.code() == query.getType()) {
                        // 中断
                        info.setInterruptTimeCountNum(info.getInterruptTimeCountNum() + runTimeData.getBrokenDuration().intValue());
                        info.setInferTimeCountNum(info.getInferTimeCountNum() + runTimeData.getDegradationDuration().intValue());
                        info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                        //计算总劣化时长
                        if (null == info.getTotalInferTimeCountNum()) {
                            info.setTotalInferTimeCountNum(0);
                        }
                        info.setTotalInferTimeCountNum(info.getTotalInferTimeCountNum() + runTimeData.getDegradationDuration().intValue());
                    } else {
                        // 故障
                        info.setInterruptTimeCountNum(info.getInterruptTimeCountNum() + runTimeData.getAlarmBrokenDuration().intValue());
                        info.setInferTimeCountNum(info.getInferTimeCountNum() + runTimeData.getAlarmDegradationDuration().intValue());
                        info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getAlarmPackLossDuration().intValue());
                        if (null == info.getTotalInferTimeCountNum()) {
                            info.setTotalInferTimeCountNum(0);
                        }
                        info.setTotalInferTimeCountNum(info.getTotalInferTimeCountNum() + runTimeData.getAlarmDegradationDuration().intValue());
                    }
                }
            }
            return null;
        });

        // 等待查询完成
        CompletableFuture.allOf(oldRunTimeDataFuture).join();
        try {
            oldRunTimeDataFuture.get();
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

    public List<VSnmpQualityInfo> getPages() {
        return pages;
    }

    public void setPages(List<VSnmpQualityInfo> pages) {
        this.pages = pages;
    }

    public List<VSnmpRunTime> getRunTimes() {
        return runTimes;
    }

    public void setRunTimes(List<VSnmpRunTime> runTimes) {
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
