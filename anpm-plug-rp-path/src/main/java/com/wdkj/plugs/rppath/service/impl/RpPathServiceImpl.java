package com.wdkj.plugs.rppath.service.impl;

import cn.hutool.core.map.MapUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.ISysDataTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.SnmpQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.VLinkDataVo;
import com.wdkj.plugs.model.vo.VRateUnit;
import com.wdkj.plugs.model.vo.VSnmpIpPairVo;
import com.wdkj.plugs.rppath.dao.click.IClickRpPathDao;
import com.wdkj.plugs.rppath.dao.mysql.IPhysTopoLinkDao;
import com.wdkj.plugs.rppath.dao.mysql.IRpPathDao;
import com.wdkj.plugs.rppath.service.IRpPathService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DevFactoryEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.num.NumberUtils;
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
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * snmp检测业务实现类
 *
 * @date 2020/9/3
 */
@Service
public class RpPathServiceImpl implements IRpPathService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(RpPathServiceImpl.class);
    @Autowired
    private IRpPathDao snmpMapper;
    @Autowired
    private IPhysTopoLinkDao physTopolinksDao;
    @Autowired
    private IClickRpPathDao clickRpPathDao;
    @Resource
    private ILanguageConfigService languageConfigService;
    @Resource
    private ICodeTableQueryService codeTableQueryService;
    @Resource
    private ISysDataTableQueryService sysDataTableQueryService;

    private final static String SNMP_FLOW = "snmp_flow";

    @Override
    public List<String> getDevIpList(Integer factory, Integer orgId, List<Integer> orgIds, Integer creatorId) {
        return snmpMapper.getDevIpList(factory, orgId, orgIds, creatorId);
    }

    @SuppressWarnings("unchecked")
    @Override
    public VSnmpIpPairVo getTrend(SnmpQuery snmpQuery) {

        VSnmpIpPairVo snmpIpPairVo = new VSnmpIpPairVo();
        //将ip转为数字
        Map<String, Object> param = new HashMap<>(12);
        param.put("beginTime", snmpQuery.getBeginTime().toEpochSecond(ZoneOffset.of("+8")));
        param.put("endTime", snmpQuery.getEndTime().toEpochSecond(ZoneOffset.of("+8")));
        param.put("devIp", IpVerify.getShortIPv6(snmpQuery.getDevIp()));
        param.put("srcIp", IpVerify.getShortIPv6(snmpQuery.getSrcIp()));
        param.put("destIp", IpVerify.getShortIPv6(snmpQuery.getDestIp()));
        param.put("linkId", snmpQuery.getLinkId());
        Map<String, Object> flowTableMap = getFlowTableName(snmpQuery);
        param.put("flowTableName", flowTableMap.get("flowTableName"));
        Map<String, Object> delayTableMap = getDelayTableName(snmpQuery, snmpQuery.getLinkId(), snmpIpPairVo);
        param.put("delayTableName", delayTableMap.get("delayTableName"));

        //查询时延丢包,查询原始数据
        VRateUnit delayRateUnit = snmpQuery.getDelayRateUnit();
        if (null != delayRateUnit) {
            if (delayRateUnit.getRateUnit() == FIGURE_1) {
                param.put("levelType", 4);
            } else if (delayRateUnit.getRateUnit() == FIGURE_2) {
                param.put("levelType", 1);
            } else if (delayRateUnit.getRateUnit() == FIGURE_3) {
                param.put("levelType", 2);
            } else if (delayRateUnit.getRateUnit() == FIGURE_4) {
                param.put("levelType", 3);
            }
            param.put("levelDuration", delayRateUnit.getRate());
        }
        List<Snmp> delayLossTrend = new LinkedList<>();
        Snmp avgFelayLossTrend = null;
        Object delayTableName = delayTableMap.get("delayTableName");
        if (Objects.nonNull(delayTableName) && StringUtils.isNotBlank(delayTableName.toString())) {
            delayLossTrend = clickRpPathDao.getDelayLossTrend(param);
            avgFelayLossTrend = clickRpPathDao.getAvgDelayLossTrend(param);
        }

        List<Double> delayCount = new LinkedList<>();
        List<Double> lossCount = new LinkedList<>();
        List<Double> flowInCount = new LinkedList<>();
        List<Double> flowOutCount = new LinkedList<>();
        List<String[]> delays = snmpIpPairVo.getDelays();
        List<String[]> lossRates = snmpIpPairVo.getLossRates();
        List<String[]> flowIntos = snmpIpPairVo.getFlowIntos();
        List<String[]> flowOuts = snmpIpPairVo.getFlowOuts();
        List<String[]> bandwidthWarningList = snmpIpPairVo.getBandwidthWarningList();

        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        //时延丢包
        /*VRateUnit delayRateUnit = snmpQuery.getDelayRateUnit();*/
        List<String> timeList = new LinkedList<>();
        int dataLevel = (int) delayTableMap.get("dataLevel");
        List<String> delayDateList = (List<String>) delayTableMap.get("dateList");
        if (delayDateList != null && delayDateList.size() > 0) {
            timeList.addAll(delayDateList);
        } else {
            if (delayRateUnit != null && null != delayRateUnit.getRateUnit() && null != delayRateUnit.getRate()) {
                /*timeList = DateUtil.getDateTimeList(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), delayRateUnit.getRateUnit(), delayRateUnit.getRate());*/
                if (2 == delayRateUnit.getRateUnit() && !CollectionUtils.isEmpty(delayLossTrend)) {
                    String startTime = DateUtil.secondToDate(delayLossTrend.get(0).getCreateTime().longValue());
                    String endTime = DateUtil.secondToDate(delayLossTrend.get(delayLossTrend.size() - 1).getCreateTime().longValue());
                    List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(snmpQuery.getBeginTime().format(df), startTime, delayRateUnit.getRate());
                    /*List<String> timeList2 = delayLossTrend.stream().map(dl->DateUtil.secondToDate(dl.getCreateTime())).collect(Collectors.toList());*/
                    List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, delayRateUnit.getRate());
                    List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, snmpQuery.getEndTime().format(df), delayRateUnit.getRate());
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
                } else {
                    timeList = DateUtil.getDateTimeList(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), delayRateUnit.getRateUnit(), delayRateUnit.getRate());
                }
            }
        }
        boolean hasHour = dataLevel == 3;
        Double maxDelay = null, maxLossRate = null, sumDelay = 0.0, sumLossRate = 0.0;
        long nowTime = System.currentTimeMillis();
        int finalDataLevel = dataLevel;
        Map<String, List<Snmp>> snmpMap = delayLossTrend.stream().collect(Collectors.groupingBy(it -> {
            int sec = it.getCreateTime();
            if (hasHour) {
                // 减一秒 算时间（时间算在上一区间）
                sec = sec - 1;
            }
            String createTime = DateUtil.secondToDate(sec);
            String formatCreateTime = "";
            if (finalDataLevel == FIGURE_3) {
                //小时
                formatCreateTime = createTime.substring(0, 14).concat("00:00");
            } else if (finalDataLevel == FIGURE_4) {
                //天
                formatCreateTime = createTime.substring(0, 11).concat("00:00:00");
            } else if (finalDataLevel == FIGURE_2) {
                // 分钟
                formatCreateTime = createTime.substring(0, 16).concat(":00");
            } else {
                // 原始数据
                formatCreateTime = createTime;
            }
            return formatCreateTime;
        }));
        String dateKey = "";

        for (String date : timeList) {
            dateKey = date;
            // 小时向后面落
            if (hasHour) {
                dateKey = processingPoint(date, -1);
            }
            if (snmpMap.containsKey(dateKey)) {
                List<Double> delayTemps = new LinkedList<>();
                List<Double> lossRateTemps = new LinkedList<>();
                for (Snmp snmp : snmpMap.get(dateKey)) {
                    Double delay = snmp.getDelay();
                    Double lossRate = snmp.getLossRate();
                    if (delay == null) {
                        delay = 0D;
                    } else {
                        delayCount.add(delay);
                        delayTemps.add(delay);
                        sumDelay += delay;
                    }
                    if (lossRate == null) {
                        lossRate = 0D;
                    } else {
                        lossCount.add(lossRate);
                        lossRateTemps.add(lossRate);
                        sumLossRate += lossRate;
                    }

                    /*delayTemps.add(delay);
                    lossRateTemps.add(lossRate);
                    sumDelay += delay;
                    sumLossRate += lossRate;*/
                    //最大值
                    maxDelay = maxDelay != null ? (maxDelay > delay ? maxDelay : delay) : delay;
                    maxLossRate = maxLossRate != null ? (maxLossRate > lossRate ? maxLossRate : lossRate) : lossRate;
                }
                if (!delayTemps.isEmpty()) {
                    double delayTempAvg = delayTemps.stream().mapToDouble(t -> t).average().getAsDouble();
                    delayTempAvg = NumberUtils.keepPrecisionDouble(delayTempAvg, 2);
                    delays.add(new String[]{date, String.valueOf(delayTempAvg)});
                } else {
                    delays.add(new String[]{date, ""});
                }
                if (!lossRateTemps.isEmpty()) {
                    double lossRateTempAvg = lossRateTemps.stream().mapToDouble(t -> t).average().getAsDouble();
                    lossRateTempAvg = NumberUtils.keepPrecisionDouble(lossRateTempAvg / 100, 2);
                    lossRates.add(new String[]{date, String.valueOf(lossRateTempAvg)});
                } else {
                    lossRates.add(new String[]{date, ""});
                }
            } else {
                lossRates.add(new String[]{date, ""});
                delays.add(new String[]{date, ""});
            }
        }
        //当前值
        if (delayLossTrend.size() > 0) {

            Snmp snmp = delayLossTrend.get(delayLossTrend.size() - 1);
            snmpIpPairVo.setCurDelay(snmp.getDelay() == null ? null : NumberUtils.keepPrecisionDouble(snmp.getDelay(), 2));
            snmpIpPairVo.setCurLossRate(snmp.getLossRate() == null || (snmp.getLossRate() != null && snmp.getLossRate() == -1) ? null : NumberUtils.keepPrecisionDouble(snmp.getLossRate() / 100, 2));
            if (null != delayLossTrend && delayLossTrend.size() > 0) {
                snmpIpPairVo.setAvgDelay(avgFelayLossTrend == null || null == avgFelayLossTrend.getDelay() ? 0 : avgFelayLossTrend.getDelay());
                snmpIpPairVo.setAvgLossRate(avgFelayLossTrend == null || null == avgFelayLossTrend.getLossRate() || avgFelayLossTrend.getLossRate() < 0 ? 0 : NumberUtils.keepPrecisionDouble(avgFelayLossTrend.getLossRate() / 100, 2));
            } else {
                snmpIpPairVo.setAvgDelay(avgFelayLossTrend == null ? null : avgFelayLossTrend.getDelay());
                snmpIpPairVo.setAvgLossRate(avgFelayLossTrend == null || null == avgFelayLossTrend.getLossRate() || avgFelayLossTrend.getLossRate() < 0 ? null : NumberUtils.keepPrecisionDouble(avgFelayLossTrend.getLossRate() / 100, 2));
            }
            snmpIpPairVo.setMaxDelay(maxDelay == null ? null : NumberUtils.keepPrecisionDouble(maxDelay, 2));
            snmpIpPairVo.setMaxLossRate(maxLossRate == null ? null : (maxLossRate < 0 || lossCount.size() == 0) ? -1.0 : NumberUtils.keepPrecisionDouble(maxLossRate / 100, 2));
        }

        param.put("orgs", null);
        param.put("devId", FIGURE_INVALID);
        param.put("postId", FIGURE_INVALID);
        param.put("portId", FIGURE_INVALID);
        Integer linkId = snmpQuery.getLinkId();
        Long id = snmpQuery.getId();
        SnmpRepeat snmpRepeat = null;

        if (null != linkId) {
            snmpRepeat = snmpMapper.getSnmpRepeatByLinkId(linkId);
        } else {
            if (Objects.nonNull(id)) {
                snmpRepeat = snmpMapper.getSnmpRepeatById(id.intValue());
            }
        }

        if (snmpRepeat != null) {
            // 查询是否自动匹配的流量
            boolean snmpRepeatMatchFlow = false;
            List<SnmpRepeatMatchFlowPO> snmpRepeatMatchFlowPOList = snmpMapper.queryMatchFlowBySnmpRepeatIds(Lists.newArrayList(snmpRepeat.getId().intValue()));
            if (!CollectionUtils.isEmpty(snmpRepeatMatchFlowPOList)) {
                SnmpRepeatMatchFlowPO matchFlowPO = snmpRepeatMatchFlowPOList.get(0);
                if (Objects.nonNull(matchFlowPO)) {
                    snmpRepeat.setDevId(matchFlowPO.getDevId());
                    snmpRepeat.setFlowDevId(matchFlowPO.getDevId());
                    snmpRepeat.setFlowPortId(matchFlowPO.getInterfaceId());
                    snmpRepeat.setFlowMatchingType(matchFlowPO.getMatchingType());
                    snmpRepeatMatchFlow = true;
                }
            }
            snmpQuery.setDevId(snmpRepeat.getDevId());
            param.put("orgs", Lists.newArrayList(snmpRepeat.getOrgId()));
            Map<Integer, List<DevPort>> devPortGroupMap = getSnmpDevicePostData(Lists.newArrayList(snmpRepeat.getDevId()));
            List<DevPort> portGroupData = devPortGroupMap.getOrDefault(snmpRepeat.getDevId(), Lists.newArrayList());
            if (!CollectionUtils.isEmpty(portGroupData)) {
                DevPort devPortTemp = null;
                if (snmpRepeatMatchFlow) {
                    Integer flowPortId = snmpRepeat.getFlowPortId();
                    // 先看看缓存里面有没得数据
                    devPortTemp = portGroupData.stream()
                            .filter(devPort -> Objects.equals(devPort.getId(), flowPortId)).findFirst()
                            .orElse(null);
                    if (devPortTemp == null) {
                        // 没得直接查询数据库
                        devPortTemp = snmpMapper.getSnmpDevPortByPortId(flowPortId);
                    }
                } else {
                    String srcIp = snmpRepeat.getSrcIp();
                    devPortTemp = portGroupData.stream()
                            .filter(devPort -> devPort.showIpIncludeIp(srcIp)).findFirst()
                            .orElse(null);
                }
                if (devPortTemp != null) {
                    // 方便后面查询使用
                    snmpQuery.setPortId(devPortTemp.getId());
                }
            }

            param.put("devId", snmpQuery.getDevId());
            param.put("postId", snmpQuery.getPortId());
            param.put("portId", snmpQuery.getPortId());
            Date createTime = snmpRepeat.getCreateTime();
            if (Objects.nonNull(createTime)) {
                param.put("snmpCreatTime", createTime.getTime() / 1000);
            }
        }

        List<Integer> vlanTypeConfig = queryDevicePortVlanTypeConfig();
        // 警戒值
        BigDecimal upstreamWarningBandwidth = null;
        if (Objects.nonNull(snmpQuery.getPortId())) {

            Long bandwidth = null;
            SnmpDevPortBandwidth portBandwidth = snmpMapper.querySnmpDevPortBandwidth(snmpQuery.getPortId());
            if (Objects.nonNull(portBandwidth)) {
                if (Objects.nonNull(portBandwidth.getBandwidth())) {
                    bandwidth = portBandwidth.getBandwidth();
                }
                if (vlanTypeConfig.contains(portBandwidth.getType())) {
                    bandwidth = null;
                }
                snmpIpPairVo.setBandwidth(Objects.nonNull(bandwidth) ? BigDecimal.valueOf(bandwidth) : null);
            }
            // 带宽值
            Integer portMonitorRate = queryDeviceMonitorRate();
            if (Objects.nonNull(bandwidth) && Objects.nonNull(portMonitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(bandwidth)
                                .multiply(
                                        new BigDecimal(portMonitorRate)
                                                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                ).setScale(2, RoundingMode.HALF_UP);
            }
        }

        // 流量、查询原始数据
        VRateUnit flowRateUnit = snmpQuery.getFlowRateUnit();
        if (null != flowRateUnit && Objects.nonNull(flowRateUnit.getRateUnit())) {
            if (flowRateUnit.getRateUnit() == FIGURE_1) {
                param.put("levelType", 4);
            } else if (flowRateUnit.getRateUnit() == FIGURE_2) {
                param.put("levelType", 1);
            } else if (flowRateUnit.getRateUnit() == FIGURE_3) {
                param.put("levelType", 2);
            } else if (flowRateUnit.getRateUnit() == FIGURE_4) {
                param.put("levelType", 3);
            }
            param.put("levelDuration", flowRateUnit.getRate());
        }


        String tableName = DynamicTableContext.genSnmpFlowTableName(snmpQuery.getDevId());
        param.put("flowTableName", tableName);
        List<SnmpFlow> snmpFlowTrend = clickRpPathDao.getSnmpFlowTrend(param);
        //因为平均的平均导致计算有误差，所以使用一下方法
        SnmpFlow avgSnmpFlowTrend = clickRpPathDao.getAvgSnmpFlowTrend(param);
        //流量
        timeList.clear();
        dataLevel = (int) flowTableMap.get("dataLevel");
        List<String> flowDateList = (List<String>) flowTableMap.get("dateList");
        if (flowDateList != null && flowDateList.size() > 0) {
            timeList.addAll(flowDateList);
        } else {
            if (flowRateUnit != null && null != flowRateUnit.getRateUnit() && null != flowRateUnit.getRate()) {
                if (2 == flowRateUnit.getRateUnit() && !CollectionUtils.isEmpty(snmpFlowTrend)) {
                    String startTime = DateUtil.secondToDate(snmpFlowTrend.get(0).getCreateTime().longValue());
                    String endTime = DateUtil.secondToDate(snmpFlowTrend.get(snmpFlowTrend.size() - 1).getCreateTime().longValue());
                    List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(snmpQuery.getBeginTime().format(df), startTime, flowRateUnit.getRate());
                    List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, flowRateUnit.getRate());
                    List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, snmpQuery.getEndTime().format(df), flowRateUnit.getRate());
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
                } else {
                    timeList = DateUtil.getDateTimeList(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), delayRateUnit.getRateUnit(), delayRateUnit.getRate());
                }
            }
        }

        boolean hasFlowHour = dataLevel == 3;
        Map<String, List<SnmpFlow>> snmpFlowMap = snmpFlowTrend.stream().collect(Collectors.groupingBy(it -> {
            int sec = it.getCreateTime();
            if (hasFlowHour) {
                // 减一秒 算时间（时间算在上一区间）
                sec = sec - 1;
            }
            String createTime = DateUtil.secondToDate(sec);
            String formatCreateTime = "";
            if (finalDataLevel == FIGURE_3) {
                //小时
                formatCreateTime = createTime.substring(0, 14).concat("00:00");
            } else if (finalDataLevel == FIGURE_4) {
                //天
                formatCreateTime = createTime.substring(0, 11).concat("00:00:00");
            } else if (finalDataLevel == FIGURE_2) {
                // 分钟
                formatCreateTime = createTime.substring(0, 16).concat(":00");
            } else {
                // 原始数据
                formatCreateTime = createTime;
            }
            return formatCreateTime;
        }));
        Double maxFlowInto = -1D, maxFlowOut = -1D, maxBandwidth = -1D;
        String key = null;
        for (String date : timeList) {
            key = date;
            if (hasFlowHour) {
                // 因为数据 数据库中 存放的是开始时间 ， 而我们是结束时间
                key = processingPoint(date, -1);
            }
            if (snmpFlowMap.containsKey(key)) {
                List<Double> flowInCountTemps = new LinkedList<>();
                List<Double> flowOutCountTemps = new LinkedList<>();

                for (SnmpFlow snmpFlow : snmpFlowMap.get(key)) {
                    Double flowInto = snmpFlow.getFlowInto();
                    Double flowOut = snmpFlow.getFlowOut();
                    if (flowInto != null) {
                        flowInCount.add(flowInto);
                    }
                    if (flowOut != null) {
                        flowOutCount.add(flowOut);
                    }
                    //求和
                    if (flowInto != null) {
                        flowInCountTemps.add(flowInto);
                    } else {
                        flowInto = 0.0;
                    }
                    if (flowOut != null) {
                        flowOutCountTemps.add(flowOut);
                    } else {
                        flowOut = 0.0;
                    }

                    //最大值
                    maxFlowInto = Math.max(flowInto, maxFlowInto);
                    maxFlowOut = Math.max(flowOut, maxFlowOut);
                }

                if (!flowInCountTemps.isEmpty()) {
                    double flowInCountTempAvg = flowInCountTemps.stream().mapToDouble(t -> t).average().getAsDouble();
                    flowInCountTempAvg = NumberUtils.keepPrecisionDouble(flowInCountTempAvg, 2);
                    maxBandwidth = Double.max(flowInCountTempAvg, maxBandwidth);
                    flowIntos.add(new String[]{date, String.valueOf(flowInCountTempAvg)});
                } else {
                    flowIntos.add(new String[]{date, ""});
                }
                if (!flowOutCountTemps.isEmpty()) {
                    double flowOutCountTempAvg = flowOutCountTemps.stream().mapToDouble(t -> t).average().getAsDouble();
                    flowOutCountTempAvg = NumberUtils.keepPrecisionDouble(flowOutCountTempAvg, 2);
                    maxBandwidth = Double.max(flowOutCountTempAvg, maxBandwidth);
                    flowOuts.add(new String[]{date, String.valueOf(flowOutCountTempAvg)});
                } else {
                    flowOuts.add(new String[]{date, ""});
                }

                if (Objects.nonNull(upstreamWarningBandwidth)) {
                    bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidth.toPlainString()});
                }

            } else {
                flowIntos.add(new String[]{date, ""});
                flowOuts.add(new String[]{date, ""});
                if (Objects.nonNull(upstreamWarningBandwidth)) {
                    bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidth.toPlainString()});
                }
            }
        }


        // 获取最大带宽
        BigDecimal maxBandwidthResult = new BigDecimal(maxBandwidth);
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidthResult = maxBandwidthResult.max(upstreamWarningBandwidth);
        }

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(snmpIpPairVo.getBandwidth()) && maxBandwidthResult.compareTo(snmpIpPairVo.getBandwidth()) <= 0) {
            maxBandwidthResult = snmpIpPairVo.getBandwidth();
        }
        snmpIpPairVo.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidthResult));

        //当前值
        if (snmpFlowTrend != null && snmpFlowTrend.size() > 0) {

            if (maxFlowInto < 0) {
                maxFlowInto = null;
            }
            if (maxFlowOut < 0) {
                maxFlowInto = null;
            }

            snmpIpPairVo.setMaxFlowInto(flowInCount.size() == 0 ? null : maxFlowInto);
            snmpIpPairVo.setMaxFlowOut(flowOutCount.size() == 0 ? null : maxFlowOut);
            snmpIpPairVo.setAvgFlowInto(null == avgSnmpFlowTrend ? 0 : avgSnmpFlowTrend.getFlowInto());
            snmpIpPairVo.setAvgFlowOut(null == avgSnmpFlowTrend ? 0 : avgSnmpFlowTrend.getFlowOut());

            SnmpFlow snmpFlow = snmpFlowTrend.get(snmpFlowTrend.size() - 1);
            snmpIpPairVo.setCurFlowInto(snmpFlow.getFlowInto());
            snmpIpPairVo.setCurFlowOut(snmpFlow.getFlowOut());
        }

        // 取值要反过来取值
//        Integer flowMatchingType = snmpRepeat.getFlowMatchingType();
//        if (Objects.nonNull(flowMatchingType) && flowMatchingType == TypeEnum.TYPE1.code()) {
//            // 入流量
//            snmpIpPairVo.replaceFlow();
//        }

        return snmpIpPairVo;
    }

    private String processingPoint(String dateTime, int num) {
        try {
            return DateUtil.getAddOfSubDate(dateTime, DateUtil.YYYYMMDDHHMMSS, 4, num);
        } catch (Exception e) {
            return dateTime;
        }

    }

    /**
     * 处理分组
     *
     * @param healthQuery
     */
    private void handleSelectGroupId(SnmpQuery healthQuery) {
        if (healthQuery.getGroupId() != null && healthQuery.getGroupId() > 0) {
            List<Map<Integer, String>> devIdsMap = snmpMapper.getDevIdsByGroupId();
            if (null != devIdsMap && devIdsMap.size() > 0) {
                List<Integer> devIds = new ArrayList<>();
                for (Map<Integer, String> map : devIdsMap) {
                    if (null != map.get("groupIds")) {
                        String[] groupIdsArr = map.get("groupIds").split(",");
                        List<String> groupIds = Arrays.asList(groupIdsArr);
                        if (groupIds.contains(String.valueOf(healthQuery.getGroupId()))) {
                            devIds.add(Integer.parseInt(String.valueOf(map.get("devId"))));
                        }
                    }
                }
                // 防止为空，查询所有的数据记录
                if (CollectionUtils.isEmpty(devIds)) {
                    devIds.add(BaseConstant.FIGURE_INVALID);
                }
                healthQuery.setDevIds(devIds.stream().distinct().collect(Collectors.toList()));
            }
        }
    }

    private Map<Integer, List<DevPort>> getSnmpDevicePostData(List<Integer> devIds) {
        List<DevPort> devPorts = snmpMapper.getSnmpDevPort(devIds);
        if (!CollectionUtils.isEmpty(devPorts)) {
            return devPorts.stream().collect(Collectors.groupingBy(DevPort::getDevId));
        }
        return Collections.EMPTY_MAP;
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
            logger.error("查询配置设备端口vlan类型失败， error=>", e);
        }
        return types;
    }

    /***
     *   测试使用
     */
    @Override
    public PageList<VSnmpIpPairVo> getTrendList(SnmpQuery snmpQuery) {
        handleSelectGroupId(snmpQuery);
        PageBounds pageBounds = new PageBounds(snmpQuery.getPageNo(), snmpQuery.getPageSize());
        if (StringUtils.isNotBlank(snmpQuery.getDevFactory())) {
            // 这里主要解决 深信服 显示的问题。暂时这么写
            if (snmpQuery.getDevFactory().equals(String.valueOf(DevFactoryEnum.SF_DEV_RUIJIE.code()))) {
                snmpQuery.setSfDevFactory(DevFactoryEnum.SF_DEV_RUIJIE.code());
                snmpQuery.setDevFactory(null);
            }
        }
        if (StringUtils.isNotBlank(snmpQuery.getDevIp())) {
            snmpQuery.setDevIp(IpVerify.getShortIPv6(snmpQuery.getDevIp()));
        }
        PageList<VSnmpIpPairVo> ipVoList = (PageList<VSnmpIpPairVo>) snmpMapper.getIpList(snmpQuery, pageBounds);
        List<Map<String, Object>> queryDevList = new ArrayList<>(10);
        Set<String> existsQuery = new HashSet<>(10);
        if (ipVoList != null && ipVoList.size() > 0) {
            // 查询中继自定义流量匹配
            snmpCustomFlowMatchProcessing(ipVoList);
            // 查询rping中继任务的周期
            Map<Integer, Integer> snmpRpingDataMap = getRpingTaskDialInterval(ipVoList);
            List<Integer> devIds = ipVoList.stream().map(VSnmpIpPairVo::getDevId).distinct().collect(Collectors.toList());
            Map<Integer, List<DevPort>> devPortGroupMap = Maps.newHashMap();
            List<VRateUnit> RateUnit = Lists.newArrayList();
            if (!CollectionUtils.isEmpty(devIds)) {
                //根据设备id查询时延任务粒度
                RateUnit = snmpMapper.getSnmpTaskRateList(devIds);
                // 1、通过 snmp_repeat 表中 dev_id 到 snmp_dev_port 表中查询同一设备，show_if_ip 中包含 snmp_repeat表 的 src_ip ip 的 接口ID，
                // 2、用配置出来的 dev_id、和接口ID 到 snmp_flow 表中去查询
                devPortGroupMap = getSnmpDevicePostData(Lists.newArrayList(devIds));
            }

            // 为啥子加这个逻辑不清楚，只是为了和中继任务管理查询页面保持一致的查询
            List<Map<String, String>> obj = snmpMapper.getDevPortInfo(devIds);
            Map<String, Map<String, String>> map1 = new HashMap<>();
            for (Map<String, String> map : obj) {
                String destIp = map.getOrDefault("destip", "");
                if (StringUtils.isNotBlank(destIp)) {
                    // 使用"destIp"的值作为新Map的键
                    map1.put(destIp, map);
                }
            }

            List<VSnmpIpPairVo> linkList = snmpMapper.getSnmpLinkId(ipVoList);

            Map<Integer, DevPort> devPortDataMap = Maps.newHashMap();
            for (VSnmpIpPairVo snmpIpPairVo : ipVoList) {


                String oldDestIp = snmpIpPairVo.getDestIp();
                Map<String, String> v = map1.get(oldDestIp);
                if (!ObjectUtils.isEmpty(v)) {
                    snmpIpPairVo.setPeerIp(v.getOrDefault("destip", ""));
                    snmpIpPairVo.setPeerName(v.getOrDefault("destname", ""));
                    snmpIpPairVo.setPeerPort(v.getOrDefault("destportname", ""));
                }

                // 这里主要解决 深信服 显示的问题。暂时这么写
                if (Objects.nonNull(snmpIpPairVo.getDeviceFactory()) && DevFactoryEnum.SF_DEV_RUIJIE.code() == snmpIpPairVo.getDeviceFactory()) {
                    snmpIpPairVo.setDevFactory(String.valueOf(snmpIpPairVo.getDeviceFactory()));
                }
                List<DevPort> portGroupData = devPortGroupMap.getOrDefault(snmpIpPairVo.getDevId(), Lists.newArrayList());
                if (!CollectionUtils.isEmpty(portGroupData)) {

                    DevPort devPortTemp = null;
                    if (snmpIpPairVo.isSnmpManualMatchingType()) {
                        // 是否主动匹配上的设备接口
                        devPortTemp = portGroupData.stream()
                                .filter(devPort -> Objects.equals(devPort.getId(), snmpIpPairVo.getPortId())).findFirst()
                                .orElse(null);
                        if (devPortTemp == null) {
                            DevPort devPort = devPortDataMap.get(snmpIpPairVo.getPortId());
                            if (Objects.isNull(devPort)) {
                                devPort = snmpMapper.getSnmpDevPortByPortId(snmpIpPairVo.getPortId());
                            }
                            if (Objects.nonNull(devPort)) {
                                devPortDataMap.put(snmpIpPairVo.getPortId(), devPort);
                            }
                            devPortTemp = devPort;
                        }
                    } else {
                        devPortTemp = portGroupData.stream()
                                .filter(devPort -> devPort.showIpIncludeIp(snmpIpPairVo.getSrcIp())).findFirst()
                                .orElse(null);
                    }
                    if (devPortTemp != null) {
                        // 方便后面查询使用
                        snmpIpPairVo.setPortId(devPortTemp.getId());
                        snmpIpPairVo.setType(StringUtils.defaultIfBlank(devPortTemp.getType(), STRING_INVALID));
                        if (StringUtils.isNotBlank(devPortTemp.getBandwidth())) {
                            snmpIpPairVo.setBandwidth(new BigDecimal(devPortTemp.getBandwidth()));
                        }
                    }
                }
                for (VRateUnit task : RateUnit) {
                    if (snmpIpPairVo.getDevId().equals(task.getDevId()) && task.getRateType() == 1) {
                        snmpIpPairVo.setDelayRateUnit(task);
                    } else if (snmpIpPairVo.getDevId().equals(task.getDevId()) && task.getRateType() == 2) {
                        snmpIpPairVo.setFlowRateUnit(task);
                    }
                }
                // 如果 是 rping 任务，需要重新设置时延粒度
                settingDelayRateUnit(snmpIpPairVo, snmpRpingDataMap);

                for (VSnmpIpPairVo ipPairVo : linkList) {
                    boolean b = (snmpIpPairVo.getDevIp().equals(ipPairVo.getDevIp())
                            && snmpIpPairVo.getSrcIp().equals(ipPairVo.getSrcIp())
                            && snmpIpPairVo.getId().equals(ipPairVo.getBizDataId())
                            && snmpIpPairVo.getDestIp().equals(ipPairVo.getDestIp()));
                    if (b) {
                        snmpIpPairVo.setLinkId(ipPairVo.getLinkId());
                        snmpIpPairVo.setDataSource(ipPairVo.getDataSource());
                        snmpIpPairVo.setBizDataId(ipPairVo.getBizDataId());
                        break;
                    }
                }

                // 设置中继流量查询粒度
                if ((Objects.nonNull(snmpIpPairVo.getDevId()) && Objects.nonNull(snmpIpPairVo.getPortId()))) {
                    String key = snmpIpPairVo.getDevId() + "-" + snmpIpPairVo.getPortId();
                    if (existsQuery.contains(key)) {
                        // 已经存在了就不执行了
                        continue;
                    }
                    existsQuery.add(key);
                    // 查询流量
                    Map<String, Object> dataMap = Maps.newHashMap();
                    dataMap.put("devId", snmpIpPairVo.getDevId());
                    dataMap.put("portId", snmpIpPairVo.getPortId());
                    dataMap.put("orgId", snmpIpPairVo.getOrgId());
                    String tableName = DynamicTableContext.genSnmpFlowTableName(snmpIpPairVo.getDevId());
                    dataMap.put("flowTableName", tableName);

                    // level : 1 秒，2 分钟，3 小时，0 天
                    Integer level = 0;
                    if (Objects.nonNull(snmpQuery.getLevel())) {
                        level = snmpQuery.getLevel();
                    } else {
                        level = getLevelBytime(snmpQuery);
                    }

                    Integer duration = 1;
                    // 原始粒度 1 秒，2 分钟，3 小时。分钟需要原始力度控制
                    if (level == FIGURE_1 || level == FIGURE_2) {
                        // 获取粒度
                        RateUnitObject rateUnitObject = handleLevelTypeAndDuration(snmpIpPairVo, FIGURE_2);
                        level = rateUnitObject.getLevelType();
                        duration = rateUnitObject.getRate();
                    }
                    // levelType： 4 秒，1 分钟，2 小时 ， 3 天
                    dataMap.put("levelType", level);
                    // levelDuration 间隔周期
                    dataMap.put("levelDuration", duration);

                    // 处理中继删除后重新创建 查出历史数据问题
                    Date createTime = snmpIpPairVo.getCreateTime();
                    if (createTime != null) {
                        dataMap.put("createTime",createTime.getTime()/1000);
                    }

                    queryDevList.add(dataMap);
                }
            }


        }
        //根据源ip和目标ip查询
        Map<String, Object> param = new HashMap<>(12);
        param.put("beginTime", snmpQuery.getBeginTime().toEpochSecond(ZoneOffset.of("+8")));
        param.put("endTime", snmpQuery.getEndTime().toEpochSecond(ZoneOffset.of("+8")));
        Map<String, Object> flowTableName = getFlowTableName(snmpQuery);
        param.put("flowTableName", flowTableName.get("flowTableName"));


        // 这里不用 ip 查询了，防止多个IP的问题。
        param.put("devIdList", ipVoList.stream().map(snmpData -> snmpData.getDevId()).distinct().collect(Collectors.toList()));
        param.put("postIdList", ipVoList.stream().map(snmpData -> snmpData.getPortId()).distinct().collect(Collectors.toList()));
        param.put("orgs", ipVoList.stream().map(VSnmpIpPairVo::getOrgId).collect(Collectors.toList()));

        param.put("list", queryDevList);

        List<SnmpFlow> snmpFlowTrendList = Lists.newArrayList();
        if (!CollectionUtils.isEmpty(queryDevList)) {
            // todo 流量查询
            snmpFlowTrendList = clickRpPathDao.getSnmpFlowTrendList4(param);
        }
        // 端口交警阀值
        Integer portMonitorRate = queryDeviceMonitorRate();
        List<Integer> vlanTypeConfig = queryDevicePortVlanTypeConfig();
        for (VSnmpIpPairVo snmpIpPairVo : ipVoList) {

            param.put("linkId", snmpIpPairVo.getLinkId());
            // 简写查询
            param.put("devIp", IpVerify.getShortIPv6(snmpIpPairVo.getDevIp()));
            param.put("srcIp", IpVerify.getShortIPv6(snmpIpPairVo.getSrcIp()));
            param.put("destIp", IpVerify.getShortIPv6(snmpIpPairVo.getDestIp()));
            param.put("orgs", Lists.newArrayList(snmpIpPairVo.getOrgId()));


            List<String[]> flowIntos = snmpIpPairVo.getFlowIntos();
            List<String[]> flowOuts = snmpIpPairVo.getFlowOuts();
            List<String[]> bandwidthWarningList = snmpIpPairVo.getBandwidthWarningList();
            List<String[]> intoBandwithRates = snmpIpPairVo.getIntoBandwithRates();
            List<String[]> outBandwithRates = snmpIpPairVo.getOutBandwithRates();


            // 时延需要link_id来查询数据
            if (Objects.nonNull(snmpIpPairVo.getLinkId())) {

                List<String[]> delays = snmpIpPairVo.getDelays();
                List<String[]> lossRates = snmpIpPairVo.getLossRates();

                String tableName = DynamicTableContext.genTraceDataTableName(snmpIpPairVo.getId(), snmpIpPairVo.getLinkId(), 1);
                param.put("delayTableName", tableName);

                // level : 1 秒，2 分钟，3 小时，0 天
                Integer level = 0;
                if (Objects.nonNull(snmpQuery.getLevel())) {
                    level = snmpQuery.getLevel();
                } else {
                    level = getLevelBytime(snmpQuery);
                }

                Integer duration = 1;
                // 原始粒度 1 秒，2 分钟，3 小时。分钟需要原始力度控制
                if (level == FIGURE_1 || level == FIGURE_2) {
                    // 获取粒度
                    RateUnitObject rateUnitObject = handleLevelTypeAndDuration(snmpIpPairVo, FIGURE_1);
                    level = rateUnitObject.getLevelType();
                    duration = rateUnitObject.getRate();
                }
                // levelType： 4 秒，1 分钟，2 小时 ， 3 天
                param.put("levelType", level);
                // levelDuration 间隔周期
                param.put("levelDuration", duration);
                //查询时延丢包
                List<Snmp> delayLossTrend = clickRpPathDao.getDelayLossTrendList2(param);
                Map<String, Snmp> snmpDelayMap = delayLossTrend.stream().collect(Collectors.toMap(Snmp::getCreateTimeStr, t -> t));
                //时延补时间
                List<String> timeList = timeTemplate(snmpQuery, level, duration);
//                记录空数据  如果  时延，流速 每一项都为空 直接将整个数组置空
                Boolean delayAllNull = true;
                Boolean lossRatesyAllNull = true;
                for (String date : timeList) {
                    Snmp snmp = snmpDelayMap.get(date);
                    if (Objects.nonNull(snmp)) {
                        delays.add(new String[]{date, snmp.getDelay() == null ? "" : NumberUtils.keepPrecisionString(snmp.getDelay(), 2)});
                        lossRates.add(new String[]{date, snmp.getLossRate() == null ? "" : NumberUtils.keepPrecisionString(snmp.getLossRate() / 100, 2)});
                        if (Objects.nonNull(snmp.getDelay()) && delayAllNull) {
                            delayAllNull = false;
                        }
                        if (Objects.nonNull(snmp.getLossRate()) && lossRatesyAllNull) {
                            lossRatesyAllNull = false;
                        }
                    } else {
                        delays.add(new String[]{date, ""});
                        lossRates.add(new String[]{date, ""});
                    }
                }

                if (delayAllNull) {
                    delays.clear();
                }
                if (lossRatesyAllNull) {
                    lossRates.clear();
                }
            }

            Map<String, Object> objectMap = queryDevList.stream().filter(dataMap -> {
                Integer devId = MapUtil.getInt(dataMap, "devId", 0);
                Integer portId = MapUtil.getInt(dataMap, "portId", 0);

                return Objects.equals(devId, snmpIpPairVo.getDevId()) && Objects.equals(portId, snmpIpPairVo.getPortId());
            }).findFirst().orElse(null);

            Integer level = MapUtil.getInt(objectMap, "levelType", 0);
            Integer duration = MapUtil.getInt(objectMap, "levelDuration", 1);

            List<SnmpFlow> snmpFlowTrend = snmpFlowTrendList.stream()
                    .filter(it ->
                            Objects.equals(it.getDevId(), snmpIpPairVo.getDevId()) &&
                                    Objects.equals(it.getInterfaceId(), snmpIpPairVo.getPortId())
                    ).collect(Collectors.toList());

            Map<String, SnmpFlow> snmpFlowMap = snmpFlowTrend.stream().collect(Collectors.toMap(SnmpFlow::getCreateTimeStr, t -> t));
            //流量补时间
            List<String> timeList = new ArrayList<>(255);
            if (level == BaseConstant.LEVEL_TYPE_MINUTE) {
                if (!CollectionUtils.isEmpty(snmpFlowTrend)) {
                    String startTime = snmpFlowTrend.get(0).getCreateTimeStr();
                    String endTime = snmpFlowTrend.get(snmpFlowTrend.size() - 1).getCreateTimeStr();
                    Integer intervalTime = 0;
                    if (null != duration) {
                        intervalTime = duration;
                    } else {
                        if (snmpFlowTrend.size() > 1) {
                            String intervalTimeData = snmpFlowTrend.get(1).getCreateTimeStr();
                            intervalTime = DateUtil.calculateDifferMinutes(cn.hutool.core.date.DateUtil.parseDate(startTime), cn.hutool.core.date.DateUtil.parseDate(intervalTimeData)).intValue();
                        }
                    }

                    DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"); // 定义日期时间格式
                    String beginTimeStr = snmpQuery.getBeginTime().format(formatter); // 格式化日期时间
                    String endTimeStr = snmpQuery.getEndTime().format(formatter); // 格式化日期时间
                    List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(beginTimeStr, startTime, intervalTime.intValue());
                    /*List<String> timeList2 = delayLossDataList.stream().map(dl->dl.getTime()).collect(Collectors.toList());*/
                    List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, intervalTime);
                    List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, endTimeStr, intervalTime.intValue());
                    if (!CollectionUtils.isEmpty(timeList1)) {
                        timeList2.addAll(timeList1);
                    }
                    if (!CollectionUtils.isEmpty(timeList2)) {
                        timeList2.addAll(timeList2);
                    }
                    if (!CollectionUtils.isEmpty(timeList3)) {
                        timeList2.addAll(timeList3);
                    }
                    timeList2 = timeList2.stream().distinct().collect(Collectors.toList());
                    timeList = timeList2;
                } else {
                    timeList = timeTemplate(snmpQuery, level, duration);
                }
            } else {
                timeList = timeTemplate(snmpQuery, level, duration);
            }


            // 带宽值
            BigDecimal bandwidth = snmpIpPairVo.getBandwidth();
            // 警戒值
            BigDecimal upstreamWarningBandwidth = null;
            if (Objects.nonNull(bandwidth)) {
                Integer type = FIGURE_INVALID;
                if (StringUtils.isNotBlank(snmpIpPairVo.getType())) {
                    type = Integer.valueOf(snmpIpPairVo.getType());
                }
                if (vlanTypeConfig.contains(type)) {
                    bandwidth = null;
                }
                if (Objects.nonNull(bandwidth) && Objects.nonNull(portMonitorRate)) {
                    upstreamWarningBandwidth =
                            new BigDecimal(bandwidth.toPlainString())
                                    .multiply(
                                            new BigDecimal(portMonitorRate)
                                                    .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                    ).setScale(2, RoundingMode.HALF_UP);
                }
            }


            //     记录空数据  如果 入流速 出流速 每一项都为空 直接将整个数组置空
            Boolean flowIntoAllNull = true;
            Boolean flowOutAllNull = true;
            Boolean intoBandAllNull = true;
            Boolean outBandAllNull = true;

            // 最大带宽
            Double maxBandwidth = new Double("-1");

            String upstreamWarningBandwidthStr = Objects.isNull(upstreamWarningBandwidth) ? "" : upstreamWarningBandwidth.toPlainString();
            for (String date : timeList) {
                SnmpFlow snmpFlow = snmpFlowMap.get(date);
                if (Objects.isNull(snmpFlow)) {
                    flowIntos.add(new String[]{date, ""});
                    flowOuts.add(new String[]{date, ""});

                    if (StringUtils.isNotBlank(upstreamWarningBandwidthStr)) {
                        bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidthStr});
                    }

                } else {

                    String value = "";
                    if (Objects.nonNull(snmpFlow.getFlowInto())) {
                        value = snmpFlow.getFlowInto().toString();
                        maxBandwidth = Double.max(maxBandwidth, snmpFlow.getFlowInto());
                    }
                    flowIntos.add(new String[]{date, value});

                    value = "";
                    if (Objects.nonNull(snmpFlow.getFlowOut())) {
                        value = snmpFlow.getFlowOut().toString();
                        maxBandwidth = Double.max(maxBandwidth, snmpFlow.getFlowOut());
                    }
                    flowOuts.add(new String[]{date, value});

                    if (StringUtils.isNotBlank(upstreamWarningBandwidthStr)) {
                        bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidthStr});
                    }

                    intoBandwithRates.add(new String[]{date, snmpFlow.getIntoBandwithRate() == null ? "" : String.valueOf(snmpFlow.getIntoBandwithRate())});
                    outBandwithRates.add(new String[]{date, snmpFlow.getOutBandwithRate() == null ? "" : String.valueOf(snmpFlow.getOutBandwithRate())});

                    if (flowIntoAllNull && Objects.nonNull(snmpFlow.getFlowInto())) {
                        flowIntoAllNull = false;
                    }
                    if (flowOutAllNull && Objects.nonNull(snmpFlow.getFlowOut())) {
                        flowOutAllNull = false;
                    }
                    if (intoBandAllNull && Objects.nonNull(snmpFlow.getIntoBandwithRate())) {
                        intoBandAllNull = false;
                    }
                    if (outBandAllNull && Objects.nonNull(snmpFlow.getOutBandwithRate())) {
                        outBandAllNull = false;
                    }
                }
            }

            BigDecimal maxBandwidthResult = new BigDecimal(maxBandwidth);
            if (Objects.nonNull(upstreamWarningBandwidth)) {
                maxBandwidthResult = maxBandwidthResult.max(upstreamWarningBandwidth);
            }

            // 流量数据小于等于带宽时，纵坐标最大值为带宽
            if (Objects.nonNull(bandwidth) && maxBandwidthResult.compareTo(bandwidth) <= 0) {
                maxBandwidthResult = bandwidth;
            }

            // 流量数据小于等于带宽时，纵坐标最大值为带宽
            snmpIpPairVo.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidthResult));

//            Integer matchingType = snmpIpPairVo.getMatchingType();
//            if (Objects.nonNull(matchingType) && matchingType == TypeEnum.TYPE1.code()) {
//                // 要反起来取值
//                List<String[]> flowIntosTemp = Lists.newArrayList(flowIntos);
//                List<String[]> intoBandwithRateTemp = Lists.newArrayList(intoBandwithRates);
//
//                snmpIpPairVo.setFlowIntos(snmpIpPairVo.getFlowOuts());
//                snmpIpPairVo.setFlowOuts(flowIntosTemp);
//
//                snmpIpPairVo.setIntoBandwithRates(snmpIpPairVo.getOutBandwithRates());
//                snmpIpPairVo.setOutBandwithRates(intoBandwithRateTemp);
//            }


            if (flowIntoAllNull) {
                flowIntos.clear();
            }
            if (flowOutAllNull) {
                flowOuts.clear();
            }
            if (intoBandAllNull) {
                intoBandwithRates.clear();
            }
            if (outBandAllNull) {
                outBandwithRates.clear();
            }

            // 最后替换用户输入的值
            snmpIpPairVo.copyAttribute();

        }
        return ipVoList;
    }

    private void settingDelayRateUnit(VSnmpIpPairVo snmpIpPairVo, Map<Integer, Integer> snmpRpingDataMap) {
        Integer rpingId = snmpIpPairVo.getRpingId();
        if (Objects.nonNull(rpingId) && rpingId > 0) {
            Integer dialInterval = snmpRpingDataMap.get(rpingId);
            if(Objects.nonNull(dialInterval)){
                VRateUnit vRateUnit = new VRateUnit();
//                        snmp_task：-- rate_unit：2 分钟 ，3 小时 4 天 ， rate 具体的频率数据
                Integer taskDialInterval = dialInterval / BaseConstant.TASK_INTERVAL;
                //如果拨测频率小于一分钟则默认颗粒度1分钟
                if (taskDialInterval <= 0) {
                    // 原始粒度
                    vRateUnit.setRateUnit(2);
                    vRateUnit.setRate(dialInterval);
                } else {
                    // 分钟粒度
                    //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                    if (taskDialInterval < BaseConstant.TASK_INTERVAL) {
                        vRateUnit.setRateUnit(2);
                        vRateUnit.setRate(taskDialInterval);
                    } else {
                        //其他颗粒度一个小时
                        vRateUnit.setRateUnit(3);
                        vRateUnit.setRate(1);
                    }
                }
                snmpIpPairVo.setDelayRateUnit(vRateUnit);
            }else{
                snmpIpPairVo.setDelayRateUnit(null);
            }
        }
    }

    private Map<Integer, Integer> getRpingTaskDialInterval(PageList<VSnmpIpPairVo> ipVoList) {
        Map<Integer, Integer> resultDataMap = new LinkedHashMap<>();
        List<Integer> rpingIdAll = ipVoList.stream().filter(data -> Objects.nonNull(data.getRpingId()) && data.getRpingId() > 0)
                .map(VSnmpIpPairVo::getRpingId).distinct().collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(rpingIdAll)) {
            List<Map<String, Object>> dataMapAll = snmpMapper.queryDialIntervalRpingIds(rpingIdAll);
            if (!CollectionUtils.isEmpty(dataMapAll)) {
                Map<Integer, Integer> dataMap = new LinkedHashMap<>();
                dataMapAll.forEach(data -> {
                    dataMap.put(MapUtil.getInt(data, "taskId", -1), MapUtil.getInt(data, "dialInterval", -1));
                });
                return dataMap;
            }
        }
        return resultDataMap;
    }

    private void snmpCustomFlowMatchProcessing(PageList<VSnmpIpPairVo> pageList) {
        if (CollectionUtils.isEmpty(pageList)) {
            return;
        }
        Set<Integer> taskIds = pageList.stream().map(VSnmpIpPairVo::getId).collect(Collectors.toSet());
        List<SnmpRepeatMatchFlowPO> snmpRepeatMatchFlowPOList = snmpMapper.queryMatchFlowBySnmpRepeatIds(Lists.newArrayList(taskIds));
        if (CollectionUtils.isEmpty(snmpRepeatMatchFlowPOList)) {
            return;
        }

        Map<Integer, SnmpRepeatMatchFlowPO> dataMap = Maps.newHashMap();
        snmpRepeatMatchFlowPOList.forEach(flowPO -> {
            dataMap.put(flowPO.getSnmpRepeatId(), flowPO);
        });
        pageList.forEach(vSnmpIpPairVo -> {
            SnmpRepeatMatchFlowPO matchFlowPO = dataMap.get(vSnmpIpPairVo.getId());
            if (Objects.nonNull(matchFlowPO)) {
                vSnmpIpPairVo.setDevId(matchFlowPO.getDevId());
                vSnmpIpPairVo.setPortId(matchFlowPO.getInterfaceId());
                vSnmpIpPairVo.setMatchingType(matchFlowPO.getMatchingType());
                vSnmpIpPairVo.setSnmpManualMatchingType(true);
            }
        });

    }


    private List<String> timeTemplate(SnmpQuery snmpQuery, Integer level, Integer levelDuration) {


        DateTimeFormatter df = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        String startTime = snmpQuery.getBeginTime().format(df);
        String endTime = snmpQuery.getEndTime().format(df);

        List<String> dataPoint = new LinkedList<>();
        // level ： 4 秒，1 分钟，2 小时 ， 3 天
        if (level == FIGURE_2) {
            // rateUnit ： 1:秒，2：分，3：小时，4：天，5：周
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 3, levelDuration);
        } else if (level == FIGURE_3) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 4, levelDuration);
        } else if (level == FIGURE_1) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 2, levelDuration);
        } else if (level == FIGURE_4) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 1, levelDuration);
        }
        return dataPoint;
    }

    private RateUnitObject handleLevelTypeAndDuration(VSnmpIpPairVo snmpIpPairVo, int state) {

        VRateUnit delayRateUnit = null;
        // 时延
        if (state == FIGURE_1) {
            delayRateUnit = snmpIpPairVo.getDelayRateUnit();
        } else if (state == FIGURE_2) {
            // 流速
            delayRateUnit = snmpIpPairVo.getFlowRateUnit();
        }
        int levelType = 1;
        Integer rate = 1;
        if (null != delayRateUnit) {
            rate = delayRateUnit.getRate();
            if (delayRateUnit.getRateUnit() == 1) {
                levelType = 4;
            } else if (delayRateUnit.getRateUnit() == 2) {
                levelType = 1;
            } else if (delayRateUnit.getRateUnit() == 3) {
                levelType = 2;
            } else if (delayRateUnit.getRateUnit() == 4) {
                levelType = 3;
            }
        }
        return new RateUnitObject(levelType, rate);
    }


    static class RateUnitObject {
        private final Integer levelType;
        private final Integer rate;

        public RateUnitObject(Integer levelType, Integer rate) {
            this.levelType = levelType;
            this.rate = rate;
        }

        public Integer getLevelType() {
            return levelType;
        }

        public Integer getRate() {
            return rate;
        }

    }

    /**
     * 原始数据采集粒度  1 秒，2 分钟，3 小时
     * (0，180分钟)，原始采集粒度；
     * (180分钟，7天)，1分钟粒度；
     * (7天，∞天)，1小时粒度；
     *
     * @param flowQuery
     * @Return java.lang.Integer
     * @date 2021/12/8
     */
    private Integer getLevelBytime(SnmpQuery flowQuery) {
        LocalDateTime endLocal = flowQuery.getEndTime();
        LocalDateTime startLocal = flowQuery.getBeginTime();
        Long endTime = endLocal.toInstant(ZoneOffset.of("+8")).toEpochMilli() / 1000;
        Long startTime = startLocal.toInstant(ZoneOffset.of("+8")).toEpochMilli() / 1000;
        int rate = 2;
        if (startTime == null || endTime == null) {
            rate = 2;
        } else {
            Long time = endTime - startTime;
            // 粒度统计
            if (time <= FIGURE_180 * FIGURE_60) {
                //30分钟内取原始粒度
                rate = 1;
            } else if (time <= FIGURE_7 * (FIGURE_60 * FIGURE_60 * FIGURE_24)) {
                //七天取分钟
                rate = 1;
            } else if (time <= FIGURE_30 * (FIGURE_60 * FIGURE_60 * FIGURE_24)) {
                //30天取小时
                rate = 3;
            } else {
                rate = 3;
            }
        }
        return rate;
    }


    public VSnmpIpPairVo getTrendList2(SnmpQuery snmpQuery, String routeType, Integer portId) {
        long a = System.currentTimeMillis();
        VSnmpIpPairVo snmpIpPairVo = new VSnmpIpPairVo();
        PageList<VSnmpIpPairVo> ipVoList = new PageList<>();
        Integer rate = 0;
        // 查询中继设备ip
        if (STRING_1.equals(routeType)) {
            // 查询中继设备ip
            Integer snmpDataByRouteId = physTopolinksDao.getSnmpDataByRouteId(snmpQuery.getLinkId());
            if (Objects.isNull(snmpDataByRouteId)) {
                return null;
            }
            snmpQuery.setId(Long.valueOf(snmpDataByRouteId));
            // 中继
            PageBounds pageBounds = new PageBounds(snmpQuery.getPageNo(), snmpQuery.getPageSize());
            SnmpQuery snmpQueryTemp = new SnmpQuery();
            snmpQueryTemp.setId(snmpQuery.getId());
            Integer rpingId = snmpMapper.queryRepingIdBySnmpRepeatId(snmpQueryTemp.getId());
            if(Objects.isNull(rpingId)){
                // 查询原来的中继信息
                ipVoList = (PageList<VSnmpIpPairVo>) snmpMapper.getIpList2(snmpQueryTemp, pageBounds);
            }else{
                ipVoList = (PageList<VSnmpIpPairVo>) snmpMapper.getIpByRpingIdsList2(snmpQueryTemp, pageBounds);
            }
            if (ObjectUtils.isEmpty(ipVoList)) {
                return null;
            }
            //获取自定义流量配置
            snmpCustomFlowMatchProcessing(ipVoList);
            snmpIpPairVo = ipVoList.get(0);
            // 需要修改 设备接口，用自动匹配的接口
            if (snmpIpPairVo.isSnmpManualMatchingType()) {
                portId = snmpIpPairVo.getPortId();
            }

        } else if (STRING_0.equals(routeType)) {
            // 拨测
            // 查询活跃路径
            Integer linkId = snmpQuery.getLinkId();
            Integer activeDial = snmpMapper.getActiveDial(linkId);
            if (activeDial != null) {
                snmpQuery.setLinkId(activeDial);
            }
            rate = snmpMapper.getDialInterval(snmpQuery.getLinkId());
            if (ObjectUtils.isEmpty(rate)) {
                return null;
            }
            snmpIpPairVo.setDevIp(IpVerify.getShortIPv6(snmpQuery.getDevIp()));
            snmpIpPairVo.setSrcIp(IpVerify.getShortIPv6(snmpQuery.getDevIp()));
            snmpIpPairVo.setDestIp(IpVerify.getShortIPv6(snmpQuery.getDestIp()));

        }
        if (ipVoList != null && ipVoList.size() > 0) {
            List<Integer> devIds = ipVoList.stream().map(VSnmpIpPairVo::getDevId).distinct().collect(Collectors.toList());
            // 查询rping中继任务的周期
            Map<Integer, Integer> snmpRpingDataMap = getRpingTaskDialInterval(ipVoList);
            //根据设备id查询时延任务粒度
            List<VRateUnit> RateUnit = snmpMapper.getSnmpTaskRateList(devIds);
            for (VRateUnit task : RateUnit) {
                if (snmpIpPairVo.getDevId().equals(task.getDevId()) && task.getRateType() == 1) {
                    snmpIpPairVo.setDelayRateUnit(task);
                } else if (snmpIpPairVo.getDevId().equals(task.getDevId()) && task.getRateType() == 2) {
                    snmpIpPairVo.setFlowRateUnit(task);
                }
            }
            // 如果 是 rping 任务，需要重新设置时延粒度
            settingDelayRateUnit(snmpIpPairVo, snmpRpingDataMap);

            List<VSnmpIpPairVo> linkList = snmpMapper.getSnmpLinkId2(snmpQuery.getLinkId());
            for (VSnmpIpPairVo ipPairVo : linkList) {
                boolean b = (snmpIpPairVo.getDevIp().equals(ipPairVo.getDevIp())
                        && snmpIpPairVo.getSrcIp().equals(ipPairVo.getSrcIp())
                        && snmpIpPairVo.getId().equals(ipPairVo.getBizDataId())
                        && snmpIpPairVo.getDestIp().equals(ipPairVo.getDestIp()));
                if (b) {
                    snmpIpPairVo.setLinkId(ipPairVo.getLinkId());
                    snmpIpPairVo.setDataSource(ipPairVo.getDataSource());
                    snmpIpPairVo.setBizDataId(ipPairVo.getBizDataId());
                    break;
                }
            }

        }
        long b = System.currentTimeMillis();
        logger.info("snmp-监测查询mysql耗时：{}", b - a);
        DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

        //根据源ip和目标ip查询
        Map<String, Object> param = new HashMap<>(12);
        param.put("beginTime", snmpQuery.getBeginTime().toEpochSecond(ZoneOffset.of("+8")));
        param.put("endTime", snmpQuery.getEndTime().toEpochSecond(ZoneOffset.of("+8")));
        Map<String, Object> flowTableName = getFlowTableName(snmpQuery);
        param.put("flowTableName", flowTableName.get("flowTableName"));
        Map<String, Object> delayTableName = getDelayTableName(snmpQuery, snmpQuery.getLinkId(), snmpIpPairVo);

        param.put("delayTableName", delayTableName.get("delayTableName"));
        param.put("linkId", snmpQuery.getLinkId());
        param.put("devIp", IpVerify.getShortIPv6(snmpIpPairVo.getDevIp()));
        param.put("srcIp", IpVerify.getShortIPv6(snmpIpPairVo.getSrcIp()));
        param.put("destIp", IpVerify.getShortIPv6(snmpIpPairVo.getDestIp()));
        param.put("orgs", Lists.newArrayList(snmpIpPairVo.getOrgId()));

        List<String[]> delays = snmpIpPairVo.getDelays();
        List<String[]> lossRates = snmpIpPairVo.getLossRates();
        //时延补时间
        VRateUnit delayRateUnit = snmpIpPairVo.getDelayRateUnit();
        List<String> timeList = new LinkedList<>();
        List<Snmp> delayLossTrend = new ArrayList<>();
        // level 4 秒， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
        TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), TrendUtils.DELAYLOSE_TREND_TYPE, true);
        int ordinal = level.ordinal();
        Integer u;
        Integer dialInterval = rate / 60;
        // u 1:秒，2：分，3：小时，4：天，5：周
        if (ordinal == 1) {
            // 小时
            u = 3;
            param.put("levelType", 2);
            param.put("levelDuration", 1);
        } else {
            // 原始粒度（ 1-秒 2-分钟 3-小时）
            // levelType颗粒度类型,1分钟，2小时，3天，4秒
            // rate 10 60 300 1800
            dialInterval = rate / 60;
            if (dialInterval == 0) {
                // 秒
                u = 1;
                param.put("levelType", 4);
                param.put("levelDuration", rate);
            } else if (dialInterval >= FIGURE_1 && dialInterval < FIGURE_5) {
                // 分钟，
                u = 2;
                param.put("levelType", 1);
                param.put("levelDuration", dialInterval);
            } else if (dialInterval >= FIGURE_5 && dialInterval <= FIGURE_30) {
                // 分钟
                u = 2;
                param.put("levelType", 1);
                param.put("levelDuration", dialInterval);
            } else {
                // 小时
                u = 3;
                param.put("levelType", 2);
                param.put("levelDuration", 1);
            }
        }


        if (STRING_0.equals(routeType)) {
            // 拨测
            if (rate != 0) {
                timeList = DateUtil.getDateTimeList(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), u, (Integer) param.get("levelDuration"));
                delayLossTrend = clickRpPathDao.getDelayLossTrend(param);
            }
        } else {
            if (delayRateUnit != null) {
                if (ordinal == FIGURE_1) {
                    param.put("levelType", 2);
                    param.put("levelDuration", 1);
                    timeList = DateUtil.getDateTimeList(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), 3, 1);
                } else {
                    if (delayRateUnit.getRateUnit() == FIGURE_2) {
                        param.put("levelType", 1);
                        param.put("levelDuration", delayRateUnit.getRate());
                    } else if (delayRateUnit.getRateUnit() == FIGURE_3) {
                        param.put("levelType", 2);
                        param.put("levelDuration", 1);
                    }
                    timeList = DateUtil.getDateTimeList(snmpQuery.getBeginTime().format(df), snmpQuery.getEndTime().format(df), delayRateUnit.getRateUnit(), delayRateUnit.getRate());
                }
                delayLossTrend = clickRpPathDao.getDelayLossTrend(param);

            }
        }

        Map<String, List<Snmp>> snmpDelayMap = delayLossTrend.stream().collect(Collectors.groupingBy(it -> {
            String createTime = DateUtil.secondToDate(it.getCreateTime().longValue());
            return createTime.substring(0, 16).concat(":00");
        }));
        RateVo rateVo = snmpMapper.queryRate2(portId, 2);
        RateVo delayRate = snmpMapper.queryRate(snmpQuery.getLinkId());
        long valTime = rateVo != null ? DateUtil.getInterValTime(rateVo.getRate(), rateVo.getRateUnit()) * 1000 : 0;
        long delayRateTime = delayRate != null ? DateUtil.getInterValTime(delayRate.getRate(), delayRate.getRateUnit()) * 1000 : 0;
        Long beforeTime = null;
        Long currentTime = null;
        Long beforeDelayTime = null;
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        for (String date : timeList) {
            boolean flag = false;
            try {
                currentTime = sdf.parse(date).getTime();
            } catch (ParseException e) {
                e.printStackTrace();
            }
            if (snmpDelayMap.containsKey(date)) {
                beforeDelayTime = currentTime;
                for (Snmp snmp : snmpDelayMap.get(date)) {
                    String createTime = DateUtil.secondToDate(snmp.getCreateTime().longValue());
                    delays.add(new String[]{createTime, snmp.getDelay() == null ? "" : NumberUtils.keepPrecisionString(snmp.getDelay(), 2)});
                    lossRates.add(new String[]{createTime, snmp.getLossRate() == null ? "" : NumberUtils.keepPrecisionString(snmp.getLossRate() / 100, 2)});
                    flag = true;
                }
            } else {
                // 生成一个默认值，不然前端趋势图时间坐标和查询条件的不一致
                delays.add(new String[]{date, ""});
                lossRates.add(new String[]{date, ""});
                flag = true;
            }
            if (!flag) {
                if (beforeDelayTime != null && ((beforeDelayTime + delayRateTime) <= currentTime)) {
                    delays.add(new String[]{date, ""});
                    lossRates.add(new String[]{date, ""});
                }
            }
        }

        long c = System.currentTimeMillis();
        logger.info("snmp-监测时延查询clickhouse耗时：{}", c - b);


        // 警戒值
        BigDecimal upstreamWarningBandwidth = null;
        // 接口的带宽
        BigDecimal portBandwidth = null;
        List<SnmpFlow> snmpFlowTrend = new ArrayList<>();

        List<String> timeList2 = new LinkedList<>();
        // levelType ： 4 秒，1 分钟，2 小时 ， 3 天
        // 流量
        if (portId != -1) {
            //流量显示
            VRateUnit flowRateUnit = snmpIpPairVo.getFlowRateUnit();
            if (flowRateUnit == null) {
                rateVo = snmpMapper.queryRate2(portId, 2);
                if (rateVo != null) {
                    flowRateUnit = new VRateUnit();
                    flowRateUnit.setRate(rateVo.getRate());
                    flowRateUnit.setRateUnit(rateVo.getRateUnit());
                }
            }
            // levelType ： 4 秒，1 分钟，2 小时 ， 3 天
            Integer levelType = -1;
            Integer levelDuration = -1;
            ordinal = level.ordinal();
            // 采集周期是否存在
            boolean rateFlag = true;
            if (ordinal == 1) {
                // 小时
                param.put("levelType", 2);
                try {
                    // 粒度为小时
                    Integer rateUnit = flowRateUnit.getRateUnit();
                    Integer rateRate = flowRateUnit.getRate();
                    if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                        // 小时
                        param.put("levelDuration", rateRate);
                    } else {
                        param.put("levelDuration", 1);
                    }
                } catch (Exception e) {
                    // 设置默认值
                    param.put("levelDuration", 1);
                }
            } else {
                try {
                    settingLevelDuration(flowRateUnit, param);
                } catch (Exception e) {
                    rateFlag = false;
                    logger.error("查询失败 error =>", e);
                }
            }
            if (rateFlag) {
                levelType = MapUtil.getInt(param, "levelType", -1);
                levelDuration = MapUtil.getInt(param, "levelDuration", -1);
                // 设置默认值
                if (levelType == null || levelType < 0) {
                    param.put("levelType", 1);
                    param.put("levelDuration", 1);
                }


                String startTime = snmpQuery.getBeginTime().format(df);
                String endTime = snmpQuery.getEndTime().format(df);
                if (levelType == FIGURE_2) {
                    // 小时
                    timeList2 = DateUtil.getDateTimeList(startTime, endTime, 3, levelDuration);
                } else if (levelType == FIGURE_3) {
                    // 天
                    timeList2 = DateUtil.getDateTimeList(startTime, endTime, 4, levelDuration);
                } else if (levelType == FIGURE_1) {
                    // 分钟
                    timeList2 = DateUtil.getDateTimeList(startTime, endTime, 2, levelDuration);
                } else if (levelType == FIGURE_4) {
                    // 秒
                    timeList2 = DateUtil.getDateTimeList(startTime, endTime, 1, levelDuration);
                }

                param.put("portId", portId);
                snmpFlowTrend = clickRpPathDao.getSnmpFlowTrend2(param);
            }
            // 查询接口带宽
            List<Integer> vlanTypeConfig = queryDevicePortVlanTypeConfig();
            SnmpDevPortBandwidth portBandwidthTemp = snmpMapper.querySnmpDevPortBandwidth(portId);
            if (Objects.nonNull(portBandwidthTemp)) {
                if (Objects.nonNull(portBandwidthTemp.getBandwidth())) {
                    portBandwidth = BigDecimal.valueOf(portBandwidthTemp.getBandwidth());
                }
                if (vlanTypeConfig.contains(portBandwidthTemp.getType())) {
                    portBandwidth = null;
                }
            }
            // 带宽值
            Integer portMonitorRate = queryDeviceMonitorRate();
            if (Objects.nonNull(portBandwidth) && Objects.nonNull(portMonitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(portBandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(portMonitorRate)
                                                .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                ).setScale(2, RoundingMode.HALF_UP);
            }
        }
        long d = System.currentTimeMillis();
        logger.info("snmp-监测流量查询clickhouse耗时：{}", d - c);

        List<String[]> flowIntos = snmpIpPairVo.getFlowIntos();
        List<String[]> flowOuts = snmpIpPairVo.getFlowOuts();
        List<String[]> intoBandwithRates = snmpIpPairVo.getIntoBandwithRates();
        List<String[]> outBandwithRates = snmpIpPairVo.getOutBandwithRates();
        List<String[]> bandwidthWarningList = snmpIpPairVo.getBandwidthWarningList();

        // 分组
        Map<String, List<SnmpFlow>> snmpFlowMap = snmpFlowTrend.stream().collect(Collectors.groupingBy(it -> {
            return it.getCreateTimeStr();
        }));

        // 获取最大值
        BigDecimal maxBandwidth = new BigDecimal("-1");
        for (String date : timeList2) {
            boolean flag = false;
            try {
                currentTime = sdf.parse(date).getTime();
            } catch (ParseException e) {
            }
            if (snmpFlowMap.containsKey(date)) {
                beforeTime = currentTime;
                for (SnmpFlow snmpFlow : snmpFlowMap.get(date)) {
                    String createTime = snmpFlow.getCreateTimeStr();
                    flowIntos.add(new String[]{createTime, snmpFlow.getFlowInto() == null ? "" : String.valueOf(snmpFlow.getFlowInto())});
                    flowOuts.add(new String[]{createTime, snmpFlow.getFlowOut() == null ? "" : String.valueOf(snmpFlow.getFlowOut())});
                    intoBandwithRates.add(new String[]{createTime, snmpFlow.getIntoBandwithRate() == null ? "" : String.valueOf(snmpFlow.getIntoBandwithRate())});
                    outBandwithRates.add(new String[]{createTime, snmpFlow.getOutBandwithRate() == null ? "" : String.valueOf(snmpFlow.getOutBandwithRate())});
                    if (Objects.nonNull(upstreamWarningBandwidth)) {
                        bandwidthWarningList.add(new String[]{createTime, upstreamWarningBandwidth.toPlainString()});
                    }
                    if (Objects.nonNull(snmpFlow.getFlowInto())) {
                        maxBandwidth = maxBandwidth.max(new BigDecimal(snmpFlow.getFlowInto()));
                    }
                    if (Objects.nonNull(snmpFlow.getFlowOut())) {
                        maxBandwidth = maxBandwidth.max(new BigDecimal(snmpFlow.getFlowOut()));
                    }
                    flag = true;
                }
            } else {
                flowIntos.add(new String[]{date, ""});
                flowOuts.add(new String[]{date, ""});
                intoBandwithRates.add(new String[]{date, ""});
                outBandwithRates.add(new String[]{date, ""});
                if (Objects.nonNull(upstreamWarningBandwidth)) {
                    bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidth.toPlainString()});
                }
                flag = true;
            }
            if (!flag) {
                if (beforeTime != null && ((beforeTime + valTime) <= currentTime)) {
                    beforeTime = currentTime;
                    flowIntos.add(new String[]{date, ""});
                    flowOuts.add(new String[]{date, ""});
                    intoBandwithRates.add(new String[]{date, ""});
                    outBandwithRates.add(new String[]{date, ""});
                    if (Objects.nonNull(upstreamWarningBandwidth)) {
                        bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidth.toPlainString()});
                    }
                }
            }
        }

        // 获取最大带宽
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(portBandwidth) && maxBandwidth.compareTo(portBandwidth) <= 0) {
            maxBandwidth = portBandwidth;
        }
        snmpIpPairVo.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));

//        // 如果是 1 ， 就要反起来取值
//        Integer matchingType = snmpIpPairVo.getMatchingType();
//        if (Objects.nonNull(matchingType) && matchingType == TypeEnum.TYPE1.code()) {
//            snmpIpPairVo.replaceFlow();
//        }

        return snmpIpPairVo;
    }


    private void settingLevelDuration(VRateUnit rate, Map<String, Object> param) {
//            <!-- levelType: 1 分钟，2 小时，3 秒 ，0 天 -->
        Integer taskDialInterval = null;
        // 流速信息时间间隔
        // rateUnit : 2 分钟 ，3 小时 4 天 ， rate 具体的频率数据
        // 采集任务被删除了
        Objects.requireNonNull(rate, "采集任务已删除,设备周期查询不到");
        if (rate != null) {
            Integer rateUnit = rate.getRateUnit();
            Integer rateRate = rate.getRate();
            if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_MINUTE)) {
                // 分钟
                taskDialInterval = rateRate * TASK_INTERVAL;
                param.put("levelType", 1);
            } else if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                // 小时
                taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
                param.put("levelType", 2);
            }
        }

        int dialInterval = 0;
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / 60;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= FIGURE_0) {
                // 原始粒度
                dialInterval = taskDialInterval;
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < FIGURE_60) {
                    dialInterval = dialInterval;
                } else {
                    //其他颗粒度一个小时
                    dialInterval = 1;
                }
            }
        } else {
            dialInterval = 1;
        }

        param.put("levelDuration", dialInterval);
    }


    @Override
    public VSnmpIpPairVo getTrendListByLinkId(SnmpQuery snmpQuery) {
        VLinkDataVo linkData = physTopolinksDao.getLinkData(Integer.valueOf(snmpQuery.getPhyLinkId()));
        if (ObjectUtils.isEmpty(linkData)) {
            // 定时任务还未跑数据
            return new VSnmpIpPairVo();
        }
        Integer routeId = linkData.getRouteId(); // routeId
        String routeType = linkData.getRouteType(); //类型 1中继 0拨测
        String fDevIp = linkData.getCurrentNodeIp();
        String fDestIp = linkData.getNextNodeIp();
        Integer portId = -1; // 查询设备端口
        if (!ObjectUtils.isEmpty(linkData.getMatchPort())) {
            portId = Integer.valueOf(linkData.getMatchPort());
        }
        snmpQuery.setDestIp(fDestIp);
        snmpQuery.setDevIp(fDevIp);
        snmpQuery.setLinkId(routeId);
        VSnmpIpPairVo trendList = getTrendList2(snmpQuery, routeType, portId);
        if (Objects.nonNull(trendList)) {
            // 替换用户修改的值
            trendList.copyAttribute();
        }
        return ObjectUtils.isEmpty(trendList) ? null : trendList;
    }

    private Map<String, Object> getDelayTableName(SnmpQuery snmpQuery, Integer linkId, VSnmpIpPairVo snmpIpPairVo) {
        List<String> dateList = new LinkedList<>();
        HashMap<String, Object> map = new HashMap<>(12);
        DateTimeFormatter ft = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        int dataLevel = 2;//分
        int rate = 1;
        VRateUnit delayRateUnit = snmpIpPairVo.getDelayRateUnit();
        if (delayRateUnit == null) {
            delayRateUnit = snmpQuery.getDelayRateUnit();
        }
        if (null != delayRateUnit) {
            rate = delayRateUnit.getRate();
        }
        snmpIpPairVo.setLevel(snmpQuery.getLevel());
        String endTime = snmpQuery.getEndTime().format(ft);
        String startTime = snmpQuery.getBeginTime().format(ft);
        EngineRoute engineRoute = snmpMapper.getEngineRouteById(linkId);
        if (snmpQuery.getLevel() == null) {
            //获取丢包时延表名
            //level : 4 秒 ， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            int level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DELAYLOSE_TREND_TYPE, false).ordinal();
            if (level == 0) {
                dataLevel = 4;
                dateList = DateUtil.getDateTimeList(startTime, endTime, 4, rate);
            } else if (level == 1) {
                dataLevel = 3;
                dateList = DateUtil.getDateTimeList(startTime, endTime, 3, rate);
            }
            snmpIpPairVo.setLevel(level);
            if (null != engineRoute) {
                String tableName = DynamicTableContext.genTraceDataTableName(engineRoute.getBizDataId(), engineRoute.getId(), engineRoute.getDataSource());
                map.put("delayTableName", tableName);
            }
        } else {
            String tableName = "";
            if (null != engineRoute) {
                tableName = DynamicTableContext.genTraceDataTableName(engineRoute.getBizDataId(), engineRoute.getId(), engineRoute.getDataSource());
            }
            if (snmpQuery.getLevel() == FIGURE_0) {
                dateList = DateUtil.getDateTimeList(startTime, endTime, 4, rate);
                dataLevel = 4;
            } else if (snmpQuery.getLevel() == FIGURE_1) {
                dateList = DateUtil.getDateTimeList(startTime, endTime, 3, rate);
                dataLevel = 3;
            } else if (snmpQuery.getLevel() == FIGURE_2) {
                // 1:秒，2：分，3：小时，4：天，5：周
                dateList = DateUtil.getDateTimeList(startTime, endTime, 2, rate);
                dataLevel = 2;
            }
            map.put("delayTableName", tableName);
        }
        map.put("dateList", dateList);
        map.put("dataLevel", dataLevel);
        return map;
    }

    private Map<String, Object> getFlowTableName(SnmpQuery snmpQuery) {
        List<String> dateList = new LinkedList<>();
        HashMap<String, Object> map = new HashMap<>(12);
        DateTimeFormatter ft = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        int dataLevel = 2;//分
        String endTime = snmpQuery.getEndTime().format(ft);
        String startTime = snmpQuery.getBeginTime().format(ft);
        VRateUnit flowRateUnit = snmpQuery.getFlowRateUnit();
        Integer rate = 1;
        if (Objects.nonNull(flowRateUnit)) {
            rate = flowRateUnit.getRate();
        }
        if (snmpQuery.getLevel() == null) {
            // level 4 秒， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            int ordinal = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DATA_TREND_TYPE, false).ordinal();
            //获取流量表名
            if (ordinal == 0) {
                dataLevel = 4;
                map.put("flowTableName", SNMP_FLOW);
                dateList = DateUtil.getDateTimeList(startTime, endTime, 4, rate);
            } else if (ordinal == 1) {
                dataLevel = 3;
                map.put("flowTableName", SNMP_FLOW);
                dateList = DateUtil.getDateTimeList(startTime, endTime, 3, rate);
            } else if (ordinal == FIGURE_2) {
                map.put("flowTableName", SNMP_FLOW);
                dataLevel = 2;
                dateList = DateUtil.getDateTimeList(startTime, endTime, 2, rate);
            } else {
                map.put("flowTableName", SNMP_FLOW);
            }
        } else if (snmpQuery.getLevel() == 0) {
            dataLevel = 4;
            map.put("flowTableName", SNMP_FLOW);
            dateList = DateUtil.getDateTimeList(startTime, endTime, 4, rate);
        } else if (snmpQuery.getLevel() == FIGURE_1) {
            dataLevel = 3;
            map.put("flowTableName", SNMP_FLOW);
            dateList = DateUtil.getDateTimeList(startTime, endTime, 3, rate);
        } else if (snmpQuery.getLevel() == FIGURE_2) {
            //snmpQuery.getLevel() : 0 天,1 小时，2 分钟，3 秒
            // 1:秒，2：分，3：小时，4：天，5：周
            dateList = DateUtil.getDateTimeList(startTime, endTime, 2, rate);
            dataLevel = 2;
            map.put("flowTableName", SNMP_FLOW);
        } else {
            map.put("flowTableName", SNMP_FLOW);
        }
        map.put("dateList", dateList);
        map.put("dataLevel", dataLevel);
        return map;
    }

    @Override
    public String getOrgNameById(Integer orgId) {
        return snmpMapper.getOrgNameById(orgId);
    }

    @Override
    public VSnmpIpPairVo getRepeatInfo(Integer linkId, SnmpQuery snmpQuery) {
//        case when sr.dev_factory=1 then '思科'
//        when sr.dev_factory=2 then '华为'
//        when sr.dev_factory=3 then '华为'
//        end dev_factory,
//        case when sr.peer_factory=1 then '思科'
//        when sr.peer_factory=2 then '华为'
//        when sr.peer_factory=3 then '华为'
//        end peer_factory,
        VSnmpIpPairVo repeatInfo = null;
        Long id = snmpQuery.getId();
        if (Objects.nonNull(id)) {
            repeatInfo = snmpMapper.getRepeatInfoById(id.intValue());
        } else {
            repeatInfo = snmpMapper.getRepeatInfoByLinkId(linkId);
        }
        if (Objects.nonNull(repeatInfo)) {

            // 为啥子加这个逻辑不清楚，只是为了和中继任务管理查询页面保持一致的查询
            List<Map<String, String>> obj = snmpMapper.getDevPortInfo(Lists.newArrayList(repeatInfo.getDevId()));
            Map<String, Map<String, String>> map1 = new HashMap<>();
            for (Map<String, String> map : obj) {
                String destIp = map.getOrDefault("destip", "");
                if (StringUtils.isNotBlank(destIp)) {
                    // 使用"destIp"的值作为新Map的键
                    map1.put(destIp, map);
                }
            }


            String oldDestIp = repeatInfo.getDestIp();
            Map<String, String> v = map1.get(oldDestIp);
            if (!ObjectUtils.isEmpty(v)) {
                repeatInfo.setPeerIp(v.getOrDefault("destip", ""));
                repeatInfo.setPeerName(v.getOrDefault("destname", ""));
                repeatInfo.setPeerPort(v.getOrDefault("destportname", ""));
            }


            // 这里主要解决 深信服 显示的问题。暂时这么写
            if (String.valueOf(DevFactoryEnum.SF_DEV_RUIJIE.code()).equals(snmpQuery.getDevFactory())) {
                if (StringUtils.isNotBlank(repeatInfo.getDevFactory())) {
                    repeatInfo.setDevFactory(String.valueOf(DevFactoryEnum.SF_DEV_RUIJIE.code()));
                }
                if (StringUtils.isNotBlank(repeatInfo.getPeerFactory())) {
                    repeatInfo.setPeerFactory(String.valueOf(DevFactoryEnum.SF_DEV_RUIJIE.code()));
                }
            }
            String peerFactory = repeatInfo.getPeerFactory();
            String devFactory = repeatInfo.getDevFactory();
            if (StringUtils.isNotBlank(peerFactory)) {
                String message = languageConfigService.getDeviceFactoryMessage(Integer.valueOf(peerFactory), LanguageUnits.getDefaultLocaleEnum());
                if (StringUtils.isNotBlank(message)) {
                    repeatInfo.setPeerFactory(message);
                }
            }

            if (StringUtils.isNotBlank(devFactory)) {
                String message = languageConfigService.getDeviceFactoryMessage(Integer.valueOf(devFactory), LanguageUnits.getDefaultLocaleEnum());
                if (StringUtils.isNotBlank(message)) {
                    repeatInfo.setDevFactory(message);
                }
            }
        }
        return repeatInfo;
    }
}
