package com.wdkj.plugs.alarm.list.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmDeriveQuery;
import com.wdkj.plugs.model.po.TencentReport;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/22
 * 描述：
 */
public interface EngineAlarmServer {

    PageList<EngineAlarmVo> page(User user, FaultBigVersionQuery query);

    List<Integer> queryEventIdsByAlarmId(Integer alamrId, List<Integer> bizDataIds, Integer recoveryed);

    TencentReport selectTencentReportById(Integer reportId);

    List<TencentReport> queryTencentReportByIds(List<Integer> reportIds);

    void shieldRecoverById(List<Integer> ids, Integer type);

    void shieldRecoverRouteById(List<Integer> ids, Integer type);

    void updateAlarmDeriveData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition);

    void updateAlarmDeriveHisData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition);

    List<Map<String, Object>> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults ,List<Integer>  dataSources);

    List<ProbeTaskAlarmPo> queryTaskNumCode(List<Integer> taskIds);

    List<ProbeSysDialTaskDestIpNamePo> querySysDialTaskDestIpNameByTaskId(Set<Integer> destIpAll);

    ProbeSysDialTaskDestIpNamePo getSysDialConfigTaskByTaskId(Integer taskId);

    EngineAlarmPO selectDataById(Integer alarmId);

    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(List<Integer> routeIdAll);

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(List<Integer> routeIds);

    List<TencentReport> selectEngineAlarmDeriveByAlarmId(List<Integer> reportIds,List<Integer> taskIds);

    List<ProbeSysDialTaskConfigTypePo> querySysDialTaskConfigTypeByTaskId(List<Integer> taskIds);
}
