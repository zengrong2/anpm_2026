package com.wdkj.plugs.dashboard.repository.handle;

import com.google.common.collect.Lists;
import com.wdkj.plugs.dashboard.dao.DashboardEngineAlarmMapper;
import com.wdkj.plugs.model.bo.dashboard.DashboardEngineAlarmQuery;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import com.wdkj.plugs.model.po.alarm.EngineAlarmPO;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/9/4
 * 描述：拆开查询实现类
 */
@Component
public class IDashboardEngineAlarmHandle {

    @Resource
    private DashboardEngineAlarmMapper dashboardEngineAlarmMapper;

    public List<EngineAlarmExtPO> selectExtByAlarmId(List<Integer> alarmIdList) {
        List<EngineAlarmExtPO> result = Lists.newLinkedList();
        List<EngineAlarmExtPO> list = dashboardEngineAlarmMapper.selectEngineAlarmDeriveByAlarmId(alarmIdList);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmDeriveHistoryByAlarmId(alarmIdList);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        return result;
    }

    public List<Integer> selectEngineAlarmIdByTaskId(List<Integer> taskIds, Integer dataSource, List<Integer> alarmTypes) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmByTaskId(taskIds, dataSource, alarmTypes);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryByTaskId(taskIds, dataSource, alarmTypes);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }

    public List<Integer> selectEngineAlarmIdBySpecialDataTask(List<Integer> groupIds,List<Integer> maintainLevels, Integer dataSource, List<Integer> alarmTypes,Integer showRecentlyAlarmNum,Long startTimeTemp ,Long endTimeTemp) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmBySpecialDataTask(groupIds,maintainLevels,dataSource, alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryBySpecialDataTask(groupIds,maintainLevels,dataSource, alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }

    public List<Integer> selectEngineAlarmIdBySnmpRepeatTask(List<Integer> groupIds,List<Integer> maintainLevels, Integer dataSource, List<Integer> alarmTypes,Integer showRecentlyAlarmNum,Long startTimeTemp ,Long endTimeTemp) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmBySnmpRepeatTask(groupIds,maintainLevels,dataSource, alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryBySnmpRepeatTask(groupIds,maintainLevels,dataSource, alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }


    public List<Integer> selectEngineAlarmIdByDialTask(List<Integer> groupIds,List<Integer> maintainLevels, Integer dataSource, List<Integer> alarmTypes,Integer lastShowRecentlyAlarmNum,Long startTimeTemp ,Long endTimeTemp) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmByDialTask(groupIds,maintainLevels, dataSource, alarmTypes,lastShowRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryByDialTask(groupIds,maintainLevels, dataSource, alarmTypes,lastShowRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }

    public List<Integer> selectEngineAlarmIdByPostChange(List<Integer> devIds, List<Integer> alarmTypes) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmByPostId(devIds, alarmTypes);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryByPostId(devIds, alarmTypes);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }

    public List<Integer> selectEngineAlarmIdByPostDeviceChange(List<Integer> groupIds,List<Integer> maintainLevels, List<Integer> alarmTypes,Integer showRecentlyAlarmNum,Long startTimeTemp ,Long endTimeTemp) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmByPostDevice(groupIds,maintainLevels,alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryByPostDevice(groupIds,maintainLevels,alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }

    public List<Integer> selectEngineAlarmIdByPostTaskChange(List<Integer> groupIds,List<Integer> maintainLevels, List<Integer> alarmTypes,Integer showRecentlyAlarmNum,Long startTimeTemp ,Long endTimeTemp) {
        List<Integer> alarmIds = Lists.newLinkedList();
        List<Integer> list = dashboardEngineAlarmMapper.selectEngineAlarmByPostTask(groupIds,maintainLevels, alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmHistoryByPostTask(groupIds,maintainLevels,alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
        if (!CollectionUtils.isEmpty(list)) {
            alarmIds.addAll(list);
        }
        return alarmIds;
    }

    public List<Integer> selectEngineAlarmIdByPostId(List<Integer> postIds, List<Integer> alarmTypes) {
        return selectEngineAlarmIdByPostChange(postIds, alarmTypes);
    }

    public List<Integer> selectEngineAlarmIdByPostTask(List<Integer> groupIds,List<Integer> maintainLevels, List<Integer> alarmTypes,Integer showRecentlyAlarmNum,Long startTimeTemp ,Long endTimeTemp) {
        return selectEngineAlarmIdByPostTaskChange(groupIds,maintainLevels, alarmTypes,showRecentlyAlarmNum,startTimeTemp,endTimeTemp);
    }

    public List<EngineAlarmPO> selectAllBySelective(DashboardEngineAlarmQuery alarmQuery) {
        List<EngineAlarmPO> result = Lists.newLinkedList();
        List<EngineAlarmPO> list = dashboardEngineAlarmMapper.selectEngineAlarmDeriveAllBySelective(alarmQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        list = dashboardEngineAlarmMapper.selectEngineAlarmDeriveHistoryAllBySelective(alarmQuery);
        if (!CollectionUtils.isEmpty(list)) {
            result.addAll(list);
        }
        return result;

    }
}
