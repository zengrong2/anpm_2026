package com.wdkj.plugs.home.handle;

import cn.hutool.core.map.MapUtil;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.wdkj.plugs.home.dao.mysql.IHomeDao;
import com.wdkj.plugs.home.dao.mysql.IHomeOptimizationDao;
import com.wdkj.plugs.home.dao.mysql.IHomeRelayDao;
import com.wdkj.plugs.model.bo.FrameComponentQuery;
import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.bo.TaskFaultIndicatorsQuery;
import com.wdkj.plugs.model.po.AlarmStatisticsNumOptimize;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/9/4
 * 描述：
 */
@Component
public class HomeServiceHandle {

    @Autowired
    private IHomeRelayDao homeRelayDao;

    @Autowired
    private IHomeOptimizationDao homeOptimizationDao;

    @Autowired
    private IHomeDao homeDao;

    public List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimizeByRelay(HomeQuery homeQuery) {
        List<AlarmStatisticsNumOptimize> result = Lists.newLinkedList();
        List<Integer> taskIds = homeQuery.getTaskIds();
        if (CollectionUtils.isEmpty(taskIds) || taskIds.size() <= BaseConstant.FIGURE_1000) {
            List<AlarmStatisticsNumOptimize> list = homeRelayDao.getAlarmStatisticsNumOptimizeByEngineAlarmDerive(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list);
            }
            list = homeRelayDao.getAlarmStatisticsNumOptimizeByEngineAlarmDeriveHistory(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list);
            }
        } else {
            // 防止太多的ID，内存溢出
            List<AlarmStatisticsNumOptimize> list = homeRelayDao.getAlarmStatisticsNumOptimizeByEngineAlarmDerive(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list.stream().filter(statisticsNumOptimize -> {
                    return taskIds.contains(statisticsNumOptimize.getId());
                }).collect(Collectors.toList()));
            }
            list = homeRelayDao.getAlarmStatisticsNumOptimizeByEngineAlarmDeriveHistory(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list.stream().filter(statisticsNumOptimize -> {
                    return taskIds.contains(statisticsNumOptimize.getId());
                }).collect(Collectors.toList()));
            }
        }
        return result;
    }

    public List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimizeBySpecial(HomeQuery homeQuery) {
        List<AlarmStatisticsNumOptimize> result = Lists.newLinkedList();
        List<Integer> taskIds = homeQuery.getTaskIds();
        if (CollectionUtils.isEmpty(taskIds) || taskIds.size() <= BaseConstant.FIGURE_1000) {
            List<AlarmStatisticsNumOptimize> list = homeOptimizationDao.getAlarmStatisticsNumOptimizeByEngineAlarmDerive(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list);
            }
            list = homeOptimizationDao.getAlarmStatisticsNumOptimizeByEngineAlarmDeriveHistory(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list);
            }
        } else {
            List<AlarmStatisticsNumOptimize> list = homeOptimizationDao.getAlarmStatisticsNumOptimizeByEngineAlarmDerive(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list.stream().filter(statisticsNumOptimize -> {
                    return taskIds.contains(statisticsNumOptimize.getId());
                }).collect(Collectors.toList()));
            }
            list = homeOptimizationDao.getAlarmStatisticsNumOptimizeByEngineAlarmDeriveHistory(homeQuery);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list.stream().filter(statisticsNumOptimize -> {
                    return taskIds.contains(statisticsNumOptimize.getId());
                }).collect(Collectors.toList()));
            }
        }
        return result;
    }

    public List<Map<String, Object>> getLinkWarnCountAll(HomeQuery query) {
        List<Map<String, Object>> result = Lists.newLinkedList();
        List<Map<String, Object>> list = homeDao.getLinkWarnCountAllByEngineAlarmDerive(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = homeDao.getLinkWarnCountAllByEngineAlarmDeriveHistory(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        return result;
    }

    public List<Map<String, Object>> getLinkWarnTaskCountAll(HomeQuery query) {
        List<Map<String, Object>> result = queryLinkWarnTaskAll(query);
        List<Map<String, Object>> dataMap = Lists.newLinkedList();
        //  date 、alarm_type 进行分组 。
        result.stream().collect(Collectors.groupingBy(data -> {
            String date = MapUtil.getStr(data, "date", "");
            Integer alarmType = MapUtil.getInt(data, "alarmType", -1);
            return date + BaseConstant.SEPARATOR_1 + alarmType;
        })).forEach((key, maps) -> {
            Map<String, Object> map = new HashMap<>(3);
            String[] keys = key.split(BaseConstant.SEPARATOR_1);
            map.put("date", keys[0]);
            map.put("alarmType", keys[1]);
            map.put("faultCount", getTaskCount(maps));
            dataMap.add(map);
        });
        return dataMap;
    }

    private Integer getTaskCount(List<Map<String, Object>> maps) {
        if (CollectionUtils.isEmpty(maps)) {
            return 0;
        }
        Set<String> taskIds = Sets.newHashSet();
        for (Map<String, Object> data : maps) {
            String taskId = MapUtil.getStr(data, "taskId", "");
            if (StringUtils.isNotBlank(taskId)) {
                taskIds.addAll(Sets.newHashSet(StringUtils.split(taskId, ",")));
            }
        }
        return taskIds.size();
    }

    private List<Map<String, Object>> queryLinkWarnTaskAll(HomeQuery query) {
        List<Map<String, Object>> result = Lists.newLinkedList();
        List<Integer> taskIds = query.getTaskIds();
        if (CollectionUtils.isEmpty(taskIds) || taskIds.size() <= BaseConstant.FIGURE_1000) {
            // 根据 date 、alarm_type 进行分组 。
            List<Map<String, Object>> list = homeDao.getLinkWarnTaskCountAllByEngineAlarmDerive(query);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list);
            }
            list = homeDao.getLinkWarnTaskCountAllByEngineAlarmDeriveHistory(query);
            if (!CollectionUtils.isEmpty(list)) {
                result.addAll(list);
            }
        } else {
            // 防止 task 太多，内存溢出
            HomeQuery homeQuery = new HomeQuery();
            BeanUtils.copyProperties(query, homeQuery);
            homeQuery.setTaskIds(null);
            // 根据 date 、alarm_type 进行分组 。
            List<Map<String, Object>> list = homeDao.getLinkWarnTaskCountAllByEngineAlarmDerive(query);
            if (!CollectionUtils.isEmpty(list)) {
                list.forEach(data -> {
                    handleNewTaskId(taskIds, data);
                });
                result.addAll(list);
            }
            list = homeDao.getLinkWarnTaskCountAllByEngineAlarmDeriveHistory(query);
            if (!CollectionUtils.isEmpty(list)) {
                list.forEach(data -> {
                    handleNewTaskId(taskIds, data);
                });
                result.addAll(list);
            }
        }

        return result;
    }

    private void handleNewTaskId(List<Integer> taskIds, Map<String, Object> data) {
        String taskIdStr = MapUtil.getStr(data, "taskId", "");
        if (StringUtils.isBlank(taskIdStr)) {
            return;
        }
        // 取交集
        List<Integer> taskTemp = Lists.newArrayList(taskIds);
        List<Integer> existsTaskId = ListUtils.StringToList(taskIdStr);
        taskTemp.retainAll(existsTaskId);
        // 重新设置taskId
        data.put("taskId", StringUtils.join(taskTemp, ","));
    }

    public List<EngineAlarmExtPO> findRouteIdAndTaskIdByAlarmIds(List<Integer> alarmIds) {
        List<EngineAlarmExtPO> result = Lists.newLinkedList();
        // 根据 date 、alarm_type 进行分组 。
        List<EngineAlarmExtPO> list = homeDao.findRouteIdAndTaskIdByEngineAlarmDeriveAlarmIds(alarmIds);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = homeDao.findRouteIdAndTaskIdByEngineAlarmDeriveAlarmHistoryIds(alarmIds);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }

        //  alarm_id 分组，在进行处理
        List<EngineAlarmExtPO> data = new ArrayList<>(255);
        result.stream().collect(Collectors.groupingBy(EngineAlarmExtPO::getAlarmId)).forEach((key, maps) -> {
            List<String> linkIds = new ArrayList<>();
            List<String> bizDataId = new ArrayList<>();
            List<String> eventIds = new ArrayList<>();
            for (EngineAlarmExtPO map : maps) {
                linkIds.add(map.getRouteId());
                bizDataId.add(map.getBizDataId());
                eventIds.add(map.getAlarmTypeStr());
            }
            EngineAlarmExtPO extPO = new EngineAlarmExtPO();
            extPO.setId(key);
            extPO.setLinkIds(StringUtils.join(linkIds, ","));
            extPO.setBizDataId(StringUtils.join(bizDataId, ","));
            extPO.setEventIds(StringUtils.join(eventIds, ","));
            data.add(extPO);
        });
        return data;
    }


    public List<EngineAlarmExtPO> findEngineAlarmExtPOByQuery(FrameComponentQuery frameComponentQuery) {
        List<EngineAlarmExtPO> result = Lists.newLinkedList();
        // 根据 date 、alarm_type 进行分组 。
        List<EngineAlarmExtPO> list = homeDao.findEngineAlarmExtByQuery(frameComponentQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = homeDao.findEngineAlarmHistoryExtByQuery(frameComponentQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        Collections.sort(result, (o1, o2) -> {
            Integer id1 = o1.getId();
            Integer id2 = o1.getId();
            return id1.compareTo(id2);
        });
        return result;
    }

    public List<AlarmStatisticsNumOptimize> findAlarmStatisticsNumOptimizePage(TaskFaultIndicatorsQuery query) {
        List<AlarmStatisticsNumOptimize> result = Lists.newLinkedList();
        // 根据 date 、alarm_type 进行分组 。
        List<AlarmStatisticsNumOptimize> list = homeDao.findEngineAlarmStatisticsNumOptimizePage(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = homeDao.findEngineAlarmHistoryStatisticsNumOptimizePage(query);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }

        return result;
    }

    public List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimize(HomeQuery homeQuery) {
        List<Integer> taskIds = homeQuery.getTaskIds();
        if (CollectionUtils.isEmpty(taskIds) || taskIds.size() <= BaseConstant.FIGURE_1000) {
            return homeDao.getAlarmStatisticsNumOptimize(homeQuery);
        }
        // 反之太多的ID，内存溢出
        HomeQuery query = new HomeQuery();
        BeanUtils.copyProperties(homeQuery, query);
        query.setTaskIds(null);
        List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimize = homeDao.getAlarmStatisticsNumOptimize(query);
        if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimize)) {
            return alarmStatisticsNumOptimize.stream().filter(statisticsNumOptimize -> {
                return taskIds.contains(statisticsNumOptimize.getId());
            }).collect(Collectors.toList());
        }
        return Collections.EMPTY_LIST;
    }
}
