package com.wdkj.plugs.specquality.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.specquality.dao.click.ISpecqualityTrendClickDao;
import com.wdkj.plugs.specquality.dao.mysql.ISpecqualityTrendDataDao;
import com.wdkj.plugs.specquality.service.ISpecqualityTrendDataService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.percent.GoodRateUtil;
import com.wdkj.plugs.utils.trend.TrendUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.COLON;

/**
 * 专线质差分析趋势图
 *
 * @author WuJuncheng
 * @date 2021/08/05
 */
@Service
public class SpecqualityTrendDataServiceImpl implements ISpecqualityTrendDataService {

    @Resource
    private ISpecqualityTrendDataDao trendMapper;
    @Resource
    private ISpecqualityTrendClickDao clickTrendDao;

    @Override
    public List<Map<String, String>> getIpNamePort() {
        return trendMapper.getIpNamePort();
    }

    @Override
    public Map<String, String> getNodesNameMap() {
        List<Map<String, String>> specialNodeNameList = trendMapper.getNodesName();
        Map<String, String> nodesNameMapNew = new HashMap<>(12);
        specialNodeNameList.forEach(nodeNameMap -> {
            if (nodeNameMap != null) {
                nodesNameMapNew.put(nodeNameMap.get("ip"), nodeNameMap.get("name"));
            }
        });
        return nodesNameMapNew;
    }

    @Override
    public VTrendEntity<?> getDelayAndLostTrend(TrendRequestQuery trendRequestQuery) {
        VTrendEntity<List<String>> trendEntity = new VTrendEntity<List<String>>();
        final String nodeIp = trendRequestQuery.getNodeIp();
        int queryType = trendRequestQuery.getQueryType();
        List<Integer> linkIdList = trendRequestQuery.getLinkIds();
        if (queryType == TrendRequestQuery.QUERY_LINK) {
            String pingTableName = DynamicTableContext.genPingDataTableName(nodeIp, Integer.parseInt(trendRequestQuery.getLinkId()));
            trendRequestQuery.setTableName(pingTableName);
            Long linkDelayTotal = clickTrendDao.getLinkDelayPointCount(trendRequestQuery);
            if (linkDelayTotal == null || linkDelayTotal == 0) {
                trendEntity.setLineOnetotal(0);
            } else {
                List<VPointInfo> delayPointList = clickTrendDao.getLinkDelayPoints(trendRequestQuery);
                List<List<String>> lineOneList = new ArrayList<>();
                delayPointList.forEach(point -> {
                    List<String> pointData = new ArrayList<>();
                    pointData.add(point.getKey());
                    String value = point.getValue();
                    if (value != null && value.contains(COLON)) {
                        value = "";
                    }
                    pointData.add(value);
                    lineOneList.add(pointData);
                });
                trendEntity.setLineOnetotal(linkDelayTotal);
                trendEntity.setLineOne(lineOneList);
            }

            Map<String, Integer> linkIdTraceTableNameMap = new HashMap<>(12);
            linkIdList.forEach(id -> {
                linkIdTraceTableNameMap.put(DynamicTableContext.genTraceDataTableName(nodeIp, id, trendRequestQuery.getLevel(), false), id);
            });
            trendRequestQuery.setLinkIdTableNameMap(linkIdTraceTableNameMap);
            Long linkLosePointTotal = clickTrendDao.getLinkLosePointCount(trendRequestQuery);
            if (linkLosePointTotal == null || linkLosePointTotal == 0) {
                trendEntity.setLineTwototal(0);
            } else {
                List<VPointInfo> linkLosePointList = clickTrendDao.getLinkLosePoints(trendRequestQuery);
                trendEntity.setLineTwototal(linkLosePointTotal);
                List<List<String>> lineTwoList = new ArrayList<>();
                linkLosePointList.forEach(point -> {
                    List<String> pointData = new ArrayList<>();
                    pointData.add(point.getKey());
                    pointData.add(point.getValue());
                    lineTwoList.add(pointData);
                });
                trendEntity.setLineTwo(lineTwoList);
            }
            return trendEntity;
        } else if (queryType == TrendRequestQuery.QUERY_NODES) {
            String preNodeIp = trendRequestQuery.getPreNodeIp();
            String curNodeIp = trendRequestQuery.getNodeIp();
            Map<String, Integer> linkIdTableNameMap = new HashMap<>(12);
            linkIdList.forEach(id -> {
                linkIdTableNameMap.put(DynamicTableContext.genTraceDataTableName(nodeIp, id, trendRequestQuery.getLevel(), false), id);
            });
            trendRequestQuery.setLinkIdTableNameMap(linkIdTableNameMap);
            Long total = 0L;
            if (trendRequestQuery.getSpecial() != null && trendRequestQuery.getSpecial()) {
                // 专线特殊处理
                // 探针专线只使用Z端ip匹配
                trendRequestQuery.setPreNodeIp(null);
                total = clickTrendDao.getNodesDelayAndLosePointCount(trendRequestQuery);
                // Z端ip未匹配到数据，则判断是否snmp，snmp再使用A端ip获取时延丢包
                if (total == null || total == 0) {
                    if (trendRequestQuery.getSnmp() != null && trendRequestQuery.getSnmp()) {
                        linkIdList.forEach(id -> {
                            linkIdTableNameMap.put(DynamicTableContext.genTraceDataTableName(preNodeIp, id), id);
                        });
                        trendRequestQuery.setLinkIdTableNameMap(linkIdTableNameMap);
                        trendRequestQuery.setNodeIp(preNodeIp);
                        trendRequestQuery.setPreNodeIp(nodeIp);
                        total = clickTrendDao.getNodesDelayAndLosePointCount(trendRequestQuery);
                    }
                }
            } else {
                total = clickTrendDao.getNodesDelayAndLosePointCount(trendRequestQuery);
            }

            if (total == null || total == 0) {
                if (trendRequestQuery.getSnmp() != null && trendRequestQuery.getSnmp()) {
                    trendRequestQuery.setNodeIp(trendRequestQuery.getPreNodeIp());
                    trendRequestQuery.setPreNodeIp(nodeIp);
                    Map<String, Integer> specialLinkIdTableNameMap = new HashMap<>(12);
                    linkIdList.forEach(id -> {
                        specialLinkIdTableNameMap.put(
                                DynamicTableContext.genTraceDataTableName(nodeIp, id, trendRequestQuery.getLevel(), false),
                                id);
                    });
                    trendRequestQuery.setLinkIdTableNameMap(specialLinkIdTableNameMap);
                    total = clickTrendDao.getNodesDelayAndLosePointCount(trendRequestQuery);
                    if (total == null || total == 0) {
                        trendEntity.setLineOnetotal(0);
                        trendEntity.setLineTwototal(0);
                        return trendEntity;
                    }
                } else {
                    trendEntity.setLineOnetotal(0);
                    trendEntity.setLineTwototal(0);
                    return trendEntity;
                }
            }
            List<VDelayAndLosePointInfo> dataList = clickTrendDao.getNodesDelayAndLosePoints(trendRequestQuery);
            // 封装时延、丢包点对象
            List<List<String>> delayPointList = new LinkedList<>();
            List<List<String>> losePointList = new LinkedList<>();
            dataList.forEach(delayAndLosePointInfo -> {
                List<String> point = new ArrayList<>();
                point.add(delayAndLosePointInfo.getTime());
                String delay = delayAndLosePointInfo.getDelay();
                if (delayAndLosePointInfo.getDelay() != null && delayAndLosePointInfo.getDelay().contains(COLON)) {
                    delay = "";
                }
                point.add(delay);
                delayPointList.add(point);

                point = new ArrayList<>();
                point.add(delayAndLosePointInfo.getTime());
                point.add(delayAndLosePointInfo.getLoseRate());
                losePointList.add(point);
            });
            // 恢复ip值，前端还要使用
            trendRequestQuery.setPreNodeIp(preNodeIp);
            trendRequestQuery.setNodeIp(curNodeIp);

            trendEntity.setLineOnetotal(total);
            trendEntity.setLineTwototal(total);
            trendEntity.setLineOne(delayPointList);
            trendEntity.setLineTwo(losePointList);
            return trendEntity;
        } else {
            return trendEntity;
        }
    }


    @Override
    public Map<String, Object> getGoodRateTrend(SpecialIndexQuery specialIndexQuery) {
        if (StringUtils.isBlank(specialIndexQuery.getLinkIds())) {
            return Collections.EMPTY_MAP;
        }

        String endTime = specialIndexQuery.getEndTime();
        String startTime = specialIndexQuery.getStartTime();

        Map<String, Object> resultMap = new HashMap<>(6);
        //获取表名
        int level = 1;
        if (Objects.isNull(specialIndexQuery.getLevel())) {
            // 4 秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.RATE_TREND_TYPE, false).ordinal();
        } else {
            level = specialIndexQuery.getLevel();
        }
        //1:小时，0：天
        specialIndexQuery.setLevel(level);
        specialIndexQuery.setSpecialIdList(Lists.newArrayList(specialIndexQuery.getSpecialId()));
        resultMap.put("level", level);
//        List<String> dateList = DateUtil.getDateTimeList(startTime, endTime, 3, 1);
        List<String> dateList;
        if (level == 0) {
            dateList = DateUtil.getDateList(startTime, endTime);
        } else {
            startTime = startTime.substring(0, 14) + "00:00";
            dateList = DateUtil.getDateList(startTime, endTime, "yyyy-MM-dd HH:mm:ss", "hour", 1);
        }

        SpecqualityGoodUsableQueryServiceAdapterImpl goodQueryServiceAdapter
                = new SpecqualityGoodUsableQueryServiceAdapterImpl(clickTrendDao, trendMapper);

        goodQueryServiceAdapter.execGoodUsableQuery(specialIndexQuery);
        // 计算可用率、优良率
        List<List<String>> useRateList = new LinkedList<>();
        List<List<String>> goodRateList = new LinkedList<>();
        List<List<String>> nrGoodRateList = new LinkedList<>();
        List<List<String>> nrUseRateList = new LinkedList<>();
        // 查询数据上报时间
        Map<String, Long> runTimeDataMap = Maps.newHashMap();
        List<VRunTime> specialDataTime = goodQueryServiceAdapter.getRunTimes();
        if (!CollectionUtils.isEmpty(specialDataTime)) {
            specialDataTime.forEach(vRunTime -> {
                runTimeDataMap.put(vRunTime.getDataTime(), vRunTime.getRunTime());
            });
        }
        // 事件
        Map<String, VSpecialFaultTime> specialDataMap = Maps.newHashMap();
        List<VSpecialFaultTime> list = goodQueryServiceAdapter.getPages();
        if (!CollectionUtils.isEmpty(list)) {
            list.forEach(vRunTime -> {
                specialDataMap.put(vRunTime.getDataTime(), vRunTime);
            });
        }

        for (String date : dateList) {

            List<String> useRateArray = new LinkedList<>();
            List<String> goodRateArray = new LinkedList<>();
            List<String> nrUseRateArray = new LinkedList<>();
            List<String> nrGoodRateArray = new LinkedList<>();
            useRateArray.add(date);
            goodRateArray.add(date);
            nrUseRateArray.add(date);
            nrGoodRateArray.add(date);

            Long runTime = runTimeDataMap.get(date);
            if (runTime != null) {
                VSpecialFaultTime faultTimeBo = specialDataMap.get(date);
                if (faultTimeBo == null) {
                    useRateArray.add("100.0");
                    goodRateArray.add("100.0");
                    nrUseRateArray.add("100.0");
                    nrGoodRateArray.add("100.0");
                } else {
                    Long brokenTime = faultTimeBo.getBrokenTime();
                    Long cutTime = faultTimeBo.getCutTime();
                    Long powerDownTime = faultTimeBo.getPowerDownTime();
                    Long busyTime = faultTimeBo.getBusyTime();
                    Long totalDegradationTime = faultTimeBo.getTotalDegradationTime();

                    Double useRate = GoodRateUtil.getUseRate(runTime, brokenTime);
                    Double goodRate = GoodRateUtil.getGoodRate(runTime, brokenTime, totalDegradationTime);
                    Double nrUseRate = GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime);
                    Double nrGoodRate = GoodRateUtil.getNrGoodRate(runTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime);

                    useRateArray.add(useRate == null ? "" : useRate + "");
                    goodRateArray.add(goodRate == null ? "" : goodRate + "");
                    nrUseRateArray.add(nrUseRate == null ? "" : nrUseRate + "");
                    nrGoodRateArray.add(nrGoodRate == null ? "" : nrGoodRate + "");
                }
            } else {
                useRateArray.add("");
                goodRateArray.add("");
                nrUseRateArray.add("");
                nrGoodRateArray.add("");
            }
            useRateList.add(useRateArray);
            goodRateList.add(goodRateArray);
            nrUseRateList.add(nrUseRateArray);
            nrGoodRateList.add(nrGoodRateArray);
        }

        resultMap.put("useRateList", useRateList);
        resultMap.put("goodRateList", goodRateList);
        resultMap.put("nrGoodRateList", nrGoodRateList);
        resultMap.put("nrUseRateList", nrUseRateList);
        return resultMap;
    }


    public Map<String, Object> getGoodRateTrendTemp(SpecialIndexQuery specialIndexQuery) {
        if (StringUtils.isBlank(specialIndexQuery.getLinkIds())) {
            return Collections.EMPTY_MAP;
        }

        String endTime = specialIndexQuery.getEndTime();
        String startTime = specialIndexQuery.getStartTime();

        Map<String, Object> resultMap = new HashMap<>(6);
        // 封装查询参数
        Map<String, Object> map = new HashMap<>(8);
        map.put("specialZIp", specialIndexQuery.getSpecialZIp());
        map.put("specialAIp", specialIndexQuery.getSpecialAIp());
        map.put("startTime", startTime);
        map.put("endTime", endTime);
        map.put("linkIds", specialIndexQuery.getLinkIds());
        map.put("specialId", specialIndexQuery.getSpecialId());
        //获取表名
        int level = 1;
        if (Objects.isNull(specialIndexQuery.getLevel())) {
            // 4 秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.RATE_TREND_TYPE, false).ordinal();
        } else {
            level = specialIndexQuery.getLevel();
        }
        //1:小时，0：天
        specialIndexQuery.setLevel(level);
        map.put("level", level);
        resultMap.put("level", level);
        List<String> dateList;
        if (level == 0) {
            dateList = DateUtil.getDateList(startTime, endTime);
        } else {
            startTime = startTime.substring(0, 14) + "00:00";
            dateList = DateUtil.getDateList(startTime, endTime, "yyyy-MM-dd HH:mm:ss", "hour", 1);
        }

        // 计算可用率、优良率
        List<List<String>> useRateList = new LinkedList<>();
        List<List<String>> goodRateList = new LinkedList<>();
        List<List<String>> nrGoodRateList = new LinkedList<>();
        List<List<String>> nrUseRateList = new LinkedList<>();
        // 查询数据上报时间
        List<String> specialDataTime = clickTrendDao.getSpecialDataTime(map);
        // 事件
        List<VSpecialFaultTime> list = clickTrendDao.getSpecialFaultTime(map);

        for (String date : dateList) {
            List<String> useRateArray = new LinkedList<>();
            List<String> goodRateArray = new LinkedList<>();
            List<String> nrUseRateArray = new LinkedList<>();
            List<String> nrGoodRateArray = new LinkedList<>();
            useRateArray.add(date);
            goodRateArray.add(date);
            nrUseRateArray.add(date);
            nrGoodRateArray.add(date);

            boolean flag = false;
            for (VSpecialFaultTime faultTimeBo : list) {
                if (date.equals(faultTimeBo.getDataTime())) {
                    Long runTime = faultTimeBo.getRunTime();
                    Long brokenTime = faultTimeBo.getBrokenTime();
                    Long cutTime = faultTimeBo.getCutTime();
                    Long powerDownTime = faultTimeBo.getPowerDownTime();
                    Long busyTime = faultTimeBo.getBusyTime();
                    Long totalDegradationTime = faultTimeBo.getTotalDegradationTime();
                    DateTimeFormatter dtfHour = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:00:00");
                    Double useRate = GoodRateUtil.getUseRate(runTime, brokenTime);
                    Double goodRate = GoodRateUtil.getGoodRate(runTime, brokenTime, totalDegradationTime);
                    Double nrUseRate = GoodRateUtil.getNrUseRate(runTime, brokenTime, cutTime, powerDownTime);
                    Double nrGoodRate = GoodRateUtil.getNrGoodRate(runTime, brokenTime, totalDegradationTime, cutTime, powerDownTime, busyTime);
                    if (!LocalDateTime.parse(date, dtfHour).
                            equals(LocalDateTime.parse(LocalDateTime.now().format(dtfHour), dtfHour).plusHours(1))) {
                        useRateArray.add(useRate == null ? "" : useRate + "");
                        goodRateArray.add(goodRate == null ? "" : goodRate + "");
                        nrUseRateArray.add(nrUseRate == null ? "" : nrUseRate + "");
                        nrGoodRateArray.add(nrGoodRate == null ? "" : nrGoodRate + "");
                    } else {
                        useRateArray.add("");
                        goodRateArray.add("");
                        nrUseRateArray.add("");
                        nrGoodRateArray.add("");
                    }

                    flag = true;
                    break;
                }
            }
            if (!flag) {
                if (specialDataTime.contains(date)) {
                    useRateArray.add("100.0");
                    goodRateArray.add("100.0");
                    nrUseRateArray.add("100.0");
                    nrGoodRateArray.add("100.0");
                } else {
                    useRateArray.add("");
                    goodRateArray.add("");
                    nrUseRateArray.add("");
                    nrGoodRateArray.add("");
                }
            }
            useRateList.add(useRateArray);
            goodRateList.add(goodRateArray);
            nrUseRateList.add(nrUseRateArray);
            nrGoodRateList.add(nrGoodRateArray);
        }

        resultMap.put("useRateList", useRateList);
        resultMap.put("goodRateList", goodRateList);
        resultMap.put("nrGoodRateList", nrGoodRateList);
        resultMap.put("nrUseRateList", nrUseRateList);
        return resultMap;
    }
}
