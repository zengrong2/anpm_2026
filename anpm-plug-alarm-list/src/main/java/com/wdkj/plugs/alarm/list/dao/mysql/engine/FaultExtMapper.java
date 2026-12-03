package com.wdkj.plugs.alarm.list.dao.mysql.engine;

import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Set;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/3
 * 描述：
 */
@Mapper
public interface FaultExtMapper {

    List<ProbeTaskAlarmPo> findProbeTaskNumByBizDataId(@Param("bizDataId") List<Integer> bizDataId);

    List<Integer> findProbeTaskByTaskNum(@Param("taskNum") String taskNum);

    List<Integer> findSnmpTaskByTaskNum(@Param("taskNum") String taskNum);

    List<EngineAlarmExtPO> selectExtByAlarmId(@Param("alarmIds") List<Integer> alarmIds);

    @Deprecated
    List<EngineAlarmExtPO> selectExtErrorIpsByAlarmId(@Param("alarmIds") List<Integer> alarmIds);

    List<EngineAlarmExtPO> selectEngineAlarmDeriveHistoryExtErrorIpsByAlarmId(@Param("alarmIds") List<Integer> alarmIds);
    List<EngineAlarmExtPO> selectEngineAlarmDeriveExtErrorIpsByAlarmId(@Param("alarmIds") List<Integer> alarmIds);


    List<EngineAlarmExtPO> selectUrgentAlarmExtByAlarmId(@Param("alarmIds") List<Integer> alarmIds);

    @Deprecated
    List<Integer> findEventIdByAlarmId(@Param("alarmId") Integer alarmId, @Param("bizDataIds") List<Integer> bizDataIds, @Param("recoveryed") Integer recoveryed);

    List<Integer> findEventIdByEngineAlarmDeriveAlarmId(@Param("alarmId") Integer alarmId, @Param("bizDataIds") List<Integer> bizDataIds, @Param("recoveryed") Integer recoveryed);
    List<Integer> findEventIdByEngineAlarmDeriveHistoryAlarmId(@Param("alarmId") Integer alarmId, @Param("bizDataIds") List<Integer> bizDataIds, @Param("recoveryed") Integer recoveryed);

    void updateEngineAlarmClearFlagById(@Param("ids") List<Integer> ids, @Param("type") Integer type);

    void updateEngineAlarmDeriveClearFlagById(@Param("ids") List<Integer> ids, @Param("type") Integer type);

    void updateEngineRouteAlarmClearFlagById(@Param("ids") List<Integer> ids, @Param("type") Integer type);

    List<EngineAlarmSpecialDataPO> getSpecialDataList(@Param("taskIds") List<Integer> taskIds);
    List<EngineAlarmSpecialDataPO> getSpecialMatchFlowDataList();

    List<EngineAlarmSnmpDevPortDataPO> getSnmpDevPortDataList();

    List<EngineAlarmDeviceDataPO> getDeviceDataList();

    List<EngineAlarmSnmpDevPortRelDataPO> getSnmpDevPortRelDataList();

    List<ProbeTaskAlarmPo> findTaskDialIntervalByTaskIds(@Param("taskIds") List<Integer> taskIds);

    List<ProbeTaskAlarmPo> queryTaskNumCode(@Param("taskIds") List<Integer> taskIds);

    List<ProbeSysDialTaskDestIpNamePo> querySysDialTaskDestIpNameByTaskId(@Param("taskIds") Set<Integer> taskIds);

    ProbeSysDialTaskDestIpNamePo getSysDialConfigTaskByTaskId(@Param("taskId") Integer taskId);

    @Deprecated
    List<EngineAlarmProPo> getAlarmPro(@Param("userId") Integer userId,
                                       @Param("orgIds") List<Integer> orgIds,
                                       @Param("id") Integer id,
                                       @Param("brominId") Integer brominId,
                                       @Param("degminId") Integer degminId,
                                       @Param("startTime") Long startTime,
                                       @Param("endTime") Long endTime,
                                       @Param("faults") List<Integer> faults,
                                       @Param("dataSources") List<Integer> dataSources);

    List<EngineAlarmProPo> getEngineAlarmDerivePro(@Param("userId") Integer userId,
                                       @Param("orgIds") List<Integer> orgIds,
                                       @Param("id") Integer id,
                                       @Param("brominId") Integer brominId,
                                       @Param("degminId") Integer degminId,
                                       @Param("startTime") Long startTime,
                                       @Param("endTime") Long endTime,
                                       @Param("faults") List<Integer> faults);

    List<EngineAlarmProPo> getEngineAlarmDeriveHistoryPro(@Param("userId") Integer userId,
                                       @Param("orgIds") List<Integer> orgIds,
                                       @Param("id") Integer id,
                                       @Param("brominId") Integer brominId,
                                       @Param("degminId") Integer degminId,
                                       @Param("startTime") Long startTime,
                                       @Param("endTime") Long endTime,
                                       @Param("faults") List<Integer> faults);


    /* 拓扑图 二层节点的查询 */
    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(@Param("routeIds") List<Integer> routeIds);

    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(@Param("routeId") Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(@Param("linkIdAll") List<Integer> linkIdAll);


    List<EngineRoutePO> getSpecialDataRouteList(@Param("taskIdAll") List<Integer> taskIdAll);

    List<ProbeSysDialTaskConfigTypePo> querySysDialTaskConfigTypeByTaskId(@Param("taskIds") List<Integer> taskIds);
}
