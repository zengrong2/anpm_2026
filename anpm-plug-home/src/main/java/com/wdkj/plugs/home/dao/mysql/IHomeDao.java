package com.wdkj.plugs.home.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.FrameComponentQuery;
import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.bo.TaskFaultIndicatorsQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import com.wdkj.plugs.model.po.device.DeviceGroupPO;
import com.wdkj.plugs.model.vo.DashboardComponentTaskGroupVo;
import com.wdkj.plugs.model.vo.VNodeDegraInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2020/6/23.
 */
@Mapper
@Repository
public interface IHomeDao {

    /**
     * 查询链路告警数
     *
     * @param param
     * @Return java.util.List<java.util.Map < java.lang.String, java.lang.Object>>
     * @date 2020/2/10
     */
    @Deprecated
    List<Map<String, Object>> getLinkWarnCount(HomeQuery param) throws Exception;

    @Deprecated
    List<Map<String, Object>> getLinkWarnCountAll(HomeQuery param);

    List<Map<String, Object>> getLinkWarnCountAllByEngineAlarmDerive(HomeQuery param);

    List<Map<String, Object>> getLinkWarnCountAllByEngineAlarmDeriveHistory(HomeQuery param);

    @Deprecated
    List<Map<String, Object>> getLinkWarnTaskCountAll(HomeQuery param);

    List<Map<String, Object>> getLinkWarnTaskCountAllByEngineAlarmDerive(HomeQuery param);
    List<Map<String, Object>> getLinkWarnTaskCountAllByEngineAlarmDeriveHistory(HomeQuery param);



    @Deprecated
    List<FaultStatistics> getLinkWarnCountOp(HomeQuery param) throws Exception;

    List<VNodeDegraInfo> getNodesBrokenInfo(HomeQuery homeQuery);

    //节点告警劣化
    List<VNodeDegraInfo> getNodesDegradationInfo(HomeQuery homeQuery);

    //获取节点ip对应机构id
    List<Map<String, String>> getNodeIpClientId();

    String getPauseLinkId();

    List<Integer> getTaskNumberAll(@Param("homeQuery") HomeQuery homeQuery);

    List<Integer> getTaskNumber(@Param("homeQuery") HomeQuery homeQuery);

    Integer getUnStatusTaskNum(@Param("homeQuery") HomeQuery homeQuery);

    @Deprecated
    Integer getAlarmStatisticsNum(@Param("homeQuery") HomeQuery homeQuery);

    /**
     * 获取链路数
     *
     * @param param
     * @Return java.util.Map<java.lang.String, java.lang.Long>
     * @date 2020/2/8
     */
    @Deprecated
    Map<String, Long> getLinkNum(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getLinkBrokenCount(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getLinkDegrCount(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getLinkNormalCount(HomeQuery param) throws Exception;

    //查询专线id
    @Deprecated
    String getSpecialLinkId(@Param("orgIds") List<Integer> orgIds) throws Exception;

    @Deprecated
    Integer getBrokenOrDegradTaskNum(@Param("homeQuery") HomeQuery homeQuery, @Param("alarmBizIds") List<String> alarmBizIds);

    @Deprecated
    List<String> getAlarmBizIds(@Param("homeQuery") HomeQuery homeQuery, @Param("faultType") Integer faultType);

    @Deprecated
    Integer getErrorTaskNum(@Param("homeQuery") HomeQuery homeQuery, @Param("alarmBizIds") List<String> alarmBizIds);

    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimize(@Param("homeQuery") HomeQuery homeQuery);

    @Deprecated
    List<TaskStatisticsNumOptimize> getTaskStatisticsNumOptimize(@Param("homeQuery") HomeQuery homeQuery);

    List<TaskStatisticsNumOptimize> getTaskStatisticsNumOptimizeByGroupId(@Param("homeQuery") HomeQuery homeQuery);

    DashboardComponent getDashboardComponentById(@Param("componentId") Integer componentId);

    List<Integer> getSpecialDataByGroupId(@Param("groupIds")  List<Integer> groupIds);

    List<Integer> getDialConfigDataByGroupId(@Param("groupIds")  List<Integer> groupIds);

    List<Integer> getSnmpDataByDeviceId(@Param("devIds") List<Integer> devIds);

    List<DeviceGroupPO> getDevIdsByGroupId();


    List<DashboardComponentTaskGroupVo> findDashboardComponentTaskGroupByComponentId(@Param("componentId")Integer componentId);

    List<Group> findGroupByGroupIds(@Param("groupIds")List<Integer> groupIds);

    List<EngineRoute> findEngineRouteByTaskIds(@Param("taskIds")List<Integer> taskIds);

    Integer getNetworkNodeNumByRouteIds(@Param("routeIds")List<Integer> routeIds);

    List<Integer> findNetworkNodeNumByRouteIds(@Param("routeIds")List<Integer> routeIds);

    List<EngineRoute> findEngineRouteBySpecialsIds(@Param("specialsIds")List<Integer> specialsIds);

    List<EngineRoute> findEngineRouteBySnmpIds(@Param("snmpIds")List<Integer> snmpIds);

    void addDashboardFrameComponent(DashboardFrameComponent dashboardFrameComponent);

    void updateDashboardFrameComponent(DashboardFrameComponent dashboardFrameComponent);

    DashboardFrameComponent getDashboardFrameComponentByType(@Param("type")Integer type);

    @Deprecated
    List<EngineAlarmExtPO> findEngineAlarmExtPOByQuery(@Param("record")FrameComponentQuery record);

    List<EngineAlarmExtPO> findEngineAlarmExtByQuery(@Param("record")FrameComponentQuery record);

    List<EngineAlarmExtPO> findEngineAlarmHistoryExtByQuery(@Param("record")FrameComponentQuery record);




    List<PathTopoData> selectDialTaskIdByGroupId(@Param("groupIds")List<Integer> groupIds, @Param("maintainLevels")List<Integer> maintainLevels,@Param("orgIds")List<Integer> orgIds);

    List<Integer> selectSnmpTaskIdIdByGroupId(@Param("groupIds")List<Integer> groupIds);

    List<Integer> selectSpecDataTaskIdByGroupId(@Param("groupIds")List<Integer> groupIds);

    List<PathTopoData> findTaskFaultIndicators(@Param("query")TaskFaultIndicatorsQuery query);

    @Deprecated
    List<AlarmStatisticsNumOptimize> findAlarmStatisticsNumOptimizePage(@Param("homeQuery") TaskFaultIndicatorsQuery homeQuery);

    List<AlarmStatisticsNumOptimize> findEngineAlarmStatisticsNumOptimizePage(@Param("homeQuery") TaskFaultIndicatorsQuery homeQuery);
    List<AlarmStatisticsNumOptimize> findEngineAlarmHistoryStatisticsNumOptimizePage(@Param("homeQuery") TaskFaultIndicatorsQuery homeQuery);

    List<DashboardComponentTaskGroupVo> findDashboardComponentTaskGroupByComponentTaskGroupsIds(@Param("componentTaskGroupsIds")List<String> componentTaskGroupsIds);

    @Deprecated
    List<EngineAlarmExtPO> findRouteIdAndTaskIdByAlarmIds(@Param("alarmIds")List<Integer> alarmIds);

    List<EngineAlarmExtPO> findRouteIdAndTaskIdByEngineAlarmDeriveAlarmIds(@Param("alarmIds")List<Integer> alarmIds);
    List<EngineAlarmExtPO> findRouteIdAndTaskIdByEngineAlarmDeriveAlarmHistoryIds(@Param("alarmIds")List<Integer> alarmIds);
}
