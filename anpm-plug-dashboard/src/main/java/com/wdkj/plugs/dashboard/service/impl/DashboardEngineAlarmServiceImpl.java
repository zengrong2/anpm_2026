package com.wdkj.plugs.dashboard.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollectionUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.dashboard.dao.DashboardEngineAlarmMapper;
import com.wdkj.plugs.dashboard.repository.handle.DashboardEngineAlarmRepository;
import com.wdkj.plugs.dashboard.repository.handle.IDashboardEngineAlarmHandle;
import com.wdkj.plugs.dashboard.service.IDashboardEngineAlarmService;
import com.wdkj.plugs.dashboard.web.DashboardController;
import com.wdkj.plugs.model.bo.ComponentRealAlarmQuery;
import com.wdkj.plugs.model.bo.dashboard.DashboardEngineAlarmQuery;
import com.wdkj.plugs.model.po.DashboardComponentRealAlarmConfig;
import com.wdkj.plugs.model.po.MonitorTaskAlarmPO;
import com.wdkj.plugs.model.po.SnmpTaskGroupPo;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import com.wdkj.plugs.model.po.alarm.EngineAlarmPO;
import com.wdkj.plugs.model.to.PageRequest;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import com.wdkj.plugs.model.vo.dashboard.DashboardEngineAlarmVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.AlarmTypeEnum;
import com.wdkj.plugs.utils.enu.DataSourceEnum;
import com.wdkj.plugs.utils.enu.YesAndNoEnum;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.NULL;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/28
 * 描述：
 */
@Service
public class DashboardEngineAlarmServiceImpl implements IDashboardEngineAlarmService {

    private static Logger logger = LoggerFactory.getLogger(DashboardEngineAlarmServiceImpl.class);

    @Resource
    private DashboardEngineAlarmMapper dashboardEngineAlarmMapper;
    @Resource
    private IDashboardEngineAlarmHandle dashboardEngineAlarmHandle;

    @Autowired
    private RedisUtil redisUtil;

    private List<EngineAlarmPO> queryList(DashboardEngineAlarmQuery query) {

        List<EngineAlarmPO> pageList = new ArrayList<>();
        List<Integer> alarmTypes = Lists.newArrayList(query.getAlarmTypes());

        // 是否配置采集器告警,它不受其他的条件的影响
        if (alarmTypes.contains(AlarmTypeEnum.GATHER_OFFLINE.getValue())) {
            // 单独查询告警数据
            DashboardEngineAlarmQuery alarmQuery = DashboardEngineAlarmQuery.toNew();
            alarmQuery.setAlarmTypes(Lists.newArrayList(AlarmTypeEnum.GATHER_OFFLINE.getValue()));
            alarmQuery.setAlarmStatus(query.getAlarmStatus());
            alarmQuery.setOrgIds(query.getOrgIds());
            alarmQuery.setPageNo(query.getPageNo());
            alarmQuery.setPageSize(query.getPageSize());
            alarmQuery.setStartTimeTemp(query.getStartTimeTemp());
            alarmQuery.setEndTimeTemp(query.getEndTimeTemp());
            List<EngineAlarmPO> list = dashboardEngineAlarmHandle.selectAllBySelective(alarmQuery);
            if (!CollectionUtils.isEmpty(list)) {
                pageList.addAll(list);
            }
            query.getAlarmTypes().removeAll(Lists.newArrayList(AlarmTypeEnum.GATHER_OFFLINE.getValue()));
        }

        // 专线拥塞 不考虑 运维等级
        if (isDedicatedLineCongestion(query)) {
            // 单独查询告警数据
            DashboardEngineAlarmQuery alarmQuery = DashboardEngineAlarmQuery.toNew();
            alarmQuery.setAlarmTypes(Lists.newArrayList(AlarmTypeEnum.SPECIAL_FLOW.getValue()));
            alarmQuery.setAlarmStatus(query.getAlarmStatus());
            alarmQuery.setEngineAlarmIds(query.getSpecialEngineAlarmIds());
            alarmQuery.setOrgIds(query.getOrgIds());
            alarmQuery.setPageNo(query.getPageNo());
            alarmQuery.setPageSize(query.getPageSize());
            alarmQuery.setStartTimeTemp(query.getStartTimeTemp());
            alarmQuery.setEndTimeTemp(query.getEndTimeTemp());
            List<EngineAlarmPO> list = dashboardEngineAlarmHandle.selectAllBySelective(alarmQuery);
            if (!CollectionUtils.isEmpty(list)) {
                pageList.addAll(list);
            }
            query.getAlarmTypes().removeAll(Lists.newArrayList(AlarmTypeEnum.SPECIAL_FLOW.getValue()));
        }

        if (!CollectionUtils.isEmpty(query.getAlarmTypes()) || !CollectionUtils.isEmpty(query.getOtherAlarmTypes())) {
            // 设置一个无效的值
            if (CollectionUtils.isEmpty(query.getAlarmTypes())) {
                query.setAlarmTypes(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            }
            // 在查询其他的条件数据
            List<EngineAlarmPO> list = dashboardEngineAlarmHandle.selectAllBySelective(query);
            if (!CollectionUtils.isEmpty(list)) {
                pageList.addAll(list);
            }
        }

        int totalSize = pageList.size();
        Integer pageSize = query.getPageSize();

        if (totalSize <= pageSize) {
            return pageList;
        }
        Collections.sort(pageList, (o1, o2) -> {
            Long alarmStartTime1 = o1.getAlarmStartTime();
            Long alarmStartTime2 = o2.getAlarmStartTime();
            if (Objects.isNull(alarmStartTime1)) {
                alarmStartTime1 = 0L;
            }
            if (Objects.isNull(alarmStartTime2)) {
                alarmStartTime2 = 0L;
            }
            int result = alarmStartTime2.compareTo(alarmStartTime1);
            if (result == 0) {
                Integer id1 = o1.getId();
                Integer id2 = o2.getId();
                return id2.compareTo(id1);
            }
            return result;
        });
        return Lists.partition(pageList, pageSize).get(0);
    }


    // 专线拥塞 不考虑 运维等级
    private boolean isDedicatedLineCongestion(DashboardEngineAlarmQuery query) {
        List<Integer> alarmTypes = query.getAlarmTypes();
        return alarmTypes.contains(AlarmTypeEnum.SPECIAL_FLOW.getValue());
    }

    @Override
    public List<DashboardEngineAlarmVo> getAlarmList(DashboardEngineAlarmQuery query,Integer showRecentlyAlarmNum) {
        Integer pageSize = query.getPageSize();
        query.setPageNo(1);
        /*if (!CollectionUtils.isEmpty(query.getOrgIds())) {
            query.getOrgIds().add(0);
        }*/
        // 查询分组信息 不能直接查询 engine_alarm 表中的 group_id 字段，这个不是 我们平台系统的分组信息
        // 1、先查询出分组的任务（拨测、中继、专线）
        // 2、通过任务ID再去 engine_alarm_derive 表中查询 alarm_id 信息
        // 3、然后在查询 alarm_id 去查询 engine_alarm 表的信息。
        if(null == query.getStartTimeTemp() && null == query.getEndTimeTemp()){
            //默认查询最近一周的实时告警
            String dashboardRealAlarmQueryTimeVal = dashboardEngineAlarmMapper.getDashboardRealAlarmQueryTimeByKey(BaseConstant.DASHBOARD_REAL_ALARM_QUERY_TIME);
            Integer dashboardRealAlarmQueryTime = BaseConstant.FIGURE_7;
            if(StringUtils.isNotBlank(dashboardRealAlarmQueryTimeVal)){
                dashboardRealAlarmQueryTime = Integer.parseInt(dashboardRealAlarmQueryTimeVal);
            }
            Date now = new Date();
            Long startTimeLong = null;
            Long endTimeLong = null;
            try {
                dashboardRealAlarmQueryTime = dashboardRealAlarmQueryTime - BaseConstant.FIGURE_1;
                String startTime = DateUtil.getAddOfSubDate(now, BaseConstant.FIGURE_3, -dashboardRealAlarmQueryTime);
                String endTime = DateUtil.getAddOfSubDate(now, BaseConstant.FIGURE_3, BaseConstant.FIGURE_1);
                startTimeLong = DateUtil.dateToStampTwo(startTime + " 00:00:00");
                endTimeLong = DateUtil.dateToStampTwo(endTime + " 00:00:00");
            } catch (Exception e) {

            }
            query.setStartTimeTemp(startTimeLong);
            query.setEndTimeTemp(endTimeLong);
        }
        queryTaskIdByGroupId(query,showRecentlyAlarmNum);
        List<EngineAlarmPO> pageList = queryList(query);
        if (CollectionUtils.isEmpty(pageList)) {
            return Collections.EMPTY_LIST;
        }
        Collections.sort(pageList, (o1, o2) -> {
            Integer recoveryed = o1.getRecoveryed();
            Integer recoveryed2 = o2.getRecoveryed();
            if (Objects.isNull(recoveryed)) {
                recoveryed = -1;
            }
            if (Objects.isNull(recoveryed2)) {
                recoveryed2 = -1;
            }
            recoveryed = convertRecoveryed(recoveryed);
            recoveryed2 = convertRecoveryed(recoveryed2);
            return recoveryed2.compareTo(recoveryed);
        });
        // 过掉专线的数据（中断、劣化等数据）
        // 这个数据需要显示出来
        List<EngineAlarmPO> page = pageList.stream().filter(engineAlarmPO -> {
            Integer dataSource = engineAlarmPO.getDataSource();
            if (Objects.isNull(dataSource)) {
                dataSource = 0;
            }
            // 7 、13、12
            Integer alarmType = engineAlarmPO.getAlarmType();
            if (Objects.isNull(alarmType)) {
                alarmType = -1;
            }
            if (DataSourceEnum.SPECIAL_PROBE.code() == dataSource) {
                return alarmType > AlarmTypeEnum.DEGRADATION.getValue();
            }
            return true;
        }).collect(Collectors.toList());

        if (CollectionUtil.isEmpty(page)) {
            return Collections.EMPTY_LIST;
        }
        // 去前面的 pageSize 条数据
        if (page.size() > pageSize) {
            List<List<EngineAlarmPO>> partition = Lists.partition(page, pageSize);
            page = partition.get(0);
        }

        // 这里吧ID查询出来， 后面还需要单独查询告警的其他的数据信息
        // 路由波动数据ID
        // 其他告警的数据ID
        List<Integer> alarmIdList = Lists.newLinkedList();

        for (EngineAlarmPO engineAlarmPO : page) {
            alarmIdList.add(engineAlarmPO.getId());
        }

        // 网络告警数据
        final Map<Integer, EngineAlarmExtPO> engineAlarmExtCacheMap = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(alarmIdList)) {
            List<EngineAlarmExtPO> alarmExtAll = dashboardEngineAlarmHandle.selectExtByAlarmId(alarmIdList);
            alarmExtAll = alarmExtAll.stream().collect(
                    Collectors.collectingAndThen(Collectors.toCollection(
                            () -> new TreeSet<>(Comparator.comparing(p -> p.getAlarmId()))), ArrayList::new)
            );

            if (!CollectionUtils.isEmpty(alarmExtAll)) {
                engineAlarmExtCacheMap.putAll(
                        alarmExtAll.stream().collect(Collectors.toMap(EngineAlarmExtPO::getAlarmId, t -> t)));
            }
        }
        // 查询其他的数据
        DashboardEngineAlarmRepository alarmRepository = new DashboardEngineAlarmRepository(dashboardEngineAlarmMapper);
        List<DashboardEngineAlarmVo> engineAlarmVos = page.stream().map(engineAlarmPO -> {
            DashboardEngineAlarmVo result = new DashboardEngineAlarmVo();
            BeanUtil.copyProperties(engineAlarmPO, result);
            result.setRecoveryed(engineAlarmPO.getRecoveryed());
            result.setFaultType(engineAlarmPO.getAlarmType());
            result.setDataSource(engineAlarmPO.getDataSource());
            result.setId(engineAlarmPO.getId());
            result.setReportState(engineAlarmPO.getRecoveryed());

            result.setFaultDesc(StringUtils.defaultIfBlank(engineAlarmPO.getAlarmDesc(), ""));
            if (Objects.nonNull(engineAlarmPO.getAlarmStartTime())) {
                result.setFaultStarttime(DateUtil.secondToDate(engineAlarmPO.getAlarmStartTime()));
                result.setAlarmStartTime(engineAlarmPO.getAlarmStartTime());
            }
            if (Objects.nonNull(engineAlarmPO.getRecoveryTime())) {
                result.setFaultEndtime(DateUtil.secondToDate(engineAlarmPO.getRecoveryTime()));
            }
            if (Objects.nonNull(engineAlarmPO.getDealDuration())) {
                result.setDealDuration(DateUtil.secondToTime(engineAlarmPO.getDealDuration()));
            }
            EngineAlarmExtPO alarmExtPO = engineAlarmExtCacheMap.get(engineAlarmPO.getId());
            if (alarmExtPO != null) {
                result.setBizDataId(alarmExtPO.getBizDataId());
                result.setLinkIds(alarmExtPO.getLinkIds());
                if (NULL.equals(alarmExtPO.getErrorIps())) {
                    result.setErrorIps("");
                } else {
                    result.setErrorIps(StringUtils.defaultIfBlank(alarmExtPO.getErrorIps(), ""));
                }
            }
            alarmRepository.handle(result);

            return result;
        }).collect(Collectors.toList());
        return engineAlarmVos;
    }

    @Override
    public Map<String, Object> getFaultListByQuery(ComponentRealAlarmQuery query, List<Integer> orgIds) {
        Map<String, Object> map = new HashMap<>(12);
        List<DashboardComponentRealAlarmConfig> componentRealAlarmConfigs = new ArrayList<>();
        if (null != query.getComponentId()) {
            componentRealAlarmConfigs = dashboardEngineAlarmMapper.findComponentRealAlarmConfigByComponentId(query.getComponentId());
            if (CollectionUtils.isEmpty(componentRealAlarmConfigs)) {
                return map;
            }
        } else {
            if (CollectionUtils.isEmpty(query.getComponentRealAlarmConfigs())) {
                return map;
            }
            componentRealAlarmConfigs = query.getComponentRealAlarmConfigs();
            componentRealAlarmConfigs.forEach(item -> {
                item.setGroupIds(query.getGroupIds());
            });
        }
        for (DashboardComponentRealAlarmConfig componentRealAlarmConfig : componentRealAlarmConfigs) {
            if (0 == componentRealAlarmConfig.getType()) {
                DashboardEngineAlarmQuery horizontalRollQuery = handleAlarmListQueryParam(orgIds, componentRealAlarmConfig);
                horizontalRollQuery.setPageNo(1);
                List<DashboardEngineAlarmVo> horizontalRollAlarmListData = Collections.EMPTY_LIST;
                if (Objects.nonNull(componentRealAlarmConfig.getShowType()) && componentRealAlarmConfig.getShowType() == YesAndNoEnum.NO.code()) {
                    horizontalRollAlarmListData = getAlarmList(horizontalRollQuery,componentRealAlarmConfig.getShowRecentlyAlarmNum());
                }
                map.put("alarmListData", horizontalRollAlarmListData);
                map.put("alarmListShowType", componentRealAlarmConfig.getShowType());
            } else if (1 == componentRealAlarmConfig.getType()) {
                DashboardEngineAlarmQuery alarmListQuery = handleAlarmListQueryParam(orgIds, componentRealAlarmConfig);
                alarmListQuery.setPageNo(1);
                List<DashboardEngineAlarmVo> alarmListData = Collections.EMPTY_LIST;
                if (Objects.nonNull(componentRealAlarmConfig.getShowType()) && componentRealAlarmConfig.getShowType() == YesAndNoEnum.NO.code()) {
                    alarmListData = getAlarmList(alarmListQuery,componentRealAlarmConfig.getShowRecentlyAlarmNum());
                }
                map.put("horizontalRollAlarmListData", alarmListData);
                map.put("horizontalShowType", componentRealAlarmConfig.getShowType());
            }
        }
        return map;
    }


    @Override
    public Map<String, Object> getFaultListByQueryTemp(ComponentRealAlarmQuery query, List<Integer> orgIds,Boolean saveCache) {
        Map<String, Object> map = new HashMap<>(12);
        List<DashboardComponentRealAlarmConfig> componentRealAlarmConfigs = new ArrayList<>();
        if (null != query.getComponentId()) {
            componentRealAlarmConfigs = dashboardEngineAlarmMapper.findComponentRealAlarmConfigByComponentId(query.getComponentId());
            if (CollectionUtils.isEmpty(componentRealAlarmConfigs)) {
                return map;
            }
        } else {
            if (CollectionUtils.isEmpty(query.getComponentRealAlarmConfigs())) {
                return map;
            }
            componentRealAlarmConfigs = query.getComponentRealAlarmConfigs();
            componentRealAlarmConfigs.forEach(item -> {
                item.setGroupIds(query.getGroupIds());
            });
        }
        Date now = new Date();
        for (DashboardComponentRealAlarmConfig componentRealAlarmConfig : componentRealAlarmConfigs) {
            if (0 == componentRealAlarmConfig.getType()) {
                DashboardEngineAlarmQuery horizontalRollQuery = handleAlarmListQueryParam(orgIds, componentRealAlarmConfig);
                horizontalRollQuery.setPageNo(1);
                List<DashboardEngineAlarmVo> horizontalRollAlarmListData = new ArrayList<>();
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getFaultListByQuery", horizontalRollQuery, componentRealAlarmConfig.getShowRecentlyAlarmNum());
                if (Objects.nonNull(componentRealAlarmConfig.getShowType()) && componentRealAlarmConfig.getShowType() == YesAndNoEnum.NO.code()) {
                    Object redisData = redisUtil.getCompressed(cacheKey);
                    List<DashboardEngineAlarmVo> cacheData = new ArrayList<>();
                    if(null != redisData){
                        cacheData = ObjectConvertToVarietyUtil.toList(redisData,DashboardEngineAlarmVo.class);
                    }
                    if(saveCache){
                        if(CollectionUtils.isEmpty(cacheData)){
                            horizontalRollQuery.setStartTimeTemp(null);
                            horizontalRollQuery.setEndTimeTemp(null);
                        }else{
                            Long startTimeTemp = DateUtil.dateToStampTwo(DateUtil.currDataAddReduceHMSNum(now, 2, -3));
                            Long endTimeTemp = DateUtil.dateToStampTwo(DateUtil.getTimeStr(now));
                            horizontalRollQuery.setStartTimeTemp(startTimeTemp);
                            horizontalRollQuery.setEndTimeTemp(endTimeTemp);
                        }
                        List<DashboardEngineAlarmVo> latestHorizontalRollAlarmListData = getAlarmList(horizontalRollQuery,componentRealAlarmConfig.getShowRecentlyAlarmNum());
                        handleLatestAndCacheData(componentRealAlarmConfig, latestHorizontalRollAlarmListData, horizontalRollAlarmListData, cacheData);
                        redisUtil.saveRedisData(cacheKey, horizontalRollAlarmListData, 60*10);// 保存10分钟 = 10 * 60 = 600秒
                    }else{
                        if(!CollectionUtils.isEmpty(cacheData)){
                            horizontalRollAlarmListData.addAll(cacheData);
                        }
                    }
                }
                map.put("alarmListData", horizontalRollAlarmListData);
                map.put("alarmListShowType", componentRealAlarmConfig.getShowType());// 30分钟
            } else if (1 == componentRealAlarmConfig.getType()) {
                DashboardEngineAlarmQuery alarmListQuery = handleAlarmListQueryParam(orgIds, componentRealAlarmConfig);
                alarmListQuery.setPageNo(1);
                List<DashboardEngineAlarmVo> alarmListData = new ArrayList<>();
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getFaultListByQuery", alarmListQuery, componentRealAlarmConfig.getShowRecentlyAlarmNum());
                if (Objects.nonNull(componentRealAlarmConfig.getShowType()) && componentRealAlarmConfig.getShowType() == YesAndNoEnum.NO.code()) {
                    Object redisData = redisUtil.getCompressed(cacheKey);
                    List<DashboardEngineAlarmVo> cacheData = new ArrayList<>();
                    if(null != redisData){
                        cacheData = ObjectConvertToVarietyUtil.toList(redisData,DashboardEngineAlarmVo.class);
                    }
                    if(saveCache){
                        if(CollectionUtils.isEmpty(cacheData)){
                            alarmListQuery.setStartTimeTemp(null);
                            alarmListQuery.setEndTimeTemp(null);
                        }else{
                            Long startTimeTemp = DateUtil.dateToStampTwo(DateUtil.currDataAddReduceHMSNum(now, 2, -3));
                            Long endTimeTemp = DateUtil.dateToStampTwo(DateUtil.getTimeStr(now));
                            alarmListQuery.setStartTimeTemp(startTimeTemp);
                            alarmListQuery.setEndTimeTemp(endTimeTemp);
                        }
                        List<DashboardEngineAlarmVo> latestHorizontalRollAlarmListData = getAlarmList(alarmListQuery,componentRealAlarmConfig.getShowRecentlyAlarmNum());
                        handleLatestAndCacheData(componentRealAlarmConfig, latestHorizontalRollAlarmListData, alarmListData, cacheData);
                        redisUtil.saveRedisData(cacheKey, alarmListData, 60*10); // 保存10分钟 = 10 * 60 = 600秒
                    }else{
                        if(!CollectionUtils.isEmpty(cacheData)){
                            alarmListData.addAll(cacheData);
                        }
                    }
                }
                map.put("horizontalRollAlarmListData", alarmListData);
                map.put("horizontalShowType", componentRealAlarmConfig.getShowType());
            }
        }
        return map;
    }

    /**
     * 处理最新数据和缓存数据的合并
     * @param componentRealAlarmConfig
     * @param latestHorizontalRollAlarmListData
     * @param horizontalRollAlarmListData
     * @param cacheData
     */
    private void handleLatestAndCacheData(DashboardComponentRealAlarmConfig componentRealAlarmConfig, List<DashboardEngineAlarmVo> latestHorizontalRollAlarmListData, List<DashboardEngineAlarmVo> horizontalRollAlarmListData, List<DashboardEngineAlarmVo> cacheData) {
        int showNum = componentRealAlarmConfig.getShowRecentlyAlarmNum();
        if (CollectionUtils.isEmpty(latestHorizontalRollAlarmListData)) {
            // 实时为空：直接从缓存取最多 showNum 条（若缓存为空则什么也不加）
            horizontalRollAlarmListData.addAll(takeTopFromCache(cacheData, showNum));
        } else {
            // 实时不为空
            if (latestHorizontalRollAlarmListData.size() >= showNum) {
                // 实时足够：取前 showNum 条（保留源顺序或按需 limit）
                horizontalRollAlarmListData.addAll(latestHorizontalRollAlarmListData.stream().limit(showNum).collect(Collectors.toList()));
            } else {
                // 实时不足：先添加全部实时，再从缓存补齐
                horizontalRollAlarmListData.addAll(latestHorizontalRollAlarmListData);
                int remaining = showNum - latestHorizontalRollAlarmListData.size();
                horizontalRollAlarmListData.addAll(takeTopFromCache(cacheData, remaining));
            }
        }
    }


    // Java
// 简化后的实现（放在同一类中）
    private List<DashboardEngineAlarmVo> takeTopFromCache(List<DashboardEngineAlarmVo> cacheData, int limit) {
        if (CollectionUtils.isEmpty(cacheData) || limit <= 0) {
            return Collections.emptyList();
        }
        return cacheData.stream().sorted(Comparator.comparing(DashboardEngineAlarmVo::getAlarmStartTime, Comparator.nullsLast(Comparator.naturalOrder()))
                        .reversed()).limit(limit).collect(Collectors.toList());
    }
    /**
     * 处理查询实体类参数
     *
     * @param orgIds
     * @param componentRealAlarmConfig
     * @return
     */
    private DashboardEngineAlarmQuery handleAlarmListQueryParam(List<Integer> orgIds, DashboardComponentRealAlarmConfig componentRealAlarmConfig) {
        DashboardEngineAlarmQuery alarmListQuery = new DashboardEngineAlarmQuery();
        alarmListQuery.setOrgIds(orgIds);
        alarmListQuery.setPageSize(componentRealAlarmConfig.getShowRecentlyAlarmNum());
        if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(componentRealAlarmConfig.getGroupIds())) {
            alarmListQuery.setGroupIds(ListUtils.StringToList(componentRealAlarmConfig.getGroupIds()));
        }
        List<Integer> maintainLevels = new ArrayList<>();//运维等级集合
        List<Integer> alarmTypes = new ArrayList<>();//告警类型集合
        List<Integer> alarmStatus = new ArrayList<>();//告警状态集合
        List<Integer> otherAlarmTypes = new ArrayList<>();//其他告警类型集合
        if (0 == componentRealAlarmConfig.getMaintainLevelOne()) {
            maintainLevels.add(1);
        }
        if (0 == componentRealAlarmConfig.getMaintainLevelTwo()) {
            maintainLevels.add(2);
        }
        if (0 == componentRealAlarmConfig.getMaintainLevelThree()) {
            maintainLevels.add(3);
        }
        if (0 == componentRealAlarmConfig.getAlarmTypeBroken()) {
            alarmTypes.add(1);
        }
        if (0 == componentRealAlarmConfig.getAlarmTypeDelay()) {
            alarmTypes.add(2);
        }
        if (0 == componentRealAlarmConfig.getAlarmTypePackLoss()) {
            alarmTypes.add(3);
        }
        // 告警类型专线拥塞
        if (0 == componentRealAlarmConfig.getAlarmTypeSpecialCongestion()) {
            alarmTypes.add(9);
        }
        // 告警类型端口拥塞
        if (0 == componentRealAlarmConfig.getAlarmTypePortCongestion()) {
            alarmTypes.add(10);
        }
        // 告警类型采集器离线
        if (0 == componentRealAlarmConfig.getAlarmTypeGetherOffline()) {
            alarmTypes.add(11);
        }
        // 告警类型端口监控
        if (0 == componentRealAlarmConfig.getAlarmTypePortMonitoring()) {
//            alarmTypes.add(13);
            otherAlarmTypes.add(13);
        }


        if (0 == componentRealAlarmConfig.getAlarmRecoverStatus()) {
            alarmStatus.add(0);
        }
        if (0 == componentRealAlarmConfig.getAlarmNoRecoverStatus()) {
            alarmStatus.add(1);
        }
        if (CollectionUtils.isEmpty(maintainLevels)) {
            maintainLevels.add(BaseConstant.FIGURE_INVALID);
        }

        if (CollectionUtils.isEmpty(alarmTypes)) {
            alarmTypes.add(BaseConstant.FIGURE_INVALID);
        }

        if (CollectionUtils.isEmpty(alarmStatus)) {
            alarmStatus.add(BaseConstant.FIGURE_INVALID);
        }

        alarmListQuery.setMaintainLevels(maintainLevels);
        alarmListQuery.setAlarmTypes(alarmTypes);
        alarmListQuery.setAlarmStatus(alarmStatus);
        alarmListQuery.setOtherAlarmTypes(otherAlarmTypes);
        return alarmListQuery;
    }


    private Integer convertRecoveryed(Integer recoveryed) {
        recoveryed = AlarmTypeEnum.ROUTE_CHANGE.getValue() == recoveryed ||
//                AlarmTypeEnum.GATHER_OFFLINE.getValue() == recoveryed ||
                AlarmTypeEnum.ILLEGAL_DEVICE_ACCESS.getValue() == recoveryed
//               || AlarmTypeEnum.DEVICE_PORT_STATUS_ALARM.getValue() == recoveryed
                ? -1 : recoveryed;
        return recoveryed;
    }

    private void queryTaskIdByGroupIdTemp(DashboardEngineAlarmQuery query) {
        if (CollectionUtils.isEmpty(query.getGroupIds()) && CollectionUtils.isEmpty(query.getMaintainLevels())) {
            return;
        }
        // 任务
        List<Integer> dialTaskIds = new ArrayList<>(30);
        List<Integer> snmpTaskIds = new ArrayList<>(30);
        List<Integer> specTaskIds = new ArrayList<>(30);
        List<Integer> postIds = new ArrayList<>(30);
        List<Integer> devIds = new ArrayList<>(30);


        if (query.getAlarmTypes().contains(AlarmTypeEnum.BREAK.getValue()) ||
                query.getAlarmTypes().contains(AlarmTypeEnum.DELAY.getValue()) ||
                query.getAlarmTypes().contains(AlarmTypeEnum.PACKET_LOSS.getValue())) {

            List<Integer> taskIds = dashboardEngineAlarmMapper.selectDialTaskIdByGroupId(query.getGroupIds(), query.getMaintainLevels());
            if (!CollectionUtils.isEmpty(taskIds)) {
                dialTaskIds.addAll(taskIds);
            }


            if (!CollectionUtils.isEmpty(query.getGroupIds())) {

                List<SnmpTaskGroupPo> snmpTaskGroupPos = dashboardEngineAlarmMapper.selectSnmpTaskIdByGroupId(query.getGroupIds(), query.getMaintainLevels());
                if (!CollectionUtils.isEmpty(snmpTaskGroupPos)) {
                    snmpTaskGroupPos.stream().forEach(snmpTaskGroupPo -> {
                        String groupPoGroupIds = snmpTaskGroupPo.getGroupIds();
                        if (StringUtils.isNotBlank(groupPoGroupIds)) {
                            List<Integer> groupIdToInt = ListUtils.StringToList(groupPoGroupIds);
                            for (Integer gid : groupIdToInt) {
                                if (query.getGroupIds().contains(gid)) {
                                    snmpTaskIds.add(snmpTaskGroupPo.getId());
                                }
                            }
                        }
                    });
                }
            }else{
                List<SnmpTaskGroupPo> snmpTaskGroupPos = dashboardEngineAlarmMapper.selectSnmpTaskIdByGroupId(query.getGroupIds(), query.getMaintainLevels());
                if (!CollectionUtils.isEmpty(snmpTaskGroupPos)) {
                    /*snmpTaskGroupPos.stream().forEach(snmpTaskGroupPo -> {
                        if (!snmpTaskIds.contains(snmpTaskGroupPo.getId())) {
                            snmpTaskIds.add(snmpTaskGroupPo.getId());
                        }
                    });*/
                    List<Integer> dbSnmpTaskIds = snmpTaskGroupPos.stream().map(snmpTaskGroupPo->snmpTaskGroupPo.getId()).distinct().collect(Collectors.toList());
                    if(!CollectionUtils.isEmpty(dbSnmpTaskIds)){
                        snmpTaskIds.addAll(dbSnmpTaskIds);
                    }
                }
            }
        }


        // 专线拥塞告警
        if (query.getAlarmTypes().contains(AlarmTypeEnum.SPECIAL_FLOW.getValue())) {
            // 只选择专线拥塞。并且分组没有选择。
            if (!CollectionUtils.isEmpty(query.getGroupIds())) {
                List<Integer> specdataIds = dashboardEngineAlarmMapper.selectSpecDataTaskIdByGroupId(query.getGroupIds());
                if (!CollectionUtils.isEmpty(specdataIds)) {
                    specTaskIds.addAll(specdataIds);
                }

                if (CollectionUtils.isEmpty(specTaskIds)) {
                    query.setSpecialEngineAlarmIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
                }
            }


        }

        // 端口流量告警
        // 查询设备信息通过分组和运维等级
        if (query.getAlarmTypes().contains(AlarmTypeEnum.SPECIAL_INTER_FLOW.getValue())) {
            postIds = dashboardEngineAlarmMapper.selectDevicePostIdByGroupId(query.getGroupIds(), query.getMaintainLevels());
        }

        // 端口监控查询
        if (query.getOtherAlarmTypes().contains(AlarmTypeEnum.DEVICE_PORT_STATUS_ALARM.getValue())) {
            devIds = dashboardEngineAlarmMapper.selectDeviceDeviceIdByGroupId(query.getGroupIds(), query.getMaintainLevels());
        }


        List<Integer> alarmIds = new ArrayList<>(50);
        // 拨测告警
        if (!CollectionUtils.isEmpty(dialTaskIds)) {
            // 设置拨测任务的告警ID
            query.setDialConfigTaskIds(dialTaskIds);
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByTaskId(dialTaskIds, BaseConstant.FIGURE_0, query.getAlarmTypes());
            if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                alarmIds.addAll(engineAlarmIds);
            }
        }


        // 中继告警
        if (!CollectionUtils.isEmpty(snmpTaskIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByTaskId(snmpTaskIds, BaseConstant.FIGURE_1, query.getAlarmTypes());
            if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                alarmIds.addAll(engineAlarmIds);
            }
        }

        // 专线告警
        if (!CollectionUtils.isEmpty(specTaskIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByTaskId(specTaskIds, BaseConstant.FIGURE_5, query.getAlarmTypes());
            if (!CollectionUtils.isEmpty(engineAlarmIds)) {
//                alarmIds.addAll(engineAlarmIds);
                query.setSpecialEngineAlarmIds(engineAlarmIds);
            }
        }


        // 端口监控告警
        if (!CollectionUtils.isEmpty(devIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            if (query.getOtherAlarmTypes().contains(AlarmTypeEnum.DEVICE_PORT_STATUS_ALARM.getValue())) {
                List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByPostChange(devIds, Lists.newArrayList(13));
                if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                    alarmIds.addAll(engineAlarmIds);
                }
            }

        }

        // 端口拥塞告警
        if (!CollectionUtils.isEmpty(postIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            if (query.getAlarmTypes().contains(AlarmTypeEnum.SPECIAL_INTER_FLOW.getValue())) {
                List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByPostId(postIds, Lists.newArrayList(10));
                if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                    alarmIds.addAll(engineAlarmIds);
                }
            }
        }


        if (CollectionUtils.isEmpty(alarmIds)) {
            // 设置无效的值
            query.setEngineAlarmIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
        } else {
            query.setEngineAlarmIds(alarmIds);
        }
    }


    private void queryTaskIdByGroupId(DashboardEngineAlarmQuery query,Integer showRecentlyAlarmNum) {
        if (CollectionUtils.isEmpty(query.getGroupIds()) && CollectionUtils.isEmpty(query.getMaintainLevels())) {
            return;
        }
        Integer lastShowRecentlyAlarmNum = null != showRecentlyAlarmNum?showRecentlyAlarmNum*2:10;
        // 异步执行
        //查询拨测任务ids
        CompletableFuture<List<Integer>> dialTaskIdsFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            if (query.getAlarmTypes().contains(AlarmTypeEnum.BREAK.getValue()) || query.getAlarmTypes().contains(AlarmTypeEnum.DELAY.getValue()) || query.getAlarmTypes().contains(AlarmTypeEnum.PACKET_LOSS.getValue())) {
                /*List<Integer> taskIds = dashboardEngineAlarmMapper.selectDialTaskIdByGroupId(query.getGroupIds(), query.getMaintainLevels());*/
                List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByDialTask(query.getGroupIds(), query.getMaintainLevels(), BaseConstant.FIGURE_0, query.getAlarmTypes(),lastShowRecentlyAlarmNum, query.getStartTimeTemp(), query.getEndTimeTemp());
                logger.info("查询拨测任务耗时=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                    return engineAlarmIds;
                }
            }
            return Collections.emptyList();
        });
        //查询中继任务ids
        CompletableFuture<List<Integer>> snmpTaskIdsFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            if (query.getAlarmTypes().contains(AlarmTypeEnum.BREAK.getValue()) || query.getAlarmTypes().contains(AlarmTypeEnum.DELAY.getValue()) || query.getAlarmTypes().contains(AlarmTypeEnum.PACKET_LOSS.getValue())) {
                /*List<SnmpTaskGroupPo> snmpTaskGroupPos = dashboardEngineAlarmMapper.selectSnmpTaskIdByGroupId(query.getGroupIds(), query.getMaintainLevels());
                logger.info("查询中继任务耗时=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(snmpTaskGroupPos)) {
                    if (!CollectionUtils.isEmpty(query.getGroupIds())) {
                        Set<Integer> groupIdSet = new HashSet<>(query.getGroupIds());
                        List<Integer> satisfySnmpTaskIds = snmpTaskGroupPos.stream().filter(po -> StringUtils.isNotBlank(po.getGroupIds()))
                                .filter(po -> {
                                    List<Integer> groupIdToInt = ListUtils.StringToList(po.getGroupIds());
                                    return groupIdToInt.stream().anyMatch(groupIdSet::contains);
                                }).map(SnmpTaskGroupPo::getId).collect(Collectors.toList());
                        return satisfySnmpTaskIds;
                    }else{
                        List<Integer> dbSnmpTaskIds = snmpTaskGroupPos.stream().map(snmpTaskGroupPo->snmpTaskGroupPo.getId()).distinct().collect(Collectors.toList());
                        return dbSnmpTaskIds;
                    }
                }*/
                List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdBySnmpRepeatTask(query.getGroupIds(), query.getMaintainLevels(), BaseConstant.FIGURE_1, query.getAlarmTypes(),lastShowRecentlyAlarmNum,query.getStartTimeTemp(), query.getEndTimeTemp());
                logger.info("查询中继任务耗时=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                    return engineAlarmIds;
                }
            }
            return Collections.emptyList();
        });

        //专线拥塞告警
        CompletableFuture<List<Integer>> specTaskIdsFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            if (query.getAlarmTypes().contains(AlarmTypeEnum.SPECIAL_FLOW.getValue())) {
                // 只选择专线拥塞。并且分组没有选择。
                if (!CollectionUtils.isEmpty(query.getGroupIds())) {
                    /*List<Integer> specdataIds = dashboardEngineAlarmMapper.selectSpecDataTaskIdByGroupId(query.getGroupIds());*/
                    List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdBySpecialDataTask(query.getGroupIds(), query.getMaintainLevels(), BaseConstant.FIGURE_5, query.getAlarmTypes(),lastShowRecentlyAlarmNum, query.getStartTimeTemp(), query.getEndTimeTemp());
                    logger.info("查询专线任务耗时=" + (System.currentTimeMillis() - start));
                    if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                        return engineAlarmIds;
                    }
                }
            }
            return Collections.emptyList();
        });

        //端口流量告警-2
        CompletableFuture<List<Integer>> postIdsFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            // 查询设备信息通过分组和运维等级
            if (query.getAlarmTypes().contains(AlarmTypeEnum.SPECIAL_INTER_FLOW.getValue())) {
                /*List<Integer> postIds = dashboardEngineAlarmMapper.selectDevicePostIdByGroupId(query.getGroupIds(), query.getMaintainLevels());*/
                List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByPostTask(query.getGroupIds(), query.getMaintainLevels(), Lists.newArrayList(10),lastShowRecentlyAlarmNum, query.getStartTimeTemp(), query.getEndTimeTemp());
                logger.info("查询端口耗时=" + (System.currentTimeMillis() - start));
                if(!CollectionUtils.isEmpty(engineAlarmIds)){
                    return engineAlarmIds;
                }
            }
            return Collections.emptyList();
        });
        //端口监控查询
        CompletableFuture<List<Integer>> devIdsFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            if (query.getOtherAlarmTypes().contains(AlarmTypeEnum.DEVICE_PORT_STATUS_ALARM.getValue())) {
                /*List<Integer> devIds = dashboardEngineAlarmMapper.selectDeviceDeviceIdByGroupId(query.getGroupIds(), query.getMaintainLevels());*/
                List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByPostDeviceChange(query.getGroupIds(), query.getMaintainLevels(), Lists.newArrayList(13),lastShowRecentlyAlarmNum, query.getStartTimeTemp(), query.getEndTimeTemp());
                logger.info("查询设备耗时=" + (System.currentTimeMillis() - start));
                if(!CollectionUtils.isEmpty(engineAlarmIds)){
                    return engineAlarmIds;
                }
            }
            return Collections.emptyList();
        });


        // 等待查询完成
        CompletableFuture.allOf(dialTaskIdsFuture,snmpTaskIdsFuture, specTaskIdsFuture,postIdsFuture,devIdsFuture).join();
        List<Integer> dialTaskIds;
        List<Integer> snmpTaskIds;
        List<Integer> specTaskIds;
        List<Integer> postIds;
        List<Integer> devIds;
        try {
            dialTaskIds = dialTaskIdsFuture.get();
            snmpTaskIds = snmpTaskIdsFuture.get();
            specTaskIds = specTaskIdsFuture.get();
            postIds = postIdsFuture.get();
            devIds = devIdsFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        //专线为空时《设置一个-9999的值
        if (CollectionUtils.isEmpty(specTaskIds)) {
            query.setSpecialEngineAlarmIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
        }
        List<Integer> alarmIds = new ArrayList<>(50);
        // 拨测告警
        if (!CollectionUtils.isEmpty(dialTaskIds)) {
            /*// 设置拨测任务的告警ID
            query.setDialConfigTaskIds(dialTaskIds);
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByTaskId(dialTaskIds, BaseConstant.FIGURE_0, query.getAlarmTypes());
            if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                alarmIds.addAll(engineAlarmIds);
            }*/
            alarmIds.addAll(dialTaskIds);
        }


        // 中继告警
        if (!CollectionUtils.isEmpty(snmpTaskIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            /*List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByTaskId(snmpTaskIds, BaseConstant.FIGURE_1, query.getAlarmTypes());
            if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                alarmIds.addAll(engineAlarmIds);
            }*/
            alarmIds.addAll(snmpTaskIds);
        }

        // 专线告警
        if (!CollectionUtils.isEmpty(specTaskIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            /*List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByTaskId(specTaskIds, BaseConstant.FIGURE_5, query.getAlarmTypes());
            if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                query.setSpecialEngineAlarmIds(engineAlarmIds);
            }*/
            query.setSpecialEngineAlarmIds(specTaskIds);
        }


        // 端口监控告警
        if (!CollectionUtils.isEmpty(devIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            if (query.getOtherAlarmTypes().contains(AlarmTypeEnum.DEVICE_PORT_STATUS_ALARM.getValue())) {
                /*List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByPostChange(devIds, Lists.newArrayList(13));
                if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                    alarmIds.addAll(engineAlarmIds);
                }*/
                alarmIds.addAll(devIds);
            }

        }

        // 端口拥塞告警
        if (!CollectionUtils.isEmpty(postIds)) {
            // 通过 engine_alarm_derive 表查询 主表 engine_alarm 的 id
            if (query.getAlarmTypes().contains(AlarmTypeEnum.SPECIAL_INTER_FLOW.getValue())) {
                /*List<Integer> engineAlarmIds = dashboardEngineAlarmHandle.selectEngineAlarmIdByPostId(postIds, Lists.newArrayList(10));
                if (!CollectionUtils.isEmpty(engineAlarmIds)) {
                    alarmIds.addAll(engineAlarmIds);
                }*/
                alarmIds.addAll(postIds);
            }
        }


        if (CollectionUtils.isEmpty(alarmIds)) {
            // 设置无效的值
            query.setEngineAlarmIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
        } else {
            query.setEngineAlarmIds(alarmIds);
        }
    }

    /***
     *
     * @param taskIds 任务的ID
     * @param objType 任务类型 3 拨测，2 中继，1 专线
     */
    @Override
    public PageList<MonitorObjVo> queryTaskAlarm(List<Integer> taskIds, Integer objType, Integer pageNo, Integer
            pageSize) {
        PageBounds pageBounds = new PageBounds(1, 10000);
        PageList<MonitorObjVo> pageList = dashboardEngineAlarmMapper.selectTaskData(taskIds, objType, pageBounds);
        if (CollectionUtils.isEmpty(pageList)) {
            return pageList;
        }
        Paginator paginator = pageList.getPaginator();
        int totalCount = paginator.getTotalCount();
        List<MonitorTaskAlarmPO> taskAlarmPOS = dashboardEngineAlarmMapper.selectTaskAlarmData(taskIds, objType);
        if (CollectionUtils.isEmpty(taskAlarmPOS)) {
            return pageList;
        }
        Map<Integer, Integer> taskAlarmDataCacheMap = taskAlarmPOS.stream().collect(Collectors.toMap(MonitorTaskAlarmPO::getTaskId, MonitorTaskAlarmPO::getAlarmType));
        for (MonitorObjVo monitorObjVo : pageList) {
            monitorObjVo.setFaultType(taskAlarmDataCacheMap.getOrDefault(monitorObjVo.getId(), null));
        }
        // 排序按照。。中断-劣化-正常排列
        Collections.sort(pageList, (o1, o2) -> {
            Integer faultTypeOne = o1.getFaultType();
            Integer faultTypeTwo = o2.getFaultType();
            if (Objects.isNull(faultTypeOne)) {
                faultTypeOne = 999;
            }
            if (Objects.isNull(faultTypeTwo)) {
                faultTypeTwo = 999;
            }
            if (faultTypeOne > faultTypeTwo) {
                return 1;
            } else if (faultTypeOne < faultTypeTwo) {
                return -1;
            }
            return 0;
        });
        List<List<MonitorObjVo>> partition = Lists.partition(pageList, pageSize);
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
        }
        if (pageNo > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
        }
        return new PageList(partition.get(pageNo - 1), new Paginator(pageNo, pageSize, totalCount));
    }
}
