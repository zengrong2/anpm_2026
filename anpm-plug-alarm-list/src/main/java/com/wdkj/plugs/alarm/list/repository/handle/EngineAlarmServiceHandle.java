package com.wdkj.plugs.alarm.list.repository.handle;

import cn.hutool.core.bean.BeanUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.alarm.list.dao.mysql.IFaultDao;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.EngineAlarmMapper;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.EngineAlarmOtherMapper;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.EngineRouteChangeMapper;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.FaultExtMapper;
import com.wdkj.plugs.core.dao.IOrgQueryDao;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmExtQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmQuery;
import com.wdkj.plugs.model.bo.alarm.EngineRouteChangeQuery;
import com.wdkj.plugs.model.po.Link;
import com.wdkj.plugs.model.po.LogEventRoute;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.AlarmClearFlagType;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_0;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_60;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/9/8
 * 描述：
 */
@Service
public class EngineAlarmServiceHandle {


    private static final Logger logger = LoggerFactory.getLogger(EngineAlarmServiceHandle.class);

    @Resource
    private FaultExtMapper faultExtMapper;
    @Resource
    private IFaultDao faultMapper;
    @Resource
    private IOrgQueryDao orgQueryDao;
    @Resource
    private EngineAlarmMapper engineAlarmMapper;
    @Resource
    private EngineAlarmOtherMapper engineAlarmOtherMapper;
    @Resource
    private EngineRouteChangeMapper engineRouteChangeMapper;


    public List<EngineAlarmProPo> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults) {

        List<EngineAlarmProPo> engineAlarmProPos = new ArrayList<>();

        List<EngineAlarmProPo> alarmPro = getEngineAlarmDerivePro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults);
        if (!CollectionUtils.isEmpty(alarmPro)) {
            engineAlarmProPos.addAll(alarmPro);
        }
        alarmPro = getEngineAlarmDeriveHistoryPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults);
        if (!CollectionUtils.isEmpty(alarmPro)) {
            engineAlarmProPos.addAll(alarmPro);
        }
        if (CollectionUtils.isEmpty(engineAlarmProPos)) {
            return Collections.EMPTY_LIST;
        }


//        ORDER BY a.recoveryed asc,a.alarm_start_time desc,id desc
//        limit 0,200

        Collections.sort(alarmPro, (o1, o2) -> {

            Integer recoveryed1 = o1.getRecoveryed();
            Integer recoveryed2 = o2.getRecoveryed();
            int compareTo = recoveryed1.compareTo(recoveryed2);
            if (compareTo == 0) {
                Integer alarmStartTime1 = o1.getAlarmStartTime();
                Integer alarmStartTime2 = o2.getAlarmStartTime();
                compareTo = alarmStartTime2.compareTo(alarmStartTime1);
                if (compareTo == 0) {
                    Integer id1 = o1.getId();
                    Integer id2 = o2.getId();
                    return id2.compareTo(id1);
                }
            }
            return compareTo;

        });
        List<List<EngineAlarmProPo>> partition = Lists.partition(alarmPro, 200);
        return partition.get(0);
    }

    private List<EngineAlarmProPo> getEngineAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults, Integer queryHistory) {

        List<EngineAlarmProPo> alarmPro = null;
        boolean queryHistoryState = queryHistory == 1;
        if (queryHistoryState) {
            alarmPro = faultExtMapper.getEngineAlarmDeriveHistoryPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults);
        } else {
            alarmPro = faultExtMapper.getEngineAlarmDerivePro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults);
        }
        if (CollectionUtils.isEmpty(alarmPro)) {
            return Collections.EMPTY_LIST;
        }
        List<Integer> alarmIds = alarmPro.stream().map(EngineAlarmProPo::getId).collect(Collectors.toList());
        Map<Integer, EngineAlarmExtPO> engineAlarmExtResultCacheMap = new HashMap<>(12);
        List<EngineAlarmExtPO> engineAlarmExtResult = new ArrayList<>();
        if (queryHistoryState) {
            engineAlarmExtResult = faultExtMapper.selectEngineAlarmDeriveHistoryExtErrorIpsByAlarmId(alarmIds);
        } else {
            engineAlarmExtResult = faultExtMapper.selectEngineAlarmDeriveExtErrorIpsByAlarmId(alarmIds);
        }
        if (!CollectionUtils.isEmpty(engineAlarmExtResult)) {
            engineAlarmExtResultCacheMap = engineAlarmExtResult.stream().collect(Collectors.toMap(EngineAlarmExtPO::getAlarmId, t -> t));
        }

        EngineAlarmExtPO engineAlarmExtPO = null;
        for (EngineAlarmProPo data : alarmPro) {
            data.setDealDuration(0);
            if (Objects.nonNull(data.getAlarmStartTime())) {
                data.setFaultStartTime(DateUtil.secondToDate(data.getAlarmStartTime()));
            }
            if (Objects.nonNull(data.getRecoveryTime())) {
                data.setFaultEndTime(DateUtil.secondToDate(data.getRecoveryTime()));
            }
            if (Objects.nonNull(data.getCreateTime())) {
                data.setCreateTs(DateUtil.secondToDate(data.getCreateTime()));
            }
            engineAlarmExtPO = engineAlarmExtResultCacheMap.get(data.getId());
            if (engineAlarmExtPO != null) {
                data.setErrorIps(StringUtils.defaultIfBlank(engineAlarmExtPO.getErrorIps(), ""));
            }
        }
        return alarmPro;

    }

    private List<EngineAlarmProPo> getEngineAlarmDeriveHistoryPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults) {
        return getEngineAlarmPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults, TypeEnum.TYPE1.code());
    }

    private List<EngineAlarmProPo> getEngineAlarmDerivePro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, Long startTimeStamp, Long endTimeStamp, List<Integer> faults) {
        return getEngineAlarmPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults, TypeEnum.TYPE0.code());
    }

    public List<EngineAlarmExtPO> selectExtErrorIpsByAlarmId(List<Integer> alarmIds) {

        List<EngineAlarmExtPO> engineAlarmProPos = new ArrayList<>(alarmIds.size());

        List<EngineAlarmExtPO> alarmPro = faultExtMapper.selectEngineAlarmDeriveExtErrorIpsByAlarmId(alarmIds);
        if (!CollectionUtils.isEmpty(alarmPro)) {
            engineAlarmProPos.addAll(alarmPro);
        }
        alarmPro = faultExtMapper.selectEngineAlarmDeriveHistoryExtErrorIpsByAlarmId(alarmIds);
        if (!CollectionUtils.isEmpty(alarmPro)) {
            engineAlarmProPos.addAll(alarmPro);
        }
        if (CollectionUtils.isEmpty(engineAlarmProPos)) {
            return Collections.EMPTY_LIST;
        }
        return engineAlarmProPos;
    }

    public List<Integer> findEventIdByAlarmId(Integer alarmId, List<Integer> bizDataIds, Integer recoveryed) {
        List<Integer> alarmIds = new ArrayList<>(255);

        List<Integer> alarmPro = faultExtMapper.findEventIdByEngineAlarmDeriveAlarmId(alarmId, bizDataIds, recoveryed);
        if (!CollectionUtils.isEmpty(alarmPro)) {
            alarmIds.addAll(alarmPro);
        }
        alarmPro = faultExtMapper.findEventIdByEngineAlarmDeriveHistoryAlarmId(alarmId, bizDataIds, recoveryed);
        if (!CollectionUtils.isEmpty(alarmPro)) {
            alarmIds.addAll(alarmPro);
        }
        if (CollectionUtils.isEmpty(alarmIds)) {
            return Collections.EMPTY_LIST;
        }
        return alarmIds;
    }

    public LogEventRoute getRouteEventLog(Integer faultType, Integer eventId) {
        // 先查询事件
        LogEventRoute routeEvent = faultMapper.getRouteEngineEvent(faultType, eventId);
        if (Objects.isNull(routeEvent)) {
            routeEvent = faultMapper.getRouteEngineEventHistory(faultType, eventId);
        }
        if (Objects.isNull(routeEvent)) {
            // 事件不存在
            return null;
        }

        Integer logTracertId = routeEvent.getLogTracertId();
        String traceData = faultMapper.getRouteEngineEventLogEventRoute(logTracertId);
        if (StringUtils.isBlank(traceData)) {
            return null;
        }
        routeEvent.setTraceData(traceData);
        return routeEvent;
    }

    public EngineAlarmPO selectByPrimaryKey(Integer alarmId) {
        EngineAlarmPO alarmPO = engineAlarmMapper.selectEngineAlarmByPrimaryKey(alarmId);
        if (Objects.nonNull(alarmPO)) {
            return alarmPO;
        }
        alarmPO = engineAlarmMapper.selectEngineAlarmHistoryByPrimaryKey(alarmId);
        if (Objects.nonNull(alarmPO)) {
            return alarmPO;
        }
        return null;
    }

    public List<EngineAlarmPO> queryByPrimaryKey(List<Integer> reportIds) {
        List<EngineAlarmPO> engineAlarmPOS = Lists.newLinkedList();
        List<EngineAlarmPO> list = engineAlarmMapper.queryEngineAlarmByPrimaryKey(reportIds);
        if (!CollectionUtils.isEmpty(list)) {
            engineAlarmPOS.addAll(list);
        }
        list = engineAlarmMapper.queryEngineAlarmHistoryByPrimaryKey(reportIds);
        if (!CollectionUtils.isEmpty(list)) {
            engineAlarmPOS.addAll(list);
        }
        return engineAlarmPOS;
    }

    public PageList<EngineAlarmPO> selectBySelective(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, PageBounds pageBounds) {

        // recoveryed 0 已恢复， 1 未恢复 全部就为空
        Integer recoveryed = alarmQuery.getRecoveryed();
        if (Objects.nonNull(recoveryed)) {
            if (TypeEnum.TYPE1.code() == recoveryed) {
                return engineAlarmMapper.selectEngineAlarmBySelective(alarmQuery, extQuery, pageBounds);
            }
            return engineAlarmMapper.selectEngineAlarmHistoryBySelective(alarmQuery, extQuery, pageBounds);
        }
        // 查询全部。
        // 未恢复
        PageVo pageVo = queryAllAlarm(alarmQuery, extQuery, pageBounds);
        Integer totalCount = pageVo.getTotalCount();
        List<EngineAlarmPO> list = pageVo.getPageList();

        Integer pageNo = pageBounds.getPage();
        Integer pageSize = pageBounds.getLimit();
        Paginator paginator = new Paginator(pageNo, pageSize, totalCount);

        if (CollectionUtils.isEmpty(list)) {
            return new PageList(Collections.EMPTY_LIST, paginator);
        }

        // 如果查询的是网络故障 ， 直接返回就行了。
        if (extQuery.isQueryNetworkFailure()) {
            return new PageList(list, paginator);
        }

        sortData(extQuery, list);
        int size = list.size();
        if (size <= pageSize) {
            return new PageList(list, paginator);
        }

        List<List<EngineAlarmPO>> partition = Lists.partition(list, pageSize);
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, paginator);
        }
        if (pageNo > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, paginator);
        }
        return new PageList(partition.get(pageNo - 1), paginator);
    }


    private PageVo queryAllAlarm(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, PageBounds pageBounds) {
        // 查询全部。
        Integer pageStart = (pageBounds.getPage() - 1) * pageBounds.getLimit();//开始条目
        Integer pageSize = pageBounds.getLimit();//分页数量
        // 未恢复
        /*CompletableFuture<List<EngineAlarmPO>> engineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            long a = System.currentTimeMillis();
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE1.code());
            List<EngineAlarmPO> pageList = engineAlarmMapper.findEngineAlarmBySelective(query, extQuery,pageSize,pageStart);
            logger.info("EngineAlarm -- 数据耗时：{}", System.currentTimeMillis() - a);
            return pageList;
        });*/

        /*CompletableFuture<Integer> engineAlarmCountFuture = CompletableFuture.supplyAsync(() -> {
            long a = System.currentTimeMillis();
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE1.code());
            Integer pageList = engineAlarmMapper.findEngineAlarmBySelectiveCount(query, extQuery);
            logger.info("EngineAlarm数量 -- 数据耗时：{}", System.currentTimeMillis() - a);
            return pageList;
        });*/

        /*CompletableFuture<List<EngineAlarmPO>> historyEngineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            // 已恢复
            long a = System.currentTimeMillis();
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE0.code());
            List<EngineAlarmPO> pageList = engineAlarmMapper.findEngineAlarmHistoryBySelective(query, extQuery,pageSize,pageStart);
            logger.info("EngineAlarmHistory -- 数据耗时：{}", System.currentTimeMillis() - a);
            return pageList;
        });*/

        /*CompletableFuture<Integer> historyEngineAlarmCountFuture = CompletableFuture.supplyAsync(() -> {
            // 已恢复
            long a = System.currentTimeMillis();
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE0.code());
            Integer pageList = engineAlarmMapper.findEngineAlarmHistoryBySelectiveCount(query, extQuery);
            logger.info("EngineAlarmHistory数量 -- 数据耗时：{}", System.currentTimeMillis() - a);
            return pageList;
        });*/
        CompletableFuture<List<EngineAlarmPO>> historyAndRealTimeEngineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            // 已恢复
            long a = System.currentTimeMillis();
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE0.code());
            List<EngineAlarmPO> pageList = engineAlarmMapper.findEngineAlarmHistoryAndRealTimeBySelective(query, extQuery,pageSize,pageStart);
            logger.info("EngineAlarmHistory -- 数据耗时：{}", System.currentTimeMillis() - a);
            return pageList;
        });


        CompletableFuture<Integer> historyAndRealTimeEngineAlarmCountFuture = CompletableFuture.supplyAsync(() -> {
            // 已恢复
            long a = System.currentTimeMillis();
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE0.code());
            Integer pageList = engineAlarmMapper.findEngineAlarmHistoryRealTimeAndBySelectiveCount(query, extQuery);
            logger.info("EngineAlarmHistory数量 -- 数据耗时：{}", System.currentTimeMillis() - a);
            return pageList;
        });

        // 等待查询完成
        /*CompletableFuture.allOf(engineAlarmFuture, historyEngineAlarmFuture,engineAlarmCountFuture,historyEngineAlarmCountFuture).join();*/
        CompletableFuture.allOf(historyAndRealTimeEngineAlarmFuture,historyAndRealTimeEngineAlarmCountFuture).join();
        /*List<EngineAlarmPO> engineAlarmInfo = null;
        List<EngineAlarmPO> engineAlarmHistoryInfo = null;
        Integer engineAlarmInfoCount = null;
        Integer engineAlarmHistoryInfoCount = null;*/
        Integer historyAndRealTimeEngineAlarmCount = null;
        List<EngineAlarmPO> historyAndRealTimeEngineAlarmInfo = null;
        try {
            /*engineAlarmInfo = engineAlarmFuture.get();
            engineAlarmHistoryInfo = historyEngineAlarmFuture.get();
            engineAlarmInfoCount = engineAlarmCountFuture.get();
            engineAlarmHistoryInfoCount = historyEngineAlarmCountFuture.get();*/
            historyAndRealTimeEngineAlarmCount = historyAndRealTimeEngineAlarmCountFuture.get();
            historyAndRealTimeEngineAlarmInfo = historyAndRealTimeEngineAlarmFuture.get();
        } catch (Exception e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        /*Integer totalCount = 0;
        List<EngineAlarmPO> list = Lists.newLinkedList();
        if (!CollectionUtils.isEmpty(engineAlarmInfo)) {
            totalCount += engineAlarmInfoCount;
            list.addAll(engineAlarmInfo);
        }

        if (!CollectionUtils.isEmpty(engineAlarmHistoryInfo)) {
            list.addAll(engineAlarmHistoryInfo);
            totalCount += engineAlarmHistoryInfoCount;
        }*/

        return new PageVo(historyAndRealTimeEngineAlarmInfo, historyAndRealTimeEngineAlarmCount);
    }


    public Map<Integer, EngineAlarmErrorIpExtPO> exportAdvanceExecution(EngineAlarmQuery alarmQuery) {
        // 查询数据
        CompletableFuture<Map<Integer, EngineAlarmErrorIpExtPO>> queryEngineAlarmExtFuture = CompletableFuture.supplyAsync(() -> {
            return queryOtherData(alarmQuery, Collections.EMPTY_LIST);
        });
        // 等待查询完成
        CompletableFuture.allOf(queryEngineAlarmExtFuture).join();
        try {
            return queryEngineAlarmExtFuture.get();
        } catch (InterruptedException | ExecutionException e) {
        }
        return Collections.EMPTY_MAP;
    }

    public Link getLinkById(Integer linkId) {
        Link link = faultMapper.getLinkById(linkId);
        return link;
    }


    class PageVo {
        private List<EngineAlarmPO> pageList;
        private Integer totalCount;

        public PageVo(List<EngineAlarmPO> pageList, Integer totalCount) {
            this.pageList = pageList;
            this.totalCount = totalCount;
        }

        public List<EngineAlarmPO> getPageList() {
            return pageList;
        }

        public void setPageList(List<EngineAlarmPO> pageList) {
            this.pageList = pageList;
        }

        public Integer getTotalCount() {
            return totalCount;
        }

        public void setTotalCount(Integer totalCount) {
            this.totalCount = totalCount;
        }
    }

    private void sortData(EngineAlarmExtQuery extQuery, List<EngineAlarmPO> list) {

        // 排序处理
        // 获取排序字段信息
        Comparator<EngineAlarmPO> comparator = null;

        String orderBy = extQuery.getOrderBy();
        String fieldName = extQuery.getFieldName();
        if (StringUtils.equalsAnyIgnoreCase(fieldName, "alarm_start_time") &&
                StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC)) {
            // alarm_start_time

            boolean ascSort = StringUtils.equalsIgnoreCase(BaseConstant.SORT_ASC, orderBy);
            comparator = (o1, o2) -> {
                Long startTs1 = Objects.isNull(o1.getAlarmStartTime()) ? 0 : o1.getAlarmStartTime();
                Long startTs2 = Objects.isNull(o2.getAlarmStartTime()) ? 0 : o2.getAlarmStartTime();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };

        } else {
            // starts
            Boolean[] descSort = new Boolean[]{true};
            if (StringUtils.isNotBlank(fieldName)) {
                boolean b = StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC);
                if (b) {
                    descSort[0] = StringUtils.equalsIgnoreCase(BaseConstant.SORT_DESC, orderBy);
                }
            }
            // 默认按照 alarm_start_time desc
            comparator = (o1, o2) -> {
                Long startTs1 = o1.getAlarmStartTime();
                Long startTs2 = o2.getAlarmStartTime();
                if (descSort[0]) {
                    return startTs2.compareTo(startTs1);
                } else {
                    return startTs1.compareTo(startTs2);
                }
            };
        }

        if (comparator != null) {
            Collections.sort(list, comparator);
        }
    }

    public PageList<EngineAlarmVo> trafficCongestionPage(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery,
                                                         Integer pageNo, Integer pageSize) {

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<EngineAlarmPO> pageList = selectBySelective(alarmQuery, extQuery, pageBounds);
        // 单独处理其他的数据
        return queryData(alarmQuery, extQuery, pageList);
    }


    private Map<Integer, EngineAlarmErrorIpExtPO> queryTrafficCongestionPageOtherData(EngineAlarmQuery alarmQuery, List<Integer> alarmIds) {
        if (CollectionUtils.isEmpty(alarmIds)) {
            return Collections.EMPTY_MAP;
        }

        List<EngineAlarmErrorIpExtPO> alarmDeriveInfo = Lists.newLinkedList();
        // recoveryed 0 已恢复， 1 未恢复 全部就为空
        Integer recoveryed = alarmQuery.getRecoveryed();
        EngineAlarmQuery engineAlarmQuery = new EngineAlarmQuery();
        EngineAlarmExtQuery alarmExtQuery = new EngineAlarmExtQuery();
        alarmExtQuery.setAlarmIds(alarmIds);
        alarmExtQuery.setQueryErrorIp(null);
        if (Objects.nonNull(recoveryed)) {
            if (TypeEnum.TYPE1.code() == recoveryed) {
                // 未恢复
                alarmDeriveInfo = engineAlarmMapper.findAlarmDeriveInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            } else {
                // 已恢复
                alarmDeriveInfo = engineAlarmMapper.findAlarmDeriveHistoryInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            }
        } else {
            // 未恢复
            List<EngineAlarmErrorIpExtPO> deriveInfo = engineAlarmMapper.findAlarmDeriveInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            if (!CollectionUtils.isEmpty(deriveInfo)) {
                alarmDeriveInfo.addAll(deriveInfo);
            }
            // 已恢复
            deriveInfo = engineAlarmMapper.findAlarmDeriveHistoryInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            if (!CollectionUtils.isEmpty(deriveInfo)) {
                alarmDeriveInfo.addAll(deriveInfo);
            }
        }

        return alarmDeriveInfo.stream().collect(Collectors.toMap(EngineAlarmErrorIpExtPO::getAlarmId, t -> t));
    }


    private Map<Integer, EngineAlarmErrorIpExtPO> queryOtherData(EngineAlarmQuery alarmQuery, List<Integer> alarmIds) {
        if (CollectionUtils.isEmpty(alarmIds)) {
            return Collections.EMPTY_MAP;
        }

        List<EngineAlarmErrorIpExtPO> alarmDeriveInfo = Lists.newLinkedList();
        // recoveryed 0 已恢复， 1 未恢复 全部就为空
        Integer recoveryed = alarmQuery.getRecoveryed();
        EngineAlarmQuery engineAlarmQuery = new EngineAlarmQuery();
        EngineAlarmExtQuery alarmExtQuery = new EngineAlarmExtQuery();
        alarmExtQuery.setAlarmIds(alarmIds);
        alarmExtQuery.setQueryErrorIp(0);
        if (Objects.nonNull(recoveryed)) {
            if (TypeEnum.TYPE1.code() == recoveryed) {
                // 未恢复
                alarmDeriveInfo = engineAlarmMapper.findAlarmDeriveInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            } else {
                // 已恢复
                alarmDeriveInfo = engineAlarmMapper.findAlarmDeriveHistoryInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            }
        } else {

            // 未恢复
            List<EngineAlarmErrorIpExtPO> deriveInfo = engineAlarmMapper.findAlarmDeriveInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            if (!CollectionUtils.isEmpty(deriveInfo)) {
                alarmDeriveInfo.addAll(deriveInfo);
            }

            // 已恢复
            deriveInfo = engineAlarmMapper.findAlarmDeriveHistoryInfoByAlarmIds(engineAlarmQuery, alarmExtQuery);
            if (!CollectionUtils.isEmpty(deriveInfo)) {
                alarmDeriveInfo.addAll(deriveInfo);
            }

        }

        return alarmDeriveInfo.stream().collect(Collectors.toMap(EngineAlarmErrorIpExtPO::getAlarmId, t -> t));
    }


    public Map<Integer, String> getOrgMap() {
        final List<Org> orgs = orgQueryDao.queryAllOrg();
        if (!CollectionUtils.isEmpty(orgs)) {
            return orgs.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
        }
        return Collections.EMPTY_MAP;
    }

    private PageList<EngineAlarmVo> queryData(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, PageList<EngineAlarmPO> pageList) {

        Map<Integer, EngineAlarmErrorIpExtPO> finalAlarmDeriveDataMap = Maps.newHashMap();
        if (!extQuery.isExportExcelOperate()) {
            finalAlarmDeriveDataMap.putAll(queryTrafficCongestionPageOtherData(alarmQuery,
                    pageList.stream().map(EngineAlarmPO::getId).collect(Collectors.toList())));
        }
        Map<Integer, String> orgNameCacheMap = getOrgMap();
        EngineAlarmRepositoryHandle alarmRepositoryHandle = new EngineAlarmRepositoryHandle(faultExtMapper, faultMapper);
        Paginator paginator = pageList.getPaginator();
        List<EngineAlarmVo> engineAlarmAll = pageList.stream().map(engineAlarmPO -> {
            EngineAlarmVo alarmVo = new EngineAlarmVo();
            copyProperty(alarmVo, engineAlarmPO);
            alarmVo.setOrgName(orgNameCacheMap.get(alarmVo.getOrgId()));

            if (!extQuery.isExportExcelOperate()) {
                // 设置 子表的参数
                setOtherParam(alarmVo, finalAlarmDeriveDataMap.get(engineAlarmPO.getId()));
                // 其他的处理逻辑
                alarmRepositoryHandle.handle(alarmVo);
            }
            return alarmVo;
        }).collect(Collectors.toList());

        return new PageList(engineAlarmAll, paginator);
    }


    public void copyProperty(EngineAlarmVo alarmVo, EngineAlarmPO engineAlarmPO) {
        BeanUtil.copyProperties(engineAlarmPO, alarmVo);
        alarmVo.setFaultCauseType(engineAlarmPO.getAlarmCauseType());
        alarmVo.setCreate_ts(engineAlarmPO.getCreateTime());
        alarmVo.setFaultType(engineAlarmPO.getAlarmType());
        alarmVo.setFaultIpName(engineAlarmPO.getAlarmIpName());
        alarmVo.setFaultDesc(engineAlarmPO.getAlarmDesc());
        // 故障链路数
        alarmVo.setLinkNum(engineAlarmPO.getLinkCount());
        if (Objects.nonNull(engineAlarmPO.getAlarmStartTime())) {
            alarmVo.setFaultStartTime(DateUtil.secondToDate(engineAlarmPO.getAlarmStartTime()));
            alarmVo.setFaultStartTimeLong(engineAlarmPO.getAlarmStartTime());
        }
        if (Objects.nonNull(engineAlarmPO.getRecoveryTime())) {
            alarmVo.setFaultEndTime(DateUtil.secondToDate(engineAlarmPO.getRecoveryTime()));
        }
        if (Objects.nonNull(engineAlarmPO.getDealDuration())) {
            alarmVo.setDealDuration(DateUtil.secondToTime(engineAlarmPO.getDealDuration()));
            alarmVo.setDealDurationLong(engineAlarmPO.getDealDuration());
        }

        String alarmIpDetails = engineAlarmPO.getAlarmIpDetails();
        if(StringUtils.isNotBlank(alarmIpDetails)){
            String text = "";
            String[] split = alarmIpDetails.split("-");
            if(split != null && split.length > 0){
                String[] split1 = split[0].split("：");
                if(split1 != null && split1.length > 0){
                    text += split1[1];
                }
            }
            text += "-" + engineAlarmPO.getAlarmIpName();
            alarmVo.setErrorIps(text);
        }


        // 系统告警需要设置为空。
        if (FaultTypeEnum.COLLECTOR_OFFLINE.code() == engineAlarmPO.getAlarmType()) {
            alarmVo.setLinkNum(null);
            alarmVo.setIsSpecialLine(null);
            alarmVo.setErrorIps(null);
            alarmVo.setErrorIpsDetail(null);
            alarmVo.setFaultCauseType(null);
            alarmVo.setOperator(null);
            alarmVo.setDealStatus(null);
        }
        // 处理故障历时
//        if (Objects.nonNull(engineAlarmPO.getAlarmStartTime())) {
//            Date startTime = DateUtil.formatTime(alarmVo.getFaultStartTime(), DateUtil.YYYYMMDDHHMMSS);
//            Date endTime;
//            String faultEndTime = alarmVo.getFaultEndTime();
//            if (StringUtils.isNotBlank(faultEndTime)) {
//                endTime = DateUtil.formatTime(faultEndTime, DateUtil.YYYYMMDDHHMMSS);
//            } else {
//                endTime = new Date();
//            }
//            alarmVo.setDealDuration(DateUtil.getDatePoor(endTime, startTime));
//        }
    }

    /***
     *   清理列表的数据
     */
    public PageList<EngineAlarmVo> queryClearData(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, Integer pageNo, Integer pageSize) {


        // 先查询字表 ， 通过 alarmId 去查询主表的数据
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        extQuery.setQueryNetworkFailure(true);
        extQuery.setQueryErrorIp(1);
        extQuery.setClearSign(true);
        // 先查询网络故障的数据
        EngineAlarmQuery alarmQueryTemp = new EngineAlarmQuery();
        BeanUtils.copyProperties(alarmQuery, alarmQueryTemp);
        // 1：中断 2：劣化 3：丢包劣化 ，4 时延丢包劣化，
        // 7：路由波动  8：紧急通知 9:专线拥塞,10 端口拥塞，12非法设备接入 , 13 端口状态监控 ， 11 系统告警
        alarmQueryTemp.setAlarmTypes(Lists.newArrayList(
                FaultTypeEnum.BREAK_OFF.code(),
                FaultTypeEnum.DELAY_DEGRADATION.code(),
                FaultTypeEnum.LOSS_DEGRADATION.code(),
                FaultTypeEnum.DELAY_LOSS_DEGRADATION.code(),
                FaultTypeEnum.SPECIAL_JAM.code(),
                FaultTypeEnum.PORT_JAM.code(),
                FaultTypeEnum.COLLECTOR_OFFLINE.code(),
                FaultTypeEnum.ILLEGAL_DEVICE_ACCESS.code(),
                FaultTypeEnum.DEVICE_PORT_STATUS_ALARM.code(),
                FaultTypeEnum.DEVICE_PORT_WORKING_MODE_ALARM.code()));

        PageVo pageVo = queryAllAlarm(alarmQueryTemp, extQuery, pageBounds);
        Integer totalCount = pageVo.getTotalCount();
        List<EngineAlarmPO> list = pageVo.getPageList();
        PageList<EngineAlarmPO> pageList = new PageList<>(list, new Paginator(pageNo, pageSize, totalCount));
        return queryPageData(alarmQuery, extQuery, pageList);
    }


    private PageList<EngineAlarmVo> routeChangePage(EngineAlarmQuery query, Integer pageNo, Integer pageSize) {


        EngineRouteChangeQuery alarmQuery = new EngineRouteChangeQuery();
        alarmQuery.setShowFlag(1);

        BeanUtil.copyProperties(query, alarmQuery);
        alarmQuery.setCleanFlag(AlarmClearFlagType.CLEAR.getCode());
        alarmQuery.setOrgIds(query.getOrgIds());
        alarmQuery.setFieldName(null);
        if (!CollectionUtils.isEmpty(alarmQuery.getOrgIds())) {
            alarmQuery.setOrgId(null);
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize * 2);
        PageList<EngineRouteChangePO> pageList = engineRouteChangeMapper.selectBySelective(alarmQuery, pageBounds);
        if (CollectionUtils.isEmpty(pageList)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }

        Map<Integer, String> orgNameCacheMap = getOrgMap();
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
    }

    /***
     * 网络故障
     */
    public PageList<EngineAlarmVo> pageData(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, Integer pageNo, Integer pageSize) {

        // 先查询字表 ， 通过 alarmId 去查询主表的数据
        boolean queryAlarmIdByDerive = isQueryAlarmIdByDerive(alarmQuery,extQuery);
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        extQuery.setQueryNetworkFailure(true);
        extQuery.setQueryErrorIp(0);
        PageList<EngineAlarmPO> pageList = null;
        if (queryAlarmIdByDerive) {
            // 先把符合条件的字表数据的 alarmId 查询出来,这里查询字表可以多查询点
            PageBounds pageBoundTemp = new PageBounds(pageNo, pageSize * 2);
            long start = System.currentTimeMillis();
            PageList<Integer> page = findAlarmIdByAlarmDeriveInfo(alarmQuery, extQuery, pageBoundTemp);
            logger.info("查询满足-- findAlarmIdByAlarmDeriveInfo -- 条件的：{}", System.currentTimeMillis() - start);
            List<Integer> alarmIds = Lists.newArrayList(BaseConstant.FIGURE_INVALID);
            if (!CollectionUtils.isEmpty(page)) {
                alarmIds = page;
            }
            List<Integer> queryAlarmIds = extQuery.getAlarmIds();
            if (CollectionUtils.isEmpty(queryAlarmIds)) {
                queryAlarmIds = Lists.newArrayList();
            }
            queryAlarmIds.addAll(alarmIds);
            extQuery.setAlarmIds(queryAlarmIds);

            // 不需要排序操作
            EngineAlarmExtQuery extQueryTemp = extQuery.copy();
            extQueryTemp.setFieldName(null);
            extQueryTemp.setOrderBy(null);
            // 这里默认查询第一页就行了，因为  alarmIds 在前面就已经查询出来了。
            pageBounds = new PageBounds(1, pageSize);
            start = System.currentTimeMillis();
            pageList = selectBySelective(alarmQuery, extQueryTemp, pageBounds);
            logger.info("查询满足-- selectBySelective -- 条件的：{}", System.currentTimeMillis() - start);
            // 需要重新组装下记录总数
            pageList = new PageList<>(pageList, page.getPaginator());
        } else {
            long start = System.currentTimeMillis();
            pageList = selectBySelective(alarmQuery, extQuery, pageBounds);
            logger.info("查询满足-- selectBySelective -- 条件的：{}", System.currentTimeMillis() - start);
        }

        return queryPageData(alarmQuery, extQuery, pageList);
    }


    private PageList<Integer> findAlarmIdByAlarmDeriveInfo(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery, PageBounds pageBounds) {
        // recoveryed 0 已恢复， 1 未恢复 全部就为空
        Integer recoveryed = alarmQuery.getRecoveryed();
        if (Objects.nonNull(recoveryed)) {
            if (TypeEnum.TYPE1.code() == recoveryed) {
                return engineAlarmOtherMapper.findAlarmDeriveIdByAlarmIds(alarmQuery, extQuery, pageBounds);
            }
            return engineAlarmOtherMapper.findAlarmDeriveHistoryIdByAlarmIds(alarmQuery, extQuery, pageBounds);
        }

        CompletableFuture<PageList<Integer>> alarmDeriveFuture = CompletableFuture.supplyAsync(() -> {
            // 查询全部。
            // 未恢复
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE1.code());
            PageList<Integer> page = engineAlarmOtherMapper.findAlarmDeriveIdByAlarmIds(query, extQuery, pageBounds);
            return page;
        });

        CompletableFuture<PageList<Integer>> alarmDeriveHistoryFuture = CompletableFuture.supplyAsync(() -> {
            // 已恢复
            EngineAlarmQuery query = new EngineAlarmQuery();
            BeanUtils.copyProperties(alarmQuery, query);
            query.setRecoveryed(TypeEnum.TYPE0.code());
            PageList<Integer> page = engineAlarmOtherMapper.findAlarmDeriveHistoryIdByAlarmIds(query, extQuery, pageBounds);
            return page;

        });
        // 等待查询完成
        CompletableFuture.allOf(alarmDeriveFuture, alarmDeriveHistoryFuture).join();
        PageList<Integer> alarmDerive = null;
        PageList<Integer> alarmDeriveHistory = null;
        try {
            alarmDerive = alarmDeriveFuture.get();
            alarmDeriveHistory = alarmDeriveHistoryFuture.get();

        } catch (Exception e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        Integer totalCount = 0;
        List<Integer> list = Lists.newLinkedList();

        if (!CollectionUtils.isEmpty(alarmDerive)) {
            list.addAll(alarmDerive);
            totalCount += alarmDerive.getPaginator().getTotalCount();
        }

        if (!CollectionUtils.isEmpty(alarmDeriveHistory)) {
            list.addAll(alarmDeriveHistory);
            totalCount += alarmDeriveHistory.getPaginator().getTotalCount();
        }
        return new PageList<>(list, new Paginator(pageBounds.getPage(), pageBounds.getLimit(), totalCount));
    }

    /***
     * 网络故障
     */
    private PageList<EngineAlarmVo> queryPageData(EngineAlarmQuery alarmQuery,
                                                  EngineAlarmExtQuery extQuery,
                                                  PageList<EngineAlarmPO> pageList) {

        // 查询其他信息
//        Map<Integer, EngineAlarmErrorIpExtPO> finalAlarmDeriveDataMap = queryAlarmDeriveData(alarmQuery, extQuery, pageList);
        Map<Integer, String> orgNameCacheMap = getOrgMap();
        EngineAlarmRepositoryHandle alarmRepositoryHandle = new EngineAlarmRepositoryHandle(faultExtMapper, faultMapper);

        boolean exportExcelOperate = extQuery.isExportExcelOperate();
        Map<Integer, Integer> taskDialIntervalDataCacheMap = new LinkedHashMap<>();
        Paginator paginator = pageList.getPaginator();
        List<EngineAlarmVo> engineAlarmAll = pageList.stream().map(engineAlarmPO -> {
            EngineAlarmVo alarmVo = new EngineAlarmVo();
            copyProperty(alarmVo, engineAlarmPO);
            alarmVo.setOrgName(orgNameCacheMap.get(alarmVo.getOrgId()));
            // 设置 子表的参数，这里不查询了， 直接放到详情页面中去查询
//            setOtherParam(alarmVo, finalAlarmDeriveDataMap.get(alarmVo.getId()));
            // 不是导出操作
            if (!exportExcelOperate) {
                // 其他的处理逻辑
                alarmRepositoryHandle.handle(alarmVo);
                // 设置拨测任务参数
//                setTaskDialIntervalParam(alarmVo, taskDialIntervalDataCacheMap);
            }
            return alarmVo;
        }).collect(Collectors.toList());

        int pageSize = paginator.getLimit();
        int pageNo = paginator.getPage();
        int totalCount = paginator.getTotalCount();
        // 是否是清除列表过来的查询，需要查询路由波动的数据
        if (extQuery.isClearSign()) {
            PageList<EngineAlarmVo> engineClearAlarmPage = routeChangePage(alarmQuery, pageNo, pageSize);
            if (!CollectionUtils.isEmpty(engineClearAlarmPage)) {
                engineAlarmAll.addAll(engineClearAlarmPage);
                totalCount += engineClearAlarmPage.getPaginator().getTotalCount();
                paginator = new Paginator(pageNo, pageSize, totalCount);
            }
        }
        // 排序数据
        sortNetworkFailureData(engineAlarmAll, extQuery);

        int size = engineAlarmAll.size();
        if (size <= pageSize) {
            return new PageList(engineAlarmAll, paginator);
        }

        List<List<EngineAlarmVo>> partition = Lists.partition(engineAlarmAll, pageSize);
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, paginator);
        }

        return new PageList(partition.get(1), paginator);
    }

    private Map<Integer, EngineAlarmErrorIpExtPO> queryAlarmDeriveData(EngineAlarmQuery alarmQuery,
                                                                EngineAlarmExtQuery extQuery,
                                                                PageList<EngineAlarmPO> pageList) {
        Map<Integer, EngineAlarmErrorIpExtPO> finalAlarmDeriveDataMap = new LinkedHashMap<>();
        boolean exportExcelOperate = extQuery.isExportExcelOperate();
        if (!exportExcelOperate) {
            List<Integer> ids = pageList.stream().map(EngineAlarmPO::getId).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(ids)) {
                List<List<Integer>> partition = Lists.partition(ids, BaseConstant.FIGURE_500);
                List<CompletableFuture<Map<Integer, EngineAlarmErrorIpExtPO>>> futures = new LinkedList<>();
                for (List<Integer> aids : partition) {
                    CompletableFuture<Map<Integer, EngineAlarmErrorIpExtPO>> alarmDeriveFuture = CompletableFuture.supplyAsync(() -> {
                        return queryOtherData(alarmQuery, aids);
                    });
                    futures.add(alarmDeriveFuture);
                }
                CompletableFuture.allOf(futures.toArray(new CompletableFuture[]{})).join();
                for (CompletableFuture<Map<Integer, EngineAlarmErrorIpExtPO>> future : futures) {
                    try {
                        finalAlarmDeriveDataMap.putAll(future.get());
                    } catch (Exception e) {
                        logger.error("查询执行异常", e);
                    }
                }
            }
        } else {
            finalAlarmDeriveDataMap.putAll(exportAdvanceExecution(alarmQuery));
        }
        return finalAlarmDeriveDataMap;
    }

    private void sortNetworkFailureData(List<EngineAlarmVo> engineAlarmAll, EngineAlarmExtQuery extQuery) {

        // 获取排序字段信息
        Comparator<EngineAlarmVo> comparator = null;

        String orderBy = extQuery.getOrderBy();
        String fieldName = extQuery.getFieldName();

        if (StringUtils.equalsAnyIgnoreCase(fieldName, "deal_duration") &&
                StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC)) {
            // alarm_start_time

            boolean ascSort = StringUtils.equalsIgnoreCase(BaseConstant.SORT_ASC, orderBy);
            comparator = (o1, o2) -> {
                Long startTs1 = Objects.isNull(o1.getDealDurationLong()) ? 0 : o1.getDealDurationLong();
                Long startTs2 = Objects.isNull(o2.getDealDurationLong()) ? 0 : o2.getDealDurationLong();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };

        } else if (StringUtils.equalsAnyIgnoreCase(fieldName, "alarm_ip") &&
                StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC)) {
            // alarm_start_time

            boolean ascSort = StringUtils.equalsIgnoreCase(BaseConstant.SORT_ASC, orderBy);
            comparator = (o1, o2) -> {
                String startTs1 = StringUtils.isBlank(o1.getErrorIps()) ? "" : o1.getErrorIps();
                String startTs2 = StringUtils.isBlank(o2.getErrorIps()) ? "" : o2.getErrorIps();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };

        } else if (StringUtils.equalsAnyIgnoreCase(fieldName, "link_count") &&
                StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC)) {
            // alarm_start_time

            boolean ascSort = StringUtils.equalsIgnoreCase(BaseConstant.SORT_ASC, orderBy);
            comparator = (o1, o2) -> {
                Integer startTs1 = Objects.isNull(o1.getLinkNum()) ? 0 : o1.getLinkNum();
                Integer startTs2 = Objects.isNull(o2.getLinkNum()) ? 0 : o2.getLinkNum();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };

        } else {
            // starts
            Boolean[] descSort = new Boolean[]{true};
            if (StringUtils.isNotBlank(fieldName)) {
                boolean b = StringUtils.equalsAnyIgnoreCase(orderBy, BaseConstant.SORT_ASC, BaseConstant.SORT_DESC);
                if (b) {
                    descSort[0] = StringUtils.equalsIgnoreCase(BaseConstant.SORT_DESC, orderBy);
                }
            }
            // 默认按照 alarm_start_time desc
            comparator = (o1, o2) -> {
                Long startTs1 = o1.getFaultStartTimeLong();
                Long startTs2 = o2.getFaultStartTimeLong();
                if (descSort[0]) {
                    return startTs2.compareTo(startTs1);
                } else {
                    return startTs1.compareTo(startTs2);
                }
            };
        }

        if (comparator != null) {
            Collections.sort(engineAlarmAll, comparator);
        }
    }

    private void setTaskDialIntervalParam(EngineAlarmVo alarmVo, Map<Integer, Integer> taskDialIntervalDataCacheMap) {
        if (CollectionUtils.isEmpty(taskDialIntervalDataCacheMap)) {
            return;
        }
        // 获取任务的频率
        if (StringUtils.isNotBlank(alarmVo.getBizDataId())) {
            Integer dialInterval = 1;
            List<Integer> taskIdAll = ListUtils.StringToList(alarmVo.getBizDataId());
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

    private void setOtherParam(EngineAlarmVo alarmVo, EngineAlarmErrorIpExtPO alarmDeriveData) {
        if (null != alarmDeriveData) {
//            alarmVo.setErrorIps(alarmDeriveData.getErrorIps());
            alarmVo.setLinkIds(alarmDeriveData.getLinkIds());
            alarmVo.setBizDataId(alarmDeriveData.getBizDataId());
        }
    }

    private Map<Integer, Integer> queryTaskDialInterval(List<Integer> taskIds) {

        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_MAP;
        }
        List<ProbeTaskAlarmPo> taskDialIntervalAll = faultExtMapper.findTaskDialIntervalByTaskIds(Lists.newArrayList(taskIds));
        if (!CollectionUtils.isEmpty(taskDialIntervalAll)) {
            return taskDialIntervalAll.stream().collect(Collectors.toMap(ProbeTaskAlarmPo::getId, ProbeTaskAlarmPo::getDialInterval));
        }
        return Collections.EMPTY_MAP;
    }


    /***
     *   是否先查询子表
     */
    private boolean isQueryAlarmIdByDerive(EngineAlarmQuery alarmQuery, EngineAlarmExtQuery extQuery) {

        List<Integer> dialBizDataIds = extQuery.getDialBizDataIds();
        List<Integer> snmpBizDataIds = extQuery.getSnmpBizDataIds();
        String alarmIpLike = extQuery.getAlarmIpLike();
        String fieldName = extQuery.getFieldName();
        if (CollectionUtils.isEmpty(dialBizDataIds) && CollectionUtils.isEmpty(snmpBizDataIds)) {
            // 不查询字表，直接查询主表
            alarmQuery.setAlarmDescLike(alarmIpLike);
        }
        if (!CollectionUtils.isEmpty(dialBizDataIds) || !CollectionUtils.isEmpty(snmpBizDataIds)) {
            //|| StringUtils.isNotBlank(alarmIpLike)
            return true;
        }
        // 排序也是这样
        if (StringUtils.equalsAnyIgnoreCase(fieldName, "alarm_ip")) {
            return true;
        }
        return false;
    }

}
