package com.wdkj.plugs.alarm.list.repository;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmDeriveQuery;
import com.wdkj.plugs.model.po.TencentReport;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;

import java.util.List;
import java.util.Set;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/3
 * 描述：
 */
public interface EngineAlarmRepository {

    /***
     * 告警主表
     */
    String ALARM_TABLE = "engine_alarm";
    /***
     * 告警从表
     */
    String ALARM_DERIVE_TABLE = "engine_alarm_derive";

    /**
     * 查询网络告警的列表结果集
     *
     * @param query 查询对象
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmVo> page(FaultBigVersionQuery query);

    /**
     * 查询紧急告警的列表结果集
     *
     * @param query 查询对象
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmVo> urgentPage(FaultBigVersionQuery query);

    /**
     * 查询路由告警的列表结果集
     *
     * @param query 查询对象
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmVo> routeChangePage(FaultBigVersionQuery query);

    /**
     * 查询流量拥塞告警的列表结果集
     *
     * @param query 查询对象
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmVo> trafficCongestionPage(FaultBigVersionQuery query);

    PageList<EngineAlarmVo> clearPage(FaultBigVersionQuery query);

    /**
     * 查询系统告警列表
     *
     * @param query 查询对象
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmVo> systemAlarmPage(FaultBigVersionQuery query);

    List<Integer> findEventIdByAlarmId(Integer alarmId, List<Integer> bizDataIds, Integer recoveryed);

    TencentReport selectTencentReportById(Integer reportId);

    List<TencentReport> queryTencentReportByIds(List<Integer> reportIds);


    void updateEngineAlarmClearFlagById(List<Integer> ids, Integer type);

    void updateEngineRouteAlarmClearFlagById(List<Integer> ids, Integer type);

    void updateAlarmDeriveData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition);

    void updateAlarmDeriveHisData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition);

    List<EngineAlarmProPo> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults , List<Integer> dataSources);

    List<ProbeTaskAlarmPo> queryTaskNumCode(List<Integer> taskIds);

    List<ProbeSysDialTaskDestIpNamePo> querySysDialTaskDestIpNameByTaskId(Set<Integer> taskIds);

    ProbeSysDialTaskDestIpNamePo getSysDialConfigTaskByTaskId(Integer taskId);

    EngineAlarmPO selectDataById(Integer alarmId);

    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(List<Integer> routeIdAll);

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(List<Integer> routeIds);

    List<TencentReport> selectEngineAlarmDeriveByAlarmId(List<Integer> reportIds, List<Integer> taskIds);

    List<ProbeSysDialTaskConfigTypePo> querySysDialTaskConfigTypeByTaskId(List<Integer> taskIds);
}
