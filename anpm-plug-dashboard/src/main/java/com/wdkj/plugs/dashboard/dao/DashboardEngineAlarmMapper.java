package com.wdkj.plugs.dashboard.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.dashboard.DashboardEngineAlarmQuery;
import com.wdkj.plugs.model.po.DashboardComponentRealAlarmConfig;
import com.wdkj.plugs.model.po.MonitorTaskAlarmPO;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.SnmpTaskGroupPo;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-03-03
 */
@Mapper
public interface DashboardEngineAlarmMapper {

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    PageList<EngineAlarmPO> selectAllBySelective(@Param("record") DashboardEngineAlarmQuery queryCondition);

    List<EngineAlarmPO> selectEngineAlarmDeriveAllBySelective(@Param("record") DashboardEngineAlarmQuery queryCondition);
    List<EngineAlarmPO> selectEngineAlarmDeriveHistoryAllBySelective(@Param("record") DashboardEngineAlarmQuery queryCondition);

    @Deprecated
    List<EngineAlarmExtPO> selectExtByAlarmId(@Param("alarmIds") List<Integer> alarmIds);

    List<EngineAlarmExtPO> selectEngineAlarmDeriveByAlarmId(@Param("alarmIds") List<Integer> alarmIds);
    List<EngineAlarmExtPO> selectEngineAlarmDeriveHistoryByAlarmId( @Param("alarmIds") List<Integer> alarmIds);

    @Deprecated
    List<EngineRouteChangePO> selectRouteChangeExtByAlarmId(@Param("alarmIds") List<Integer> alarmIds);

    PageList<MonitorObjVo> selectTaskData(@Param("taskIds") List<Integer> taskIds, @Param("taskType") Integer objType, PageBounds pageBounds);

    List<MonitorTaskAlarmPO> selectTaskAlarmData(@Param("taskIds") List<Integer> taskIds, @Param("taskType") Integer objType);

    List<EngineAlarmSnmpDevPortDataPO> getSnmpDevPortDataList();

    List<EngineAlarmSpecialDataPO> getSpecialDataList(@Param("taskIds") List<Integer> taskIds);

    List<SnmpRepeat> getSnmpReatList(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

    List<EngineRoutePO> getSpecialDataRouteList(@Param("taskIdAll") List<Integer> taskIdAll);


    List<Integer> selectDialTaskIdByGroupId(@Param("groupIds") List<Integer> groupIds, @Param("maintainLevels") List<Integer> maintainLevels);

    List<SnmpTaskGroupPo> selectSnmpTaskIdByGroupId(@Param("groupIds") List<Integer> groupIds, @Param("maintainLevels") List<Integer> maintainLevels);

    List<Integer> selectSpecDataTaskIdByGroupId(@Param("groupIds") List<Integer> groupIds);

    @Deprecated
    List<Integer> selectEngineAlarmIdByTaskId(@Param("taskIds") List<Integer> taskIds, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes);

    List<Integer> selectEngineAlarmByTaskId(@Param("taskIds") List<Integer> taskIds, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes);

    List<Integer> selectEngineAlarmByDialTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmBySnmpRepeatTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmBySpecialDataTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);


    List<Integer> selectEngineAlarmHistoryByTaskId(@Param("taskIds") List<Integer> taskIds, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes);

    List<Integer> selectEngineAlarmHistoryByDialTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmHistoryBySnmpRepeatTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmHistoryBySpecialDataTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("dataSource") Integer dataSource, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    @Deprecated
    List<Integer> selectEngineAlarmIdByPostChange(@Param("taskIds") List<Integer> taskIds, @Param("alarmTypes") List<Integer> alarmTypes);

    List<Integer> selectEngineAlarmByPostId(@Param("taskIds") List<Integer> taskIds, @Param("alarmTypes") List<Integer> alarmTypes);

    List<Integer> selectEngineAlarmByPostDevice(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmByPostTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmHistoryByPostId(@Param("taskIds") List<Integer> taskIds, @Param("alarmTypes") List<Integer> alarmTypes);

    List<Integer> selectEngineAlarmHistoryByPostDevice(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    List<Integer> selectEngineAlarmHistoryByPostTask(@Param("groupIds") List<Integer> groupIds,@Param("maintainLevels") List<Integer> maintainLevels, @Param("alarmTypes") List<Integer> alarmTypes,@Param("showRecentlyAlarmNum")Integer showRecentlyAlarmNum,@Param("startTimeTemp")Long startTimeTemp ,@Param("endTimeTemp")Long endTimeTemp);

    @Deprecated
    List<Integer> selectEngineAlarmIdByPostId(@Param("taskIds") List<Integer> taskIds, @Param("alarmTypes") List<Integer> alarmTypes);

    List<DashboardComponentRealAlarmConfig> findComponentRealAlarmConfigByComponentId(@Param("componentId") Integer componentId);

    List<Integer> selectDevicePostIdByGroupId(@Param("groupIds") List<Integer> groupIds, @Param("maintainLevels") List<Integer> maintainLevels);

    List<Integer> selectDeviceDeviceIdByGroupId(@Param("groupIds") List<Integer> groupIds, @Param("maintainLevels") List<Integer> maintainLevels);

    String getDashboardRealAlarmQueryTimeByKey(@Param("key")String key);
}
