package com.wdkj.plugs.alarm.list.repository.impl;

import cn.hutool.core.bean.BeanUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.alarm.list.dao.mysql.IFaultDao;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.EngineAlarmDeriveMapper;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.EngineAlarmMapper;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.EngineRouteChangeMapper;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.FaultExtMapper;
import com.wdkj.plugs.alarm.list.repository.EngineAlarmRepository;
import com.wdkj.plugs.alarm.list.repository.handle.EngineAlarmRepositoryHandle;
import com.wdkj.plugs.alarm.list.repository.handle.EngineAlarmServiceHandle;
import com.wdkj.plugs.core.dao.IOrgQueryDao;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.exception.DataNoFindException;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmDeriveQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmExtQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmQuery;
import com.wdkj.plugs.model.bo.alarm.EngineRouteChangeQuery;
import com.wdkj.plugs.model.po.TencentReport;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.AlarmClearFlagType;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Repository;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/3
 * 描述：
 */
@Repository
public class EngineAlarmRepositoryImpl implements EngineAlarmRepository {

    protected static final Logger logger = LoggerFactory.getLogger(EngineAlarmRepositoryImpl.class);

    @Resource
    private EngineAlarmMapper engineAlarmMapper;
    @Resource
    private EngineAlarmDeriveMapper engineAlarmDeriveMapper;
    @Resource
    private EngineRouteChangeMapper engineRouteChangeMapper;
    @Resource
    private FaultExtMapper faultExtMapper;
    @Resource
    private IFaultDao faultMapper;
    @Resource
    private IOrgQueryDao orgQueryDao;
    @Autowired
    private LocaleMessage localeMessage;
    @Resource
    private EngineAlarmServiceHandle engineAlarmServiceHandle;

    private void alarmSort(FaultBigVersionQuery query) {
        // 排序字段
        if (StringUtils.isNotBlank(query.getFieldName())) {
            if (FAULT_START_TIME.equals(query.getFieldName())) {
                query.setFieldName("alarm_start_time");
            } else if (DEAL_DURATION.equals(query.getFieldName())) {
                query.setFieldName("deal_duration");
            } else if (ERROR_IPS.equals(query.getFieldName())) {
                query.setFieldName("alarm_ip");
            } else if (LINK_NUM.equals(query.getFieldName())) {
                query.setFieldName("link_count");
            } else {
                query.setFieldName(null);
            }
        }
    }

    private void paramHandle(FaultBigVersionQuery query) throws Exception {

        if (CollectionUtils.isEmpty(query.getDialBizDataIds())) {
            query.setDialBizDataIds(Lists.newLinkedList());
        }

        if (CollectionUtils.isEmpty(query.getSnmpBizDataIds())) {
            query.setSnmpBizDataIds(Lists.newLinkedList());
        }

        // 腾讯紧急告警ID集合，以逗号 "," 分隔
        String tencentIds = query.getTencentIds();
        if (StringUtils.isNotBlank(tencentIds)) {
            List<Integer> idInt = ListUtils.StringToList(tencentIds);
            if (CollectionUtils.isEmpty(query.getDeriveAlarmIds())) {
                query.setDeriveAlarmIds(new LinkedList<>());
            }
            query.getDeriveAlarmIds().addAll(idInt);
            // 传了id代表查看详情，需去掉查询时间限制
            if (Objects.nonNull(query.getInform()) && query.getInform() == 1) {
                query.setStartTime(null);
                query.setEndTime(null);
            }
        }
        faultIdParamHandle(query);
        // 排序字段
        alarmSort(query);

        if (Objects.nonNull(query.getCompareType())) {
            // TypeEnum.TYPE1.code() 小于等于60分钟
            // TypeEnum.TYPE2.code() 大于60分钟
            if (query.getCompareType() == TypeEnum.TYPE1.code() ||
                    query.getCompareType() == TypeEnum.TYPE2.code()) {
                query.setCompareTime(60 * 60);
            } else {
                // 分钟数
                if (Objects.nonNull(query.getFaultStartTime())) {
                    query.setFaultStartTime(query.getFaultStartTime() * 60);
                }
                if (Objects.nonNull(query.getFaultEndTime())) {
                    query.setFaultEndTime(query.getFaultEndTime() * 60);
                }
            }
        }

        //判断是否有分组条件，获取对应的任务id，然后查询 engine_alarm_derive 中 alarm_id
        if (Objects.nonNull(query.getGroupId())) {
            List<Integer> proIds = faultMapper.getProByGroupId(query.getGroupId());
            List<Integer> snmpIds = faultMapper.getSnmpGroupId(query.getGroupId());
            if (CollectionUtils.isEmpty(proIds) && CollectionUtils.isEmpty(snmpIds)) {
                throw new DataNoFindException(localeMessage.getMessage("alarm.group") + query.getGroupId() + localeMessage.getMessage("alarm.repeater.not.found"));
            }

            if (!CollectionUtils.isEmpty(proIds)) {
                query.setDialBizDataIds(proIds);
            }
            if (!CollectionUtils.isEmpty(snmpIds)) {
                query.setSnmpBizDataIds(snmpIds);
            }

        }
        if (StringUtils.isNotBlank(query.getKeyword())) {
            // 拨测任务编号
            List<Integer> taskAlarm = faultExtMapper.findProbeTaskByTaskNum(query.getKeyword());
            if (!CollectionUtils.isEmpty(taskAlarm)) {
                query.getDialBizDataIds().addAll(taskAlarm);
            }
            // 中继编号
            taskAlarm = faultExtMapper.findSnmpTaskByTaskNum(query.getKeyword());
            if (!CollectionUtils.isEmpty(taskAlarm)) {
                query.getSnmpBizDataIds().addAll(taskAlarm);
            }
        }
    }

    private void faultIdParamHandle(FaultBigVersionQuery query) {


        // 告警子表的ID
        if (StringUtils.isNotBlank(query.getFaultIdStrs())) {
            if (CollectionUtils.isEmpty(query.getDeriveAlarmIds())) {
                query.setDeriveAlarmIds(new LinkedList<>());
            }
            if (CollectionUtils.isEmpty(query.getAlarmIds())) {
                query.setAlarmIds(new LinkedList<>());
            }

            List<Integer> ids = ListUtils.StringToList(query.getFaultIdStrs());
            if (Objects.nonNull(query.getTargetType())) {
                if (query.getTargetType() == TypeEnum.TYPE1.code()) {
                    // 弹窗是 主表ID
                    query.getAlarmIds().addAll(ids);
                } else {
                    // 子表ID
                    query.getDeriveAlarmIds().addAll(ids);
                }
            } else {
                // 子表ID
                query.getDeriveAlarmIds().addAll(ids);
            }

        }

    }

    /***
     * 网络故障
     */
    @Override
    public PageList<EngineAlarmVo> page(FaultBigVersionQuery query) {
        try {
            paramHandle(query);
            EngineAlarmQuery alarmQuery = new EngineAlarmQuery();
            BeanUtil.copyProperties(query, alarmQuery);
            alarmQuery.setOrgIds(query.getOrgs());
            alarmQuery.setRecoveryed(query.getRecoveryed());
            alarmQuery.setOperator(query.getOpt());
            alarmQuery.setIsSpecialLine(query.getIsSpecialLine());
            if (!CollectionUtils.isEmpty(query.getDeriveAlarmIds())) {
                // 说明是 查看详情页面进来的，及查询所有的数据
                alarmQuery.setCleanFlag(null);
            } else {
                alarmQuery.setCleanFlag(getAlarmClearFlag(query.getDelFlag()));
            }
            alarmQuery.setCreateTimeGt(transferTime(query.getStartTimeLong()));
            alarmQuery.setCreateTimeLt(transferTime(query.getEndTimeLong()));
            if (Objects.isNull(alarmQuery.getDataSource())) {
                alarmQuery.setDataSourceIn(Lists.newArrayList(TypeEnum.TYPE0.code(), TypeEnum.TYPE1.code()));
            }
            if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                alarmQuery.setOrgId(null);
            }

            if (Objects.nonNull(query.getFaultType())) {
                if (query.getFaultType() == FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION.code()) {
                    // 紧急查看详情的请求
                    if (Objects.isNull(query.getInform()) || query.getInform() != 1) {
                        alarmQuery.setAlarmTypes(Lists.newArrayList(
                                FaultTypeEnum.BREAK_OFF.code(),
                                FaultTypeEnum.DELAY_DEGRADATION.code(),
                                FaultTypeEnum.LOSS_DEGRADATION.code()));
                    }
                } else {
                    alarmQuery.setAlarmTypes(Lists.newArrayList(query.getFaultType()));
                }
            }

            EngineAlarmExtQuery extQuery = new EngineAlarmExtQuery();
            BeanUtil.copyProperties(query, extQuery);
            extQuery.setAlarmIds(query.getAlarmIds());
            // 紧急告警查看详情使用
            extQuery.setDeriveAlarmIds(query.getDeriveAlarmIds());
            extQuery.setDialBizDataIds(query.getDialBizDataIds());
            extQuery.setSnmpBizDataIds(query.getSnmpBizDataIds());
            extQuery.setAlarmIpLike(query.getKeyword());
            extQuery.setIds(query.getIds());

            return engineAlarmServiceHandle.pageData(alarmQuery, extQuery, query.getPageNo(), query.getPageSize());
//            return queryData(alarmQuery, extQuery, query.getPageNo(), query.getPageSize());
        } catch (Exception e) {
            logger.error("EngineAlarmRepositoryImpl query error = > ", e);
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
    }

    private PageList<EngineAlarmVo> queryData(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, int pageNo, int pageSize) {
        /*PageBounds pageBounds = new PageBounds(pageNo, pageSize);*/
        PageList<EngineAlarmExtPO> pageList = null;
        List<EngineAlarmExtPO> dataList = null;
        /*long a = System.currentTimeMillis();*/
        Integer pageStart = (pageNo - 1) * pageSize;//开始条目
        if (AlarmClearFlagType.NO_CLEAR.getCode().equals(alarmQuery.getCleanFlag())) {
            /*pageList = engineAlarmMapper.selectAllBySelective(alarmQuery, extQuery, pageBounds);*/
            dataList = engineAlarmMapper.selectAllBySelectiveList(alarmQuery, extQuery, pageSize, pageStart);
            /*dataList = engineAlarmMapper.selectAllBySelectiveListTemp(alarmQuery, extQuery, pageSize, pageStart);
            handleAlarmDeriveAndHistoryStringAgg(alarmQuery, extQuery, dataList);*/
        } else {
            /*pageList = engineAlarmMapper.selectClearPageBySelective(alarmQuery, extQuery,pageBounds);*/
            dataList = engineAlarmMapper.selectClearPageBySelectiveList(alarmQuery, extQuery, pageSize, pageStart);
        }
        /*long b = System.currentTimeMillis();
        logger.info("故障清单耗时=" + (b - a) );*/
        if (CollectionUtils.isEmpty(dataList)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }
        pageList = new PageList(dataList, new Paginator(pageNo, pageSize, dataList.get(0).getTotalCount()));
        Map<Integer, String> orgNameCacheMap = engineAlarmServiceHandle.getOrgMap();

        Map<Integer, Integer> taskDialIntervalDataCacheMap = new LinkedHashMap<>();

        // 是否是导出，导出就不查询这些数据
        if (!extQuery.isExportExcelOperate()) {

            Set<Integer> taskIds = new HashSet<>();
            pageList.stream().filter(engineAlarmExtPO -> {
                Integer dataSource = engineAlarmExtPO.getDataSource();
                if (Objects.isNull(dataSource)) {
                    return false;
                }
                return dataSource == 0 || dataSource == 4;
            }).forEach(engineAlarmExtPO -> {
                taskIds.addAll(ListUtils.StringToList(engineAlarmExtPO.getBizDataId()));
            });

            if (!CollectionUtils.isEmpty(taskIds)) {
                List<ProbeTaskAlarmPo> taskDialIntervalAll = faultExtMapper.findTaskDialIntervalByTaskIds(Lists.newArrayList(taskIds));
                if (!CollectionUtils.isEmpty(taskDialIntervalAll)) {
                    taskDialIntervalDataCacheMap.putAll(taskDialIntervalAll.stream().collect(Collectors.toMap(ProbeTaskAlarmPo::getId, ProbeTaskAlarmPo::getDialInterval)));
                }
            }
        }
        EngineAlarmRepositoryHandle alarmRepositoryHandle = new EngineAlarmRepositoryHandle(faultExtMapper, faultMapper);
        Paginator paginator = pageList.getPaginator();
        List<EngineAlarmVo> engineAlarmAll = pageList.stream().map(engineAlarmPO -> {
            EngineAlarmVo alarmVo = new EngineAlarmVo();
            engineAlarmServiceHandle.copyProperty(alarmVo, engineAlarmPO);
            alarmVo.setOrgName(orgNameCacheMap.get(alarmVo.getOrgId()));

            if (!extQuery.isExportExcelOperate()) {
                // 其他的处理逻辑
                alarmRepositoryHandle.handle(alarmVo);

                if (!taskDialIntervalDataCacheMap.isEmpty()) {
                    // 获取任务的频率
                    String bizDataId = engineAlarmPO.getBizDataId();
                    if (StringUtils.isNotBlank(bizDataId)) {
                        Integer dialInterval = 1;
                        List<Integer> taskIdAll = ListUtils.StringToList(bizDataId);
                        for (Integer taskId : taskIdAll) {
                            Integer dialIntervalStr = taskDialIntervalDataCacheMap.getOrDefault(taskId, 1);
                            dialInterval = Math.max(dialInterval, dialIntervalStr);
                        }
                        int interval = dialInterval / FIGURE_60;
                        if (interval <= FIGURE_0) {
                            dialInterval = 1;
                        }//如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                        else if (dialInterval < FIGURE_60) {
                            dialInterval = 1;
                        } else {
                            //其他颗粒度一个小时
                            dialInterval = 1;
                        }
                        alarmVo.setDialInterval(dialInterval);
                    }
                }
            }
            return alarmVo;
        }).collect(Collectors.toList());
        return new PageList(engineAlarmAll, paginator);
    }

    /**
     * 处理engine_alarm_derive和engine_alarm_derive_history表的errorIps，alarmDesc，linkIds，bizDataId信息
     *
     * @param alarmQuery
     * @param extQuery
     * @param dataList
     */
    /*private void handleAlarmDeriveAndHistoryStringAgg(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, List<EngineAlarmExtPO> dataList) {
        if (!CollectionUtils.isEmpty(dataList)) {
            List<Integer> alarmIds = dataList.stream().filter(data -> null != data.getId()).map(data -> data.getId()).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(alarmIds)) {
                extQuery.setAlarmIds(alarmIds);
                // 并行查询derive数据和history数据
                CompletableFuture<List<EngineAlarmExtPO>> alarmDeriveFuture = CompletableFuture.supplyAsync(() ->
                        engineAlarmMapper.findAlarmDeriveInfoByAlarmIds(alarmQuery, extQuery)
                );
                CompletableFuture<List<EngineAlarmExtPO>> alarmDeriveHistoryFuture = CompletableFuture.supplyAsync(() ->
                        engineAlarmMapper.findAlarmDeriveHistoryInfoByAlarmIds(alarmQuery, extQuery)
                );
                // 等待两个查询完成
                List<EngineAlarmExtPO> alarmDeriveDataList = alarmDeriveFuture.join();
                List<EngineAlarmExtPO> alarmDeriveHistoryDataList = alarmDeriveHistoryFuture.join();

                Map<Integer, EngineAlarmExtPO> alarmDeriveDataMap = new HashMap<>();
                Map<Integer, EngineAlarmExtPO> alarmDeriveHistoryDataMap = new HashMap<>();
                if (!CollectionUtils.isEmpty(alarmDeriveDataList)) {
                    alarmDeriveDataMap = alarmDeriveDataList.stream().collect(Collectors.toMap(EngineAlarmExtPO::getAlarmId, config -> config, (k1, k2) -> k1));
                }
                if (!CollectionUtils.isEmpty(alarmDeriveHistoryDataList)) {
                    alarmDeriveHistoryDataMap = alarmDeriveHistoryDataList.stream().collect(Collectors.toMap(EngineAlarmExtPO::getAlarmId, config -> config, (k1, k2) -> k1));
                }
                Map<Integer, EngineAlarmExtPO> finalAlarmDeriveDataMap = alarmDeriveDataMap;
                Map<Integer, EngineAlarmExtPO> finalAlarmDeriveHistoryDataMap = alarmDeriveHistoryDataMap;
                dataList.forEach(item -> {
                    if (null != item.getId()) {
                        EngineAlarmExtPO alarmDeriveData = finalAlarmDeriveDataMap.get(item.getId());
                        if (null != alarmDeriveData) {
                            item.setErrorIps(alarmDeriveData.getErrorIps());
                            item.setAlarmDesc(alarmDeriveData.getAlarmDesc());
                            item.setLinkIds(alarmDeriveData.getLinkIds());
                            item.setBizDataId(alarmDeriveData.getBizDataId());
                        }
                        EngineAlarmExtPO alarmDeriveHistoryData = finalAlarmDeriveHistoryDataMap.get(item.getId());
                        if (null != alarmDeriveHistoryData) {
                            if (StringUtils.isNotBlank(item.getErrorIps())) {
                                item.setErrorIps(item.getErrorIps() + "," + alarmDeriveHistoryData.getErrorIps());
                            } else {
                                item.setErrorIps(alarmDeriveHistoryData.getErrorIps());
                            }
                            if (StringUtils.isNotBlank(item.getAlarmDesc())) {
                                item.setAlarmDesc(item.getAlarmDesc() + "," + alarmDeriveHistoryData.getAlarmDesc());
                            } else {
                                item.setAlarmDesc(alarmDeriveHistoryData.getAlarmDesc());
                            }
                            if (StringUtils.isNotBlank(item.getLinkIds())) {
                                item.setLinkIds(item.getLinkIds() + "," + alarmDeriveHistoryData.getLinkIds());
                            } else {
                                item.setLinkIds(alarmDeriveHistoryData.getLinkIds());
                            }
                            if (StringUtils.isNotBlank(item.getBizDataId())) {
                                item.setBizDataId(item.getBizDataId() + "," + alarmDeriveHistoryData.getBizDataId());
                            } else {
                                item.setBizDataId(alarmDeriveHistoryData.getBizDataId());
                            }
                        }
                    }
                });
            }
        }
    }*/


    /***
     * 紧急告警的
     */
    @Override
    public PageList<EngineAlarmVo> urgentPage(FaultBigVersionQuery query) {
        try {

            EngineAlarmQuery alarmQuery = new EngineAlarmQuery();
            EngineAlarmExtQuery extQuery = new EngineAlarmExtQuery();

            BeanUtil.copyProperties(query, alarmQuery);
            alarmQuery.setOrgIds(query.getOrgs());
            alarmQuery.setCleanFlag(getAlarmClearFlag(query.getDelFlag()));
            alarmQuery.setAlarmTypes(Lists.newArrayList(query.getFaultType()));
            alarmQuery.setCreateTimeGt(transferTime(query.getStartTimeLong()));
            alarmQuery.setCreateTimeLt(transferTime(query.getEndTimeLong()));
            alarmQuery.setDataSourceIn(Lists.newArrayList(8));

            extQuery.setBizDataIds(query.getBizDataIds());
            if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                alarmQuery.setOrgId(null);
            }

            PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
            PageList<EngineAlarmPO> pageList = engineAlarmServiceHandle.selectBySelective(alarmQuery, extQuery, pageBounds);
            if (CollectionUtils.isEmpty(pageList)) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
            }
            // 查询 tencentIds ,faultDesc 等字段数据
            List<Integer> alarmIds = pageList.stream().map(EngineAlarmPO::getId).collect(Collectors.toList());

            List<EngineAlarmExtPO> engineAlarmExtResult = faultExtMapper.selectUrgentAlarmExtByAlarmId(alarmIds);
            Map<Integer, String> alarmExtMap = new LinkedHashMap<>();
            if (!CollectionUtils.isEmpty(engineAlarmExtResult)) {
                alarmExtMap.putAll(engineAlarmExtResult.stream().collect(Collectors.toMap(EngineAlarmExtPO::getAlarmId, EngineAlarmExtPO::getAlarmDeriveIds)));
            }
            Paginator paginator = pageList.getPaginator();
            List<EngineAlarmVo> engineAlarmAll = pageList.stream().map(engineAlarmPO -> {
                EngineAlarmVo alarmVo = new EngineAlarmVo();
                engineAlarmServiceHandle.copyProperty(alarmVo, engineAlarmPO);
                alarmVo.setTencentIds(alarmExtMap.get(engineAlarmPO.getId()));
                return alarmVo;
            }).collect(Collectors.toList());
            return new PageList(engineAlarmAll, paginator);
        } catch (Exception e) {
            logger.error("EngineAlarmRepositoryImpl query error = > ", e);
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
    }

    private Integer getAlarmClearFlag(Integer delFlag) {
        // 删除标识（0正常，1删除，2清除）
        if (Objects.nonNull(delFlag)) {
            return AlarmClearFlagType.NO_CLEAR.getCode().equals(delFlag) ?
                    AlarmClearFlagType.NO_CLEAR.getCode() :
                    AlarmClearFlagType.CLEAR.getCode();
        }
        return AlarmClearFlagType.NO_CLEAR.getCode();
    }

    /***
     * 路由波动告警
     */
    @Override
    public PageList<EngineAlarmVo> routeChangePage(FaultBigVersionQuery query) {
        try {

            String fieldName = query.getFieldName();
            paramHandle(query);

            if (StringUtils.isNotBlank(fieldName)) {
                query.setFieldName("create_time");
            }

            EngineRouteChangeQuery alarmQuery = new EngineRouteChangeQuery();
            alarmQuery.setShowFlag(1);

            BeanUtil.copyProperties(query, alarmQuery);
            alarmQuery.setOrgIds(query.getOrgs());
            alarmQuery.setDescription(query.getKeyword());

            alarmQuery.setCleanFlag(getAlarmClearFlag(query.getDelFlag()));
            alarmQuery.setTaskIds(query.getAlarmIds());
            alarmQuery.setCreateTimeGt(transferTime(query.getStartTimeLong()));
            alarmQuery.setCreateTimeLt(transferTime(query.getEndTimeLong()));
            alarmQuery.setTaskIds(query.getDialBizDataIds());
            alarmQuery.setIds(query.getIds());
            if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                alarmQuery.setOrgId(null);
            }

            PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
            PageList<EngineRouteChangePO> pageList = engineRouteChangeMapper.selectBySelective(alarmQuery, pageBounds);
            if (CollectionUtils.isEmpty(pageList)) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
            }

            Map<Integer, String> orgNameCacheMap = engineAlarmServiceHandle.getOrgMap();
            Paginator paginator = pageList.getPaginator();
            List<EngineAlarmVo> engineAlarmAll = pageList.stream().map(engineAlarmPO -> {
                EngineAlarmVo alarmVo = new EngineAlarmVo();
                alarmVo.setOrgId(engineAlarmPO.getOrgId());

                if (Objects.nonNull(engineAlarmPO.getReportTime())) {
                    alarmVo.setFaultStartTime(DateUtil.secondToDate(engineAlarmPO.getReportTime()));
                }
                alarmVo.setId(engineAlarmPO.getId());
                alarmVo.setRecoveryed(0);
                alarmVo.setIsSpecialLine(0);
                if (Objects.nonNull(engineAlarmPO.getOrgId())) {
                    alarmVo.setOrgName(orgNameCacheMap.get(engineAlarmPO.getOrgId()));
                }
                alarmVo.setFaultType(FaultTypeEnum.ROUTE_WAVE.code());
                alarmVo.setDataSource(engineAlarmPO.getDataSource());
                alarmVo.setBizDataId(String.valueOf(engineAlarmPO.getBizDataId()));
                alarmVo.setFaultDesc(engineAlarmPO.getDescription());
                alarmVo.setErrorIps(engineAlarmPO.getOldRoutePath());
                alarmVo.setErrorIpsDetail(engineAlarmPO.getNewRoutePath());
                alarmVo.setLinkIds(engineAlarmPO.getOldRouteId() + "," + engineAlarmPO.getNewRouteId());
                alarmVo.setCreate_ts(engineAlarmPO.getCreateTime());
                return alarmVo;
            }).collect(Collectors.toList());
            return new PageList(engineAlarmAll, paginator);
        } catch (Exception e) {
            logger.error("EngineAlarmRepositoryImpl routeChangePage error = > ", e);
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
    }

    /***
     * 流量拥塞
     */
    @Override
    public PageList<EngineAlarmVo> trafficCongestionPage(FaultBigVersionQuery query) {
        try {
            paramHandle(query);
            EngineAlarmQuery alarmQuery = new EngineAlarmQuery();

            BeanUtil.copyProperties(query, alarmQuery);
            alarmQuery.setOperator(query.getOpt());
            alarmQuery.setOrgIds(query.getOrgs());
            alarmQuery.setCleanFlag(getAlarmClearFlag(query.getDelFlag()));
            alarmQuery.setCreateTimeGt(transferTime(query.getStartTimeLong()));
            alarmQuery.setCreateTimeLt(transferTime(query.getEndTimeLong()));
            alarmQuery.setIsSpecialLine(null);
            alarmQuery.setAlarmDescLike(query.getKeyword());
            if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                alarmQuery.setOrgId(null);
            }


            if (Objects.nonNull(query.getFaultType())) {
                if (query.getFaultType() == FaultTypeEnum.SPECIAL_PORT_JAM.code()) {
                    alarmQuery.setAlarmTypes(Lists.newArrayList(
                            FaultTypeEnum.SPECIAL_JAM.code(),
                            FaultTypeEnum.PORT_JAM.code()));
                } else {
                    alarmQuery.setAlarmTypes(Lists.newArrayList(query.getFaultType()));
                }
            }

            EngineAlarmExtQuery extQuery = new EngineAlarmExtQuery();
            BeanUtil.copyProperties(query, extQuery);
            extQuery.setDeriveAlarmIds(query.getDeriveAlarmIds());
            extQuery.setAlarmIds(query.getAlarmIds());
            extQuery.setBizDataIds(query.getBizDataIds());
            extQuery.setAlarmIpLike(query.getKeyword());

            return engineAlarmServiceHandle.trafficCongestionPage(alarmQuery, extQuery, query.getPageNo(), query.getPageSize());
        } catch (Exception e) {
            logger.error("EngineAlarmRepositoryImpl query error = > ", e);
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
    }

    @Override
    public PageList<EngineAlarmVo> systemAlarmPage(FaultBigVersionQuery query) {
        try {

            faultIdParamHandle(query);
            EngineAlarmQuery alarmQuery = new EngineAlarmQuery();
            EngineAlarmExtQuery extQuery = new EngineAlarmExtQuery();
            extQuery.setDeriveAlarmIds(query.getDeriveAlarmIds());
            extQuery.setAlarmIds(query.getAlarmIds());
            extQuery.setOrderBy(query.getOrderBy());
            if (StringUtils.isNotBlank(query.getFieldName())) {
                extQuery.setFieldName("alarm_start_time");
            }

            BeanUtil.copyProperties(query, alarmQuery);
            alarmQuery.setOrgIds(query.getOrgs());
            alarmQuery.setCleanFlag(getAlarmClearFlag(query.getDelFlag()));
            alarmQuery.setCreateTimeGt(transferTime(query.getStartTimeLong()));
            alarmQuery.setCreateTimeLt(transferTime(query.getEndTimeLong()));
            alarmQuery.setAlarmDescLike(query.getKeyword());
            if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                alarmQuery.setOrgId(null);
            }

            if (Objects.nonNull(query.getFaultType())) {
                if (query.getFaultType() == FaultTypeEnum.SYSTEM_ALARM.code()) {
                    alarmQuery.setAlarmTypes(Lists.newArrayList(FaultTypeEnum.COLLECTOR_OFFLINE.code()));
                } else if (query.getFaultType() == FaultTypeEnum.ILLEGAL_DEVICE_ACCESS.code()) {
                    alarmQuery.setAlarmTypes(Lists.newArrayList(FaultTypeEnum.ILLEGAL_DEVICE_ACCESS.code()));
                    if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                        alarmQuery.getOrgIds().add(0);
                    }
                } else if (query.getFaultType() == FaultTypeEnum.DEVICE_PORT_STATUS_ALARM.code()) {
                    // 端口设备告警
                    List<Integer> alarmTypes = Lists.newArrayList(FaultTypeEnum.DEVICE_PORT_STATUS_ALARM.code());
                    alarmTypes.add(FaultTypeEnum.DEVICE_PORT_WORKING_MODE_ALARM.code());
                    alarmQuery.setAlarmTypes(alarmTypes);
                    if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                        alarmQuery.getOrgIds().add(0);
                    }
                } else {
                    alarmQuery.setAlarmTypes(Lists.newArrayList(query.getFaultType()));
                }
            }
            PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
            PageList<EngineAlarmPO> pageList = engineAlarmServiceHandle.selectBySelective(alarmQuery, extQuery, pageBounds);
            if (CollectionUtils.isEmpty(pageList)) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
            }
            Map<Integer, String> orgNameCacheMap = engineAlarmServiceHandle.getOrgMap();
            Paginator paginator = pageList.getPaginator();
            List<EngineAlarmVo> engineAlarmAll = pageList.stream().map(engineAlarmPO -> {
                EngineAlarmVo alarmVo = new EngineAlarmVo();
                engineAlarmServiceHandle.copyProperty(alarmVo, engineAlarmPO);
                if (Objects.nonNull(engineAlarmPO.getOrgId())) {
                    alarmVo.setOrgName(orgNameCacheMap.get(engineAlarmPO.getOrgId()));
                }
                return alarmVo;
            }).collect(Collectors.toList());
            return new PageList(engineAlarmAll, paginator);
        } catch (Exception e) {
            logger.error("EngineAlarmRepositoryImpl query error = > ", e);
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
    }

    @Override
    public PageList<EngineAlarmVo> clearPage(FaultBigVersionQuery query) {
        try {
            alarmSort(query);
            EngineAlarmExtQuery extQuery = new EngineAlarmExtQuery();
            EngineAlarmQuery alarmQuery = new EngineAlarmQuery();
            alarmQuery.setOrgIds(query.getOrgs());
            alarmQuery.setCleanFlag(AlarmClearFlagType.CLEAR.getCode());
            extQuery.setFieldName(query.getFieldName());
            extQuery.setOrderBy(query.getOrderBy());

            alarmQuery.setCreateTimeGt(transferTime(query.getStartTimeLong()));
            alarmQuery.setCreateTimeLt(transferTime(query.getEndTimeLong()));
            if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
                alarmQuery.setOrgId(null);
            }

            return engineAlarmServiceHandle.queryClearData(alarmQuery, extQuery, query.getPageNo(), query.getPageSize());
        } catch (Exception e) {
            logger.error("EngineAlarmRepositoryImpl query error = > ", e);
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
    }

    @Override
    public List<Integer> findEventIdByAlarmId(Integer alarmId, List<Integer> bizDataIds, Integer recoveryed) {
        return engineAlarmServiceHandle.findEventIdByAlarmId(alarmId, bizDataIds, recoveryed);
    }

    @Override
    public void updateEngineAlarmClearFlagById(List<Integer> ids, Integer type) {
        faultExtMapper.updateEngineAlarmClearFlagById(ids, type);
        faultExtMapper.updateEngineAlarmDeriveClearFlagById(ids, type);
    }

    @Override
    public void updateEngineRouteAlarmClearFlagById(List<Integer> ids, Integer type) {
        faultExtMapper.updateEngineRouteAlarmClearFlagById(ids, type);
    }

    @Override
    public void updateAlarmDeriveData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition) {
        engineAlarmDeriveMapper.updateByPrimaryKeyBySelective(alarmDerivePO, queryCondition);
    }

    @Override
    public void updateAlarmDeriveHisData(EngineAlarmDerivePO alarmDerivePO, EngineAlarmDeriveQuery queryCondition) {
        engineAlarmDeriveMapper.updateByPrimaryKeyBySelectiveHis(alarmDerivePO, queryCondition);
    }

    @Override
    public List<EngineAlarmProPo> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults, List<Integer> dataSources) {

        return engineAlarmServiceHandle.getAlarmPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults);
    }

    @Override
    public List<ProbeTaskAlarmPo> queryTaskNumCode(List<Integer> taskIds) {
        return faultExtMapper.queryTaskNumCode(taskIds);
    }

    @Override
    public List<ProbeSysDialTaskDestIpNamePo> querySysDialTaskDestIpNameByTaskId(Set<Integer> taskIds) {
        return faultExtMapper.querySysDialTaskDestIpNameByTaskId(taskIds);
    }

    @Override
    public ProbeSysDialTaskDestIpNamePo getSysDialConfigTaskByTaskId(Integer taskId) {
        return faultExtMapper.getSysDialConfigTaskByTaskId(taskId);
    }

    @Override
    public EngineAlarmPO selectDataById(Integer alarmId) {
        EngineAlarmPO alarmPO = engineAlarmServiceHandle.selectByPrimaryKey(alarmId);
        if (Objects.isNull(alarmPO)) {
            return null;
        }
        return alarmPO;
    }

    @Override
    public List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(Integer routeId) {
        return faultExtMapper.queryEngineLinkRouteDataByLinkId(routeId);
    }

    @Override
    public List<EngineLinkPo> queryEngineLinkDataByLinkId(List<Integer> routeIdAll) {
        return faultExtMapper.queryEngineLinkDataByLinkId(routeIdAll);
    }

    @Override
    public List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(List<Integer> routeIds) {
        return faultExtMapper.queryEngineLinkRouteResultDataByRouteId(routeIds);
    }

    @Override
    public List<TencentReport> queryTencentReportByIds(List<Integer> reportIds) {
        List<EngineAlarmPO> engineAlarmPOS = engineAlarmServiceHandle.queryByPrimaryKey(reportIds);
        if (CollectionUtils.isEmpty(engineAlarmPOS)) {
            return Collections.EMPTY_LIST;
        }

        return engineAlarmPOS.stream().map(engineAlarmPO -> {
            return copyEngineAlarmPO(engineAlarmPO);
        }).collect(Collectors.toList());
    }

    @Override
    public List<TencentReport> selectEngineAlarmDeriveByAlarmId(List<Integer> reportIds, List<Integer> taskIds) {
        EngineAlarmDeriveQuery deriveQuery = new EngineAlarmDeriveQuery();
        deriveQuery.setAlarmIds(reportIds);
        // 只查询未恢复的告警信息
        deriveQuery.setRecoveryed(StatusEnum.STATUS1.code());
        deriveQuery.setBizDataIds(taskIds);
        List<EngineAlarmDerivePO> engineAlarmPOS = engineAlarmDeriveMapper.selectBySelective(deriveQuery);
        if (CollectionUtils.isEmpty(engineAlarmPOS)) {
            return Collections.EMPTY_LIST;
        }
        return engineAlarmPOS.stream().map(engineAlarmPO -> {
            return copyEngineAlarmDerivePO(engineAlarmPO);
        }).collect(Collectors.toList());
    }

    @Override
    public TencentReport selectTencentReportById(Integer reportId) {
        EngineAlarmPO alarmPO = engineAlarmServiceHandle.selectByPrimaryKey(reportId);
        if (Objects.isNull(alarmPO)) {
            return null;
        }
        return copyEngineAlarmPO(alarmPO);
    }

    @Override
    public List<ProbeSysDialTaskConfigTypePo> querySysDialTaskConfigTypeByTaskId(List<Integer> taskIds) {
        return faultExtMapper.querySysDialTaskConfigTypeByTaskId(taskIds);
    }

    private TencentReport copyEngineAlarmDerivePO(EngineAlarmDerivePO alarmPO) {
        TencentReport tencentReport = new TencentReport();
        tencentReport.setId(alarmPO.getId());
        tencentReport.setAlarmId(alarmPO.getAlarmId());
        tencentReport.setBussType(alarmPO.getAlarmType().toString());
        tencentReport.setFaultDesc(alarmPO.getAlarmDesc());
        tencentReport.setCreateTs(alarmPO.getCreateTime().intValue());
        tencentReport.setErrorTracerts("");
        tencentReport.setOrgId(alarmPO.getOrgId());
        tencentReport.setDataSource(alarmPO.getDataSource());
        tencentReport.setAlarmCauseType(alarmPO.getAlarmCauseType());
        tencentReport.setAlarmType(alarmPO.getAlarmType());
        tencentReport.setRecoveryed(alarmPO.getRecoveryed());
        tencentReport.setErrorIps(alarmPO.getAlarmIp());
        tencentReport.setErrorIpsDetail(alarmPO.getAlarmIpDetails());

        tencentReport.setEventIds(String.valueOf(alarmPO.getEventId()));
        tencentReport.setBizDataId(alarmPO.getBizDataId());

        if (Objects.nonNull(alarmPO.getAlarmStartTime())) {
            tencentReport.setFaultStarttime(DateUtil.secondToDate(alarmPO.getAlarmStartTime()));
        }
        if (Objects.nonNull(alarmPO.getAlarmEndTime())) {
            tencentReport.setFaultEndtime(DateUtil.secondToDate(alarmPO.getAlarmEndTime()));
        }

        if (Objects.nonNull(alarmPO.getRecoveryTime())) {
            tencentReport.setCbaRecoveryTime(DateUtil.secondToDate(alarmPO.getRecoveryTime()));
        }


        return tencentReport;
    }

    private TencentReport copyEngineAlarmPO(EngineAlarmPO alarmPO) {
        TencentReport tencentReport = new TencentReport();
        tencentReport.setId(alarmPO.getId());
        tencentReport.setBussType(alarmPO.getAlarmType().toString());
        tencentReport.setFaultDesc(alarmPO.getAlarmDesc());
        tencentReport.setDealStatus(alarmPO.getDealStatus());
        tencentReport.setErrorIps(alarmPO.getAlarmIpDetails());
        tencentReport.setErrorIpsDetail(alarmPO.getAlarmIpDetails());
        tencentReport.setCreateTs(alarmPO.getCreateTime().intValue());
        tencentReport.setErrorTracerts("");
        tencentReport.setOrgId(alarmPO.getOrgId());
        tencentReport.setDataSource(alarmPO.getDataSource());
        tencentReport.setAlarmCauseType(alarmPO.getAlarmCauseType());
        tencentReport.setAlarmType(alarmPO.getAlarmType());
        tencentReport.setRecoveryed(alarmPO.getRecoveryed());
        if (Objects.nonNull(alarmPO.getAlarmStartTime())) {
            tencentReport.setFaultStarttime(DateUtil.secondToDate(alarmPO.getAlarmStartTime()));
        }
        if (Objects.nonNull(alarmPO.getAlarmEndTime())) {
            tencentReport.setFaultEndtime(DateUtil.secondToDate(alarmPO.getAlarmEndTime()));
        }

        if (Objects.nonNull(alarmPO.getRecoveryTime())) {
            tencentReport.setCbaRecoveryTime(DateUtil.secondToDate(alarmPO.getRecoveryTime()));
        }
        List<EngineAlarmExtPO> engineAlarmExtResult = engineAlarmServiceHandle.selectExtErrorIpsByAlarmId(Lists.newArrayList(alarmPO.getId()));
        if (!CollectionUtils.isEmpty(engineAlarmExtResult)) {
            EngineAlarmExtPO extPO = engineAlarmExtResult.get(0);
            tencentReport.setErrorIps(extPO.getErrorIps());
            tencentReport.setErrorIpsDetail(extPO.getErrorIpsDetail());
            tencentReport.setEventIds(extPO.getEventIds());
        }
        return tencentReport;
    }

    private Integer transferTime(String dataTime) {
        if (StringUtils.isNotBlank(dataTime)) {
            return Integer.valueOf(dataTime);
        }
        return null;
    }
}
