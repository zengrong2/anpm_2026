package com.wdkj.plugs.pathrun.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.GongHangIndexBo;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.bo.device.BatchNodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.NodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.VirtualHostNodeQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineEventPO;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.pathrun.dao.click.IClickTrendDao;
import com.wdkj.plugs.pathrun.dao.mysql.ITrendDataDao;
import com.wdkj.plugs.pathrun.dao.mysql.SpecialMatchFlowMapper;
import com.wdkj.plugs.pathrun.service.ITrendDataService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DataSourceEnum;
import com.wdkj.plugs.utils.enu.PathDedicatedLineMatchRuleType;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * Description:
 * Created by liupan ON 2021/4/1
 */
@Service
public class TrendDataServiceImpl implements ITrendDataService {

    protected static final Logger logger = LoggerFactory.getLogger(TrendDataServiceImpl.class);

    @Autowired
    private LocaleMessage localeMessage;

    private static Logger log = LoggerFactory.getLogger(TrendDataServiceImpl.class);

    @Autowired
    private ITrendDataDao trendMapper;
    @Autowired
    private IClickTrendDao clickTrendDao;
    @Autowired
    private PathRunRestTemplateAware pathRunRestTemplateAware;
    @Autowired
    private SpecialMatchFlowMapper specialMatchFlowMapper;

    @Resource
    private ICodeTableQueryService codeTableQueryService;

    private final String DEFAULT_LINK_ID = "-1";

    /*@Override
    public VTrendEntity<?> getDataTrend(TrendRequestQuery trendRequestQuery) {
        VTrendEntity<List<String>> trendEntity = new VTrendEntity<List<String>>();
        Long total = clickTrendDao.getDataPointCount(trendRequestQuery);
        if (total == null || total == 0) {
            trendEntity.setLineOnetotal(0);
            trendEntity.setLineTwototal(0);
            return trendEntity;
        }
        List<VDataPointInfo> dataPointInfoList = clickTrendDao.getDataPoints(trendRequestQuery);
        List<List<String>> inDataList = new ArrayList<>();
        List<List<String>> outDataList = new ArrayList<>();
        dataPointInfoList.forEach(dataPointInfo -> {
            String key = dataPointInfo.getKey();
            List<String> point = new ArrayList<>();
            point.clear();
            point.add(key);
            point.add(dataPointInfo.getInData() + "");
            inDataList.add(point);

            point = new ArrayList<>();
            point.add(key);
            point.add(dataPointInfo.getOutData() + "");
            outDataList.add(point);
        });
        trendEntity.setLineOnetotal(total);
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwototal(total);
        trendEntity.setLineTwo(inDataList);
        return trendEntity;
    }*/

    @Override
    public List<Map<String, String>> getIpNamePort() {
        return trendMapper.getIpNamePort();
    }

    @Override
    public Map<String, String> getNodesNameMap(String srcIp, String destIp) {
        List<String> ips = new ArrayList<>(2);
        if(StringUtils.isNotBlank(srcIp)){
            ips.add(srcIp);
        }
        if(StringUtils.isNotBlank(destIp)){
            ips.add(destIp);
        }
        if(CollectionUtils.isEmpty(ips)){
            return Collections.EMPTY_MAP;
        }
        List<Map<String, String>> specialNodeNameList = trendMapper.getNodesName(ips);
        Map<String, String> nodesNameMapNew = new HashMap<>(12);
        specialNodeNameList.forEach(nodeNameMap -> {
            if (nodeNameMap != null) {
                nodesNameMapNew.put(nodeNameMap.get("ip"), nodeNameMap.get("name"));
            }
        });
        return nodesNameMapNew;
    }

    /**
     * 处理分析对象颗粒度类型和时长
     *
     * @param trendQuery
     */
    private void handleLevelTypeAndDuration(TrendRequestQuery trendQuery) {

        int level = trendQuery.getLevel();
        int dialInterval = 0;
        Integer taskDialInterval = null;
        List<Integer> bizDataIds = null;
        // 如果是分钟和秒的粒度 ， 就查询 原始粒度
        if (TrendUtils.QUERY_LEVEL.MINUTE.ordinal() == trendQuery.getLevel() ||
                TrendUtils.QUERY_LEVEL.DETAIL_NORMAL.ordinal() == trendQuery.getLevel() ||
                TrendUtils.QUERY_LEVEL.DETAIL_HIGH.ordinal() == trendQuery.getLevel()) {


            List<EngineRoute> engineRoutes = null;
            if (!CollectionUtils.isEmpty(trendQuery.getLinkIds()) && !Objects.equals(trendQuery.getLinkId(), DEFAULT_LINK_ID)) {
                engineRoutes = trendMapper.findEngineRouteByLinkIds(trendQuery.getLinkIds());
            } else {

                if (Objects.nonNull(trendQuery.getSpecialId())) {
                    engineRoutes = trendMapper.findEngineRouteBySpacialId(trendQuery.getSpecialId());
                }
            }

            EngineRoute route = null;
            if (!CollectionUtils.isEmpty(engineRoutes)) {
                route = engineRoutes.get(0);
            }
            if (Objects.nonNull(route)) {
                Integer dataSource = route.getDataSource();
                Integer bizDataId = route.getBizDataId();
                // 专线要分开来查询
                if (dataSource == DataSourceEnum.SPECIAL_PROBE.code()) {
                    // 单独查询专线的数据 ， 看看是关联的 拨测还是中继的数据
                    SpecialData specialData = trendMapper.findSpacialData(bizDataId);
                    if (Objects.nonNull(specialData)) {
                        taskDialInterval = getTaskDialInterval(specialData, trendQuery);
                    } else {
                        bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    }
                } else {
                    bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                }
            } else {
                if (Objects.nonNull(trendQuery.getSpecialId())) {
                    // 单独查询专线的数据 ， 看看是关联的 拨测还是中继的数据
                    SpecialData specialData = trendMapper.findSpacialData(trendQuery.getSpecialId());
                    if (Objects.nonNull(specialData)) {
                        taskDialInterval = getTaskDialInterval(specialData, trendQuery);
                    }
                }
            }
            //找到最小颗粒度
            if (!CollectionUtils.isEmpty(bizDataIds)) {
                taskDialInterval = trendMapper.getDialConfigMaxDialIntervalByIds(bizDataIds);
            }
        }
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

    private Integer getTaskDialInterval(SpecialData specialData, TrendRequestQuery trendQuery) {
        Integer taskDialInterval = null;
        // 匹配的中继信息
        // rateType ： 1 时延 ， 2 流速
        // 目前采集流速就只有分钟的粒度，所有直接算
        Integer queryDataType = trendQuery.getQueryDataType();
        if (Objects.isNull(queryDataType)) {
            queryDataType = BaseConstant.SNMP_DELAY;
        }
        if (Objects.nonNull(specialData)) {
            if (Objects.nonNull(specialData.getSnmpRepeatId())) {
                // 中继
                taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), trendQuery.getDeviceId());
            } else if (Objects.nonNull(specialData.getDialConfigId())) {
                // 拨测
                if (Objects.equals(trendQuery.getQueryDataType(), SNMP_DELAY)) {
                    // // 时延
                    taskDialInterval = trendMapper.getDialConfigMaxDialIntervalByDialConfigIds(Lists.newArrayList(specialData.getDialConfigId()));
                } else if (Objects.equals(trendQuery.getQueryDataType(), SNMP_FLOW)) {
                    // 流量
                    taskDialInterval = getSpecialTaskDialInterval(SNMP_FLOW, specialData.getSnmpRepeatId(), trendQuery.getDeviceId());
                }
            } else {
                if (BaseConstant.SNMP_FLOW.equals(queryDataType)) {
                    // 流量数据
                    taskDialInterval = getSpecialTaskDialInterval(SNMP_FLOW, specialData.getSnmpRepeatId(), trendQuery.getDeviceId());
                }
            }
        }
        return taskDialInterval;
    }

    private Integer getSpecialTaskDialInterval(Integer queryDataType, Integer querySnmpRepeatId, Integer queryDeviceId) {
        Integer taskDialInterval = null;
        SpecialRepeatDialInterval repeatDialInterval = null;
        if (Objects.equals(queryDataType, SNMP_DELAY)) {
            //2025.12.29 判断是否有rping，获取rping的拨测频率
            taskDialInterval = trendMapper.getRepeatDialIntervalToRping(Lists.newArrayList(querySnmpRepeatId));
            if (null != taskDialInterval){
                return taskDialInterval;
            }
            // 时延
            repeatDialInterval = trendMapper.getRepeatDialInterval(Lists.newArrayList(querySnmpRepeatId), queryDataType);
        } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
            // 流量
            repeatDialInterval = trendMapper.getFlowDialIntervalByDevId(Lists.newArrayList(queryDeviceId), queryDataType);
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


    @SuppressWarnings("static-access")
    @Override
    public VTrendEntity<?> getDelayAndLostTrend(TrendRequestQuery trendRequestQuery) {
        VTrendEntity<List<String>> trendEntity = new VTrendEntity<List<String>>();
        trendEntity.setLineOne(Lists.newArrayList());
        trendEntity.setLineTwo(Lists.newArrayList());

        if (Objects.equals(DEFAULT_LINK_ID, trendRequestQuery.getLinkId())) {
            return trendEntity;
        }

        int queryType = trendRequestQuery.getQueryType();
        // 在某些接口只传递spacialId
        Integer specialId = trendRequestQuery.getSpecialId();
        String nodeIp1 = trendRequestQuery.getNodeIp();
        if (StringUtils.isBlank(nodeIp1) && specialId != null) {
            nodeIp1 = trendMapper.getSpacialIp(specialId);
        }
        //原始数据采集粒度  3 秒，2 engine_route分钟，1 小时，0 天
        // 0 天,1 小时,2 分钟，3 秒(仅高频ping适用)，4 秒（普通）
        //处理分析对象颗粒度类型和时长
        trendRequestQuery.setQueryDataType(BaseConstant.SNMP_DELAY);
        handleLevelTypeAndDuration(trendRequestQuery);

        String nodeIp = nodeIp1;

        List<String> dataPoint = new LinkedList<>();

        // 1分钟，2小时，3天,4秒
        if (trendRequestQuery.getLevelType() == BaseConstant.LEVEL_TYPE_MINUTE) {
            dataPoint = DateUtil.getDateTimeList(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), DateUtil.RATE_UNIT_MINUTE, trendRequestQuery.getLevelDuration());
        } else if (trendRequestQuery.getLevelType() == BaseConstant.LEVEL_TYPE_HOUR) {
            dataPoint = DateUtil.getDateTimeList(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), DateUtil.RATE_UNIT_HOUR, trendRequestQuery.getLevelDuration());
        } else if (trendRequestQuery.getLevelType() == BaseConstant.LEVEL_TYPE_DAY) {
            dataPoint = DateUtil.getDateTimeList(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), DateUtil.RATE_UNIT_DAY, trendRequestQuery.getLevelDuration());
        } else if (trendRequestQuery.getLevelType() == BaseConstant.LEVEL_TYPE_SECOND) {
            dataPoint = DateUtil.getDateTimeList(trendRequestQuery.getStartTime(), trendRequestQuery.getEndTime(), DateUtil.RATE_UNIT_SECOND, trendRequestQuery.getLevelDuration());
        }

        trendEntity.setLineOnetotal(dataPoint.size());
        trendEntity.setLineTwototal(dataPoint.size());
        //转换成Map
//        Map<String, VTrendPointInfo> dataPointMap = new LinkedHashMap<>();
//        Map<String, VTrendPointInfo> dataPointCopyMap = new LinkedHashMap<>();
        Map<String, VDelayAndLosePointInfo> delayLossDataMap = new LinkedHashMap<>();
        for (String time : dataPoint) {
//            dataPointMap.put(time, new VTrendPointInfo(time, ""));
//            dataPointCopyMap.put(time, new VTrendPointInfo(time, ""));
            delayLossDataMap.put(time, new VDelayAndLosePointInfo(time, "", ""));
        }
        if (queryType == trendRequestQuery.QUERY_LINK) {
            // 转换
            trendRequestQuery.setPreNodeIp(IpVerify.getShortIPv6(trendRequestQuery.getPreNodeIp()));
            trendRequestQuery.setNodeIp(IpVerify.getShortIPv6(trendRequestQuery.getNodeIp()));
            String pingTableName = DynamicTableContext.genPingDataTableName(IpVerify.getShortIPv6(nodeIp), Integer.parseInt(trendRequestQuery.getLinkId()));
            trendRequestQuery.setTableName(pingTableName);
            Long linkDelayTotal = clickTrendDao.getLinkDelayPointCount(trendRequestQuery);
            if (linkDelayTotal == null || linkDelayTotal == 0) {
                trendEntity.setLineOnetotal(0);
            } else {
                List<VPointInfo> delayPointList = clickTrendDao.getLinkDelayPoints(trendRequestQuery);
                if (delayPointList != null && delayPointList.size() > 0) {
                    for (VPointInfo point : delayPointList) {
                        String value = point.getValue();
                        if (value.contains(BaseConstant.COLON_SEPARATOR_2)) {
                            point.setValue("");
                        }
                        if (value.contains(BaseConstant.COLON_SEPARATOR)) {
                            point.setValue("");
                        }
                        if (Objects.equals(BaseConstant.INVALID_VALUE, point.getValue())) {
                            point.setValue("");
                        }
                        if (StringUtils.isNotBlank(point.getValue())) {
                            if (Double.parseDouble(point.getValue()) < 0) {
                                point.setValue("");
                            }
                        }
                    }
                }
                List<List<String>> lineOneList = new ArrayList<>();
                delayPointList.forEach(point -> {
                    List<String> pointData = new ArrayList<>();
                    pointData.add(point.getKey());
                    pointData.add(point.getValue());
                    lineOneList.add(pointData);
                });
                trendEntity.setLineOnetotal(linkDelayTotal);
                trendEntity.setLineOne(lineOneList);
            }

            Map<String, Integer> linkIdTraceTableNameMap = new HashMap<>(12);
            List<Integer> linkIdList = trendRequestQuery.getLinkIds();
            linkIdList.forEach(id -> {
                Link link = trendMapper.getLinkById(id);
                if (link != null) {
                    String tableName = DynamicTableContext.genTraceDataTableName(link.getBizDataId(), id, link.getDataSource());
                    linkIdTraceTableNameMap.put(tableName, id);
                }
            });
            trendRequestQuery.setLinkIdTableNameMap(linkIdTraceTableNameMap);
            Long linkLosePointTotal = clickTrendDao.getLinkLosePointCount(trendRequestQuery);
            if (linkLosePointTotal == null || linkLosePointTotal == 0) {
                trendEntity.setLineTwototal(0);
            } else {
                List<VPointInfo> linkLosePointList = clickTrendDao.getLinkLosePoints(trendRequestQuery);
                if (linkLosePointList != null && linkLosePointList.size() > 0) {
                    for (int i = 0; i < linkLosePointList.size(); i++) {
                        VPointInfo point = linkLosePointList.get(i);
                        String value = point.getValue();
                        if (value.contains(BaseConstant.COLON_SEPARATOR_2)) {
                            point.setValue("");
                        }
                        if (value.contains(BaseConstant.COLON_SEPARATOR)) {
                            point.setValue("");
                        }
                        if (Objects.equals(BaseConstant.INVALID_VALUE, value)) {
                            point.setValue("");
                        }
                        if (StringUtils.isNotBlank(point.getValue())) {
                            if (Double.parseDouble(point.getValue()) < 0) {
                                point.setValue("");
                            }
                        }
                    }
                }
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

            // 表名称，link_id
            Map<String, Integer> linkIdTableNameMap = new HashMap<>(12);
            List<Integer> linkIdList = trendRequestQuery.getLinkIds();
            linkIdList.forEach(id -> {

                Link link = trendMapper.getLinkById(id);
                if (Objects.nonNull(link)) {
                    String tableName = DynamicTableContext.genTraceDataTableName(link.getBizDataId(), id, link.getDataSource());
                    linkIdTableNameMap.put(tableName, id);
                }
            });
            // 链路可能为空
            if (CollectionUtils.isEmpty(linkIdTableNameMap)) {
                return trendEntity;
            }
            trendRequestQuery.setLinkIdTableNameMap(linkIdTableNameMap);

//            //封装时延、丢包点对象
            List<List<String>> delayPointList = new LinkedList<>();
            List<List<String>> losePointList = new LinkedList<>();
            // 转换IP
            trendRequestQuery.setPreNodeIp(IpVerify.getShortIPv6(trendRequestQuery.getPreNodeIp()));
            trendRequestQuery.setNodeIp(IpVerify.getShortIPv6(trendRequestQuery.getNodeIp()));
            List<VDelayAndLosePointInfo> delayLossDataList = clickTrendDao.getNodesDelayAndLosePoints(trendRequestQuery);
            if (!CollectionUtils.isEmpty(delayLossDataList)) {
                //当为分钟时特殊处理
                if (trendRequestQuery.getLevelType() == BaseConstant.LEVEL_TYPE_MINUTE) {
                    List<String> timeList = new ArrayList<>();
                    String startTime = delayLossDataList.get(0).getTime();
                    String endTime = delayLossDataList.get(delayLossDataList.size() - 1).getTime();
                    Long intervalTime = 0L;
                    if (null != trendRequestQuery.getLevelDuration()) {
                        intervalTime = trendRequestQuery.getLevelDuration().longValue();
                    } else {
                        if (delayLossDataList.size() > 1) {
                            String intervalTimeData = delayLossDataList.get(1).getTime();
                            intervalTime = DateUtil.calculateDifferMinutes(DateUtil.parseDate(startTime), DateUtil.parseDate(intervalTimeData));
                        }
                    }
                    List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(trendRequestQuery.getStartTime(), startTime, intervalTime.intValue());
                    /*List<String> timeList2 = delayLossDataList.stream().map(dl->dl.getTime()).collect(Collectors.toList());*/
                    List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, intervalTime.intValue());
                    List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, trendRequestQuery.getEndTime(), intervalTime.intValue());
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
                        delayLossDataMap.put(time, new VDelayAndLosePointInfo(time, "", ""));
                    }
                }
                String delay = null;
                for (VDelayAndLosePointInfo data : delayLossDataList) {

                    delay = data.getDelay();

                    if (delay == null) {
                        data.setDelay("");
                    } else if (delay.contains(BaseConstant.COLON_SEPARATOR)) {
                        data.setDelay("");
                    } else if (delay.contains(BaseConstant.COLON_SEPARATOR_2)) {
                        data.setDelay("");
                    }
                    if (Objects.equals(BaseConstant.INVALID_VALUE, delay)) {
                        data.setDelay("");
                    }
                    if (StringUtils.isNotBlank(data.getDelay())) {
                        if (Double.parseDouble(data.getDelay()) < 0) {
                            data.setDelay("");
                        }
                    }
                    //fix bug3823 【专线健康档案】趋势图详情页面，丢包率显示异常（日期），具体参考截图。
                    //所以加上trick
                    if (data.getLoseRate() == null) {
                        data.setLoseRate("");
                    } else if (data.getLoseRate().contains(BaseConstant.COLON_SEPARATOR)) {
                        data.setLoseRate("");
                    } else if (data.getLoseRate().contains(BaseConstant.COLON_SEPARATOR_2)) {
                        data.setLoseRate("");
                    }
                    if (Objects.equals(BaseConstant.INVALID_VALUE, data.getLoseRate())) {
                        data.setLoseRate("");
                    }
                    if (StringUtils.isNotBlank(data.getLoseRate())) {
                        if (Double.parseDouble(data.getLoseRate()) < 0) {
                            data.setLoseRate("");
                        }
                        if (Double.parseDouble(data.getLoseRate()) == 100) {
                            data.setDelay("");
                        }
                    }
                    delayLossDataMap.put(data.getTime(), data);
                }
            } else {
                for (String time : dataPoint) {
                    List<String> point = Lists.newArrayList(time, "");
                    delayPointList.add(point);
                    losePointList.add(point);
                }
//                //恢复ip值，前端还要使用
                trendRequestQuery.setPreNodeIp(preNodeIp);
                trendRequestQuery.setNodeIp(curNodeIp);
                trendEntity.setLineOne(delayPointList);
                trendEntity.setLineTwo(losePointList);
                return trendEntity;
            }
            delayLossDataMap = sortLoseByKey(delayLossDataMap);//map根据时间排序
            delayLossDataMap.forEach((time, delayAndLosePointInfo) -> {
                List<String> point = new LinkedList<>();
                point.add(delayAndLosePointInfo.getTime());
                if (delayAndLosePointInfo.getDelay() != null && delayAndLosePointInfo.getDelay().contains(COLON)) {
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
            trendRequestQuery.setPreNodeIp(preNodeIp);
            trendRequestQuery.setNodeIp(curNodeIp);
            trendEntity.setLineOne(delayPointList);
            trendEntity.setLineTwo(losePointList);
            return trendEntity;
        } else {
            return trendEntity;
        }
    }

    public Map<String, VDelayAndLosePointInfo> sortLoseByKey(Map<String, VDelayAndLosePointInfo> map) {
        Object[] keys = map.keySet().toArray();
        Arrays.sort(keys);
        Map<String, VDelayAndLosePointInfo> sortMap = new LinkedHashMap<>();
        for (int i = 0; i < keys.length; i++) {
            sortMap.put(keys[i].toString(), map.get(keys[i]));
        }
        return sortMap;
    }

    /*@Override
    public VTrendEntity<?> getHealthyDataTrend(TrendRequestQuery trendRequestQuery) {
        VTrendEntity<List<String>> trendEntity = new VTrendEntity<List<String>>();
        Long total = clickTrendDao.getHealthyDataPointCount(trendRequestQuery);
        if (total == null || total == 0) {
            trendEntity.setLineOnetotal(0);
            trendEntity.setLineTwototal(0);
            return trendEntity;
        }
        Long upBandwidth = getBandwidth(trendRequestQuery.getUpBandwidth());//上行带宽
        Long downBandwidth = getBandwidth(trendRequestQuery.getDownBandwidth());//下行带宽
        String startTime = trendRequestQuery.getStartTime();
        String endTime = trendRequestQuery.getEndTime();
        List<String> dateList = new LinkedList<>();
        int level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DELAYLOSE_TREND_TYPE, false).ordinal();
        if (level == 0) {
            dateList = DateUtil.getDateTimeList(startTime, endTime, 4, 1);
        } else if (level == 1) {
            dateList = DateUtil.getDateTimeList(startTime, endTime, 3, 1);
        } else {
            dateList = DateUtil.getDateTimeList(startTime, endTime, 2, 1);
        }
        List<VDataPointInfo> dataInfoList = new ArrayList<>();
        for (String s : dateList) {
            VDataPointInfo data = new VDataPointInfo();
            data.setKey(s);
            dataInfoList.add(data);
        }
        List<VDataPointInfo> dataPointInfoList = clickTrendDao.getHealthyDataPoints(trendRequestQuery);
        for (int i = 0; i < dataInfoList.size(); i++) {
            VDataPointInfo info = dataInfoList.get(i);
            for (int j = 0; j < dataPointInfoList.size(); j++) {
                VDataPointInfo item = dataPointInfoList.get(j);
                if (item.getKey().equals(info.getKey())) {
                    dataInfoList.set(i, item);
                }
            }
        }

        List<List<String>> inDataList = new ArrayList<>();
        List<List<String>> outDataList = new ArrayList<>();
        List<List<String>> inUseRateList = new ArrayList<>();
        List<List<String>> outUseRateList = new ArrayList<>();
        dataInfoList.forEach(dataPointInfo -> {
            String key = dataPointInfo.getKey();
            List<String> point = new ArrayList<>();
            point.clear();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getInData()) ? "" : dataPointInfo.getInData() + "");
            inDataList.add(point);

            point = new ArrayList<>();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getOutData()) ? "" : dataPointInfo.getOutData() + "");
            outDataList.add(point);

            //计算入利用率
            point = new ArrayList<>();
            point.add(key);
            if (downBandwidth == null || downBandwidth == 0) {
                point.add("");
            } else {
                Double inUseRate = 100 * dataPointInfo.getInData() / downBandwidth.doubleValue();
                point.add(NumberUtils.keepFormatString(inUseRate));
            }
            inUseRateList.add(point);

            //计算出利用率
            point = new ArrayList<>();
            point.add(key);
            if (upBandwidth == null || upBandwidth == 0) {
                point.add("");
            } else {
                Double outUseRate = 100 * dataPointInfo.getOutData() / upBandwidth.doubleValue();
                point.add(NumberUtils.keepFormatString(outUseRate));
            }
            outUseRateList.add(point);
        });
        trendEntity.setLineOnetotal(total);
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwototal(total);
        trendEntity.setLineTwo(inDataList);
        trendEntity.setInUseRateList(inUseRateList);
        trendEntity.setOutUseRateList(outUseRateList);
        return trendEntity;
    }*/

    public static Long getBandwidth(String bandwidth) {
        if (StringUtils.isEmpty(bandwidth)) {
            return null;
        }
        Long upstream = null;
        try {
            if (!IPPoolUtil.isNumber(bandwidth)) {
                upstream = bandwidth.toUpperCase().contains("K") ? 1024L : bandwidth.toUpperCase().contains("M") ? 1024 * 1024L : bandwidth.toUpperCase().contains("G") ? 1024 * 1024 * 1024L : bandwidth.toUpperCase().contains("T") ? 1024 * 1024 * 1024 * 1024L : bandwidth.toUpperCase().contains("P") ? 1024 * 1024 * 1024 * 1024L * 1024L : 1L;
                upstream = Long.valueOf(bandwidth.substring(0, bandwidth.length() - 1)) * upstream;
            } else {
                upstream = Long.parseLong(bandwidth);
            }
        } catch (Exception e) {
            log.error("getBandwidth is error:" + e.getMessage(), e);
        }
        return upstream;
    }

    @Override
    public Link getLinkById(Integer linkId) {
        return trendMapper.getLinkById(linkId);
    }

    @Override
    public LogBrokenEvent getBroken(Integer linkId) {
        return trendMapper.getBroken(linkId);
    }

    @Override
    public List<LogBrokenEvent> getEventByLinkId(Integer linkId) {
        return trendMapper.getEventByLinkId(linkId);
    }

    @Override
    public List<SpecialData> getSpecialDataListByZip(String zip) {
        return trendMapper.getSpecialDataListByZip(zip);
    }

    @Override
    public List<SpecialData> getSpecialDataList(List<Integer> orgIds) {
        return trendMapper.getSpecialDataList(orgIds);
    }

    @Override
    public List<SpecialData> getSpecialDataListByAip(String zip) {
        return trendMapper.getSpecialDataListByAip(zip);
    }

    @Override
    public VData selectIndexLink(GongHangIndexBo queryParam) {
        return clickTrendDao.selectIndexLink(queryParam);
    }

    @Override
    public List<VData> selectIndexLinkByLinkId(GongHangIndexBo queryParam) {
        return clickTrendDao.selectIndexLinkByLinkId(queryParam);
    }

    @Override
    public String getDegradationIp(Integer sysLinkId) {
        return trendMapper.getDegradationIp(sysLinkId);
    }

    @Override
    public String getLoseDeEventIp(Integer sysLinkId) {
        return trendMapper.getLoseDeEventIp(sysLinkId);
    }

    @Override
    public LogBrokenEvent getDegradationEvent(Integer sysLinkId) {
        return trendMapper.getDegradationEvent(sysLinkId);
    }

    @Override
    public LogBrokenEvent getLoseDeEvent(Integer sysLinkId) {
        return trendMapper.getLoseDeEvent(sysLinkId);
    }

    @Override
    public String getDeviceName(String sourceIp, String ip, Integer linkId, List<Integer> orgIds, String
            getherCode) {
        String destName = trendMapper.getDestName(ip, linkId, orgIds);
        if (StringUtils.isNotBlank(destName)) {
            return destName;
        }
        if (StringUtils.isNotBlank(getherCode)) {
            // 查询 采集器 对应的 设备和接口ip
            String deviceNameStr = "";
            Map<String, String> deviceNameDataMap = trendMapper.getDeviceName2(ip, getherCode, orgIds);
            if (!CollectionUtils.isEmpty(deviceNameDataMap)) {
                // 先判断 设备ip，在判断接口ip判断
                String deviceIp = deviceNameDataMap.getOrDefault("deviceIp", "");
                if (ip.equals(deviceIp)) {
                    deviceNameStr = deviceNameDataMap.getOrDefault("deviceName", "");
                }
            }
            if (StringUtils.isNotBlank(deviceNameStr)) {
                return deviceNameStr;
            }
            deviceNameDataMap = trendMapper.getInterfaceName(ip, getherCode, orgIds);
            if (!CollectionUtils.isEmpty(deviceNameDataMap)) {
                String interfaceIp = deviceNameDataMap.getOrDefault("interfaceIp", "");
                if (ip.equals(interfaceIp)) {
                    deviceNameStr = deviceNameDataMap.getOrDefault("interfaceName", "");
                }
            }
            return deviceNameStr;
        }
        // 增加匹配获取设备名称
//        String devName = trendMapper.getDevName(ip, orgIds);
//        if (StringUtils.isNotBlank(devName)) {
//            return devName;
//        }
        return "";
    }


    @Override
    public String getDeviceName(Integer linkId, String ip, List<Integer> orgIds) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        query.setIp(ip);
        NodeIpDeviceName nodeIpDeviceName = pathRunRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }

    @Override
    public List<NodeIpDeviceName> getDeviceName(Integer linkId, List<String> ipAll, List<Integer> orgIds) {
        // 查询设备名称
        BatchNodeIpDeviceNameQuery deviceNameQuery = new BatchNodeIpDeviceNameQuery();
        deviceNameQuery.setLinkId(linkId);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIpAll(ipAll);
        return pathRunRestTemplateAware.postBatch(deviceNameQuery);

    }

    @Override
    public NodeIpDeviceName getVirtualNode(Integer linkId, String ip, List<Integer> orgIds) {
        // 查询设备名称
        VirtualHostNodeQuery deviceNameQuery = new VirtualHostNodeQuery();
        deviceNameQuery.setLinkId(linkId);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIps(Lists.newArrayList(ip));
        return pathRunRestTemplateAware.postVirtualNode(deviceNameQuery);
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

    @Override
    public VTrendEntity<?> getSpecialFlowTrend(TrendRequestQuery trendRequestQuery) {


        VTrendEntity<List<String>> trendEntity = new VTrendEntity<>();

        trendEntity.setLineOne(Lists.newLinkedList());
        trendEntity.setLineTwo(Lists.newLinkedList());

        trendEntity.setOutUseRateList(Lists.newLinkedList());
        trendEntity.setInUseRateList(Lists.newLinkedList());
        trendEntity.setBandwidthWarningList(Lists.newLinkedList());

        trendEntity.setLineOnetotal(0);
        trendEntity.setLineTwototal(0);

        // 查看专线是否存在
        SpecialData specialData = specialMatchFlowMapper.querySpecialDataById(trendRequestQuery.getSpecialId());
        if (Objects.isNull(specialData)) {
            trendEntity.setErrorMsg("专线数据不存在或者已经被删除了");
            return trendEntity;
        }

        SpecialMatchFlow specialMatchFlow = specialMatchFlowMapper.querySpecialMatchFlow(trendRequestQuery.getSpecialId());
        if (Objects.isNull(specialMatchFlow)) {
            trendEntity.setErrorMsg("查询专线没有匹配的流量信息");
            return trendEntity;
        }
        log.info(localeMessage.getMessage("pathRun.TGQDLMFRIS"), specialMatchFlow);
        trendEntity.setMatchingType(specialMatchFlow.getMatchingType());
        trendRequestQuery.setDeviceId(specialMatchFlow.getDevId());

        String startTime = trendRequestQuery.getStartTime();
        String endTime = trendRequestQuery.getEndTime();
        List<String> dateList = Lists.newLinkedList();

        // 查询流速信息
        trendRequestQuery.setQueryDataType(SNMP_FLOW);
        // 查询粒度
        handleLevelTypeAndDuration(trendRequestQuery);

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

        List<VSpecialFlowVo> specialFlowTrend = clickTrendDao.getSpecialFlowTrend(trendRequestQuery);
        if (CollectionUtils.isEmpty(specialFlowTrend)) {
            log.info(localeMessage.getMessage("pathRun.NTDF"));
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
                /*List<String> timeList2 = delayLossDataList.stream().map(dl->dl.getTime()).collect(Collectors.toList());*/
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

        List<List<String>> bandwidthWarningList = Lists.newLinkedList();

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
        List<List<String>> inUseRateList = Lists.newLinkedList();
        List<List<String>> outUseRateList = Lists.newLinkedList();


        // 带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        // 最大带宽
        BigDecimal upstreamBandwidth = null;
        if (StringUtils.isNotBlank(specialData.getUpstreamBandwidth())) {
            upstreamBandwidth = DataUnitUtils.convertBW(specialData.getUpstreamBandwidth());
            Integer monitorRate = querySpecialMonitorRate();
            if (Objects.nonNull(upstreamBandwidth) && Objects.nonNull(monitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(upstreamBandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(monitorRate)
                                                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                ).setScale(2, RoundingMode.HALF_UP);
            }
        }

        BigDecimal maxBandwidth = new BigDecimal(-1);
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

            //计算入利用率
            point = Lists.newLinkedList();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getIntoRate()) ? "" : getValue(dataPointInfo.getIntoRate()));
            inUseRateList.add(point);

            //计算出利用率
            point = Lists.newLinkedList();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getOutRate()) ? "" : getValue(dataPointInfo.getOutRate()));
            outUseRateList.add(point);

            if (Objects.nonNull(upstreamWarningBandwidth)) {
                // 带宽警戒线
                point = Lists.newLinkedList();
                point.add(key);
                point.add(upstreamWarningBandwidth.toPlainString());
                bandwidthWarningList.add(point);
            }

        }
        trendEntity.setLineOnetotal(specialFlowTrend.size());
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwototal(specialFlowTrend.size());
        trendEntity.setLineTwo(inDataList);
        trendEntity.setInUseRateList(inUseRateList);
        trendEntity.setOutUseRateList(outUseRateList);
        trendEntity.setBandwidthWarningList(bandwidthWarningList);


        // 获取流量纵坐标的最大值
        // 结合 流量的最大值和 警戒线的阀值 求最大值。
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(upstreamBandwidth) && maxBandwidth.compareTo(upstreamBandwidth) <= 0) {
            maxBandwidth = upstreamBandwidth;
        }
        trendEntity.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));

//        // 流量数据小于等于带宽时，纵坐标最大值为带宽
//        if (Objects.nonNull(upstreamBandwidth)) {
//            if (Objects.nonNull(upstreamWarningBandwidth)) {
//                upstreamBandwidth = upstreamBandwidth.max(upstreamWarningBandwidth);
//            }
//            trendEntity.setMaxBandwidth(upstreamBandwidth);
//        }

        // 获取设备信息，用于流量趋势图标题显示
        String devIp = IpVerify.getShortIPv6(trendRequestQuery.getDevIp());
        Map<String, String> devInfo = trendMapper.getDevInfo(IpVerify.getShortIPv6(trendRequestQuery.getNodeIp()), devIp, trendRequestQuery.getOrgId());
        if (devInfo != null && !devInfo.isEmpty()) {
            trendEntity.setDevName(devInfo.get("devName"));
            trendEntity.setInterfaceIp(devInfo.get("interfaceIp"));
            trendEntity.setInterfaceName(devInfo.get("interfaceName"));
        }
        return trendEntity;
    }

    private String getValue(BigDecimal decimal) {
        if (Objects.nonNull(decimal)) {
            return decimal.setScale(2, RoundingMode.HALF_UP).toPlainString();
        }
        return null;
    }

    @Override
    public LogEventRoute getRouteEventLog(Integer logTracertId) {
        return trendMapper.getRouteEventLog(logTracertId);
    }

    @Override
    public String getSysDialConfigGetherCode(Integer sysLinkId, List<Integer> orgIds) {
        return trendMapper.getSysDialConfigGetherCode(sysLinkId, orgIds);
    }

    @Override
    public EngineEventPO getEngineEventPOByrRouteId(Integer sysLinkId) {
        return trendMapper.getEngineEventPOByrRouteId(sysLinkId);
    }

    @Override
    public Device getDeviceByDevId(Integer devId) {
        return trendMapper.getDeviceByDevId(devId);
    }

    @Override
    public List<Device> findDevicesByIds(List<Integer> devIds) {
        return trendMapper.findDevicesByIds(devIds);
    }

    @Override
    public SnmpLinkCompletionData getSnmpLinkCompletionDataById(Integer routeId) {
        return trendMapper.getSnmpLinkCompletionDataById(routeId);
    }

    @Override
    public List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(Integer routeId) {
        return trendMapper.queryEngineLinkRouteResultDataByRouteId(routeId);
    }

    @Override
    public List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(Integer routeId) {
        return trendMapper.queryEngineLinkRouteDataByLinkId(routeId);
    }

    @Override
    public List<EngineLinkPo> queryEngineLinkDataByLinkId(List<Integer> linkIdAll) {
        return trendMapper.queryEngineLinkDataByLinkId(linkIdAll);
    }

    @Override
    public LogEventRoute getLogEventRouteByEngineRouteId(Integer engineRouteId) {
        return trendMapper.getLogEventRouteByEngineRouteId(engineRouteId);
    }

    @Override
    public List<Device> finAllDeviceByOrgIds(List<Integer> orgIds,List<String> ips) {
        return trendMapper.finAllDeviceByOrgIds(orgIds,ips);
    }

    @Override
    public List<Device> finAllDeviceByDevIds(List<Integer> devIds,List<String> ips) {
        return trendMapper.finAllDeviceByDevIds(devIds,ips);
    }

    @Override
    public Link getLinkByTaskDestIp(String destIp, String sourceIp, Integer configType) {
        return trendMapper.getLinkByTaskDestIp(destIp, sourceIp, configType);
    }

    @Override
    public SysGether getGetherBySourceIp(String sourceIp) {
        return trendMapper.getGetherBySourceIp(sourceIp);
    }

    @Override
    public SysDialConfig getTaskByDestIp(String sourceIp, String destIp, Integer configType) {
        return trendMapper.getTaskByDestIp(sourceIp, destIp, configType);
    }

    /***
     *   查询匹配专线规则
     */
    @Override
    public PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules() {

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
            logger.error("专线匹配规则 配置有误，请检查表 sys_data_table 是否配置了 pathDedicatedLineMatchRules 字典数据。");
            result = PathDedicatedLineMatchRuleType.Z_IP;
        }
        return result;
    }
}
