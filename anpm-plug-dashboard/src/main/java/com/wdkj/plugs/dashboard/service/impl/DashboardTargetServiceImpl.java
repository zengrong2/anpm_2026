package com.wdkj.plugs.dashboard.service.impl;


import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.ISysDataTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.dashboard.dao.IDashboardDao;
import com.wdkj.plugs.dashboard.dao.click.IDashboardTargetMapper;
import com.wdkj.plugs.dashboard.service.IDashboardTargetService;
import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.SpecialDataMatchConfig;
import com.wdkj.plugs.model.vo.SpecialDataMatchVo;
import com.wdkj.plugs.model.vo.VDashboardVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.sql.TrendSqlTool;
import com.wdkj.plugs.utils.sql.TrendSqlUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author Quan
 */
@Service
public class DashboardTargetServiceImpl implements IDashboardTargetService {

    private static Logger logger = LoggerFactory.getLogger(DashboardTargetServiceImpl.class);

    @Resource
    private IDashboardTargetMapper dashboardTargetMapper;
    @Resource
    private IDashboardDao dashboardDao;

    @Resource
    private ISysDataTableQueryService sysDataTableQueryService;

    // 专线任务
    private final Integer typeOne = 1;
    // 中继任务
    private final Integer typeTwo = 2;
    //
    // 拨测任务
    private final Integer typeThree = 3;
    // 设备任务
    private final Integer typeFour = 4;


    //    数据来源 （0 探针 1 snmp 4 周期ping 5 专线 7 路径变化告警 8 紧急告警 9专线拥塞）
    // snmp
    private static final Integer SNMP_DATA_SOURCE = 1;
    // 专线
    private static final Integer SPECIAL_DATA_SOURCE = 5;

    @Override
    public BigDecimal queryWarningBandwidth(DashboardTargetQuery query) {
        BigDecimal upstreamWarningBandwidth = null;
        // 最大带宽
        BigDecimal upstreamBandwidth = query.getBandwidth();
        if (Objects.nonNull(upstreamBandwidth)) {
            Integer monitorRate = null;
            if (typeFour.equals(query.getObjectType()) ||
                    typeTwo.equals(query.getObjectType())) {
                monitorRate = query.getPortMonitorRate();
            } else if (typeOne.equals(query.getObjectType())) {
                monitorRate = query.getSpecialMonitorRate();
            } else if (typeThree.equals(query.getObjectType())) {
                if (Objects.nonNull(query.getDialConfigSpecialId())) {
                    // 配置了专线
                    monitorRate = query.getSpecialMonitorRate();
                } else {
                    monitorRate = query.getPortMonitorRate();
                }
            }
            if (Objects.nonNull(upstreamBandwidth) && Objects.nonNull(monitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(upstreamBandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(monitorRate)
                                                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP))
                                .setScale(2, RoundingMode.HALF_UP);
            }
        }
        return upstreamWarningBandwidth;
    }

    @Override
    public List<Map<String, Object>> getData(DashboardTargetQuery query, List<Integer> orgIds) {
        List<Map<String, Object>> result = Lists.newLinkedList();
        // 简写IP进行查询
        query.setDestIp(IpVerify.getShortIPv6(query.getDestIp()));
        query.setInterfaceIp(IpVerify.getShortIPv6(query.getInterfaceIp()));
        query.setDevIp(IpVerify.getShortIPv6(query.getDevIp()));

        if(Objects.nonNull(query.getDevId())){
            String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(query.getDevId());
            query.setSnmpFlowTableName(snmpFlowTableName);
        }

        if (typeOne.equals(query.getObjectType())) {
            // 1.专线;
            // 查询流速信息 ， 就直接查询就行了，不用 查询 路径数据
            if (!DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {
                //获取原始表名，根据数据id查询链路id
                VDashboardVo dashboardVo = dashboardDao.getSpecialLinkId(query);
                if (Objects.isNull(dashboardVo)) {
                    logger.info("DashboardTargetServiceImpl 查询专线 指标--链路信息不存在");
                    return result;
                }
                String tableName = DynamicTableContext.genTraceDataTableName(dashboardVo.getTaskId(), dashboardVo.getLinkId(), SPECIAL_DATA_SOURCE);
                query.setTableName(tableName);
                query.setLinkIds(Lists.newArrayList(dashboardVo.getLinkId()));
            }

            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getDelay(query);
            } else if (DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getLose(query);
            } else if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                List<Map<String, Object>> list = dashboardTargetMapper.getSpecialUseRate(queryClone);
                return list;
            } else if (DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                List<Map<String, Object>> list = dashboardTargetMapper.getSpecialFineRate(queryClone);
                return list;
            } else if (DashboardTargetIndicatorType.INSPEED.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialInSpeed(query);
            } else if (DashboardTargetIndicatorType.OUTSPEED.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialOutSpeed(query);
            } else if (DashboardTargetIndicatorType.INRATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialInRate(query);
            } else if (DashboardTargetIndicatorType.OUTRATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialOutRate(query);
            }
        } else if (typeTwo.equals(query.getObjectType())) {
            // 2. 中继;
            VDashboardVo dashboardVo = dashboardDao.getSnmpLinkId(query);
            if (Objects.isNull(dashboardVo)) {
                logger.info("DashboardTargetServiceImpl 查询中继 指标--链路信息不存在");
                return result;
            }
            // 如果 查询流速信息，需要的参数
            if (DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {
                query.setDevIp(null);
                query.setInterfaceIp(null);
                if (isInvalid(query)) {
                    return Collections.EMPTY_LIST;
                }

                query.setOrgIds(orgIds);
            }
            String tableName = DynamicTableContext.genTraceDataTableName(dashboardVo.getTaskId(), dashboardVo.getLinkId(), SNMP_DATA_SOURCE);
            query.setTableName(tableName);
            query.setDestIp(IpVerify.getShortIPv6(dashboardVo.getDestIp()));
            query.setLinkIds(Lists.newArrayList(dashboardVo.getLinkId()));

            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getDelay(query);
            } else if (DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getLose(query);
            } else if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                List<Map<String, Object>> list = dashboardTargetMapper.getSnmpUseRate(queryClone);
                return list;
            } else if (DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                List<Map<String, Object>> list = dashboardTargetMapper.getSnmpFineRate(queryClone);
                return list;
            } else if (DashboardTargetIndicatorType.INSPEED.getCode().equals(query.getIndicatorType())) {
                if(null == query.getDevId()){
                    return Collections.EMPTY_LIST;
                }
                if(query.getDevId() == BaseConstant.FIGURE_INVALID){
                    return Collections.EMPTY_LIST;
                }
                String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(query.getDevId());
                query.setSnmpFlowTableName(snmpFlowTableName);
                return dashboardTargetMapper.getInSpeed(query);
            } else if (DashboardTargetIndicatorType.OUTSPEED.getCode().equals(query.getIndicatorType())) {
                if(null == query.getDevId()){
                    return Collections.EMPTY_LIST;
                }
                if(query.getDevId() == BaseConstant.FIGURE_INVALID){
                    return Collections.EMPTY_LIST;
                }
                String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(query.getDevId());
                query.setSnmpFlowTableName(snmpFlowTableName);
                return dashboardTargetMapper.getOutSpeed(query);
            } else if (DashboardTargetIndicatorType.INRATE.getCode().equals(query.getIndicatorType())) {
                if(null == query.getDevId()){
                    return Collections.EMPTY_LIST;
                }
                if(query.getDevId() == BaseConstant.FIGURE_INVALID){
                    return Collections.EMPTY_LIST;
                }
                String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(query.getDevId());
                query.setSnmpFlowTableName(snmpFlowTableName);
                // 入利用率
                return dashboardTargetMapper.getInRateSpeed(query);
            } else if (DashboardTargetIndicatorType.OUTRATE.getCode().equals(query.getIndicatorType())) {
                if(null == query.getDevId()){
                    return Collections.EMPTY_LIST;
                }
                if(query.getDevId() == BaseConstant.FIGURE_INVALID){
                    return Collections.EMPTY_LIST;
                }
                String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(query.getDevId());
                query.setSnmpFlowTableName(snmpFlowTableName);
                // 出利用率
                return dashboardTargetMapper.getOutRateSpeed(query);
            }
        } else if (typeThree.equals(query.getObjectType())) {
            // 3.拨测
            VDashboardVo dashboardVo = dashboardDao.getPathLink(query);
            if (Objects.isNull(dashboardVo)) {
                logger.info("DashboardTargetServiceImpl 查询拨测任务 指标--链路信息不存在");
                return result;
            }
            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType()) ||
                    DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                query.setSql(getSql(dashboardVo, query.getStartTime(), query.getEndTime()));
            } else {
                // 如果 查询流速信息，当 配置的设备ID和端口ID都为空的话， 就直接 返回空
                if (DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {
                    if (isInvalid(query)) {
                        return Collections.EMPTY_LIST;
                    }
                }
            }
            query.setLinkIds(ListUtils.StringToList(dashboardVo.getLinkIds()));
            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getPathDelay(query);
            } else if (DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getPathLose(query);
            } else if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                List<Map<String, Object>> list = dashboardTargetMapper.getPathUseRate(queryClone);
                return list;
            } else if (DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                List<Map<String, Object>> list = dashboardTargetMapper.getPathFineRate(queryClone);
                return list;
            } else if (DashboardTargetIndicatorType.INSPEED.getCode().equals(query.getIndicatorType())) {
                // 入流速
                List<Map<String, Object>> list = Lists.newLinkedList();
                if (specMatchingType(query)) {
                    list = dashboardTargetMapper.getOutSpeed(query);
                } else {
                    list = dashboardTargetMapper.getInSpeed(query);
                }
                return list;
            } else if (DashboardTargetIndicatorType.OUTSPEED.getCode().equals(query.getIndicatorType())) {
                // 出流速
                List<Map<String, Object>> list = Lists.newLinkedList();
                if (specMatchingType(query)) {
                    list = dashboardTargetMapper.getInSpeed(query);
                } else {
                    list = dashboardTargetMapper.getOutSpeed(query);
                }
                return list;
            } else if (DashboardTargetIndicatorType.INRATE.getCode().equals(query.getIndicatorType())) {
                // 入利用率
                List<Map<String, Object>> list = Lists.newLinkedList();
                if (specMatchingType(query)) {
                    list = dashboardTargetMapper.getOutRateSpeed(query);
                } else {
                    list = dashboardTargetMapper.getInRateSpeed(query);
                }
                return list;
            } else if (DashboardTargetIndicatorType.OUTRATE.getCode().equals(query.getIndicatorType())) {
                // 出利用率
                List<Map<String, Object>> list = Lists.newLinkedList();
                if (specMatchingType(query)) {
                    list = dashboardTargetMapper.getInRateSpeed(query);
                } else {
                    list = dashboardTargetMapper.getOutRateSpeed(query);
                }
                return list;
            }
        } else if (typeFour.equals(query.getObjectType())) {
            // 3.设备端口
            Integer count = dashboardDao.getDevice(query.getObjectId());
            if (Objects.isNull(count) || count <= 0) {
                logger.info("DashboardTargetServiceImpl 查询设备任务 指标--设备信息不存在");
                return result;
            }
            // 如果 查询流速信息，当 配置的设备ID和设备Ip都为空的话， 就直接 返回空
            if (DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {
                if (isInvalid(query)) {
                    return Collections.EMPTY_LIST;
                }
            }
            if (DashboardTargetIndicatorType.INSPEED.getCode().equals(query.getIndicatorType())) {
                // 入流速
                List<Map<String, Object>> list = dashboardTargetMapper.getInSpeed(query);
                return list;
            } else if (DashboardTargetIndicatorType.OUTSPEED.getCode().equals(query.getIndicatorType())) {
                // 出流速
                List<Map<String, Object>> list = dashboardTargetMapper.getOutSpeed(query);
                return list;
            } else if (DashboardTargetIndicatorType.INRATE.getCode().equals(query.getIndicatorType())) {
                // 入利用率
                List<Map<String, Object>> list = dashboardTargetMapper.getInRateSpeed(query);
                return list;
            } else if (DashboardTargetIndicatorType.OUTRATE.getCode().equals(query.getIndicatorType())) {
                // 出利用率
                List<Map<String, Object>> list = dashboardTargetMapper.getOutRateSpeed(query);
                return list;
            }
        }
        return Collections.EMPTY_LIST;
    }

    /***
     * 查询拨测任务流量取值方向 ， 如果是 专线的z-a 就要反过来查询
     */
    private boolean specMatchingType(DashboardTargetQuery query) {
        Integer matchingType = query.getMatchingType();
        if (Objects.nonNull(matchingType) && matchingType == TypeEnum.TYPE0.code()) {
            return true;
        }
        return false;

    }


    /***
     * 查询中继流量取值方向 ， 如果是 对端→本端 就要反过来查询
     */
    private boolean snmpMatchingType(DashboardTargetQuery query) {
        Integer matchingType = query.getMatchingType();
        if (Objects.nonNull(matchingType) && matchingType == TypeEnum.TYPE1.code()) {
            return true;
        }
        return false;

    }

    /***
     *  查询配置设备端口vlan类型
     */
    @Override
    public List<Integer> queryDevicePortVlanTypeConfig() {
        DataTable code = sysDataTableQueryService.findByKey("devicePortVlanTypeConfig");
        if (Objects.isNull(code)) {
            return Collections.EMPTY_LIST;
        }
        String devicePortVlanTypeConfig = code.getValue();
        if (StringUtils.isBlank(devicePortVlanTypeConfig)) {
            return Collections.EMPTY_LIST;
        }
        List<Integer> types = new ArrayList<>();
        try {
            types = ListUtils.StringToList(devicePortVlanTypeConfig);
        } catch (Exception e) {
            logger.error("查询配置设备端口vlan类型失败， error=>", e);
        }
        return types;
    }

    /***
     *   查询匹配专线规则
     */
    @Override
    public PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules() {

        String pathDedicatedLineMatchRules = dashboardDao.getPathDedicatedLineMatchRules();
        if (StringUtils.isBlank(pathDedicatedLineMatchRules)) {
            return PathDedicatedLineMatchRuleType.Z_IP;
        }
        PathDedicatedLineMatchRuleType result = null;
        try {
            Integer matchRule = Integer.valueOf(pathDedicatedLineMatchRules);
            // 默认为 Z 端IP 进行匹配
            result = PathDedicatedLineMatchRuleType.getOrDefault(matchRule);
        } catch (Exception e) {
            logger.error("专线匹配规则 配置有误，请检查表 sys_data_table 是否配置了 pathDedicatedLineMatchRules 字典数据。");
            result = PathDedicatedLineMatchRuleType.Z_IP;
        }
        return result;
    }

    /***
     * 判断值是否有效
     */
    private boolean isInvalid(DashboardTargetQuery query) {
        if (Objects.isNull(query.getDevId()) || Objects.isNull(query.getPortId())) {
            return true;
        }
        if (Objects.equals(query.getDevId(), FIGURE_INVALID) ||
                Objects.equals(query.getPortId(), FIGURE_INVALID)) {
            return true;
        }
        return false;
    }

    @Override
    public void querySpecialMatchFlow(DashboardTargetQuery query) {
        if (typeOne.equals(query.getObjectType())) {
            //     INSPEED(5, "入流速"),
            //    OUTSPEED(6, "出流速"),
            //    INRATE(7, "入利用率"),
            //    OUTRATE(8, "出利用率");
            if (DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {

                // 专线
                if (Objects.nonNull(query.getObjectId())) {
                    SpecialMatchFlow specialMatchFlow = dashboardDao.querySpecialMatchFlow(query.getObjectId());
                    if (Objects.nonNull(specialMatchFlow)) {
                        query.setMatchingType(specialMatchFlow.getMatchingType());
                        query.setDevId(specialMatchFlow.getDevId());
                        query.setPortId(specialMatchFlow.getInterfaceId());
                    } else {
                        // 设置一个无效的值
                        query.setDevId(FIGURE_INVALID);
                    }
                }
            }
        }
    }


    /****
     * 获取任务的 检测频率时间
     */
    @Override
    public void dialInterval(DashboardTargetQuery query) {

        // 优良率直接 1 小时粒度
        if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType()) ||
                DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
            query.setLevel(TaskRateType.HOUR.getCode());
            query.setLevelDuration(1);
        } else {
            // 查询专线的设备信息
            querySpecialMatchFlow(query);
            // 查询粒度
            handleLevelTypeAndDuration(query);
        }

    }


    /**
     * 处理分析对象颗粒度类型和时长
     *
     * @param query
     */
    private void handleLevelTypeAndDuration(DashboardTargetQuery query) {

        Integer taskId = query.getObjectId();
        //  1 时延 ， 2 流速
        Integer queryDataType = SNMP_DELAY;
        if (DashboardTargetIndicatorType.isDelay(query.getIndicatorType())) {
            queryDataType = SNMP_DELAY;
        } else if (DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {
            queryDataType = SNMP_FLOW;
        }

        int dialInterval = 0;
        Integer taskDialInterval = null;
        if (Objects.nonNull(taskId)) {
            if (typeThree.equals(query.getObjectType())) {
                // 3.拨测
                if (Objects.equals(queryDataType, SNMP_DELAY)) {
                    taskDialInterval = dashboardDao.findTaskIntervalById(taskId);
                } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
                    // 拨测任务需要查询流速信息
                    // 优先取 关联的专线的流量
                    Integer id = queryDedicatedLineMatch(query);
                    if (Objects.nonNull(id)) {
                        // 流速
                        taskDialInterval = getSpecialTaskDialInterval(SNMP_FLOW, null, query.getDevId());
                    } else {
                        // 查询逻辑和 拨测任务管理详情页面 一致
                        taskDialInterval = handleLevelTypeAndDurationSysDialConfigFlow(query);
                    }
                }
            } else if (typeTwo.equals(query.getObjectType())) {
                // 2.中继
                SpecialRepeatDialInterval repeatDialInterval = null;
                if (Objects.equals(queryDataType, SNMP_DELAY)) {
                    //2025.12.29 判断是否有rping，获取rping的拨测频率
                    taskDialInterval = dashboardDao.getRepeatDialIntervalToRping(taskId);
                    if (Objects.isNull(taskDialInterval)) {
                        repeatDialInterval = dashboardDao.getRepeatDialInterval(Lists.newArrayList(taskId), queryDataType);
                    }
                } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
                    // 中继的流速，需要关联查询设备的端口ID
                    VDashboardVo dashboardVo = dashboardDao.getSnmpById(taskId);
                    if (Objects.nonNull(dashboardVo)) {
                        SnmpRepeatMatchFlowPO flowPO = dashboardDao.querySnmpMatchFlow(taskId);
                        if (Objects.nonNull(flowPO)) {
                            query.setDevId(flowPO.getDevId());
                            query.setPortId(flowPO.getInterfaceId());
                            query.setMatchingType(flowPO.getMatchingType());
                            repeatDialInterval = dashboardDao.getDevicePortDialInterval(queryDataType, flowPO.getInterfaceId());

                        } else {
                            String srcIp = IpVerify.getShortIPv6(dashboardVo.getSrcIp());
                            repeatDialInterval = dashboardDao.getRepeatFlowDialInterval(Lists.newArrayList(taskId), queryDataType, srcIp);
                        }
                    }
                }
                if (Objects.nonNull(repeatDialInterval)) {
                    // 查询 设置
                    query.setDevId(repeatDialInterval.getDevId());
                    query.setPortId(repeatDialInterval.getPostId());
                    if (StringUtils.isNotBlank(repeatDialInterval.getBandwidth())) {
                        List<Integer> list = query.getVlanTypeConfig();
                        if (!list.contains(repeatDialInterval.getType())) {
                            query.setBandwidth(new BigDecimal(repeatDialInterval.getBandwidth()));
                        } else {
                            query.setBandwidth(null);
                        }

                    }
                    taskDialInterval = repeatDialInterval.getDialInterval();
                    if (null != taskDialInterval) {
                        if (repeatDialInterval.getDialIntervalUnit() == FIGURE_2) {
                            // 分钟
                            taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL;
                        } else if (repeatDialInterval.getDialIntervalUnit() == FIGURE_3) {
                            // 小时
                            taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL * TASK_INTERVAL;
                        }
                    }
                } else {
                    query.setDevId(FIGURE_INVALID);
                    query.setPortId(FIGURE_INVALID);
                }
            } else if (typeOne.equals(query.getObjectType())) {
                // 1.专线
                // 单独查询专线的数据 ， 看看是关联的 拨测还是中继的数据
                SpecialData specialData = dashboardDao.findSpacialData(taskId);
                if (Objects.nonNull(specialData)) {
                    if (StringUtils.isNotBlank(specialData.getUpstreamBandwidth())) {
                        query.setBandwidth(DataUnitUtils.convertBW(specialData.getUpstreamBandwidth()));
                    }
                    // 关联中继
                    Integer snmpRepeatId = specialData.getSnmpRepeatId();
                    if (Objects.nonNull(snmpRepeatId)) {
                        // 匹配的中继信息
                        // rateType ： 1 时延 ， 2 流速
                        // 目前采集流速就只有分钟的粒度，所有直接算
                        taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), query.getDevId());
                    } else if (Objects.nonNull(specialData.getDialConfigId())) {
                        // 关联的拨测任务
                        if (Objects.equals(queryDataType, SNMP_DELAY)) {
                            // 时延数据
                            taskDialInterval = dashboardDao.findTaskIntervalById(specialData.getDialConfigId());
                        } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
                            // 流速
                            taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), query.getDevId());
                        }
                    } else {
                        if (Objects.equals(queryDataType, SNMP_FLOW)) {
                            // 流速
                            taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), query.getDevId());
                        }
                    }
                }
            } else if (typeFour.equals(query.getObjectType())) {
                SnmpDevPortBandwidth portBandwidth = dashboardDao.queryPortBandwidth(query.getPortId());
                // 查询接口的带宽数据
                if (Objects.nonNull(portBandwidth)) {
                    List<Integer> list = query.getVlanTypeConfig();
                    BigDecimal bandwidth = null;
                    if (Objects.nonNull(portBandwidth.getBandwidth())) {
                        bandwidth = new BigDecimal(portBandwidth.getBandwidth());
                    }
                    if (list.contains(portBandwidth.getType())) {
                        bandwidth = null;
                    }
                    query.setBandwidth(bandwidth);
                }

                // 设备信息
                // rateUnit : 2 分钟 ，3 小时 4 天 ， rate 具体的频率数据
                RateVo rate = dashboardDao.queryRate(taskId, SNMP_FLOW);
                if (rate != null) {
                    // 后面会判断这个值
                    query.setDevId(taskId);
                    Integer rateUnit = rate.getRateUnit();
                    Integer rateRate = rate.getRate();
                    if (Objects.equals(rateUnit, FIGURE_2)) {
                        // 分钟
                        taskDialInterval = rateRate * TASK_INTERVAL;
                        query.setLevel(TaskRateType.MINUTE.getCode());
                    } else if (Objects.equals(rateUnit, FIGURE_3)) {
                        // 小时
                        taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
                        query.setLevel(TaskRateType.HOUR.getCode());
                    }
                }
            }
        }

        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / BaseConstant.TASK_INTERVAL;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= 0) {
                // 原始粒度
                if (query.getLevel() == null) {
                    query.setLevel(TaskRateType.SECOND.getCode());
                }
                query.setLevelDuration(taskDialInterval);
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < FIGURE_60) {
                    if (query.getLevel() == null) {
                        query.setLevel(TaskRateType.MINUTE.getCode());
                    }
                    query.setLevelDuration(dialInterval);
                } else {
                    //其他颗粒度一个小时
                    if (query.getLevel() == null) {
                        query.setLevel(TaskRateType.HOUR.getCode());
                    }
                    query.setLevelDuration(1);
                }
            }
        } else {
            query.setLevel(TaskRateType.MINUTE.getCode());
            query.setLevelDuration(1);
        }
    }

    /**
     * 处理是否是专线和专线运营商名称
     *
     * @param orgIds
     * @return
     */
    private SpecialDataMatchConfig handleSpecialDataZIpAndMap(List<Integer> orgIds) {

        SpecialDataMatchConfig specialDataMatchConfig = new SpecialDataMatchConfig();

        Map<String, String> specialDataIpMap = new HashMap<>();
        specialDataMatchConfig.setSpecialDataIpMap(specialDataIpMap);
        PathDedicatedLineMatchRuleType type = queryPathDedicatedLineMatchRules();
        specialDataMatchConfig.setType(type);
        List<SpecialData> specialDataList = getSpecialDataList(orgIds);
        if (!CollectionUtils.isEmpty(specialDataList)) {
            specialDataList.forEach(specialData -> {
                String matchIp = specialData.getMatchIp(type);
                if (StringUtils.isNotBlank(matchIp)) {
                    specialDataIpMap.put(matchIp, "");
                    specialDataMatchConfig.addSpecialDataIdMap(matchIp, "", specialData.getId());
                }
            });
        }
        return specialDataMatchConfig;
    }


    private List<SpecialData> getSpecialDataList(List<Integer> orgIds) {
        return dashboardDao.getSpecialDataList(orgIds);
    }

    /**
     * 2024-01-19 张高力确认，当流速是拨测任务时，通过探针id与采集任务的映射探针做关联，可能会存在多个关联的采集任务，取端口id最小的采集器任务对应的流速周期
     *
     * @param trendQuery
     */
    private Integer handleLevelTypeAndDurationSysDialConfigFlow(DashboardTargetQuery trendQuery) {

        // 设置无效值 ， 防止报错
        Integer devId = FIGURE_INVALID;
        Integer portId = FIGURE_INVALID;
        Integer taskDialInterval = null;

        List<EngineRoute> engineRoutes = dashboardDao.findEngineRouteByTaskId(trendQuery.getObjectId(), DataSourceEnum.DIAL_TEST_PROBE.code());
        if (CollectionUtils.isEmpty(engineRoutes)) {
            return null;
        }
        String destIp = IpVerify.getShortIPv6(engineRoutes.get(0).getDestIp());
        // 流量
        //2024-01-19 张高力确认，当流速是拨测任务时，通过探针id与采集任务的映射探针做关联，可能会存在多个关联的采集任务，取id最小的采集器任务对应的流速周期
        //当为分钟粒度时，查询拨测任务探针id与采集任务的映射探针做关联，可能会存在多个关联的采集任务，取端口id最小的采集器任务对应的流速周期
        List<Integer> bizDataIds = engineRoutes.stream().map(EngineRoute::getBizDataId).collect(Collectors.toList());
        //
        SpecialRepeatDialInterval sysDialConfigInterval = dashboardDao.getSysDialConfigFlowInterval(bizDataIds, BaseConstant.SNMP_FLOW, destIp);
        if (null != sysDialConfigInterval) {
            taskDialInterval = sysDialConfigInterval.getDialInterval();
            // 设置设备ID和端口ID
            devId = sysDialConfigInterval.getDevId();
            portId = sysDialConfigInterval.getPostId();
            if (StringUtils.isNotBlank(sysDialConfigInterval.getBandwidth())) {
                List<Integer> vlanTypeConfig = trendQuery.getVlanTypeConfig();
                if (!vlanTypeConfig.contains(sysDialConfigInterval.getType())) {
                    trendQuery.setBandwidth(new BigDecimal(sysDialConfigInterval.getBandwidth()));
                } else {
                    trendQuery.setBandwidth(null);
                }
            }
        }
        if (null != taskDialInterval) {
            if (sysDialConfigInterval.getDialIntervalUnit() == FIGURE_2) {
                // 分钟
                taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL;
            } else if (sysDialConfigInterval.getDialIntervalUnit() == FIGURE_3) {
                // 小时
                taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL * TASK_INTERVAL;
            }
        }

        trendQuery.setDevId(devId);
        trendQuery.setPortId(portId);
        return taskDialInterval;
    }

    private Integer queryDedicatedLineMatch(DashboardTargetQuery query) {
        SysDialConfig dialConfig = dashboardDao.querySysDialConfig(query.getObjectId());
        if (dialConfig == null) {
            return null;
        }
        String destIp = IpVerify.getShortIPv6(dialConfig.getDestIp());
        SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndMap(query.getOrgIds());
        SpecialDataMatchVo dedicatedLineIdentification = specialDataMatchConfig.getDedicatedLineIdentification(null, destIp);
        if (Objects.nonNull(dedicatedLineIdentification) && dedicatedLineIdentification.isSpecialMathState()) {
            Integer specialId = dedicatedLineIdentification.getSpecialId();
            // 拨测关联的专线的Id
            query.setDialConfigSpecialId(specialId);
            SpecialData specialData = dashboardDao.findSpacialData(specialId);
            if (Objects.nonNull(specialData)) {
                if (StringUtils.isNotBlank(specialData.getUpstreamBandwidth())) {
                    query.setBandwidth(DataUnitUtils.convertBW(specialData.getUpstreamBandwidth()));
                }
            }
            // 专线 关联的流量
            SpecialMatchFlow specialMatchFlow = dashboardDao.querySpecialMatchFlow(specialId);
            if (Objects.nonNull(specialMatchFlow)) {
                query.setMatchingType(specialMatchFlow.getMatchingType());
                query.setDevId(specialMatchFlow.getDevId());
                query.setPortId(specialMatchFlow.getInterfaceId());
            } else {
                // 设置一个无效的值
                query.setDevId(FIGURE_INVALID);
                query.setPortId(FIGURE_INVALID);
            }

            return specialId;
        }

        return null;
    }


    private Integer getSpecialTaskDialInterval(Integer queryDataType, Integer querySnmpRepeatId, Integer queryDeviceId) {
        Integer taskDialInterval = null;
        SpecialRepeatDialInterval repeatDialInterval = null;
        if (Objects.equals(queryDataType, SNMP_DELAY)) {
            //2025.12.29 判断是否有rping，获取rping的拨测频率
            taskDialInterval = dashboardDao.getRepeatDialIntervalToRping(querySnmpRepeatId);
            if (Objects.nonNull(taskDialInterval)) {
                return taskDialInterval;
            }
            // 时延
            repeatDialInterval = dashboardDao.getRepeatDialInterval(Lists.newArrayList(querySnmpRepeatId), queryDataType);
        } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
            // 流量
            repeatDialInterval = dashboardDao.getFlowDialIntervalByDevId(Lists.newArrayList(queryDeviceId), queryDataType);
        }
        if (Objects.nonNull(repeatDialInterval)) {
            taskDialInterval = repeatDialInterval.getDialInterval();
            if (null != taskDialInterval) {
                if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), SNMP_TASK_RATE_UNIT_MINUTE)) {
                    // 分钟
                    taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL;
                } else if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), SNMP_TASK_RATE_UNIT_HOUR)) {
                    // 小时
                    taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL * TASK_INTERVAL;
                }
            }
        }
        return taskDialInterval;
    }


    private String getSql(VDashboardVo dashboardVo, Long startTime, Long endTime) {
        Map<String, TrendSqlTool> tableNameMap = new HashMap<>();
        List<Integer> linkIds = ListUtils.StringToList(dashboardVo.getLinkIds());
        for (Integer linkId : linkIds) {
            String tableName = DynamicTableContext.genTraceDataTableName(dashboardVo.getTaskId(), linkId, dashboardVo.getDataSource());
            if (!tableNameMap.containsKey(tableName)) {
                TrendSqlTool tool = new TrendSqlTool();
                tool.setTableName(tableName);
                tool.setLinkIds(new ArrayList<>());
                tool.setDestIp(IpVerify.getShortIPv6(dashboardVo.getDestIp()));
                tool.setStartTimeLong(startTime);
                tool.setEndTimeLong(endTime);
                tableNameMap.put(tableName, tool);
            }
            tableNameMap.get(tableName).getLinkIds().add(linkId);
        }
        return TrendSqlUtils.getDelaySql(new ArrayList<>(tableNameMap.values()));
    }

    private DashboardTargetQuery setQueryParm(DashboardTargetQuery query) {
        DateTimeFormatter dtfHour = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00:00");
        String ss = LocalDateTime.now().format(dtfHour);
        LocalDateTime hourEnd = LocalDateTime.parse(ss, dtfHour);
        Long time = hourEnd.toInstant(ZoneOffset.of("+8")).toEpochMilli();
        long startTimestamp = query.getStartTime();
        LocalDateTime startTime = LocalDateTime.ofEpochSecond(startTimestamp, 0, ZoneOffset.ofHours(8));
        String startTimeStr = startTime.format(dtfHour);
        LocalDateTime hourStart = LocalDateTime.parse(startTimeStr, dtfHour);
        Long timeStart = hourStart.toInstant(ZoneOffset.of("+8")).toEpochMilli();
        DashboardTargetQuery queryClone = new DashboardTargetQuery();

        BeanUtils.copyProperties(query, queryClone);
        //需要加1S
        queryClone.setEndTime(time / 1000L + 1);
        queryClone.setStartTime(timeStart / 1000L);
        return queryClone;
    }


    /*@Override
    public Map<String, Object> getTarget(DashboardTargetQuery query, User user) {
        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                creatorId = user.getId();
            }
        }
        Map<String, Object> result = new HashMap<>(12);
        if (typeOne.equals(query.getObjectType())) {

            //获取原始表名，根据数据id查询链路id
            VDashboardVo dashboardVo = dashboardDao.getSpecialLinkId(query);
            if (Objects.isNull(dashboardVo)) {
                return result;
            }
            String tableName = DynamicTableContext.genTraceDataTableName(dashboardVo.getTaskId(), dashboardVo.getLinkId(), SPECIAL_DATA_SOURCE);
            query.setTableName(tableName);
            query.setDestIp(dashboardVo.getDestIp());
            query.setLinkIds(Lists.newArrayList(dashboardVo.getLinkId()));

            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getDelayTarget(query);
            } else if (DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getLoseTarget(query);
            } else if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialUseRateTarget(query);
            } else if (DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialFineRateTarget(query);
            } else if (DashboardTargetIndicatorType.INSPEED.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialInSpeedTarget(query);
            } else if (DashboardTargetIndicatorType.OUTSPEED.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialOutSpeedTarget(query);
            } else if (DashboardTargetIndicatorType.INRATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialInRateTarget(query);
            } else if (DashboardTargetIndicatorType.OUTRATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getSpecialOutRateTarget(query);
            }
        } else if (typeTwo.equals(query.getObjectType())) {
            VDashboardVo dashboardVo = dashboardDao.getSnmpLinkId(query);
            if (Objects.isNull(dashboardVo)) {
                return result;
            }
            String tableName = DynamicTableContext.genTraceDataTableName(dashboardVo.getTaskId(), dashboardVo.getLinkId(), SNMP_DATA_SOURCE);
            query.setTableName(tableName);
            query.setDestIp(dashboardVo.getDestIp());
            query.setLinkIds(Lists.newArrayList(dashboardVo.getLinkId()));

            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getDelayTarget(query);
            } else if (DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getLoseTarget(query);
            } else if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                return dashboardTargetMapper.getSnmpUseRateTarget(queryClone);
            } else if (DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
                DashboardTargetQuery queryClone = this.setQueryParm(query);
                return dashboardTargetMapper.getSnmpFineRateTarget(queryClone);
            } else if (DashboardTargetIndicatorType.INSPEED.getCode().equals(query.getIndicatorType())) {
                query.setDevIp(dashboardVo.getDevIp());
                query.setInterfaceIp(dashboardVo.getSrcIp());
                return dashboardTargetMapper.getInSpeedTarget(query, orgIds, creatorId);
            } else if (DashboardTargetIndicatorType.OUTSPEED.getCode().equals(query.getIndicatorType())) {
                query.setDevIp(dashboardVo.getDevIp());
                query.setInterfaceIp(dashboardVo.getSrcIp());
                return dashboardTargetMapper.getOutSpeedTarget(query, orgIds, creatorId);
            }
        } else if (typeThree.equals(query.getObjectType())) {

            VDashboardVo dashboardVo = dashboardDao.getPathLink(query);
            if (Objects.isNull(dashboardVo)) {
                return result;
            }
            query.setSql(getSql(dashboardVo, query.getStartTime(), query.getEndTime()));
            query.setLinkIds(ListUtils.StringToList(dashboardVo.getLinkIds()));
            if (DashboardTargetIndicatorType.DELAY.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getPathDelayTarget(query);
            } else if (DashboardTargetIndicatorType.LOSE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getPathLoseTarget(query);
            } else if (DashboardTargetIndicatorType.USERATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getPathUseRateTarget(query);
            } else if (DashboardTargetIndicatorType.FINERATE.getCode().equals(query.getIndicatorType())) {
                return dashboardTargetMapper.getPathFineRateTarget(query);
            }
        }
        return new HashMap<>(12);

    }*/

}
