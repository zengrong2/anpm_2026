package com.wdkj.plugs.spechealthy.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import com.wdkj.plugs.model.vo.VRunTime;
import com.wdkj.plugs.model.vo.VSpecialFaultTime;
import com.wdkj.plugs.spechealthy.dao.click.ISpecialIndexClickDao;
import com.wdkj.plugs.spechealthy.dao.mysql.ISpecialIndexDao;
import com.wdkj.plugs.spechealthy.service.ISpecialIndexGoodUsableQueryServiceAdapter;
import com.wdkj.plugs.utils.date.DateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.util.CollectionUtils;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/21
 * 描述：
 */
public class SpecialIndexGoodUsableQueryServiceAdapterImpl implements ISpecialIndexGoodUsableQueryServiceAdapter {

    private static final SimpleDateFormat SDF = new SimpleDateFormat(DateUtil.YYYYMMDDHHMMSS);

    private static Logger logger = LoggerFactory.getLogger(SpecialIndexGoodUsableQueryServiceAdapterImpl.class);


    private final ISpecialIndexDao specialIndexMapper;
    private final ISpecialIndexClickDao specialIndexClickMapper;

    private List<VSpecialFaultTime> pages = new ArrayList<>();
    private List<VRunTime> runTimes = new ArrayList<>();


    public SpecialIndexGoodUsableQueryServiceAdapterImpl(ISpecialIndexClickDao specialIndexClickMapper, ISpecialIndexDao specialIndexMapper) {
        this.specialIndexClickMapper = specialIndexClickMapper;
        this.specialIndexMapper = specialIndexMapper;

    }

    @Override
    public void execGoodUsableQuery(SpecialIndexQuery query) {

        QueryTime queryTime = new QueryTime(query.getStartTime(), query.getEndTime());
        query.setStartTimeStamp(queryTime.getStartTime());
        query.setEndTimeStamp(queryTime.getEndTime());

        List<VSpecialFaultTime> qualityInfos = null;
        List<VRunTime> runTimeTaskList = null;

        if (Boolean.TRUE.equals(queryTime.getQueryNew())) {
            qualityInfos = specialIndexClickMapper.getSpecialGoodUsable(query);
            runTimeTaskList = specialIndexClickMapper.getSpecialRunDataTime(query);
        }

        if (CollectionUtils.isEmpty(qualityInfos)) {
            qualityInfos = new ArrayList<>();
        }

        if (CollectionUtils.isEmpty(runTimeTaskList)) {
            runTimeTaskList = new ArrayList<>();
        }

        if (Boolean.TRUE.equals(queryTime.getQueryOld())) {

            //组合数据,主要是把旧数据组合到最新数据中
            SpecialIndexQuery queryOld = new SpecialIndexQuery();
            BeanUtils.copyProperties(query, queryOld);


//            queryOld.setStartTimeLong(queryTime.getOldStartTime());
//            queryOld.setEndTimeLong(queryTime.getOldEndTime());

            Long oldStartTime = queryTime.getOldStartTime();
            String s = DateUtil.timeStampToDateStr(oldStartTime * 1000, DateUtil.YYYYMMDDHH0000);
            Integer oldStartTime1 = DateUtil.getTime(s);

            Long oldEndTime = queryTime.getOldEndTime();
            String s2 = DateUtil.timeStampToDateStr(oldEndTime * 1000, DateUtil.YYYYMMDDHH0000);
            Integer oldEndTime2 = DateUtil.getTime(s2);

            queryOld.setStartTimeStamp(Long.valueOf(oldStartTime1));
            queryOld.setEndTimeStamp(Long.valueOf(oldEndTime2));

            List<VRunTime> oldRunTimeList = specialIndexClickMapper.getOldRunTimeDataList(queryOld);
            if (CollectionUtils.isEmpty(oldRunTimeList)) {
                oldRunTimeList = new ArrayList<>();
            }

            List<VRunTime> newRunTimeList = new ArrayList<>(runTimeTaskList);
            Map<String, List<VRunTime>> infoMap = newRunTimeList.stream().collect(Collectors.groupingBy(VRunTime::getDataTime));
            for (VRunTime runTimeData : oldRunTimeList) {
                String dataTime = runTimeData.getDataTime();
                if (!infoMap.containsKey(dataTime)) {
                    VRunTime newInfo = new VRunTime();
                    newInfo.setDataTime(dataTime);
                    // 时长
                    newInfo.setRunTime(0L);
                    infoMap.put(dataTime, Lists.newArrayList(newInfo));
                    runTimeTaskList.add(newInfo);
                }
                VRunTime info = infoMap.get(dataTime).get(0);
                info.setRunTime(info.getRunTime() + runTimeData.getRunTime());
            }

            List<VSpecialFaultTime> oldQualityInfos = specialIndexClickMapper.getOldGoodUsablePointsHourTemp(queryOld);
            if (CollectionUtils.isEmpty(oldQualityInfos)) {
                oldQualityInfos = new ArrayList<>();
            }

            List<VSpecialFaultTime> newList = new ArrayList<>(qualityInfos);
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
                    qualityInfos.add(newInfo);
                }
                VSpecialFaultTime info = oldInfoMap.get(time).get(0);
                info.setBrokenTime(null == info.getBrokenTime() ? 0 : info.getBrokenTime() + usablePointInfo.getBrokenTime());
                info.setTotalDegradationTime(null == info.getTotalDegradationTime() ? 0 : info.getTotalDegradationTime() + usablePointInfo.getTotalDegradationTime());
                info.setCutTime(null == info.getCutTime() ? 0 : info.getCutTime() + usablePointInfo.getCutTime().intValue());
                info.setPowerDownTime(null == info.getPowerDownTime() ? 0 : info.getPowerDownTime() + usablePointInfo.getPowerDownTime().intValue());
                info.setBusyTime(null == info.getBusyTime() ? 0 : info.getBusyTime() + usablePointInfo.getBusyTime().intValue());
            }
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
