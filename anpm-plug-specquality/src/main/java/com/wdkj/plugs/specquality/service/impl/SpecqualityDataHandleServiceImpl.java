package com.wdkj.plugs.specquality.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.vo.VSpecqualityEventInfo;
import com.wdkj.plugs.model.vo.VTaskAnalysisDurationInfo;
import com.wdkj.plugs.specquality.dao.click.ISpecqualityClickDao;
import com.wdkj.plugs.specquality.service.ISpecqualityDataHandleService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/4/12
 * 描述：
 */
@Service
public class SpecqualityDataHandleServiceImpl implements ISpecqualityDataHandleService {

    private static Logger logger = LoggerFactory.getLogger(SpecqualityDataHandleServiceImpl.class);

    @Resource
    private ISpecqualityClickDao specqualityClickDao;

    @Override
    public void durationOfTimeHandle(SpecqualityEventListQuery query, PageList<VSpecqualityEventInfo> pages) {
        Long startTimeLong = DateUtil.dateToStampTwo(query.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(query.getEndTime());
        // 未恢复的不用查询，只需要查询已恢复的时间历时
        List<Integer> eventIds = pages.stream().filter(vTaskEventInfo -> {
            // 1未恢复0已恢复2已清除
            if ("0".equals(vTaskEventInfo.getStatus())) {
                Long dataEndTimeLong = 0L;
                Long dataStartTimeLong = 0L;
                if(vTaskEventInfo.getLastActiveTs() != null){
                    dataEndTimeLong = Long.valueOf(vTaskEventInfo.getLastActiveTs());
                }
                if(vTaskEventInfo.getStartTs() != null){
                    dataStartTimeLong =  DateUtil.dateToStampTwo(vTaskEventInfo.getStartTs());
                }

                if (dataStartTimeLong >= startTimeLong && dataEndTimeLong <= endTimeLong) {
                    return true;
                }
                return false;
            }
            return false;
        }).map(VSpecqualityEventInfo::getClickHouseEventId).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(eventIds)) {
            return;
        }

        long start = System.currentTimeMillis();
        // 是否是故障
        // type 1 事件 ， 2 故障
        Integer isFault = TypeEnum.TYPE1.code() == query.getStatisticalAngle() ? 0 : 1;
        Integer taskId = Integer.valueOf(query.getSpecialId());
        List<Integer> taskIds = Lists.newArrayList(taskId);

        // 这里做个分段查询，防止ck查询报错
        List<VTaskAnalysisDurationInfo> vTaskAnalysisDurationInfos = new LinkedList<>();
        List<List<Integer>> lists = Lists.partition(eventIds, 50);
        for (List<Integer> queryEventId : lists) {
            List<VTaskAnalysisDurationInfo> infos = specqualityClickDao.queryTaskEventDurationOfTime(taskIds, StringUtils.join(queryEventId, ","), startTimeLong, endTimeLong, isFault);
            if (!CollectionUtils.isEmpty(infos)) {
                vTaskAnalysisDurationInfos.addAll(infos);
            }
        }
        logger.info("SpecqualityDataHandleServiceImpl||查询质差分析时间数据的具体历时时长||花费时长：{}", System.currentTimeMillis() - start);
        if (!CollectionUtils.isEmpty(vTaskAnalysisDurationInfos)) {

            // 只过滤出符合条件的 事件数据
            Map<Integer, List<VTaskAnalysisDurationInfo>> analysisDurationInfoMap = new HashMap<>();
            vTaskAnalysisDurationInfos.stream().filter(data -> {
                return eventIds.contains(data.getEventAlarmId()) || eventIds.contains(data.getDelayEventAlarmId()) ;
            }).forEach(data -> {
                if(data.getEventAlarmId() > 0) {
                    analysisDurationInfoMap.putIfAbsent(data.getEventAlarmId(), Lists.newArrayList());
                    analysisDurationInfoMap.get(data.getEventAlarmId()).add(data);
                }

                if(data.getDelayEventAlarmId() > 0){
                    analysisDurationInfoMap.putIfAbsent(data.getDelayEventAlarmId(), Lists.newArrayList());
                    analysisDurationInfoMap.get(data.getDelayEventAlarmId()).add(data);
                }


            });

            logger.info("SpecqualityDataHandleServiceImpl||查询质差分析时间数据的具体历时时长||clickHouse 事件ID：{}", analysisDurationInfoMap.keySet());
            if (CollectionUtils.isEmpty(analysisDurationInfoMap)) {
                return;
            }

            for (VSpecqualityEventInfo page : pages) {
                Integer id = page.getClickHouseEventId();
                List<VTaskAnalysisDurationInfo> info = analysisDurationInfoMap.get(id);
                if (info != null) {
                    Long durationData = getDurationData(page.getEventType(), info);
                    // 不相等才替换
                    if (!Objects.equals(page.getDurationOfTime(), durationData)) {
                        logger.info("SpecqualityDataHandleServiceImpl||查询质差分析时间数据的具体历时时长||openGuass 中事件时长：{}", page.getDurationOfTime());
                        // 重新赋值
                        page.setDurationOfTime(durationData);
                        logger.info("SpecqualityDataHandleServiceImpl||查询质差分析时间数据的具体历时时长||clickHouse 中事件时长：{}", durationData);
                    }
                }
            }
        }
    }

    private Long getDurationData(Integer eventType, List<VTaskAnalysisDurationInfo> infos) {
        Long result = 0L;
        for (VTaskAnalysisDurationInfo info : infos) {
            if (TypeEnum.TYPE1.code() == eventType) {
                // 中断
                result += info.getBrokenDuration();
            } else if (TypeEnum.TYPE2.code() == eventType) {
                // 时延劣化
                result += info.getDegradationDuration();
            } else if (TypeEnum.TYPE3.code() == eventType) {
                // 丢包劣化
                result += info.getPacketLossDegradationDuration();
            }
        }

        return result;
    }
}
