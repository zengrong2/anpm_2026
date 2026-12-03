package com.wdkj.plugs.rpquality.service.impl;

import cn.hutool.core.map.MapUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.vo.VSnmpEventInfo;
import com.wdkj.plugs.model.vo.VSpecqualityEventInfo;
import com.wdkj.plugs.model.vo.VTaskAnalysisDurationInfo;
import com.wdkj.plugs.rpquality.dao.click.IClickSnmpQualityDao;
import com.wdkj.plugs.rpquality.dao.mysql.ISnmpQualityDao;
import com.wdkj.plugs.rpquality.service.ISnmpQualityHandleService;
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
public class SnmpQualityHandleServiceImpl implements ISnmpQualityHandleService {

    private static Logger logger = LoggerFactory.getLogger(SnmpQualityHandleServiceImpl.class);

    @Resource
    private IClickSnmpQualityDao clickSnmpQualityDao;

    @Resource
    private ISnmpQualityDao snmpQualityMapper;

    @Override
    public void durationOfTimeHandle(SnmpQualityQuery query, PageList<VSnmpEventInfo> pages) {
        Long startTimeLong = DateUtil.dateToStampTwo(query.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(query.getEndTime());
        // 未恢复的不用查询，只需要查询已恢复的时间历时
        List<Integer> eventIds = pages.stream().filter(vTaskEventInfo -> {
            // 1未恢复0已恢复2已清除
            if ("0".equals(vTaskEventInfo.getState())) {
                Long dataStartTimeLong = Long.valueOf(vTaskEventInfo.getStartTime());
                Long dataEndTimeLong = Long.valueOf(vTaskEventInfo.getEndTime());
                if (dataStartTimeLong >= startTimeLong && dataEndTimeLong <= endTimeLong) {
                    return true;
                }
                return false;
            }
            return false;
        }).map(VSnmpEventInfo::getEventId).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(eventIds)) {
            return;
        }

        long start = System.currentTimeMillis();
        // 是否是故障
        // type 1 事件 ， 2 故障
        Integer isFault = TypeEnum.TYPE1.code() == query.getType() ? 0 : 1;
        Integer taskId = Integer.valueOf(query.getTaskId());
        List<Integer> taskIds = Lists.newArrayList(taskId);
        List<VTaskAnalysisDurationInfo> vTaskAnalysisDurationInfos =
                clickSnmpQualityDao.queryTaskEventDurationOfTime(taskIds, startTimeLong, endTimeLong, isFault);

        logger.info("SnmpQualityHandleServiceImpl||查询质差分析时间数据的具体历时时长||花费时长：{}", System.currentTimeMillis() - start);
        if (!CollectionUtils.isEmpty(vTaskAnalysisDurationInfos)) {

            Map<Integer, List<VTaskAnalysisDurationInfo>> analysisDurationInfoMap = new HashMap<>();
            // 只过滤出符合条件的 事件数据
            vTaskAnalysisDurationInfos.stream().filter(data -> {
                return eventIds.contains(data.getEventAlarmId()) || eventIds.contains(data.getDelayEventAlarmId());
            }).forEach(data -> {
                if (data.getEventAlarmId() > 0) {
                    analysisDurationInfoMap.putIfAbsent(data.getEventAlarmId(), Lists.newArrayList());
                    analysisDurationInfoMap.get(data.getEventAlarmId()).add(data);
                }
                if (data.getDelayEventAlarmId() > 0) {
                    analysisDurationInfoMap.putIfAbsent(data.getDelayEventAlarmId(), Lists.newArrayList());
                    analysisDurationInfoMap.get(data.getDelayEventAlarmId()).add(data);
                }
            });


            logger.info("SnmpQualityHandleServiceImpl||查询质差分析时间数据的具体历时时长||clickHouse 事件ID：{}", analysisDurationInfoMap.keySet());
            if (CollectionUtils.isEmpty(analysisDurationInfoMap)) {
                return;
            }

            for (VSnmpEventInfo page : pages) {
                Integer id = page.getEventId();
                List<VTaskAnalysisDurationInfo> infos = analysisDurationInfoMap.get(id);
                if (infos != null) {
                    Long durationData = getDurationData(Integer.valueOf(page.getType()), infos);
                    // 不相等才替换
                    if (!Objects.equals(Long.valueOf(page.getTakeTime()), durationData)) {
                        logger.info("SnmpQualityHandleServiceImpl||查询质差分析时间数据的具体历时时长||openGuass 中事件时长：{}", page.getTakeTime());
                        // 重新赋值
                        page.setTakeTime(String.valueOf(durationData));
                        logger.info("SnmpQualityHandleServiceImpl||查询质差分析时间数据的具体历时时长||clickHouse 中事件时长：{}", durationData);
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


    @Override
    public PageList<VSnmpEventInfo> getEventInfos(PageBounds pageBounds, String taskId, String startTimeStr, String endTimeStr, Integer userId, SnmpQualityQuery snmpQualityQuery) {
        List<VSnmpEventInfo> result = Lists.newLinkedList();
        List<VSnmpEventInfo> list = snmpQualityMapper.getEngineEventInfos(taskId, startTimeStr, endTimeStr, userId, snmpQualityQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = snmpQualityMapper.getEngineEventHistoryInfos(taskId, startTimeStr, endTimeStr, userId, snmpQualityQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), 0));
        }
        sortData(snmpQualityQuery, result);
        int totalCount = result.size();
        List<List<VSnmpEventInfo>> partition = Lists.partition(result, snmpQualityQuery.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), totalCount));
        }
        if (snmpQualityQuery.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), totalCount));
        }
        return new PageList(partition.get(snmpQualityQuery.getPageNo() - 1), new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), totalCount));
    }



    private void sortData(SnmpQualityQuery query, List<VSnmpEventInfo> result) {
        // 排序处理
        // 获取排序字段信息
        Comparator<VSnmpEventInfo> comparator = null;

        String fieldName = query.getFieldName();
        String orderBy = query.getOrderBy();

        if (StringUtils.equalsAnyIgnoreCase("takeTime", fieldName) &&
                StringUtils.equalsAnyIgnoreCase(orderBy, "asc", "desc")) {

            boolean ascSort = StringUtils.equalsIgnoreCase("asc", orderBy);

            comparator = (o1, o2) -> {
                Long startTs1 = Objects.isNull(o1.getTakeTimeSecond()) ? 0 : o1.getTakeTimeSecond();
                Long startTs2 = Objects.isNull(o2.getTakeTimeSecond()) ? 0 : o2.getTakeTimeSecond();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };
        } else {

            Boolean[] descSort = new Boolean[]{true};
            if (StringUtils.isNotBlank(fieldName)) {
                boolean b = StringUtils.equalsAnyIgnoreCase(orderBy, "asc", "desc");
                if (b) {
                    descSort[0] = StringUtils.equalsIgnoreCase("desc", orderBy);
                }
            }
            // 默认按照 StartTs desc
            comparator = (o1, o2) -> {
                Integer startTs1 = o1.getStartTime();
                Integer startTs2 = o2.getStartTime();
                if (descSort[0]) {
                    return startTs2.compareTo(startTs1);
                } else {
                    return startTs1.compareTo(startTs2);
                }
            };
        }
        if (comparator != null) {
            Collections.sort(result, comparator);
        }

    }

    @Override
    public PageList<VSnmpEventInfo> getEventInfosFault(PageBounds pageBounds, String taskId, String startTimeStr, String endTimeStr, Integer userId, SnmpQualityQuery snmpQualityQuery) {
        List<VSnmpEventInfo> result = Lists.newLinkedList();
        List<VSnmpEventInfo> list = snmpQualityMapper.getEventInfosByEngineAlarm(taskId, startTimeStr, endTimeStr, userId, snmpQualityQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = snmpQualityMapper.getEventInfosByEngineAlarmHistory(taskId, startTimeStr, endTimeStr, userId, snmpQualityQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), 0));
        }
        sortData(snmpQualityQuery, result);
        int totalCount = result.size();
        List<List<VSnmpEventInfo>> partition = Lists.partition(result, snmpQualityQuery.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), totalCount));
        }
        if (snmpQualityQuery.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), totalCount));
        }
        return new PageList(partition.get(snmpQualityQuery.getPageNo() - 1), new Paginator(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), totalCount));

    }
}
