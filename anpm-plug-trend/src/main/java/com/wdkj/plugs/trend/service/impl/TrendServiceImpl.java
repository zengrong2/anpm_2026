package com.wdkj.plugs.trend.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.service.ISysDataTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.trend.dao.click.ITrendClickDao;
import com.wdkj.plugs.trend.dao.mysql.ITrendDao;
import com.wdkj.plugs.trend.service.ITrendService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DataSourceEnum;
import com.wdkj.plugs.utils.enu.PathDedicatedLineMatchRuleType;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * Description:
 * Created by zoujian ON 2020/9/8.
 */
@Service("trendService")
public class TrendServiceImpl implements ITrendService {

    private static Logger log = LoggerFactory.getLogger(TrendServiceImpl.class);

    @Autowired
    private ITrendDao trendMapper;

    @Autowired
    private ITrendClickDao trendClickMapper;
    @Resource
    private ICodeTableQueryService codeTableQueryService;

    @Resource
    private ISysDataTableQueryService sysDataTableQueryService;

    /**
     * 　* @description: 获取时延丢包趋势
     * 　* @param
     * 　* @return
     * 　* @author zoujian
     * 　* @date 2020/9/8 16:19
     */
    @Override
    public VTrendEntity getDelayAndLostTrend(TrendQuery trendQuery) {
        VTrendEntity trendEntity = new VTrendEntity<List<String>>();
        final String nodeIp = trendQuery.getNodeIp();
        int queryType = trendQuery.getQueryType();
        List<Integer> linkIdList = trendQuery.getLinkIds();
        if (CollectionUtils.isEmpty(linkIdList)) {
            return trendEntity;
        }
        List<EngineRoute> engineRouteInfo = trendMapper.findEngineRouteByLinkIds(linkIdList);
        if (engineRouteInfo == null || engineRouteInfo.size() == 0) {
            return trendEntity;
        }
        Integer bizDataId = engineRouteInfo.get(0).getBizDataId();
        Integer dataSource = engineRouteInfo.get(0).getDataSource();
        // 查询该任务下所有路径
        String startT = DateUtil.dateToTimeStamp(trendQuery.getStartTime());
        List<Integer> routeIds = trendMapper.getRouteIdsByTaskId(bizDataId, null, dataSource);
        if (CollectionUtils.isEmpty(routeIds)) {
            return trendEntity;
        }
        List<EngineRoute> engineRoutes = trendMapper.findEngineRouteByLinkIds(routeIds);

        List<String> dataPoint = new LinkedList<>();
        //原始数据采集粒度  3 秒，2 engine_route分钟，1 小时，0 天
        // 0 天,1 小时,2 分钟，3 秒(仅高频ping适用)，4 秒（普通）
        //处理分析对象颗粒度类型和时长
        handleLevelTypeAndDuration(trendQuery, engineRoutes, BaseConstant.SNMP_DELAY);
        if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_MINUTE) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_MINUTE, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_HOUR) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_HOUR, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_DAY) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_DAY, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_SECOND) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_SECOND, trendQuery.getLevelDuration());
        }
        Long total = Long.valueOf(dataPoint.size());
        trendEntity.setLineOnetotal(total);
        trendEntity.setLineTwototal(total);
        //转换成Map
        Map<String, VTrendPointInfo> dataPointMap = new LinkedHashMap<>();
        Map<String, VTrendPointInfo> dataPointCopyMap = new LinkedHashMap<>();
        Map<String, VTrendDelayAndLosePointInfo> delayLoseMap = new LinkedHashMap<>();
        Map<String, VTrendDelayAndLosePointInfo> delayLoseCopyMap = new LinkedHashMap<>();
        Map<String, VTrendDelayAndLosePointInfo> delayLossDataMap = new LinkedHashMap<>();
        for (String time : dataPoint) {
            dataPointMap.put(time, new VTrendPointInfo(time, ""));
            dataPointCopyMap.put(time, new VTrendPointInfo(time, ""));
            delayLoseMap.put(time, new VTrendDelayAndLosePointInfo(time, "", ""));
            delayLoseCopyMap.put(time, new VTrendDelayAndLosePointInfo(time, "", ""));
            delayLossDataMap.put(time, new VTrendDelayAndLosePointInfo(time, "", ""));
        }
        if (queryType == TrendQuery.QUERY_LINK) {
            List<List<String>> lineOneList = new LinkedList<>();
            Map<String, DelayLoseTrendMap> linkIdTraceTableNameListMap = new HashMap<>(12);

            // IPv6 缩写查询
            String nodeIpShort = IpVerify.getShortIPv6(nodeIp);
            String queryNodeIpShort = IpVerify.getShortIPv6(trendQuery.getNodeIp());

            engineRoutes.forEach(engineRoute -> {
                String tableName = DynamicTableContext.genTraceDataTableName(engineRoute.getBizDataId(), engineRoute.getId(), engineRoute.getDataSource());
                // IPv6 缩写查询
                String destIpShort = IpVerify.getShortIPv6(engineRoute.getDestIp());
                if (null != linkIdTraceTableNameListMap.get(tableName) && !CollectionUtils.isEmpty(linkIdTraceTableNameListMap.get(tableName).getRouteIds())) {
                    List idList = linkIdTraceTableNameListMap.get(tableName).getRouteIds();
                    idList.add(engineRoute.getId());
                    DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                    delayLoseTrendMap.setRouteIds(idList);
                    if (ObjectUtils.isEmpty(trendQuery.getNodeIp())) {
                        List<String> destIps = linkIdTraceTableNameListMap.get(tableName).getDestIps();
                        destIps.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                        delayLoseTrendMap.setDestIps(destIps);
                    } else {
                        delayLoseTrendMap.setDestIps(Collections.singletonList(queryNodeIpShort));
                    }
                    linkIdTraceTableNameListMap.put(tableName, delayLoseTrendMap);
                } else {
                    List idList = new LinkedList();
                    idList.add(engineRoute.getId());
                    DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                    delayLoseTrendMap.setRouteIds(idList);
                    List destIpsList = new LinkedList();

                    if (ObjectUtils.isEmpty(trendQuery.getNodeIp())) {
                        destIpsList.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                        delayLoseTrendMap.setDestIps(destIpsList);
                    } else {
                        delayLoseTrendMap.setDestIps(Collections.singletonList(queryNodeIpShort));
                    }
                    linkIdTraceTableNameListMap.put(tableName, delayLoseTrendMap);
                }
            });

            //这里传入进行了修改,传入list进去
            trendQuery.setDelayLoseTableNameListMap(linkIdTraceTableNameListMap);
            //遇到了这个问题https://bibichuan.github.io/posts/7f908340.html 3.Max query size exceeded
            //需要测试或运维帮忙修改clickhouse配置max_query_size,
            List<VTrendDelayAndLosePointInfo> linkPointList = null;
            if (null != linkIdTraceTableNameListMap && linkIdTraceTableNameListMap.size() > 0) {
                // 链路大于 1 条。并且查询是小时粒度，需要把所有的链路数据，聚合起来求平均值
                if (linkIdTraceTableNameListMap.size() > 1 && TrendUtils.QUERY_LEVEL.HOUR.ordinal() == trendQuery.getLevel()) {
                    linkPointList = trendClickMapper.getLinkLosePointsByHour(trendQuery);
                } else {
                    linkPointList = trendClickMapper.getLinkLosePoints(trendQuery);
                }
            }
            if (linkPointList != null && linkPointList.size() > 0) {
                for (VTrendDelayAndLosePointInfo point : linkPointList) {
                    if ("-1".equals(point.getDelay())) {
                        point.setDelay(null);
                    }
                    if (StringUtils.isNotBlank(point.getDelay())) {
                        if (Double.parseDouble(point.getDelay()) < 0) {
                            point.setDelay(null);
                        }
                    }
                    if ("-1".equals(point.getLoseRate())) {
                        point.setLoseRate(null);
                    }
                    if (StringUtils.isNotBlank(point.getLoseRate())) {
                        if (Double.parseDouble(point.getLoseRate()) < 0) {
                            point.setLoseRate(null);
                        }
                    }
                    delayLoseMap.put(point.getTime(), point);
                }
            } else {
                return null;
            }
            //map根据时间排序
            delayLoseCopyMap = sortLoseByKey(delayLoseMap);
            List<List<String>> lineTwoList = new ArrayList<>();
            delayLoseCopyMap.forEach((time, point) -> {
                List<String> delayDta = Lists.newLinkedList();
                if (point.getDelay() != null && point.getDelay().contains(BaseConstant.COLON_SEPARATOR)) {
                    point.setDelay("");
                }
                delayDta.add(point.getTime());
                delayDta.add(Objects.isNull(point.getDelay()) ? "" : point.getDelay());
                List<String> loseData = new ArrayList<>();
                loseData.add(point.getTime());
                loseData.add(Objects.isNull(point.getLoseRate()) ? "" : point.getLoseRate());
                lineOneList.add(delayDta);
                lineTwoList.add(loseData);
            });
            List<List<String>> lineOne = new ArrayList<>();
            List<List<String>> lineTwo = new ArrayList<>();
            if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_MINUTE) {
                lineOne = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineOneList, TrendUtils.RATE_UNIT_MINUTE, trendQuery.getLevelDuration());
                lineTwo = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineTwoList, TrendUtils.RATE_UNIT_MINUTE, trendQuery.getLevelDuration());
            } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_HOUR) {
                lineOne = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineOneList, TrendUtils.RATE_UNIT_HOUR, trendQuery.getLevelDuration());
                lineTwo = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineTwoList, TrendUtils.RATE_UNIT_HOUR, trendQuery.getLevelDuration());
            } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_DAY) {
                lineOne = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineOneList, TrendUtils.RATE_UNIT_DAY, trendQuery.getLevelDuration());
                lineTwo = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineTwoList, TrendUtils.RATE_UNIT_DAY, trendQuery.getLevelDuration());
            } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_SECOND) {
                lineOne = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineOneList, TrendUtils.RATE_UNIT_SECOND, trendQuery.getLevelDuration());
                lineTwo = TrendUtils.fillPointData(trendQuery.getStartTime(), trendQuery.getEndTime(), lineTwoList, TrendUtils.RATE_UNIT_SECOND, trendQuery.getLevelDuration());
            }

            trendEntity.setLineOne(lineOne);
            trendEntity.setLineTwo(lineTwo);
            return trendEntity;
        } else if (queryType == TrendQuery.QUERY_NODES) {


            String preNodeIp = trendQuery.getPreNodeIp();
            String curNodeIp = trendQuery.getNodeIp();

            Map<String, DelayLoseTrendMap> linkIdTableNameListMap = new HashMap<>(12);

            // IPv6 缩写查询
            String nodeIpShort = IpVerify.getShortIPv6(nodeIp);
            String queryNodeIpShort = IpVerify.getShortIPv6(trendQuery.getNodeIp());

            engineRoutes.forEach(engineRoute -> {
                String tableName = DynamicTableContext.genTraceDataTableName(engineRoute.getBizDataId(), engineRoute.getId(), engineRoute.getDataSource());
                // IPv6 缩写查询
                final String destIpShort = IpVerify.getShortIPv6(engineRoute.getDestIp());
                if (null != linkIdTableNameListMap.get(tableName) && !CollectionUtils.isEmpty(linkIdTableNameListMap.get(tableName).getRouteIds())) {
                    List idList = linkIdTableNameListMap.get(tableName).getRouteIds();
                    idList.add(engineRoute.getId());
                    DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                    delayLoseTrendMap.setRouteIds(idList);
                    if (ObjectUtils.isEmpty(trendQuery.getNodeIp())) {
                        List<String> destIps = linkIdTableNameListMap.get(tableName).getDestIps();
                        destIps.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                        delayLoseTrendMap.setDestIps(destIps);
                    } else {
                        delayLoseTrendMap.setDestIps(Collections.singletonList(queryNodeIpShort));
                    }
                    linkIdTableNameListMap.put(tableName, delayLoseTrendMap);
                } else {
                    List idList = new ArrayList();
                    idList.add(engineRoute.getId());
                    DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                    delayLoseTrendMap.setRouteIds(idList);
                    if (ObjectUtils.isEmpty(trendQuery.getNodeIp())) {
                        List<String> destIps = linkIdTableNameListMap.get(tableName).getDestIps();
                        destIps.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                        delayLoseTrendMap.setDestIps(destIps);
                    } else {
                        delayLoseTrendMap.setDestIps(Collections.singletonList(queryNodeIpShort));
                    }
                    linkIdTableNameListMap.put(tableName, delayLoseTrendMap);
                }
            });

            trendQuery.setDelayLoseTableNameListMap(linkIdTableNameListMap);
            if (trendQuery.getSpecial() != null && trendQuery.getSpecial()) {//专线特殊处理
                trendQuery.setPreNodeIp(null);//探针专线只使用Z端ip匹配
                total = trendClickMapper.getNodesDelayAndLosePointCount(trendQuery);
                if (total == null || total == 0) {//Z端ip未匹配到数据，则判断是否snmp，snmp再使用A端ip获取时延丢包
                    if (trendQuery.getSnmp() != null && trendQuery.getSnmp()) {

                        engineRoutes.forEach(engineRoute -> {
                            // IPv6 缩写查询
                            final String destIpShort = IpVerify.getShortIPv6(engineRoute.getDestIp());

                            String tableName = DynamicTableContext.genTraceDataTableName(engineRoute.getBizDataId(), engineRoute.getId(), engineRoute.getDataSource());
                            if (!CollectionUtils.isEmpty(linkIdTableNameListMap.get(tableName).getRouteIds())) {
                                List idList = linkIdTableNameListMap.get(tableName).getRouteIds();
                                idList.add(engineRoute.getId());
                                DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                                delayLoseTrendMap.setRouteIds(idList);
                                List<String> destIps = linkIdTableNameListMap.get(tableName).getDestIps();
                                destIps.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                                delayLoseTrendMap.setDestIps(destIps);
                                linkIdTableNameListMap.put(tableName, delayLoseTrendMap);
                            } else {
                                List idList = new ArrayList();
                                idList.add(engineRoute.getId());
                                DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                                delayLoseTrendMap.setRouteIds(idList);
                                List destIpsList = new LinkedList();
                                destIpsList.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                                delayLoseTrendMap.setDestIps(destIpsList);
                                linkIdTableNameListMap.put(tableName, delayLoseTrendMap);
                            }
                        });

                        trendQuery.setDelayLoseTableNameListMap(linkIdTableNameListMap);
                        trendQuery.setNodeIp(IpVerify.getShortIPv6(preNodeIp));
                        trendQuery.setPreNodeIp(IpVerify.getShortIPv6(nodeIp));
                        total = trendClickMapper.getNodesDelayAndLosePointCount(trendQuery);
                    }
                }
            } else {
                trendQuery.setNodeIp(IpVerify.getShortIPv6(trendQuery.getNodeIp()));
                trendQuery.setPreNodeIp(IpVerify.getShortIPv6(trendQuery.getPreNodeIp()));
                total = trendClickMapper.getNodesDelayAndLosePointCount(trendQuery);
            }

            if (total == null || total == 0) {
                if (trendQuery.getSnmp() != null && trendQuery.getSnmp() == true) {
                    trendQuery.setNodeIp(IpVerify.getShortIPv6(trendQuery.getPreNodeIp()));
                    trendQuery.setPreNodeIp(IpVerify.getShortIPv6(nodeIp));
                    Map<String, DelayLoseTrendMap> specialLinkIdTableNameListMap = new HashMap<>(12);

                    engineRoutes.forEach(engineRoute -> {
                        // IPv6 缩写查询
                        final String destIpShort = IpVerify.getShortIPv6(engineRoute.getDestIp());

                        String tableName = DynamicTableContext.genTraceDataTableName(engineRoute.getBizDataId(), engineRoute.getId(), engineRoute.getDataSource());
                        if (null != specialLinkIdTableNameListMap.get(tableName) && !CollectionUtils.isEmpty(specialLinkIdTableNameListMap.get(tableName).getRouteIds())) {
                            List idList = specialLinkIdTableNameListMap.get(tableName).getRouteIds();
                            idList.add(engineRoute.getId());
                            DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                            delayLoseTrendMap.setRouteIds(idList);
                            List<String> destIps = specialLinkIdTableNameListMap.get(tableName).getDestIps();
                            destIps.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                            delayLoseTrendMap.setDestIps(destIps);
                            specialLinkIdTableNameListMap.put(tableName, delayLoseTrendMap);
                        } else {
                            List idList = new ArrayList();
                            idList.add(engineRoute.getId());
                            DelayLoseTrendMap delayLoseTrendMap = new DelayLoseTrendMap();
                            delayLoseTrendMap.setRouteIds(idList);
                            List destIpsList = new LinkedList();
                            destIpsList.add(1 == engineRoutes.size() ? nodeIpShort : destIpShort);
                            delayLoseTrendMap.setDestIps(destIpsList);
                            specialLinkIdTableNameListMap.put(tableName, delayLoseTrendMap);
                        }
                    });

                    trendQuery.setDelayLoseTableNameListMap(specialLinkIdTableNameListMap);
                    total = trendClickMapper.getNodesDelayAndLosePointCount(trendQuery);
                }
            }
            //封装时延、丢包点对象
            List<List<Object>> delayPointList = new LinkedList<>();
            List<List<Object>> losePointList = new LinkedList<>();
            if (total == null || total == 0) {
                //端对端详情页面当时延丢包无数据时,没有数据则回显LineOne和LineTwo空数组
//                if (null != trendQuery.getShowPeerToPeer() && 1 == trendQuery.getShowPeerToPeer()) {
//                    return null;
//                } else {
//                    dataPointMap.forEach((time, pointInfo) -> {
//                        List<Object> point = new LinkedList<>();
//                        point.add(pointInfo.getKey());
//                        if (pointInfo.getValue() != null && pointInfo.getValue().contains(BaseConstant.COLON_SEPARATOR)) {
//                            pointInfo.setValue("");
//                        }
//                        point.add(pointInfo.getValue());
//                        delayPointList.add(point);
//                        losePointList.add(point);
//                    });
//                    //恢复ip值，前端还要使用
//                    trendQuery.setPreNodeIp(preNodeIp);
//                    trendQuery.setNodeIp(curNodeIp);
//                    trendEntity.setLineOne(delayPointList);
//                    trendEntity.setLineTwo(losePointList);
//                    return trendEntity;
//                }

                dataPointMap.forEach((time, pointInfo) -> {
                    List<Object> point = new LinkedList<>();
                    point.add(pointInfo.getKey());
                    if (pointInfo.getValue() != null && pointInfo.getValue().contains(BaseConstant.COLON_SEPARATOR)) {
                        pointInfo.setValue("");
                    }
                    point.add(pointInfo.getValue());
                    delayPointList.add(point);
                    losePointList.add(point);
                });
                //恢复ip值，前端还要使用
                trendQuery.setPreNodeIp(preNodeIp);
                trendQuery.setNodeIp(curNodeIp);
                trendEntity.setLineOne(delayPointList);
                trendEntity.setLineTwo(losePointList);
                return trendEntity;
            }

            // IPV6 简写查询
            trendQuery.setInterfaceIp(IpVerify.getShortIPv6(trendQuery.getInterfaceIp()));
            trendQuery.setDevIp(IpVerify.getShortIPv6(trendQuery.getDevIp()));
            trendQuery.setNodeIp(IpVerify.getShortIPv6(trendQuery.getNodeIp()));
            trendQuery.setPreNodeIp(IpVerify.getShortIPv6(trendQuery.getPreNodeIp()));
            List<VTrendDelayAndLosePointInfo> delayLossDataList = null;
            // 链路大于 1 条。并且查询是小时粒度，需要把所有的链路数据，聚合起来求平均值
            if (trendQuery.getDelayLoseTableNameListMap().size() > 1 && TrendUtils.QUERY_LEVEL.HOUR.ordinal() == trendQuery.getLevel()) {
                delayLossDataList = trendClickMapper.getNodesDelayAndLosePointsByHour(trendQuery);
            } else {
                delayLossDataList = trendClickMapper.getNodesDelayAndLosePoints(trendQuery);
            }

            if (delayLossDataList != null && delayLossDataList.size() > 0) {
                if (trendQuery.getLevelType() == BaseConstant.LEVEL_TYPE_MINUTE) {
                    List<String> timeList = new ArrayList<>();
                    String startTime = delayLossDataList.get(0).getTime();
                    String endTime = delayLossDataList.get(delayLossDataList.size() - 1).getTime();
                    Integer intervalTime = 0;
                    if (null != trendQuery.getLevelDuration()) {
                        intervalTime = trendQuery.getLevelDuration();
                    } else {
                        if (delayLossDataList.size() > 1) {
                            String intervalTimeData = delayLossDataList.get(1).getTime();
                            intervalTime = DateUtil.calculateDifferMinutes(DateUtil.parseDate(startTime), DateUtil.parseDate(intervalTimeData)).intValue();
                        }
                    }
                    List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(trendQuery.getStartTime(), startTime, intervalTime.intValue());
                    /*List<String> timeList2 = delayLossDataList.stream().map(dl->dl.getTime()).collect(Collectors.toList());*/
                    List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, intervalTime);
                    List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, trendQuery.getEndTime(), intervalTime.intValue());
                    if (!CollectionUtils.isEmpty(timeList1)) {
                        timeList.addAll(timeList1);
                    }
                    if (!CollectionUtils.isEmpty(timeList2)) {
                        timeList.addAll(timeList2);
                    }
                    if (!CollectionUtils.isEmpty(timeList3)) {
                        timeList.addAll(timeList3);
                    }
                    timeList = timeList.stream().distinct().collect(Collectors.toList());
                    delayLossDataMap.clear();
                    for (String time : timeList) {
                        delayLossDataMap.put(time, new VTrendDelayAndLosePointInfo(time, "", ""));
                    }
                }
                for (VTrendDelayAndLosePointInfo data : delayLossDataList) {
                    if (data.getDelay() == null) {
                        data.setDelay("");
                    } else if (data.getDelay().contains(BaseConstant.COLON_SEPARATOR)) {
                        data.setDelay("");
                    }
                    // 处理丢包率为负数情况
                    if (Double.parseDouble(data.getLoseRate()) < 0) {
                        data.setLoseRate("");
                    }
                    delayLossDataMap.put(data.getTime(), data);
                }
            }
            delayLossDataMap = sortLoseByKey(delayLossDataMap);//map根据时间排序
            delayLossDataMap.forEach((time, delayAndLosePointInfo) -> {
                List<Object> point = new LinkedList<>();
                point.add(delayAndLosePointInfo.getTime());
                if (delayAndLosePointInfo.getDelay() != null && delayAndLosePointInfo.getDelay().contains(BaseConstant.COLON_SEPARATOR)) {
                    delayAndLosePointInfo.setDelay("");
                }
                point.add(delayAndLosePointInfo.getDelay());
                delayPointList.add(point);

                point = new LinkedList<>();
                point.add(delayAndLosePointInfo.getTime());
                point.add(delayAndLosePointInfo.getLoseRate());
                losePointList.add(point);
            });
            //恢复ip值，前端还要使用
            trendQuery.setPreNodeIp(preNodeIp);
            trendQuery.setNodeIp(curNodeIp);

            trendEntity.setLineOne(delayPointList);
            trendEntity.setLineTwo(losePointList);
            return trendEntity;
        } else {
            return trendEntity;
        }
    }

    private void handleTaskDialInterval(TrendQuery trendQuery) {
        int dialInterval = 0;
        int level = trendQuery.getLevel();
        Integer taskDialInterval = null;
        // rateType ： 1 时延 ， 2 流速
        // 目前采集流速就只有分钟的粒度，所有直接算
        Integer queryDataType = SNMP_FLOW;
        // 流量数据
        taskDialInterval = getSpecialTaskDialInterval(queryDataType, trendQuery.getDevId());
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / BaseConstant.TASK_INTERVAL;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= 0) {
                // 原始粒度
                // 如果更具时间判断出来的 粒度 是 分钟，但是数据的采集粒度是 秒的情况
                if (level == 2) {
                    // 分钟粒度
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    taskDialInterval = 1;
                } else {
                    trendQuery.setLevelType(4);
                    trendQuery.setLevel(4);
                }
                trendQuery.setLevelDuration(taskDialInterval);
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < FIGURE_60) {
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    trendQuery.setLevelDuration(dialInterval);
                } else {
                    //其他颗粒度一个小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevel(1);
                    trendQuery.setLevelDuration(1);
                }
            }
        } else {
            // level: 0 天,1 小时，2 分钟，3 秒(仅高频ping适用)，4 秒
            // levelType: 颗粒度类型，1分钟，2小时，3天,4秒
            switch (level) {
                case 1:
                    //小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevel(1);
                    trendQuery.setLevelDuration(1);
                    break;
                case 2:
                    //分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    trendQuery.setLevelDuration(1);
                    break;
                default:
                    //默认分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    trendQuery.setLevelDuration(1);
                    break;
            }
        }
    }

    private Integer getSpecialTaskDialInterval(Integer queryDataType, Integer queryDeviceId) {
        Integer taskDialInterval = null;
        // 流量
        SpecialRepeatDialInterval repeatDialInterval = trendMapper.getFlowDialIntervalByDevId(Lists.newArrayList(queryDeviceId), queryDataType);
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


    /**
     * 处理分析对象颗粒度类型和时长
     *
     * @param trendQuery
     * @param type       1 时延数据 2 流量数据
     */
    private void handleLevelTypeAndDuration(TrendQuery trendQuery, List<EngineRoute> engineRoutes, Integer type) {
        int level = trendQuery.getLevel();
        int dialInterval = 0;
        Integer taskDialInterval = null;
        List<Integer> bizDataIds = null;
        EngineRoute route = null;
        if (!CollectionUtils.isEmpty(engineRoutes)) {
            route = engineRoutes.get(0);
        }
        Integer dataSource = route.getDataSource();
        trendQuery.setDataSource(dataSource);
        // 拿到bizDataId查询所有路径
        if (TrendQuery.QUERY_LEVEL_TYPE_SECOND == level) {
            if (Objects.nonNull(dataSource)) {
                // 拨测，
                if (DataSourceEnum.DIAL_TEST_PROBE.code() == dataSource || DataSourceEnum.HIGH_FREQUENCY.code() == dataSource) {
                    bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                } else if (DataSourceEnum.BREAK_OFF_PROBE.code() == dataSource) {
                    // 中继（时延好流量需要单独查询粒度）
                    List<Integer> repeatBizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    // 查询中继任务对应的设备和端口信息
                    querySnmpRepeatDevIdOrInterfaceId(trendQuery, repeatBizDataIds);
                    // 查询时间颗粒度
                    taskDialInterval = getTaskDialInterval(trendQuery, type, repeatBizDataIds);

                } else {
                    // 专线数据
                    bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                }
            }
        } else if (level == TrendQuery.QUERY_LEVEL_TYPE_HOUR) {
            // level == 2 主要是 处理 中继的流速的的粒度操作
            if (DataSourceEnum.BREAK_OFF_PROBE.code() == dataSource) {
                if (Objects.equals(type, BaseConstant.SNMP_FLOW)) {
                    // 中继（时延好流量需要单独查询粒度）
                    List<Integer> repeatBizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    // 查询中继任务对应的设备和端口信息
                    querySnmpRepeatDevIdOrInterfaceId(trendQuery, repeatBizDataIds);
                    // 查询时间颗粒度
                    taskDialInterval = getTaskDialInterval(trendQuery, type, repeatBizDataIds);
                }
            }
        } else {
            // 中继流量，
            if (DataSourceEnum.BREAK_OFF_PROBE.code() == dataSource) {
                if (Objects.equals(type, BaseConstant.SNMP_FLOW)) {
                    // 中继（时延好流量需要单独查询粒度）
                    List<Integer> repeatBizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    // 查询中继任务对应的设备和端口信息
                    querySnmpRepeatDevIdOrInterfaceId(trendQuery, repeatBizDataIds);
                }
            }
        }
        //找到最小颗粒度
        if (null != bizDataIds && bizDataIds.size() > 0) {
            taskDialInterval = trendMapper.getDialConfigMaxDialIntervalByIds(bizDataIds);
        }
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / BaseConstant.TASK_INTERVAL;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= 0) {
                trendQuery.setLevelType(4);
                trendQuery.setLevelDuration(taskDialInterval);
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < BaseConstant.TASK_INTERVAL) {
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(dialInterval);
                } else {//其他颗粒度一个小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevelDuration(1);
                }
            }
        } else {
            switch (level) {
                case 1://小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevelDuration(1);
                    break;
                case 2://分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(1);
                    break;
                default://默认分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(1);
                    break;
            }
        }
    }

    /***
     *   查询匹配专线规则
     */
    private PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules() {

        String pathDedicatedLineMatchRules = trendMapper.getPathDedicatedLineMatchRules();
        if (StringUtils.isBlank(pathDedicatedLineMatchRules)) {
            return PathDedicatedLineMatchRuleType.Z_IP;
        }
        PathDedicatedLineMatchRuleType result = null;
        try {
            Integer matchRule = Integer.valueOf(pathDedicatedLineMatchRules);
            // 默认为 Z 端IP 进行匹配
            result = PathDedicatedLineMatchRuleType.getOrDefault(matchRule);
        } catch (Exception e) {
            log.error("专线匹配规则 配置有误，请检查表 sys_data_table 是否配置了 pathDedicatedLineMatchRules 字典数据。");
            result = PathDedicatedLineMatchRuleType.Z_IP;
        }
        return result;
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
        List<SpecialData> specialDataList = trendMapper.getSpecialDataList(orgIds);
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


    private Integer queryDedicatedLineMatch(TrendQuery query, List<EngineRoute> engineRoutes) {
        if (CollectionUtils.isEmpty(engineRoutes)) {
            return null;
        }
        // 只有拨测才会走下面的逻辑
        EngineRoute engineRoute = engineRoutes.get(0);
        if (DataSourceEnum.DIAL_TEST_PROBE.code() != engineRoute.getDataSource()) {
            return null;
        }
        // queryType === 1 点击的设备
        String prevNodeIp = null;
        String destIp = IpVerify.getShortIPv6(query.getNodeIp());
        if ((Objects.nonNull(query.getQueryType()))) {
            // 判断上一跳是否匹配专线
            String routePathLayer = engineRoute.getRoutePathLayer();

            if (StringUtils.isNotBlank(routePathLayer)) {
                List<String> list = ListUtils.StringToListStr(routePathLayer);
                if (!StringUtils.equals(engineRoute.getDestIp(), list.get(list.size() - 1))) {
                    list.add(engineRoute.getDestIp());
                }
                if (!StringUtils.equals(engineRoute.getSourceIp(), list.get(0))) {
                    list.add(0, engineRoute.getSourceIp());
                }

                int destIpIndex = -1;
                int size = list.size();
                for (int index = size - 1; index >= 0; index--) {
                    if (StringUtils.equals(destIp, list.get(index))) {
                        destIpIndex = index;
                        break;
                    }
                }
                if (destIpIndex > 0) {
                    prevNodeIp = list.get(destIpIndex - 1);
                }
            }

            SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndMap(query.getOrgIds());
            SpecialDataMatchVo dedicatedLineIdentification = specialDataMatchConfig.getDedicatedLineIdentification(prevNodeIp, destIp);
            if (Objects.nonNull(dedicatedLineIdentification) && dedicatedLineIdentification.isSpecialMathState()) {
                Integer specialId = dedicatedLineIdentification.getSpecialId();
                // 拨测关联的专线的Id
                query.setDialConfigSpecialId(specialId);
                return specialId;
            }

        }
        return null;
    }

    /**
     * 2024-01-19 张高力确认，当流速是拨测任务时，通过探针id与采集任务的映射探针做关联，可能会存在多个关联的采集任务，取端口id最小的采集器任务对应的流速周期
     *
     * @param trendQuery
     * @param engineRoutes
     */
    private void handleLevelTypeAndDurationSysDialConfigFlow(TrendQuery trendQuery, List<EngineRoute> engineRoutes) {
        int level = trendQuery.getLevel();
        int dialInterval = 0;
        Integer taskDialInterval = null;
        trendQuery.setDevId(BaseConstant.FIGURE_INVALID);
        trendQuery.setInterfaceId(BaseConstant.FIGURE_INVALID);

        /*List<Integer> bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
        SpecialRepeatDialInterval sysDialConfigInterval = trendMapper.getSysDialConfigFlowInterval(bizDataIds, BaseConstant.SNMP_FLOW, IpVerify.getShortIPv6(trendQuery.getNodeIp()));*/
        List<Integer> probeIds = engineRoutes.stream().filter(er->null != er.getProbeId()).map(er -> er.getProbeId()).collect(Collectors.toList());
        SpecialRepeatDialInterval sysDialConfigInterval = null;
        if(!CollectionUtils.isEmpty(probeIds)){
            SpecialRepeatDialInterval dbSysDialConfigInterval = trendMapper.getDialTaskFlowIntervalByProbeIds(probeIds, BaseConstant.SNMP_FLOW, IpVerify.getShortIPv6(trendQuery.getNodeIp()));
            if(null != dbSysDialConfigInterval && null != dbSysDialConfigInterval.getDevId()){
                Integer interfaceId = trendMapper.getMinInterfaceIdByDevId(dbSysDialConfigInterval.getDevId(),IpVerify.getShortIPv6(trendQuery.getNodeIp()));
                if(null != interfaceId){
                    dbSysDialConfigInterval.setPostId(interfaceId);
                    sysDialConfigInterval = dbSysDialConfigInterval;
                }
            }
        }
        if (null != sysDialConfigInterval) {
            trendQuery.setDevId(sysDialConfigInterval.getDevId());
            trendQuery.setInterfaceId(sysDialConfigInterval.getPostId());
            trendQuery.setSnmpDevInfoCreateTime(sysDialConfigInterval.getSnmpDevInfoCreateTime());
        }
        //当为分钟粒度时，查询拨测任务探针id与采集任务的映射探针做关联，可能会存在多个关联的采集任务，取端口id最小的采集器任务对应的流速周期
        if (TrendUtils.RATE_UNIT_MINUTE == level ||
                TrendUtils.QUERY_LEVEL.DETAIL_NORMAL.ordinal() == level ||
                TrendUtils.QUERY_LEVEL.DETAIL_HIGH.ordinal() == level) {
            if (TrendUtils.RATE_UNIT_MINUTE == level || TrendUtils.NORMAL_DETAIL_FACORY == level) {
                if (null != sysDialConfigInterval) {
                    taskDialInterval = sysDialConfigInterval.getDialInterval();
                }
            }
            if (null != taskDialInterval) {
                trendQuery.setDevId(sysDialConfigInterval.getDevId());
                dialInterval = taskDialInterval / BaseConstant.TASK_INTERVAL;
                //如果拨测频率小于一分钟则默认颗粒度1分钟
                if (dialInterval <= 0) {
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(taskDialInterval);
                } else {
                    trendQuery.setLevelType(2);
                    trendQuery.setLevelDuration(1);
                }
            } else {
                switch (level) {
                    case 1://小时
                        trendQuery.setLevelType(2);
                        trendQuery.setLevelDuration(1);
                        break;
                    case 2://分钟
                        trendQuery.setLevelType(1);
                        trendQuery.setLevelDuration(1);
                        break;
                    default://默认分钟
                        trendQuery.setLevelType(1);
                        trendQuery.setLevelDuration(1);
                        break;
                }
            }
        } else {
            // 可能查询的是小时粒度
            switch (level) {
                case 1://小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevelDuration(1);
                    break;
                case 2://分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(1);
                    break;
                default://默认分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(1);
                    break;
            }
        }
    }

    /***
     *   通过中继的 srcIP 查询 snmp_dev_port 表中的接口ID
     */
    private void querySnmpRepeatDevIdOrInterfaceId(TrendQuery query, List<Integer> repeatBizDataIds) {

        Integer snmpRepeatId = BaseConstant.FIGURE_INVALID;
        if (!CollectionUtils.isEmpty(repeatBizDataIds)) {
            snmpRepeatId = repeatBizDataIds.get(0);
        }
        Integer devId = BaseConstant.FIGURE_INVALID;
        Integer interfaceId = BaseConstant.FIGURE_INVALID;
        Integer matchingType = TypeEnum.TYPE0.code();
        boolean snmpManualMatching = false;
        // 先查询 snmp_repeat_match_flow 表是否有对应的关系
        SnmpRepeatMatchFlowPO snmpRepeatMatchFlowPO = trendMapper.queryMatchFlow(snmpRepeatId);
        if (Objects.nonNull(snmpRepeatMatchFlowPO)) {
            devId = snmpRepeatMatchFlowPO.getDevId();
            interfaceId = snmpRepeatMatchFlowPO.getInterfaceId();
            matchingType = snmpRepeatMatchFlowPO.getMatchingType();
            snmpManualMatching = true;
        } else {
            SnmpRepeat snmpRepeat = trendMapper.getSnmpRepeatDevIdOrInterfaceId(snmpRepeatId);
            if (snmpRepeat != null) {
                devId = snmpRepeat.getDevId();
                List<DevPort> devPorts = trendMapper.getSnmpDevPort(snmpRepeat.getDevId(), IpVerify.getShortIPv6(snmpRepeat.getSrcIp()));
                if (!CollectionUtils.isEmpty(devPorts)) {
                    DevPort devPortTemp = devPorts.get(0);
                    if (devPortTemp != null) {
                        interfaceId = devPortTemp.getId();
                    }
                }
            }
            Date snmpDevInfoCreateTime = trendMapper.getDevInfoCreateTime(snmpRepeat.getSnmpTaskCode().split("-")[0]);
            query.setSnmpDevInfoCreateTime(snmpDevInfoCreateTime);
        }
        query.setDevId(devId);
        query.setInterfaceId(interfaceId);
        query.setMatchingType(matchingType);
        query.setSnmpManualMatching(snmpManualMatching);
    }

    private Integer getTaskDialInterval(TrendQuery trendQuery, Integer type, List<Integer> repeatBizDataIds) {
        Integer taskDialInterval = null;
        //  1 时延 ， 2 流速
        Integer queryDataType = type;
        if (Objects.isNull(type)) {
            queryDataType = BaseConstant.SNMP_DELAY;
        }
        if (CollectionUtils.isEmpty(repeatBizDataIds)) {
            return taskDialInterval;
        }
        SpecialRepeatDialInterval repeatDialInterval = null;

        if (Objects.equals(queryDataType, BaseConstant.SNMP_FLOW)) {
            // 流量
            boolean snmpManualMatching = trendQuery.isSnmpManualMatching();
            if (snmpManualMatching) {
                RateVo rateVo = trendMapper.queryDeviceRate(trendQuery.getDevId(), queryDataType);
                if (Objects.nonNull(rateVo)) {
                    repeatDialInterval = new SpecialRepeatDialInterval();
                    repeatDialInterval.setDialInterval(rateVo.getRate());
                    repeatDialInterval.setDialIntervalUnit(rateVo.getRateUnit());
                }
            } else {
                // 通过
                repeatDialInterval = trendMapper.getRepeatDialInterval(repeatBizDataIds, queryDataType);
            }
        } else {
            // 时延
            //2025.12.29 判断是否有rping，获取rping的拨测频率
            if (SNMP_DELAY.equals(queryDataType)) {
                taskDialInterval = trendMapper.getRepeatDialIntervalToRping(repeatBizDataIds);
                if (null != taskDialInterval) {
                    return taskDialInterval;
                }
            }
            repeatDialInterval = trendMapper.getRepeatDialInterval(repeatBizDataIds, queryDataType);

        }
        if (Objects.nonNull(repeatDialInterval)) {
            taskDialInterval = repeatDialInterval.getDialInterval();
            if (null != taskDialInterval) {
                if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), BaseConstant.SNMP_TASK_RATE_UNIT_MINUTE)) {
                    // 分钟
                    taskDialInterval = taskDialInterval.intValue() * BaseConstant.TASK_INTERVAL;
                } else if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), BaseConstant.SNMP_TASK_RATE_UNIT_HOUR)) {
                    // 小时
                    taskDialInterval = taskDialInterval.intValue() * BaseConstant.TASK_INTERVAL * BaseConstant.TASK_INTERVAL;
                }
            }
        }

        return taskDialInterval;
    }


    /**
     * 　* @description: 可用率优良率
     * 　* @param
     * 　* @return
     * 　* @author zoujian
     * 　* @date 2020/9/9 14:57
     */
    @Override
    public VTrendEntity getGoodAndUsableRateTrend(TrendQuery trendQuery) throws Exception {
        VTrendEntity trendEntity = new VTrendEntity<VTrendPointInfo>();
        // 0 天,1 小时,2 分钟，3 秒
        trendQuery.setLevel(1);//现在优良率可用率只有一个小时处理
        int level = trendQuery.getLevel();
        List<String> dateTimes = null;

        // 1:秒，2：分，3：小时，4：天，5：周
        // TODO 目前只显示 小时粒度
        int rateUnit = 1;
        if (level == 0) {
            //day
            rateUnit = 4;
            trendQuery.setLevel(0);
        } else {
            // 手动缩放的粒度
            if (trendQuery.getManualZoom() == 1) {
                // 前端传参数  level
                if (level == FIGURE_1) {
                    //hour
                    rateUnit = 3;
                    trendQuery.setLevel(1);
                } else if (level == FIGURE_2) {
                    // 分钟
                    rateUnit = 2;
                } else {
                    // 秒
                    rateUnit = 1;
                }
            } else {
                // 图形单独处理
                if (Objects.nonNull(trendQuery.getGraphType())) {
                    if (trendQuery.getGraphType() == FIGURE_2) {
                        if (level == FIGURE_1) {
                            //hour
                            rateUnit = 3;
                            trendQuery.setLevel(1);
                        } else if (level == FIGURE_2) {
                            // 分钟
                            rateUnit = 2;
                        } else {
                            // 秒
                            rateUnit = 1;
                        }
                    } else {
                        rateUnit = 3;
                        trendQuery.setLevel(1);
                    }
                } else {
                    //hour
                    rateUnit = 3;
                    trendQuery.setLevel(1);
                }
            }
        }
        // 原始时间粒度
        dateTimes = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), rateUnit, 1);

        trendEntity.setLineOnetotal(dateTimes.size());
        trendEntity.setLineTwototal(trendEntity.getLineOnetotal());
        // 查询该任务下所有路径
        List<Integer> linkIdList = trendQuery.getLinkIds();
        List<EngineRoute> engineRouteInfo = trendMapper.findEngineRouteByLinkIds(linkIdList);
        if (engineRouteInfo == null || engineRouteInfo.size() == 0) {
            return null;
        }
        // 查询该任务下所有路径
        List<Integer> routeIds = trendMapper.getRouteIdsByTaskId(engineRouteInfo.get(0).getBizDataId(), null, engineRouteInfo.get(0).getDataSource());
        String commaSeparatedRouteIds = routeIds.stream()
                .map(Object::toString)
                .collect(Collectors.joining(","));
        String linkIds = trendQuery.getLinkId();
        if (commaSeparatedRouteIds != null) {
            if (linkIds != null) {
                linkIds = commaSeparatedRouteIds + "," + linkIds;
            } else {
                linkIds = commaSeparatedRouteIds;
            }
        }
        trendQuery.setLinkId(linkIds);
        // 后面直接用 taskId 和 dataSource 进行查询
        trendQuery.setTaskIds(Lists.newArrayList(engineRouteInfo.get(0).getBizDataId()));
        trendQuery.setDataSource(engineRouteInfo.get(0).getDataSource());

        TrendQueryServiceAdapterImpl queryServiceAdapter = new TrendQueryServiceAdapterImpl(trendClickMapper, trendMapper);
        queryServiceAdapter.execGoodUsableQuery(trendQuery);

        // 获取 中断时长、 劣化时长
//        List<VTrendGoodAndUsablePointInfo> hourPointList = trendClickMapper.getGoodUsablePointsHour(trendQuery);
        List<VTrendGoodAndUsablePointInfo> hourPointList = queryServiceAdapter.getPages();
        Map<String, VTrendGoodAndUsablePointInfo> goodAndUsablePointMap = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(hourPointList)) {
            hourPointList.forEach(item -> {
                goodAndUsablePointMap.put(item.getTime(), item);
            });
        } else {
            return null;
        }
        //获取运行时长
        Map<String, VRunTime> runTimeMap = new LinkedHashMap<>();
//        List<VRunTime> runTimeList = trendClickMapper.getRunTime(trendQuery, level);
        List<VRunTime> runTimeList = queryServiceAdapter.getRunTimes();

        if (!CollectionUtils.isEmpty(runTimeList)) {
            runTimeList.forEach(runTime -> {
                runTimeMap.put(runTime.getDataTime(), runTime);
            });
        }

        List<List<Object>> goodRateList = new LinkedList<>();
        List<List<Object>> usableRateList = new LinkedList<>();

        VTrendGoodAndUsablePointInfo goodAndUsableVTrendPointInfo = null;
        VRunTime runTimeObj = null;
        String goodRate = null, useableRate = null;
        Long runTime = 0L;
        // 总时间
        for (String dateTime : dateTimes) {
            // 运行时长
            runTimeObj = runTimeMap.get(dateTime);
            if (runTimeObj != null) {
                goodAndUsableVTrendPointInfo = goodAndUsablePointMap.get(dateTime);
                if (goodAndUsableVTrendPointInfo != null) {
                    long brokenDuration = goodAndUsableVTrendPointInfo.getBrokenDuration() == null ? -1 : goodAndUsableVTrendPointInfo.getBrokenDuration();
                    long degradatioinDuration = goodAndUsableVTrendPointInfo.getDegradationDuration() == null ? -1 : goodAndUsableVTrendPointInfo.getDegradationDuration();
                    if (brokenDuration == -1 && degradatioinDuration == -1) {
                        goodRate = "100";
                        useableRate = "100";
                    } else {
                        runTime = runTimeObj.getRunTime();
                        brokenDuration = brokenDuration == -1 ? 0 : brokenDuration;
                        degradatioinDuration = degradatioinDuration == -1 ? 0 : degradatioinDuration;
                        goodRate = this.getHalfPercent(runTime - brokenDuration - degradatioinDuration, runTime);
                        useableRate = this.getHalfPercent(runTime - brokenDuration, runTime);
                    }
                } else {
                    goodRate = "100";
                    useableRate = "100";
                }
            } else {
                goodRate = null;
                useableRate = null;
            }
            goodRateList.add(Lists.newArrayList(dateTime, goodRate));
            usableRateList.add(Lists.newArrayList(dateTime, useableRate));
        }

        trendEntity.setLineOne(usableRateList);
        trendEntity.setLineTwo(goodRateList);

        return trendEntity;
    }

    //计算两数百分比
    private String getHalfPercent(long numerator, long denominator) {
        if (numerator <= 0) {
            return "0";
        }
        if (numerator > denominator) {
            return "100";
        }
        BigDecimal numeratorBD = new BigDecimal(numerator * 100);
        BigDecimal denominatorBD = new BigDecimal(denominator);
        if (denominatorBD.compareTo(new BigDecimal(0)) < 1) {
            return null;
        }
        String percentResult = numeratorBD.divide(denominatorBD, 2, RoundingMode.HALF_UP).toString();
        return percentResult;
    }

    @Override
    public SpecialMatchFlow querySpecialMatchFlow(Integer speciaId) {
        return trendMapper.querySpecialMatchFlow(speciaId);
    }

    @Override
    public VTrendEntity getSpecialDataTrend(TrendQuery trendRequestQuery) {

        VTrendEntity<List<String>> trendEntity = new VTrendEntity<>();

        trendEntity.setLineOne(Lists.newLinkedList());
        trendEntity.setLineTwo(Lists.newLinkedList());

        trendEntity.setOutUseRateList(Lists.newLinkedList());
        trendEntity.setInUseRateList(Lists.newLinkedList());
        trendEntity.setBandwidthWarningList(Lists.newLinkedList());

        trendEntity.setLineOnetotal(0);
        trendEntity.setLineTwototal(0);

        // 查看专线是否存在
        SpecialData specialData = trendMapper.querySpecialDataById(trendRequestQuery.getFlowSpeciaId());
        if (Objects.isNull(specialData)) {
            trendEntity.setErrorMsg("专线数据不存在或者已经被删除了");
            return trendEntity;
        }

        SpecialMatchFlow specialMatchFlow = trendMapper.querySpecialMatchFlow(trendRequestQuery.getFlowSpeciaId());
        if (Objects.isNull(specialMatchFlow)) {
            trendEntity.setErrorMsg("查询专线没有匹配的流量信息");
            return trendEntity;
        }
        log.info("没有查询到专线匹配流量信息:{}", trendRequestQuery.getFlowSpeciaId());
        trendEntity.setMatchingType(specialMatchFlow.getMatchingType());
        trendRequestQuery.setInterfaceId(specialMatchFlow.getInterfaceId());
        trendRequestQuery.setDevId(specialMatchFlow.getDevId());
        trendRequestQuery.setSpecialId(trendRequestQuery.getFlowSpeciaId());


        // 0：z-a端匹配，1：a-2端匹配
        Integer matchingType = specialMatchFlow.getMatchingType();


        String startTime = trendRequestQuery.getStartTime();
        String endTime = trendRequestQuery.getEndTime();
        List<String> dateList = Lists.newLinkedList();
        // 查询粒度
        handleTaskDialInterval(trendRequestQuery);

        Integer levelDuration = trendRequestQuery.getLevelDuration();
        if (Objects.isNull(levelDuration)) {
            // 防止报错 ， 默认值处理
            levelDuration = 1;
            trendRequestQuery.setLevelDuration(1);
        }
        Integer level = trendRequestQuery.getLevel();
        // level: 4 秒 ，3 秒，2 分钟，1 小时，0 天
        if (Objects.isNull(level)) {
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DATA_TREND_TYPE, false).ordinal();
        }
        if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_DAY) {
            // 天
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_DAY, levelDuration);
        } else if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_HOUR) {
            // 小时
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_HOUR, levelDuration);
        } else if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_MINUTE) {
            // 分钟
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_MINUTE, levelDuration);
        } else {
            // 秒
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_SECOND, levelDuration);
        }

        List<VSpecialFlowVo> specialFlowTrend = trendClickMapper.getSpecialFlowTrend(trendRequestQuery);
        if (CollectionUtils.isEmpty(specialFlowTrend)) {
            log.info("没有查询到流量数据");
            trendEntity.setLineOnetotal(0);
            trendEntity.setLineTwototal(0);
            return trendEntity;
        }

        Map<String, VSpecialFlowVo> specialFlowTrendCacheMap = specialFlowTrend.stream().collect(Collectors.toMap(VSpecialFlowVo::getKey, t -> t));
        List<VSpecialFlowVo> dataInfoList = new LinkedList<>();
        // 分钟为粒度时，需要单独处理，挪点进行匹配
        if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_MINUTE) {
            {
                dateList = new ArrayList<>();
                String startTime1 = specialFlowTrend.get(0).getKey();
                String endTime1 = specialFlowTrend.get(specialFlowTrend.size() - 1).getKey();
                Integer intervalTime = levelDuration;
                String startTime2 = trendRequestQuery.getStartTime();
                String endTime2 = trendRequestQuery.getEndTime();

                List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(startTime2, startTime1, intervalTime.intValue());
                List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime1, endTime1, intervalTime);
                List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime1, endTime2, intervalTime);
                if (!CollectionUtils.isEmpty(timeList1)) {
                    dateList.addAll(timeList1);
                }
                if (!CollectionUtils.isEmpty(timeList2)) {
                    dateList.addAll(timeList2);
                }
                if (!CollectionUtils.isEmpty(timeList3)) {
                    dateList.addAll(timeList3);
                }
                dateList = dateList.stream().distinct().collect(Collectors.toList());
            }
        }


        // 带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        BigDecimal bandwidth = null;
        if (StringUtils.isNotBlank(specialData.getUpstreamBandwidth())) {
            // 最大带宽
            bandwidth = DataUnitUtils.convertBW(specialData.getUpstreamBandwidth());
            Integer monitorRate = querySpecialMonitorRate();
            if (Objects.nonNull(bandwidth) && Objects.nonNull(monitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(bandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(monitorRate)
                                                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                ).setScale(2, RoundingMode.HALF_UP);
            }
        }

        VSpecialFlowVo data = null;
        for (String time : dateList) {
            data = specialFlowTrendCacheMap.getOrDefault(time, null);
            if (Objects.isNull(data)) {
                data = new VSpecialFlowVo();
            }
            data.setKey(time);
            dataInfoList.add(data);
        }

        // 回收
        specialFlowTrendCacheMap.clear();
        specialFlowTrendCacheMap = null;

        List<List<String>> inDataList = Lists.newLinkedList();
        List<List<String>> outDataList = Lists.newLinkedList();
        List<List<String>> bandwidthWarningList = Lists.newLinkedList();

        BigDecimal maxBandwidth = new BigDecimal("-1");

        for (VSpecialFlowVo dataPointInfo : dataInfoList) {
            String key = dataPointInfo.getKey();
            List<String> point = Lists.newLinkedList();
            point.add(key);
            String value = "";
            if (Objects.nonNull(dataPointInfo.getIntoSpeed())) {
                value = getValue(dataPointInfo.getIntoSpeed());
                maxBandwidth = maxBandwidth.max(dataPointInfo.getIntoSpeed());
            }

            point.add(value);
            inDataList.add(point);

            point = Lists.newLinkedList();
            point.add(key);
            value = "";
            if (Objects.nonNull(dataPointInfo.getOutSpeed())) {
                value = getValue(dataPointInfo.getOutSpeed());
                maxBandwidth = maxBandwidth.max(dataPointInfo.getOutSpeed());
            }

            point.add(value);
            outDataList.add(point);

            if (Objects.nonNull(upstreamWarningBandwidth)) {
                // 带宽警戒线
                point = Lists.newLinkedList();
                point.add(key);
                point.add(upstreamWarningBandwidth.toPlainString());
                bandwidthWarningList.add(point);
            }
        }

        //
        if (Objects.nonNull(matchingType) && matchingType == FIGURE_0) {
            trendEntity.setLineOnetotal(inDataList.size());
            trendEntity.setLineOne(inDataList);
            trendEntity.setLineTwototal(outDataList.size());
            trendEntity.setLineTwo(outDataList);
        } else {
            trendEntity.setLineOnetotal(outDataList.size());
            trendEntity.setLineOne(outDataList);
            trendEntity.setLineTwototal(inDataList.size());
            trendEntity.setLineTwo(inDataList);
        }

//        trendEntity.setLineOnetotal(specialFlowTrend.size());
//        trendEntity.setLineOne(outDataList);
//        trendEntity.setLineTwototal(specialFlowTrend.size());
//        trendEntity.setLineTwo(inDataList);
        trendEntity.setBandwidthWarningList(bandwidthWarningList);

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(bandwidth) && maxBandwidth.compareTo(bandwidth) <= 0) {
            maxBandwidth = bandwidth;
        }
        trendEntity.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));

        trendEntity.setInterfaceIp(trendRequestQuery.getNodeIp());

        Integer interfaceId = trendRequestQuery.getInterfaceId();
        Integer devId = trendRequestQuery.getDevId();

        if (Objects.nonNull(interfaceId) && Objects.nonNull(devId)) {

            List<Integer> orgIds = new ArrayList<>();
            // 简写IP进行查询
            Map<String, String> devInfo3 = trendMapper.getDevInfo3(devId, interfaceId, orgIds);
            if (devInfo3 != null && !devInfo3.isEmpty()) {
                trendEntity.setDevName(devInfo3.get("devName"));
                trendEntity.setInterfaceIp(trendRequestQuery.getNodeIp());
                trendEntity.setInterfaceName(devInfo3.get("interfaceName"));
            }
        }

        return trendEntity;
    }

    private Integer querySpecialMonitorRate() {
        CodeTable codeTable = codeTableQueryService.findByKey("SPECIAL_MONITOR_RATE");
        if (Objects.nonNull(codeTable)) {
            String value = codeTable.getValue();
            if (StringUtils.isNotBlank(value)) {
                try {
                    return Integer.valueOf(value);
                } catch (Exception e) {
                    return null;
                }
            }
        }

        return null;
    }

    private String getValue(BigDecimal decimal) {
        if (Objects.nonNull(decimal)) {
            return decimal.setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        return null;
    }

    /***
     *  查询配置设备端口vlan类型
     */
    private List<Integer> queryDevicePortVlanTypeConfig() {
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
            log.error("查询配置设备端口vlan类型失败， error=>", e);
        }
        return types;
    }

    /**
     * 　* @description:流量趋势图
     * 　* @param
     * 　* @return
     * 　* @author zoujian
     * 　* @date 2020/9/9 17:42
     */
    @SuppressWarnings("unchecked")
    @Override
    public VTrendEntity getDataTrend(TrendQuery trendQuery) {

        VTrendEntity trendEntity = new VTrendEntity<List<Object>>();
        trendEntity.setLineTwototal(0);
        trendEntity.setLineOnetotal(0);
        trendEntity.setLineTwo(Collections.EMPTY_LIST);
        trendEntity.setLineOne(Collections.EMPTY_LIST);
        trendEntity.setBandwidthWarningList(Collections.EMPTY_LIST);

        List<Integer> linkIdList = trendQuery.getLinkIds();
        if (CollectionUtils.isEmpty(linkIdList)) {
            return trendEntity;
        }
        List<EngineRoute> engineRoutes = trendMapper.findEngineRouteByLinkIds(linkIdList);
        if (CollectionUtils.isEmpty(engineRoutes)) {
            return trendEntity;
        }

        // 节点IP 匹配到了专线，因此要查询专线的流量数据
        // 这种情况主要针对于 源到目标的情况
        Integer dialConfigSpecialId = queryDedicatedLineMatch(trendQuery, engineRoutes);
        if (Objects.nonNull(dialConfigSpecialId)) {
            trendQuery.setFlowSpeciaId(dialConfigSpecialId);
            SpecialMatchFlow specialMatchFlow = trendMapper.querySpecialMatchFlow(dialConfigSpecialId);
            if (Objects.nonNull(specialMatchFlow)) {
                return getSpecialDataTrend(trendQuery);
            }
        }

        // 流量
        //2024-01-19 张高力确认，当流速是拨测任务时，通过探针id与采集任务的映射探针做关联，可能会存在多个关联的采集任务，取id最小的采集器任务对应的流速周期
        Integer dataSource = engineRoutes.get(0).getDataSource();
        if (DataSourceEnum.DIAL_TEST_PROBE.code() == dataSource) {
            handleLevelTypeAndDurationSysDialConfigFlow(trendQuery, engineRoutes);
        } else {
            handleLevelTypeAndDuration(trendQuery, engineRoutes, BaseConstant.SNMP_FLOW);
        }
        /*handleLevelTypeAndDuration(trendQuery, engineRoutes, BaseConstant.SNMP_FLOW);*/
        //step 1  判断是否是专线
        //专线没查到数据，再判断是否是中继 中继取本端，探针去当前节点s
        if (trendQuery.getSnmp()) {
            // 中继直接 用 设备ID和接口ID进行查询
            trendQuery.setInterfaceId(trendQuery.getInterfaceId());
            trendQuery.setDevId(trendQuery.getDevId());
        } else {
            trendQuery.setInterfaceId(trendQuery.getInterfaceId());
            trendQuery.setDevId(trendQuery.getDevId());
        }
        if (null == trendQuery.getDevId()) {
            log.info("没有查出来流量数据");
            return trendEntity;
        }
        if (trendQuery.getDevId() == BaseConstant.FIGURE_INVALID) {
            log.info("没有查出来流量数据");
            return trendEntity;
        }
        String tableName = DynamicTableContext.genSnmpFlowTableName(trendQuery.getDevId());
        trendQuery.setSnmpFlowTableName(tableName);
        Long total = trendClickMapper.getDataPointCount(trendQuery);
        if (total == null || total == 0) {
            log.info("没有查出来流量数据");
            return trendEntity;
        }


        // 带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        // 接口带宽
        BigDecimal bandwidth = null;
        // 获取接口的带宽
        Integer queryInterfaceId = trendQuery.getInterfaceId();
        if (Objects.nonNull(queryInterfaceId)) {
            SnmpDevPortBandwidth portBandwidth = trendMapper.querySnmpDevPortBandwidth(queryInterfaceId);
            if (Objects.nonNull(portBandwidth)) {
                List<Integer> portTypes = queryDevicePortVlanTypeConfig();
                if (portTypes.contains(portBandwidth.getType())) {
                    bandwidth = null;
                } else {
                    if (Objects.nonNull(portBandwidth.getBandwidth())) {
                        bandwidth = new BigDecimal(portBandwidth.getBandwidth());
                    }
                }
            }
            Integer monitorRate = queryDeviceMonitorRate();
            if (Objects.nonNull(bandwidth) && Objects.nonNull(monitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(bandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(monitorRate)
                                                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                ).setScale(2, RoundingMode.HALF_UP);
            }
        }

        List<List<Object>> inDataList = new LinkedList<>();
        List<List<Object>> outDataList = new LinkedList<>();
        List<List<Object>> bandwidthWarningList = new LinkedList<>();

        List<String> dataPoint = null;

        if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_MINUTE) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_MINUTE, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_HOUR) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_HOUR, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_DAY) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_DAY, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_SECOND) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_SECOND, trendQuery.getLevelDuration());
        }

        trendEntity.setLineOnetotal(Long.valueOf(dataPoint.size()));
        trendEntity.setLineTwototal(Long.valueOf(dataPoint.size()));
        //转换成Map
        Map<String, VTrendDataPointInfo> dataPointMap = new LinkedHashMap<>();
        for (String time : dataPoint) {
            dataPointMap.put(time, new VTrendDataPointInfo(time, null, null));
        }
        List<VTrendDataPointInfo> dataPointInfoList = trendClickMapper.getDataPoints(trendQuery);
        if (dataPointInfoList != null && dataPointInfoList.size() > 0) {
            Map<String, VTrendDataPointInfo> map = new HashMap<>();
            for (VTrendDataPointInfo data : dataPointInfoList) {
                map.put(data.getKey(), data);
            }
            for (Map.Entry<String, VTrendDataPointInfo> infoEntry : dataPointMap.entrySet()) {
                VTrendDataPointInfo vTrendDataPointInfo = map.get(infoEntry.getKey());
                if (vTrendDataPointInfo != null) {
                    dataPointMap.put(infoEntry.getKey(), vTrendDataPointInfo);
                }
            }
        } else {
            return trendEntity;
        }

        // 最大带宽
        BigDecimal maxBandwidth = new BigDecimal("-1");

        for (Map.Entry<String, VTrendDataPointInfo> entry : dataPointMap.entrySet()) {
            String key = entry.getKey();
            VTrendDataPointInfo dataPointInfo = entry.getValue();
            List<Object> point = new ArrayList<>(2);
            point.add(key);
            String value = "";
            if (Objects.nonNull(dataPointInfo.getInData()) && dataPointInfo.getInData() >= 0) {
                value = dataPointInfo.getInData().toString();
                maxBandwidth = maxBandwidth.max(new BigDecimal(dataPointInfo.getInData().toString()));
            }
            point.add(value);
            inDataList.add(point);


            point = new ArrayList<>(2);
            point.add(key);
            value = "";
            if (Objects.nonNull(dataPointInfo.getOutData()) && dataPointInfo.getOutData() >= 0) {
                value = dataPointInfo.getOutData().toString();
                maxBandwidth = maxBandwidth.max(new BigDecimal(dataPointInfo.getOutData().toString()));
            }
            point.add(value);
            outDataList.add(point);

            // 添加带框警戒线
            if (Objects.nonNull(upstreamWarningBandwidth)) {
                point = new ArrayList<>(2);
                point.add(key);
                point.add(upstreamWarningBandwidth.toPlainString());
                bandwidthWarningList.add(point);
            }
        }

        // 默认的对应关系是 0 。本端→对端 。
        // 1 就要取反
        // 匹配关系(0：出流速对应的是（本端→对端），1：出流速对应的是（对端→本端）
//        Integer matchingType = trendQuery.getMatchingType();
//        if (Objects.nonNull(matchingType) && matchingType == TypeEnum.TYPE1.code()) {
//            trendEntity.setLineOne(inDataList);
//            trendEntity.setLineTwo(outDataList);
//        }else{
//            trendEntity.setLineOne(outDataList);
//            trendEntity.setLineTwo(inDataList);
//        }
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwo(inDataList);
        trendEntity.setBandwidthWarningList(bandwidthWarningList);

        // 获取最大带宽
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }
        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(bandwidth) && maxBandwidth.compareTo(bandwidth) <= 0) {
            maxBandwidth = bandwidth;
        }
        trendEntity.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));

        Integer interfaceId = trendQuery.getInterfaceId();
        Integer devId = trendQuery.getDevId();
        if (Objects.nonNull(interfaceId) && Objects.nonNull(devId)) {

            List<Integer> orgIds = new ArrayList<>();
            if (!trendQuery.getSnmp() && dataPointInfoList != null && dataPointInfoList.size() > 0) {
                // 简写IP进行查询
                orgIds = dataPointInfoList.stream().filter(da -> null != da.getOrgId()).map(da -> da.getOrgId()).distinct().collect(Collectors.toList());
            }
            // 简写IP进行查询
            Map<String, String> devInfo3 = trendMapper.getDevInfo3(devId, interfaceId, orgIds);
            if (devInfo3 != null && !devInfo3.isEmpty()) {
                trendEntity.setDevName(devInfo3.get("devName"));
                trendEntity.setInterfaceIp(trendQuery.getNodeIp());
                trendEntity.setInterfaceName(devInfo3.get("interfaceName"));
            }
        }
        return trendEntity;
    }

    private Integer queryDeviceMonitorRate() {
        CodeTable codeTable = codeTableQueryService.findByKey("PORT_MONITOR_RATE");
        if (Objects.nonNull(codeTable)) {
            String value = codeTable.getValue();
            if (StringUtils.isNotBlank(value)) {
                try {
                    return Integer.valueOf(value);
                } catch (Exception e) {
                    return null;
                }
            }
        }

        return null;

    }

    @Override
    public List<BizIpRPort> getIpNamePort() {
        return trendMapper.getIpNamePort();
    }

    @Override
    public VSysDialConfigVo getPathType(List<Integer> linkIds) {
        if (linkIds.size() > 0) {
            return trendMapper.getPathType(linkIds.get(0));
        }
        return null;
    }

    @Override
    public LinkInfo getLinkInfoByIds(List<Integer> linkIds) {
        return trendMapper.getLinkInfoByIds(linkIds);
    }

    @Override
    public LinkInfo getLinkInfoByIp(String linkId, String ip, String sourceIp) {
        // 可能存在多条链路id，所以分隔id取第一个
        // 统一用简写查询
        ip = IpVerify.getShortIPv6(ip);
        sourceIp = IpVerify.getShortIPv6(sourceIp);
        String[] linkids = linkId.split(",");
        LinkInfo info = trendMapper.getLinkInfoByIp(Integer.parseInt(linkids[0]), ip);
        if (info == null || StringUtils.isBlank(info.getDestName())) {
            info = new LinkInfo();
            String devName = trendMapper.getDevName(ip);
            if (StringUtils.isNotBlank(devName)) {
                info.setDestName(devName);
            } else {
                info.setDestName(trendMapper.getDeviceName(sourceIp, ip));
            }
        }
        return info;
    }

    @Override
    public Map<String, String> getDevNameAndPort(String srcIp, String destIp, String devIp) {
        return trendMapper.getDevNameAndPort(srcIp, destIp, devIp);
    }

    @Override
    public EngineRoute getEngineActiveRoute(Integer taskId) {
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        sysDialConfigQuery.setTaskId(taskId);
        // 查询活跃的路径信息
        sysDialConfigQuery.setRouteStatus(1);
        return trendMapper.getEngineRoutes(sysDialConfigQuery);
    }

    @Override
    public EngineRoute getEngineActiveRouteBySelective(SysDialConfig configQuery) {
        SysDialConfig dialConfigBySelective = this.getDialConfigBySelective(configQuery);
        if (Objects.isNull(dialConfigBySelective)) {
            return null;
        }
        return this.getEngineActiveRoute(dialConfigBySelective.getId());
    }

    @Override
    public SysGether getGetherBySourceIp(String sourceIp) {
        return trendMapper.getGetherBySourceIp(sourceIp);
    }

    @Override
    public SysDialConfig getTaskByDestIp(String sourceIp, String destIp, Integer configType) {
        return trendMapper.getTaskByDestIp(sourceIp, destIp, configType);
    }

    @Override
    public SysDialConfig getDialConfigBySelective(SysDialConfig sysDialConfig) {
        //探针+探针端口+拨测类型（UDP、TCP）+目标（IP/MAC（如果IP、mac同时存在，取mac））+目标端口；
//        探针+拨测类型（ping)+目标（IP/MAC（如果IP、mac同时存在，取mac））
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        // 增加机构条件限制
//        sysDialConfigQuery.setOrgId(sysDialConfig.getOrgId());
        sysDialConfigQuery.setParentId(StatusEnum.STATUS0.code());
        sysDialConfigQuery.setIsPaisheng(String.valueOf(StatusEnum.STATUS0.code()));
        sysDialConfigQuery.setConfigType(sysDialConfig.getConfigType());
        sysDialConfigQuery.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
        sysDialConfigQuery.setDestIp(IpVerify.getShortIPv6(sysDialConfig.handleNatDestIp()));
        if (Objects.nonNull(sysDialConfig.getSourcePort())) {
            sysDialConfigQuery.setSourcePort(sysDialConfig.getSourcePort());
        }
        if (Objects.nonNull(sysDialConfig.getDestPort())) {
            sysDialConfigQuery.setDestPort(sysDialConfig.getDestPort());
        }
        if (StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfigQuery.setDestMac(sysDialConfig.getDestMac());
        }
        return trendMapper.selectBySelective(sysDialConfigQuery);
    }


    public Map<String, VTrendDelayAndLosePointInfo> sortLoseByKey(Map<String, VTrendDelayAndLosePointInfo> map) {
        Object[] keys = map.keySet().toArray();
        Arrays.sort(keys);
        Map<String, VTrendDelayAndLosePointInfo> sortMap = new LinkedHashMap<>();
        for (int i = 0; i < keys.length; i++) {
            sortMap.put(keys[i].toString(), map.get(keys[i]));
        }
        return sortMap;
    }

    private Map<String, VTrendDataPointInfo> sortTrendDataByKey(Map<String, VTrendDataPointInfo> map) {
        Object[] keys = map.keySet().toArray();
        Arrays.sort(keys);
        Map<String, VTrendDataPointInfo> sortMap = new LinkedHashMap<>();
        for (int i = 0; i < keys.length; i++) {
            sortMap.put(keys[i].toString(), map.get(keys[i]));
        }
        return sortMap;
    }
}
