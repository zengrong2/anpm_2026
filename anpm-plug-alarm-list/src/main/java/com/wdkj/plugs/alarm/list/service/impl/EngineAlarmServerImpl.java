package com.wdkj.plugs.alarm.list.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.alarm.list.repository.EngineAlarmRepository;
import com.wdkj.plugs.alarm.list.repository.handle.EngineAlarmServiceHandle;
import com.wdkj.plugs.alarm.list.service.EngineAlarmServer;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmDeriveQuery;
import com.wdkj.plugs.model.po.TencentReport;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import java.util.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/22
 * 描述：
 */
@Service
public class EngineAlarmServerImpl implements EngineAlarmServer {

    protected static final Logger logger = LoggerFactory.getLogger(EngineAlarmServerImpl.class);

    @Resource
    private EngineAlarmRepository engineAlarmRepository;

    private final Map<FaultTypeEnum, QueryAlarmHandle> handleMap = new HashMap<>(10);

    @PostConstruct
    public void init() {
        handleMap.put(FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION, (query) -> engineAlarmRepository.page(query));
        handleMap.put(FaultTypeEnum.BREAK_OFF, handleMap.get(FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION));
        handleMap.put(FaultTypeEnum.DELAY_DEGRADATION, handleMap.get(FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION));
        handleMap.put(FaultTypeEnum.LOSS_DEGRADATION, handleMap.get(FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION));
        handleMap.put(FaultTypeEnum.DELAY_LOSS_DEGRADATION, handleMap.get(FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION));

        handleMap.put(FaultTypeEnum.ROUTE_WAVE, (query) -> engineAlarmRepository.routeChangePage(query));
        handleMap.put(FaultTypeEnum.URGENT_ALARM, (query) -> engineAlarmRepository.urgentPage(query));
        handleMap.put(FaultTypeEnum.SPECIAL_PORT_JAM, (query) -> engineAlarmRepository.trafficCongestionPage(query));
        handleMap.put(FaultTypeEnum.SPECIAL_JAM, handleMap.get(FaultTypeEnum.SPECIAL_PORT_JAM));
        handleMap.put(FaultTypeEnum.PORT_JAM, handleMap.get(FaultTypeEnum.SPECIAL_PORT_JAM));
        // 采集器离线
        handleMap.put(FaultTypeEnum.SYSTEM_ALARM, (query) -> engineAlarmRepository.systemAlarmPage(query));
        handleMap.put(FaultTypeEnum.COLLECTOR_OFFLINE, handleMap.get(FaultTypeEnum.SYSTEM_ALARM));
        handleMap.put(FaultTypeEnum.CLEAN_UP_TYPE, (query) -> engineAlarmRepository.clearPage(query));
        //非法设备告警
        handleMap.put(FaultTypeEnum.ILLEGAL_DEVICE_ACCESS, handleMap.get(FaultTypeEnum.SYSTEM_ALARM));
        // 端口状态监控
        handleMap.put(FaultTypeEnum.DEVICE_PORT_STATUS_ALARM, handleMap.get(FaultTypeEnum.SYSTEM_ALARM));
    }

    interface QueryAlarmHandle {
        PageList<EngineAlarmVo> handle(FaultBigVersionQuery query);
    }

    @Override
    public PageList<EngineAlarmVo> page(User user, FaultBigVersionQuery query) {
        logger.info("EngineAlarmServerImpl 请求参数为：{}", JsonUtils.obj2json(query));
        if (Objects.isNull(query.getFaultType())) {
            query.setFaultType(FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION.code());
        }
        FaultTypeEnum typeEnum = FaultTypeEnum.valueOf(query.getFaultType());
        return handleMap.get(typeEnum).handle(query);
    }

    @Override
    public List<Integer> queryEventIdsByAlarmId(Integer alarmId, List<Integer> bizDataIds, Integer recoveryed) {
        logger.info("EngineAlarmServerImpl 根据故障id查询事件列表请求参数：alarmId {} ", alarmId);
        return engineAlarmRepository.findEventIdByAlarmId(alarmId, bizDataIds, recoveryed);
    }

    @Override
    public TencentReport selectTencentReportById(Integer reportId) {
        return engineAlarmRepository.selectTencentReportById(reportId);
    }

    @Override
    public List<TencentReport> queryTencentReportByIds(List<Integer> reportIds) {
        return engineAlarmRepository.queryTencentReportByIds(reportIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void shieldRecoverById(List<Integer> ids, Integer type) {
        logger.info("EngineAlarmServerImpl 清除操作请求参数为：ids {} ， type : {} ", ids, type);
        engineAlarmRepository.updateEngineAlarmClearFlagById(ids, type);
    }

    @Override
    public void shieldRecoverRouteById(List<Integer> ids, Integer type) {
        logger.info("EngineAlarmServerImpl 路由波动清除操作请求参数为：ids {} ， type : {} ", ids, type);
        engineAlarmRepository.updateEngineRouteAlarmClearFlagById(ids, type);
    }

    @Override
    public void updateAlarmDeriveData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition) {
        engineAlarmRepository.updateAlarmDeriveData(alarmDerivePO, queryCondition);
    }

    @Override
    public void updateAlarmDeriveHisData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition) {
        engineAlarmRepository.updateAlarmDeriveHisData(alarmDerivePO, queryCondition);
    }

    @Override
    public List<Map<String, Object>> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults , List<Integer> dataSources) {
        List<EngineAlarmProPo> alarmProAll = engineAlarmRepository.getAlarmPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults , dataSources);
        if (CollectionUtils.isEmpty(alarmProAll)) {
            return Collections.EMPTY_LIST;
        }
        List<Map<String, Object>> maps = new LinkedList<>();
        for (EngineAlarmProPo engineAlarmProPo : alarmProAll) {
            maps.add(BeanUtil.beanToMap(engineAlarmProPo));
        }
        return maps;
    }

    @Override
    public List<ProbeTaskAlarmPo> queryTaskNumCode(List<Integer> taskIds) {
        return engineAlarmRepository.queryTaskNumCode(taskIds);
    }

    @Override
    public List<ProbeSysDialTaskDestIpNamePo> querySysDialTaskDestIpNameByTaskId(Set<Integer> destIpAll) {
        return engineAlarmRepository.querySysDialTaskDestIpNameByTaskId(destIpAll);
    }

    @Override
    public ProbeSysDialTaskDestIpNamePo getSysDialConfigTaskByTaskId(Integer taskId) {
        return engineAlarmRepository.getSysDialConfigTaskByTaskId(taskId);
    }

    @Override
    public EngineAlarmPO selectDataById(Integer alarmId) {
        return engineAlarmRepository.selectDataById(alarmId);
    }

    @Override
    public List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(Integer routeId) {
        return engineAlarmRepository.queryEngineLinkRouteDataByLinkId(routeId);
    }

    @Override
    public List<EngineLinkPo> queryEngineLinkDataByLinkId(List<Integer> routeIdAll) {
        return engineAlarmRepository.queryEngineLinkDataByLinkId(routeIdAll);
    }

    @Override
    public List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(List<Integer> routeIds) {
        return engineAlarmRepository.queryEngineLinkRouteResultDataByRouteId(routeIds);
    }

    @Override
    public List<TencentReport> selectEngineAlarmDeriveByAlarmId(List<Integer> reportIds, List<Integer> taskIds) {
        return engineAlarmRepository.selectEngineAlarmDeriveByAlarmId(reportIds, taskIds);
    }

    @Override
    public List<ProbeSysDialTaskConfigTypePo> querySysDialTaskConfigTypeByTaskId(List<Integer> taskIds) {
        return engineAlarmRepository.querySysDialTaskConfigTypeByTaskId(taskIds);
    }
}
