package com.wdkj.plugs.taskanalysis.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.TaskEventListQuery;
import com.wdkj.plugs.model.vo.VTaskAnalysisDurationInfo;
import com.wdkj.plugs.model.vo.VTaskEventInfo;
import com.wdkj.plugs.taskanalysis.dao.click.ITaskAnalysisClickExtDao;
import com.wdkj.plugs.taskanalysis.dao.mysql.ITaskAnalysisDao;
import com.wdkj.plugs.taskanalysis.service.ITaskAnalysisHandleService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.string.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/4/12
 * 描述：
 */
@Service
public class TaskAnalysisHandleServiceImpl implements ITaskAnalysisHandleService {

    private static Logger logger = LoggerFactory.getLogger(TaskAnalysisHandleServiceImpl.class);

    @Resource
    private ITaskAnalysisClickExtDao taskAnalysisClickExtDao;

    @Resource
    private ITaskAnalysisDao taskAnalysisDao;

    @Override
    public void durationOfTimeHandle(TaskEventListQuery taskEventListQuery, PageList<VTaskEventInfo> pages) {
        Long startTimeLong = DateUtil.dateToStampTwo(taskEventListQuery.getStartTime());
        Long endTimeLong = DateUtil.dateToStampTwo(taskEventListQuery.getEndTime());
        // 未恢复的不用查询，只需要查询已恢复的时间历时
        /*List<Integer> eventIds = pages.stream().filter(vTaskEventInfo -> {
            // 1未恢复0已恢复2已清除
            if ("0".equals(vTaskEventInfo.getStatus())) {
                Long dataStartTimeLong = DateUtil.dateToStampTwo(vTaskEventInfo.getStartTs());
                Long dataEndTimeLong = Long.valueOf(vTaskEventInfo.getLastActiveTs());
                if (dataStartTimeLong >= startTimeLong && dataEndTimeLong <= endTimeLong) {
                    return true;
                }
                return false;
            }
            return false;
        }).map(VTaskEventInfo::getId).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(eventIds)) {
            return;
        }*/

        long start = System.currentTimeMillis();
        // 是否是故障
        Integer isFault = TypeEnum.TYPE1.code() == taskEventListQuery.getType() ? 0 : 1;
        List<VTaskAnalysisDurationInfo> vTaskAnalysisDurationInfos =
                taskAnalysisClickExtDao.queryTaskEventDurationOfTime(Lists.newArrayList(taskEventListQuery.getTaskId()), startTimeLong, endTimeLong, isFault);

        logger.info("vTaskAnalysisDurationInfos||查询质差分析时间数据的具体历时时长||花费时长：{}", System.currentTimeMillis() - start);
        if (!CollectionUtils.isEmpty(vTaskAnalysisDurationInfos)) {
            Map<String,Long> eventAlarmMap = new HashMap<>();
            vTaskAnalysisDurationInfos.stream().forEach(data -> {
                if (data.getEventAlarmId() > 0) {
                    if(data.getBrokenDuration()>0){
                        String mapKey = data.getEventAlarmId()+"_"+1;
                        eventAlarmMap.putIfAbsent(mapKey, 0L);
                        eventAlarmMap.put(mapKey, eventAlarmMap.get(mapKey) + data.getBrokenDuration());
                    }else if(data.getPacketLossDegradationDuration()>0){
                        String mapKey = data.getEventAlarmId()+"_"+3;
                        eventAlarmMap.putIfAbsent(mapKey, 0L);
                        eventAlarmMap.put(mapKey, eventAlarmMap.get(mapKey) + data.getPacketLossDegradationDuration());
                    }
                }
                if (data.getDelayEventAlarmId() > 0 && data.getDegradationDuration()>0) {
                    String mapKey = data.getDelayEventAlarmId()+"_"+2;
                    eventAlarmMap.putIfAbsent(mapKey, 0L);
                    eventAlarmMap.put(mapKey, eventAlarmMap.get(mapKey) + data.getDegradationDuration());
                }
            });

            /*// 只过滤出符合条件的 事件数据

            Map<Integer, List<VTaskAnalysisDurationInfo>> analysisDurationInfoMap = new HashMap<>();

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


            logger.info("vTaskAnalysisDurationInfos||查询质差分析时间数据的具体历时时长||clickHouse 事件ID：{}", analysisDurationInfoMap.keySet());
            if (CollectionUtils.isEmpty(analysisDurationInfoMap)) {
                return;
            }*/

            /*for (VTaskEventInfo page : pages) {
                Integer id = page.getId();
                List<VTaskAnalysisDurationInfo> info = analysisDurationInfoMap.get(id);
                if (info != null) {
                    Long durationData = getDurationData(page.getEventType(), info);
                    // 不相等才替换
                    if (!Objects.equals(page.getDurationOfTime(), durationData)) {
                        logger.info("vTaskAnalysisDurationInfos||查询质差分析时间数据的具体历时时长||openGuass 中事件时长：{}", page.getDurationOfTime());
                        // 重新赋值
                        page.setDurationOfTime(durationData);
                        logger.info("vTaskAnalysisDurationInfos||查询质差分析时间数据的具体历时时长||clickHouse 中事件时长：{}", durationData);
                    }
                }
            }*/
            for (VTaskEventInfo page : pages) {
                Integer id = page.getId();
                Long durationData = eventAlarmMap.get(id+"_"+page.getEventType());
                // 不相等才替换
                if (!Objects.equals(page.getDurationOfTime(), durationData)) {
                    logger.info("vTaskAnalysisDurationInfos||查询质差分析时间数据的具体历时时长||openGuass 中事件时长：{}", page.getDurationOfTime());
                    // 重新赋值
                    page.setDurationOfTime(durationData);
                    logger.info("vTaskAnalysisDurationInfos||查询质差分析时间数据的具体历时时长||clickHouse 中事件时长：{}", durationData);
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
    public PageList<VTaskEventInfo> getTaskEventList(TaskEventListQuery query, Integer type) {
        List<VTaskEventInfo> result = Lists.newLinkedList();
        List<VTaskEventInfo> list = taskAnalysisDao.getTaskEngineEventList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = taskAnalysisDao.getTaskEngineEventHistoryList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        if (CollectionUtils.isEmpty(list)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        sort(query, result);
        int totalCount = result.size();
        List<List<VTaskEventInfo>> partition = Lists.partition(result, query.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        if (query.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        return new PageList(partition.get(query.getPageNo() - 1), new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
    }

    @Override
    public PageList<VTaskEventInfo> getTaskEventListTemp(TaskEventListQuery query, Integer type) {
        List<VTaskEventInfo> result = Lists.newLinkedList();

        // 异步执行
        //查询拨测任务信息
        CompletableFuture<Map<Integer, Integer>> dialTaskConfigTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, Integer> dialTaskConfigTypeMap = new HashMap<>();
            List<VTaskEventInfo> dialTaskConfigTypes = taskAnalysisDao.findDialTaskConfigTypesByTaskId(query.getTaskId());
            if(!CollectionUtils.isEmpty(dialTaskConfigTypes)){
                dialTaskConfigTypeMap = dialTaskConfigTypes.stream().collect(Collectors.toMap(VTaskEventInfo::getTaskId, VTaskEventInfo::getTaskType));
                return dialTaskConfigTypeMap;
            }
            logger.info("查询拨测任务信息耗时=" + (System.currentTimeMillis() - start));
            return dialTaskConfigTypeMap;
        });
        //查询路径数据信息
        CompletableFuture<Map<Integer, VTaskEventInfo>> engineRouteMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, VTaskEventInfo> engineRouteMap = new HashMap<>();
            List<VTaskEventInfo> engineRoutes = taskAnalysisDao.findEngineRouteByTaskId(query.getTaskId());
            if(!CollectionUtils.isEmpty(engineRoutes)){
                engineRouteMap = engineRoutes.stream().collect(Collectors.toMap(VTaskEventInfo::getLinkId, route->route));
                return engineRouteMap;
            }
            logger.info("查询路径数据信息耗时=" + (System.currentTimeMillis() - start));
            return engineRouteMap;
        });
        long startTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getStartTime()):null;
        long endTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getEndTime()):null;
        query.setStartTimeLong(startTime);
        query.setEndTimeLong(endTime);
        //查询任务实时表数据信息
        CompletableFuture<List<VTaskEventInfo>> vTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VTaskEventInfo> vTaskEventInfos = new ArrayList<>();
            List<VTaskEventInfo> dbVTaskEventInfos = taskAnalysisDao.getTaskEngineEventList(query, type);
            if(!CollectionUtils.isEmpty(dbVTaskEventInfos)){
                vTaskEventInfos.addAll(dbVTaskEventInfos);
                return vTaskEventInfos;
            }
            logger.info("查询任务实时表数据信息耗时=" + (System.currentTimeMillis() - start));
            return vTaskEventInfos;
        });
        //查询任务历史表数据信息
        CompletableFuture<List<VTaskEventInfo>> historyVTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VTaskEventInfo> historyVTaskEventInfos = new ArrayList<>();
            List<VTaskEventInfo> dbHistoryVTaskEventInfos = taskAnalysisDao.getTaskEngineEventHistoryList(query, type);
            if(!CollectionUtils.isEmpty(dbHistoryVTaskEventInfos)){
                historyVTaskEventInfos.addAll(dbHistoryVTaskEventInfos);
                return historyVTaskEventInfos;
            }
            logger.info("查询任务历史表数据信息耗时=" + (System.currentTimeMillis() - start));
            return historyVTaskEventInfos;
        });

        // 等待查询完成
        CompletableFuture.allOf(dialTaskConfigTypeMapFuture,engineRouteMapFuture, vTaskEventInfosFuture,historyVTaskEventInfosFuture).join();
        Map<Integer, Integer> dialTaskConfigTypeMap;
        Map<Integer, VTaskEventInfo> engineRouteMap;
        List<VTaskEventInfo> vTaskEventInfos;
        List<VTaskEventInfo> historyVTaskEventInfos;
        try {
            dialTaskConfigTypeMap = dialTaskConfigTypeMapFuture.get();
            engineRouteMap = engineRouteMapFuture.get();
            vTaskEventInfos = vTaskEventInfosFuture.get();
            historyVTaskEventInfos = historyVTaskEventInfosFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        /*List<VTaskEventInfo> list = taskAnalysisDao.getTaskEngineEventList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = taskAnalysisDao.getTaskEngineEventHistoryList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }*/
        if(!CollectionUtils.isEmpty(vTaskEventInfos)){
            result.addAll(vTaskEventInfos);
        }
        if(!CollectionUtils.isEmpty(historyVTaskEventInfos)){
            result.addAll(historyVTaskEventInfos);
        }
        result.stream().forEach(item->{
            item.setTaskType(dialTaskConfigTypeMap.getOrDefault(item.getTaskId(),null));
            VTaskEventInfo engineRoute = engineRouteMap.get(item.getLinkId());
            if(null != engineRoute){
                item.setDevIp(engineRoute.getDevIp());
                item.setDataSource(engineRoute.getDataSource());
                item.setSourceIp(engineRoute.getSourceIp());
                item.setDestIp(engineRoute.getDestIp());
                if(item.getErrorIp().equals(engineRoute.getErrorIp())){
                    item.setErrorIp(engineRoute.getDestIp());
                }
            }
        });
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        sort(query, result);
        int totalCount = result.size();
        List<List<VTaskEventInfo>> partition = Lists.partition(result, query.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        if (query.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        return new PageList(partition.get(query.getPageNo() - 1), new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
    }

    @Override
    public PageList<VTaskEventInfo> getTaskAlarmEventList(TaskEventListQuery query, Integer type) {
        List<VTaskEventInfo> result = Lists.newLinkedList();
        List<VTaskEventInfo> list = taskAnalysisDao.getTaskEngineAlarmEventList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = taskAnalysisDao.getTaskEngineAlarmHistoryEventList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        sort(query, result);
        int totalCount = result.size();
        List<List<VTaskEventInfo>> partition = Lists.partition(result, query.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        if (query.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        return new PageList(partition.get(query.getPageNo() - 1), new Paginator(query.getPageNo(), query.getPageSize(), totalCount));

    }

    @Override
    public PageList<VTaskEventInfo> getTaskAlarmEventListTemp(TaskEventListQuery query, Integer type) {
        List<VTaskEventInfo> result = Lists.newLinkedList();
        long startAA = System.currentTimeMillis();
        // 异步执行
        //查询拨测任务信息
        CompletableFuture<Map<Integer, Integer>> dialTaskConfigTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, Integer> dialTaskConfigTypeMap = new HashMap<>();
            List<VTaskEventInfo> dialTaskConfigTypes = taskAnalysisDao.findDialTaskConfigTypesByTaskId(query.getTaskId());
            if(!CollectionUtils.isEmpty(dialTaskConfigTypes)){
                dialTaskConfigTypeMap = dialTaskConfigTypes.stream().collect(Collectors.toMap(VTaskEventInfo::getTaskId, VTaskEventInfo::getTaskType));
                return dialTaskConfigTypeMap;
            }
            logger.info("查询拨测任务信息耗时=" + (System.currentTimeMillis() - start));
            return dialTaskConfigTypeMap;
        });
        //查询路径数据信息
        CompletableFuture<Map<Integer, VTaskEventInfo>> engineRouteMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, VTaskEventInfo> engineRouteMap = new HashMap<>();
            List<VTaskEventInfo> engineRoutes = taskAnalysisDao.findEngineRouteByTaskId(query.getTaskId());
            if(!CollectionUtils.isEmpty(engineRoutes)){
                engineRouteMap = engineRoutes.stream().collect(Collectors.toMap(VTaskEventInfo::getLinkId, route->route));
                return engineRouteMap;
            }
            logger.info("查询路径数据信息耗时=" + (System.currentTimeMillis() - start));
            return engineRouteMap;
        });
        long startTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getStartTime()):null;
        long endTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getEndTime()):null;
        query.setStartTimeLong(startTime);
        query.setEndTimeLong(endTime);
        //查询任务实时表数据信息
        CompletableFuture<List<VTaskEventInfo>> vTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VTaskEventInfo> vTaskEventInfos = new ArrayList<>();
            List<VTaskEventInfo> dbVTaskEventInfos = taskAnalysisDao.getTaskEngineAlarmEventList(query, type);
            if(!CollectionUtils.isEmpty(dbVTaskEventInfos)){
                vTaskEventInfos.addAll(dbVTaskEventInfos);
                return vTaskEventInfos;
            }
            logger.info("查询任务实时表数据信息耗时=" + (System.currentTimeMillis() - start));
            return vTaskEventInfos;
        });
        //查询任务历史表数据信息
        CompletableFuture<List<VTaskEventInfo>> historyVTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VTaskEventInfo> historyVTaskEventInfos = new ArrayList<>();
            List<VTaskEventInfo> dbHistoryVTaskEventInfos = taskAnalysisDao.getTaskEngineAlarmHistoryEventList(query, type);
            if(!CollectionUtils.isEmpty(dbHistoryVTaskEventInfos)){
                historyVTaskEventInfos.addAll(dbHistoryVTaskEventInfos);
                return historyVTaskEventInfos;
            }
            logger.info("查询任务历史表数据信息耗时=" + (System.currentTimeMillis() - start));
            return historyVTaskEventInfos;
        });

        // 等待查询完成
        CompletableFuture.allOf(dialTaskConfigTypeMapFuture,engineRouteMapFuture, vTaskEventInfosFuture,historyVTaskEventInfosFuture).join();
        Map<Integer, Integer> dialTaskConfigTypeMap;
        Map<Integer, VTaskEventInfo> engineRouteMap;
        List<VTaskEventInfo> vTaskEventInfos;
        List<VTaskEventInfo> historyVTaskEventInfos;
        try {
            dialTaskConfigTypeMap = dialTaskConfigTypeMapFuture.get();
            engineRouteMap = engineRouteMapFuture.get();
            vTaskEventInfos = vTaskEventInfosFuture.get();
            historyVTaskEventInfos = historyVTaskEventInfosFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        if(!CollectionUtils.isEmpty(vTaskEventInfos)){
            result.addAll(vTaskEventInfos);
        }
        if(!CollectionUtils.isEmpty(historyVTaskEventInfos)){
            result.addAll(historyVTaskEventInfos);
        }
        result.stream().forEach(item->{
            item.setTaskType(dialTaskConfigTypeMap.getOrDefault(item.getTaskId(),null));
            VTaskEventInfo engineRoute = engineRouteMap.get(item.getLinkId());
            if(null != engineRoute){
                item.setDevIp(engineRoute.getDevIp());
                item.setDataSource(engineRoute.getDataSource());
                item.setSourceIp(engineRoute.getSourceIp());
                item.setDestIp(engineRoute.getDestIp());
                if(item.getErrorIp().equals(engineRoute.getErrorIp())){
                    item.setErrorIp(engineRoute.getDestIp());
                }
            }
        });
        logger.info("查询质差详情数据耗时=" + (System.currentTimeMillis() - startAA));
        /*List<VTaskEventInfo> list = taskAnalysisDao.getTaskEngineAlarmEventList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = taskAnalysisDao.getTaskEngineAlarmHistoryEventList(query, type);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }*/
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        sort(query, result);
        int totalCount = result.size();
        List<List<VTaskEventInfo>> partition = Lists.partition(result, query.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        if (query.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), totalCount));
        }
        return new PageList(partition.get(query.getPageNo() - 1), new Paginator(query.getPageNo(), query.getPageSize(), totalCount));

    }


    private void sort(TaskEventListQuery query, List<VTaskEventInfo> result) {

        // 排序处理
        // 获取排序字段信息
        Comparator<VTaskEventInfo> comparator = null;

        String fieldName = query.getFieldName();
        String orderBy = query.getOrderBy();
        if (StringUtils.equalsAnyIgnoreCase(fieldName, BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_LAST_ACTIVETS) &&
                StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC)) {
            // lastActiveTs

            boolean ascSort = StringUtils.equalsIgnoreCase(BaseConstant.SORT_ASC, orderBy);
            comparator = (o1, o2) -> {
                Integer startTs1 = Objects.isNull(o1.getLastActiveTsLong()) ? 0 : o1.getLastActiveTsLong();
                Integer startTs2 = Objects.isNull(o2.getLastActiveTsLong()) ? 0 : o2.getLastActiveTsLong();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };

        } else if (StringUtils.equalsAnyIgnoreCase(fieldName, BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION_OF_TIME) &&
                StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC)) {
            // durationOfTime

            boolean ascSort = StringUtils.equalsIgnoreCase(BaseConstant.SORT_ASC, orderBy);
            comparator = (o1, o2) -> {
                Long startTs1 = Objects.isNull(o1.getDurationOfTime()) ? 0 : o1.getDurationOfTime();
                Long startTs2 = Objects.isNull(o2.getDurationOfTime()) ? 0 : o2.getDurationOfTime();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };

        } else {
            // starts
            Boolean[] descSort = new Boolean[]{true};
            if (StringUtils.isNotBlank(fieldName)) {
                boolean b = StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC);
                if (b) {
                    descSort[0] = StringUtils.equalsIgnoreCase(BaseConstant.SORT_DESC, orderBy);
                }
            }
            // 默认按照 StartTs desc
            comparator = (o1, o2) -> {
                Integer startTs1 = o1.getStartTsLong();
                Integer startTs2 = o2.getStartTsLong();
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
}
