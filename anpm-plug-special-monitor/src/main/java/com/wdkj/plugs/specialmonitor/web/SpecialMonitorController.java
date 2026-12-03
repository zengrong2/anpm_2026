package com.wdkj.plugs.specialmonitor.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.bo.SpecialMonitorQuery;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.po.SysLisk;
import com.wdkj.plugs.specialmonitor.service.ISpecialMonitorService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.num.NumberUtils;




import com.wdkj.plugs.utils.percent.PercentUtils;
//import io.swagger.annotations.Api;
//import io.swagger.annotations.ApiImplicitParam;
//import io.swagger.annotations.ApiImplicitParams;
//import io.swagger.annotations.ApiOperation;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StopWatch;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


/**
 * @作者: liupan
 * @创建时间: 2021/3/17<br>
 */
@RestController
@RequestMapping(value = "/specialmonitor")

public class SpecialMonitorController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SpecialMonitorController.class);

    @Resource
    private ISpecialMonitorService specialDataService;
    @Resource
    private ICodeTableQueryService codeTableQueryService;

    /**
     * 获得专线管理列表
     *
     * @param pageNo
     * @param pageSize
     * @param specialDataQuery
     * @param request
     * @return
     */
    @PostMapping("/list")


    public Result<?> list(Integer pageNo, Integer pageSize,
                          SpecialDataQuery specialDataQuery, HttpServletRequest request) {
        try {
            if (pageNo == null) {
                pageNo = 1;
            }
            if (pageSize == null) {
                pageSize = 10;
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            PageList<SpecialData> list = specialDataService.list(user, specialDataQuery, pageNo, pageSize);

            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, list, pageSize));
        } catch (Exception e) {
            logger.error("Query SpecialData List Error=> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 获得专线管理列表
     *
     * @param specialMonitorQuery
     * @param request
     * @return
     */
    @PostMapping("/getCutGranularityTrend")


    public Result<?> getCutGranularityTrend(@RequestBody SpecialMonitorQuery specialMonitorQuery, HttpServletRequest request) {
        return getTrend(specialMonitorQuery, request);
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

    /**
     * 获得专线管理列表
     *
     * @param specialMonitorQuery
     * @param request
     * @return
     */
    @PostMapping("/getTrend")


    public Result<?> getTrend(@RequestBody SpecialMonitorQuery specialMonitorQuery, HttpServletRequest request) {
        try {
            if (StringUtils.isNotBlank(specialMonitorQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specialMonitorQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specialMonitorQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specialMonitorQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            if (Objects.isNull(specialMonitorQuery.getPageNo())) {
                specialMonitorQuery.setPageNo(1);
            }
            if (Objects.isNull(specialMonitorQuery.getPageSize())) {
                specialMonitorQuery.setPageSize(10);
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            String endTimeStr = specialMonitorQuery.getEndTime();
            String startTimeStr = specialMonitorQuery.getStartTime();
            LocalDateTime endLocal = LocalDateTime.parse(endTimeStr, dtf);
            LocalDateTime startLocal = LocalDateTime.parse(startTimeStr, dtf);
            specialMonitorQuery.setEndTime(endTimeStr);
            specialMonitorQuery.setStartTime(startTimeStr);

            Long endLong = endLocal.toInstant(ZoneOffset.of("+8")).toEpochMilli() / 1000;
            Long startLong = startLocal.toInstant(ZoneOffset.of("+8")).toEpochMilli() / 1000;
            /*
             * 原始数据采集粒度  1 秒，2 分钟，3 小时，0 天
             * (0，7天)，原始粒度；
             * (7天，∞天)，1小时粒度；
             */
            Integer level = 0;
            if (Objects.nonNull(specialMonitorQuery.getLevel())) {
                level = specialMonitorQuery.getLevel();
            } else {
                level = getLevelBytime(startLong, endLong, specialMonitorQuery.getType());
            }
            // 创建一个计时器
            StopWatch watch = new StopWatch(localeMessage.getMessage("specialMonitor.DLM"));
            watch.start(localeMessage.getMessage("specialMonitor.InquiryHotline"));
            PageList<SpecialData> list = specialDataService.listAndChinese(user, specialMonitorQuery, specialMonitorQuery.getPageNo(), specialMonitorQuery.getPageSize());

            watch.stop();
            List<Map<String, Object>> data = new LinkedList<>();
            watch.start(localeMessage.getMessage("specialMonitor.QueryIndicators"));

            // 专线警戒线阀值,只有专线流量才会显示
            Integer monitorRate = null;
            if (Objects.nonNull(specialMonitorQuery.getType()) && FIGURE_2 == specialMonitorQuery.getType()) {
                monitorRate = querySpecialMonitorRate();
            }

            for (SpecialData specialData : list) {
                Map<String, Object> info = Maps.newHashMap();
                String id = String.valueOf(specialData.getId());
                specialMonitorQuery.setSpecialIds(id);
                // 是否有链路信息
                SysLisk link = specialDataService.getLinkDataBySpecialId(id);
                if (Objects.isNull(link)) {
                    // 流量与利用率 不需要路径信息
                    if (specialMonitorQuery.getType() == FIGURE_2) {
                        link = new SysLisk();
                    }
                }

                SpecialMatchFlow specialMatchFlow = specialDataService.querySpecialMatchFlow(specialData.getId());
                if (Objects.nonNull(specialMatchFlow)) {
                    logger.info("专线线路监测 => 查询专线匹配流速信息SpecialMatchFlow ：{} ", specialMatchFlow);
                    specialData.setMatchingType(specialMatchFlow.getMatchingType());
                    specialMonitorQuery.setDevId(specialMatchFlow.getDevId());
                }

                if (link != null) {

                    // 带宽警戒线
                    BigDecimal upstreamWarningBandwidth = null;
                    // 最大带宽
                    BigDecimal upstreamBandwidth = null;
                    if (StringUtils.isNotBlank(specialData.getUpstreamBandwidth())) {
                        upstreamBandwidth = DataUnitUtils.convertBW(specialData.getUpstreamBandwidth());
                        if (Objects.nonNull(upstreamBandwidth) && Objects.nonNull(monitorRate)) {
                            upstreamWarningBandwidth =
                                    new BigDecimal(upstreamBandwidth.toPlainString())
                                            .multiply(
                                                    new BigDecimal(monitorRate)
                                                            .divide(new BigDecimal("100"), 2, RoundingMode.HALF_UP)
                                            ).setScale(2, RoundingMode.HALF_UP);
                        }
                    }

                    // link中的id和dest_ip进行clickHouse表的计算
                    Map<String, Object> param = Maps.newHashMap();
                    //  1-丢包时延,2-流量与利用率,3-免责可用率
                    if (specialMonitorQuery.getType() == FIGURE_1) {
                        param.put("tableName", DynamicTableContext.genTraceDataTableName(specialData.getId(), link.getId(), link.getDataSource()));
                    }
                    param.put("destIp", IpVerify.getShortIPv6(link.getDestIp()));
                    param.put("linkId", link.getId());
                    param.put("linkType", 1);
                    param.put("orgId", link.getOrgId());
                    param.put("startTime", specialMonitorQuery.getStartTime());
                    param.put("endTime", specialMonitorQuery.getEndTime());
                    param.put("level", level);

                    Map<String, Object> monitorData = Maps.newHashMap();
                    Map<String, Object> flowMonitorData = Maps.newHashMap();

                    List<Map<String, Object>> trend = specialDataService.getTrendMonitorDataBatch(specialData, link, specialMonitorQuery, param);

                    // 流量重新赋值
                    if (Objects.nonNull(specialMonitorQuery.getLevel())) {
                        if (!Objects.equals(level, specialMonitorQuery.getLevel())) {
                            param.put("level", level);
                            level = specialMonitorQuery.getLevel();
                        }
                    }

                    List<Map<String, Object>> timeTemplateClone = Lists.newLinkedList();

                    if (!CollectionUtils.isEmpty(trend)) {

                        Object dateTime = null;
                        Map<String, Map<String, Object>> dataCacheMap = new LinkedHashMap<>();
                        for (Map<String, Object> trendMap : trend) {
                            dateTime = trendMap.get("dateTime");
                            if (Objects.nonNull(dateTime)) {
                                dataCacheMap.putIfAbsent(dateTime.toString(), trendMap);
                            }
                        }
                        Integer type = specialMonitorQuery.getType();
                        if (type == FIGURE_1) {
                            extractedDelayLose(monitorData, trend);
                        } else if (type == FIGURE_2) {
                            extractedFlow(monitorData, trend);
                        } else {
                            extractedGood(monitorData, trend);
                        }

                        List<String> timeList = timeTemplate(specialMonitorQuery, level, specialMonitorQuery.getLevelDuration());
                        for (String time : timeList) {
                            Map<String, Object> objectMap = dataCacheMap.get(time);
                            if (Objects.isNull(objectMap)) {
                                objectMap = getNull(time, type);
                            }
                            if (Objects.nonNull(upstreamWarningBandwidth) && specialMonitorQuery.getType() == FIGURE_2) {
                                objectMap.put("bandwidthWarning", upstreamWarningBandwidth);
                            }
                            timeTemplateClone.add(objectMap);
                        }
                    }

                    info.put("trend", timeTemplateClone);
                    info.put("target", monitorData);
                    // 设置警戒线数据
                    if (specialMonitorQuery.getType() == FIGURE_2) {

                        BigDecimal maxBandwidth = new BigDecimal("-1");
                        Object maxBw = monitorData.remove("maxBandwidth");
                        if (Objects.nonNull(maxBw) && StringUtils.isNotBlank(maxBw.toString())) {
                            maxBandwidth = maxBandwidth.max(new BigDecimal(maxBw.toString()));
                        }

                        // 流量数据小于等于带宽时，纵坐标最大值为带宽
                        if (Objects.nonNull(upstreamWarningBandwidth)) {
                            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
                        }

                        // 流量数据小于等于带宽时，纵坐标最大值为带宽
                        if (Objects.nonNull(upstreamBandwidth) && maxBandwidth.compareTo(upstreamBandwidth) <= 0) {
                            maxBandwidth = upstreamBandwidth;
                        }
                        flowMonitorData.put("maxBandwidth", PercentUtils.getPercentCeiling(maxBandwidth));
                        info.put("flow", flowMonitorData);
                    }
                }

                info.put("specialData", specialData);
                info.put("level", level);
                data.add(info);
            }
            watch.stop();
            logger.info("专线检测计时");
            logger.info(watch.prettyPrint());
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, data, specialMonitorQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query SpecialMonitor List Error =>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    private HashMap<String, Object> getNull(String time, Integer type) {
        HashMap<String, Object> map = Maps.newHashMap();
        map.put("dateTime", time);
        if (FIGURE_1 == type) {
            map.put("delay", null);
            map.put("lose", null);
        } else if (FIGURE_2 == type) {
            map.put("flowIntoSpeed", null);
            map.put("flowOutSpeed", null);
            map.put("useFlowIntoSpeed", null);
            map.put("useFlowOutSpeed", null);
        } else if (FIGURE_3 == type) {
            map.put("useRate", null);
            map.put("useRateRelief", null);
            map.put("fineRate", null);
            map.put("fineRateRelief", null);
        }
        return map;
    }

    private void extractedGood(Map<String, Object> monitorData, List<Map<String, Object>> trend) {
        String fineRate = null, fineRateRelief = null, useRate = null, useRateRelief = null;
        Double fineRateMax = null, fineRateMin = null;
        Double fineRateReliefMax = null, fineRateReliefMin = null;
        Double useRateMax = null, useRateMin = null;
        Double useRateReliefMax = null, useRateReliefMin = null;
        int fineRateCount = 0, fineRateReliefCount = 0, useRateCount = 0, useRateReliefCount = 0;


        BigDecimal fineRateSum = new BigDecimal("0"), fineRateReliefSum = new BigDecimal("0"),
                useRateSum = new BigDecimal("0"), useRateReliefSum = new BigDecimal("0");

        for (Map<String, Object> map : trend) {
            if (Objects.nonNull(map.get("fineRate"))) {
                double goodRate = Double.parseDouble(String.valueOf(map.get("fineRate")));
                if (goodRate < 0) {
                    goodRate = 0;
                    map.put("fineRate", goodRate);
                } else if (goodRate > 100) {
                    goodRate = 100;
                    map.put("fineRate", goodRate);
                }
                fineRateMax = fineRateMax != null ? (fineRateMax > goodRate ? fineRateMax : goodRate) : goodRate;
                fineRateMin = fineRateMin != null ? (fineRateMin < goodRate ? fineRateMin : goodRate) : goodRate;
                fineRateSum = fineRateSum.add(new BigDecimal(String.valueOf(goodRate)));
                fineRateCount = fineRateCount + 1;
                fineRate = String.valueOf(goodRate);
            }
            if (Objects.nonNull(map.get("fineRateRelief"))) {
                double fineRateRelie = Double.parseDouble("NaN".equals(String.valueOf(
                        map.get("fineRateRelief"))) ? "0" : String.valueOf(map.get("fineRateRelief")));
                if (fineRateRelie < 0) {
                    fineRateRelie = 0;
                    map.put("fineRateRelief", fineRateRelie);
                } else if (fineRateRelie > 100) {
                    fineRateRelie = 100;
                    map.put("fineRateRelief", fineRateRelie);
                }
                fineRateReliefMax = fineRateReliefMax != null ? (fineRateReliefMax > fineRateRelie ? fineRateReliefMax : fineRateRelie) : fineRateRelie;
                fineRateReliefMin = fineRateReliefMin != null ? (fineRateReliefMin < fineRateRelie ? fineRateReliefMin : fineRateRelie) : fineRateRelie;
                fineRateReliefSum = fineRateReliefSum.add(new BigDecimal(String.valueOf(fineRateRelie)));
                fineRateReliefCount = fineRateReliefCount + 1;
                fineRateRelief = String.valueOf(fineRateRelie);
            }
            if (Objects.nonNull(map.get("useRate"))) {
                double use = Double.parseDouble(String.valueOf(map.get("useRate")));
                if (use < 0) {
                    use = 0;
                    map.put("useRate", use);
                } else if (use > 100) {
                    use = 100;
                    map.put("useRate", use);
                }
                useRateMax = useRateMax != null ? (useRateMax > use ? useRateMax : use) : use;
                useRateMin = useRateMin != null ? (useRateMin < use ? useRateMin : use) : use;
                useRateSum = useRateSum.add(new BigDecimal(String.valueOf(use)));
                useRateCount = useRateCount + 1;
                useRate = String.valueOf(use);
            }
            if (Objects.nonNull(map.get("useRateRelief"))) {
                double useRateRelie = Double.parseDouble(
                        "NaN".equals(String.valueOf(map.get("useRateRelief"))) ? "0" : String.valueOf(map.get("useRateRelief"))
                );
                if (useRateRelie < 0) {
                    useRateRelie = 0;
                    map.put("useRateRelief", useRateRelie);
                } else if (useRateRelie > 100) {
                    useRateRelie = 100;
                    map.put("useRateRelief", useRateRelie);
                }
                useRateReliefMax = useRateReliefMax != null ? (useRateReliefMax > useRateRelie ? useRateReliefMax : useRateRelie) : useRateRelie;
                useRateReliefMin = useRateReliefMin != null ? (useRateReliefMin < useRateRelie ? useRateReliefMin : useRateRelie) : useRateRelie;
                useRateReliefSum = useRateReliefSum.add(new BigDecimal(String.valueOf(useRateRelie)));
                ;
                useRateReliefCount = useRateReliefCount + 1;
                useRateRelief = String.valueOf(useRateRelie);
            }
        }
        monitorData.put("fineRateMax", toBigDecimalString(fineRateMax));
        monitorData.put("fineRateMin", toBigDecimalString(fineRateMin));
        monitorData.put("fineRate", fineRate);
        monitorData.put("fineRateReliefMax", toBigDecimalString(fineRateReliefMax));
        monitorData.put("fineRateReliefMin", toBigDecimalString(fineRateReliefMin));
        monitorData.put("fineRateRelief", fineRateRelief);

        monitorData.put("useRateMax", toBigDecimalString(useRateMax));
        monitorData.put("useRateMin", toBigDecimalString(useRateMin));
        monitorData.put("useRate", useRate);
        monitorData.put("useRateReliefMax", toBigDecimalString(useRateReliefMax));
        monitorData.put("useRateReliefMin", toBigDecimalString(useRateReliefMin));
        monitorData.put("useRateRelief", useRateRelief);

        if (fineRateCount > 0) {
            String fineRateAvgStr = fineRateSum.divide(new BigDecimal(fineRateCount), 2, RoundingMode.HALF_UP).toPlainString();
            if (NULL.equals(fineRateAvgStr)) {
                fineRateAvgStr = null;
            }
            monitorData.put("fineRateAvg", fineRateAvgStr);
        }
        if (fineRateReliefCount > 0) {
            String fineRateReliefAvgStr = fineRateReliefSum.divide(new BigDecimal(fineRateReliefCount), 2, RoundingMode.HALF_UP).toPlainString();
            if (NULL.equals(fineRateReliefAvgStr)) {
                fineRateReliefAvgStr = null;
            }
            monitorData.put("fineRateReliefAvg", fineRateReliefAvgStr);
        }

        if (useRateCount > 0) {
            String useRateAvgStr = useRateSum.divide(new BigDecimal(useRateCount), 2, RoundingMode.HALF_UP).toPlainString();
            if (NULL.equals(useRateAvgStr)) {
                useRateAvgStr = null;
            }
            monitorData.put("useRateAvg", useRateAvgStr);
        }
        if (useRateReliefCount > 0) {
            String useRateReliefAvgStr = useRateReliefSum.divide(new BigDecimal(useRateReliefCount), 2, RoundingMode.HALF_UP).toPlainString();
            if (NULL.equals(useRateReliefAvgStr)) {
                useRateReliefAvgStr = null;
            }
            monitorData.put("useRateReliefAvg", useRateReliefAvgStr);
        }
    }

    private void extractedFlow(Map<String, Object> monitorData, List<Map<String, Object>> trend) {
        String flowIntoSpeed = null, flowOutSpeed = null, useFlowIntoSpeed = null, useFlowOutSpeed = null;
        Double flowIntoSpeedMax = null, flowIntoSpeedMin = null;
        Double flowOutSpeedMax = null, flowOutSpeedMin = null;
        Double useFlowIntoSpeedMax = null, useFlowIntoSpeedMin = null;
        Double useFlowOutSpeedMax = null, useFlowOutSpeedMin = null;
        int intoSpeedCount = 0, outSpeedCount = 0, useFlowIntoSpeedCount = 0, useFlowOutSpeedCount = 0;

        BigDecimal intoSpeedSum = new BigDecimal("0"), outSpeedSum = new BigDecimal("0"),
                useFlowIntoSpeedSum = new BigDecimal("0"), useFlowOutSpeedSum = new BigDecimal("0");


        // 最大带宽
        BigDecimal maxBandwidth = new BigDecimal("-1");

        for (Map<String, Object> map : trend) {
            if (Objects.nonNull(map.get("flowIntoSpeed"))) {
                double intoSpeed = Double.parseDouble(String.valueOf(map.get("flowIntoSpeed")));
                if (intoSpeed != -1) {
                    flowIntoSpeedMax = flowIntoSpeedMax != null ? (flowIntoSpeedMax > intoSpeed ? flowIntoSpeedMax : intoSpeed) : intoSpeed;
                    flowIntoSpeedMin = flowIntoSpeedMin != null ? (flowIntoSpeedMin < intoSpeed ? flowIntoSpeedMin : intoSpeed) : intoSpeed;
                    BigDecimal decimal = new BigDecimal(String.valueOf(intoSpeed));
                    intoSpeedSum = intoSpeedSum.add(decimal);
                    maxBandwidth = maxBandwidth.max(decimal);
                    intoSpeedCount = intoSpeedCount + 1;
                    flowIntoSpeed = String.valueOf(map.get("flowIntoSpeed"));
                }
            }
            if (Objects.nonNull(map.get("flowOutSpeed"))) {
                double outSpeed = Double.parseDouble(String.valueOf(map.get("flowOutSpeed")));
                if (outSpeed != -1) {
                    flowOutSpeedMax = flowOutSpeedMax != null ? (flowOutSpeedMax > outSpeed ? flowOutSpeedMax : outSpeed) : outSpeed;
                    flowOutSpeedMin = flowOutSpeedMin != null ? (flowOutSpeedMin < outSpeed ? flowOutSpeedMin : outSpeed) : outSpeed;

                    BigDecimal decimal = new BigDecimal(String.valueOf(outSpeed));
                    outSpeedSum = outSpeedSum.add(decimal);
                    maxBandwidth = maxBandwidth.max(decimal);

                    outSpeedCount = outSpeedCount + 1;
                    flowOutSpeed = String.valueOf(map.get("flowOutSpeed"));
                }
            }
            if (Objects.nonNull(map.get("useFlowIntoSpeed"))) {
                double useIntoSpeed = Double.parseDouble(String.valueOf(map.get("useFlowIntoSpeed")));
                if (useIntoSpeed != -1) {
                    useFlowIntoSpeedMax = useFlowIntoSpeedMax != null ? (useFlowIntoSpeedMax > useIntoSpeed ? useFlowIntoSpeedMax : useIntoSpeed) : useIntoSpeed;
                    useFlowIntoSpeedMin = useFlowIntoSpeedMin != null ? (useFlowIntoSpeedMin < useIntoSpeed ? useFlowIntoSpeedMin : useIntoSpeed) : useIntoSpeed;
                    useFlowIntoSpeedSum = useFlowIntoSpeedSum.add(new BigDecimal(String.valueOf(useIntoSpeed)));
                    useFlowIntoSpeedCount = useFlowIntoSpeedCount + 1;
                    useFlowIntoSpeed = String.valueOf(map.get("useFlowIntoSpeed"));
                }
            }
            if (Objects.nonNull(map.get("useFlowOutSpeed"))) {
                double useOutSpeed = Double.parseDouble(String.valueOf(map.get("useFlowOutSpeed")));
                if (useOutSpeed != -1) {
                    useFlowOutSpeedMax = useFlowOutSpeedMax != null ? (useFlowOutSpeedMax > useOutSpeed ? useFlowOutSpeedMax : useOutSpeed) : useOutSpeed;
                    useFlowOutSpeedMin = useFlowOutSpeedMin != null ? (useFlowOutSpeedMin < useOutSpeed ? useFlowOutSpeedMin : useOutSpeed) : useOutSpeed;
                    useFlowOutSpeedSum = useFlowOutSpeedSum.add(new BigDecimal(String.valueOf(useOutSpeed)));
                    useFlowOutSpeedCount = useFlowOutSpeedCount + 1;
                    useFlowOutSpeed = String.valueOf(map.get("useFlowOutSpeed"));
                }
            }
        }
        monitorData.put("maxBandwidth", PercentUtils.getPercentCeiling(maxBandwidth));
        monitorData.put("flowIntoSpeedMax", toBigDecimalString(flowIntoSpeedMax));
        monitorData.put("flowIntoSpeedMin", toBigDecimalString(flowIntoSpeedMin));
        monitorData.put("flowIntoSpeed", flowIntoSpeed);
        monitorData.put("flowOutSpeedMax", toBigDecimalString(flowOutSpeedMax));
        monitorData.put("flowOutSpeedMin", toBigDecimalString(flowOutSpeedMin));
        monitorData.put("flowOutSpeed", flowOutSpeed);

        monitorData.put("useFlowIntoSpeedMax", toBigDecimalString(useFlowIntoSpeedMax));
        monitorData.put("useFlowIntoSpeedMin", toBigDecimalString(useFlowIntoSpeedMin));
        monitorData.put("useFlowIntoSpeed", useFlowIntoSpeed);
        monitorData.put("useFlowOutSpeedMax", toBigDecimalString(useFlowOutSpeedMax));
        monitorData.put("useFlowOutSpeedMin", toBigDecimalString(useFlowOutSpeedMin));
        monitorData.put("useFlowOutSpeed", useFlowOutSpeed);
        if (intoSpeedCount > 0) {
            String flowIntoSpeedAvg = intoSpeedSum.divide(new BigDecimal(intoSpeedCount), 2, RoundingMode.HALF_UP).toPlainString();
            monitorData.put("flowIntoSpeedAvg", flowIntoSpeedAvg);
        }
        if (outSpeedCount > 0) {
            String flowOutSpeedAvg = outSpeedSum.divide(new BigDecimal(outSpeedCount), 2, RoundingMode.HALF_UP).toPlainString();
            monitorData.put("flowOutSpeedAvg", flowOutSpeedAvg);
        }

        if (useFlowIntoSpeedCount > 0) {
            String useFlowIntoSpeedAvg = useFlowIntoSpeedSum.divide(new BigDecimal(useFlowIntoSpeedCount), 2, RoundingMode.HALF_UP).toPlainString();
            monitorData.put("useFlowIntoSpeedAvg", useFlowIntoSpeedAvg);
        }
        if (useFlowOutSpeedCount > 0) {
            String useFlowOutSpeedAvg = useFlowOutSpeedSum.divide(new BigDecimal(useFlowOutSpeedCount), 2, RoundingMode.HALF_UP).toPlainString();
            monitorData.put("useFlowOutSpeedAvg", useFlowOutSpeedAvg);
        }
    }

    private String toBigDecimalString(Double value) {
        if (Objects.isNull(value)) {
            return "";
        }
        if (NULL.equalsIgnoreCase(value.toString())) {
            return "";
        }
        BigDecimal decimal = BigDecimal.valueOf(value);
        return decimal.toPlainString();
    }

    private void extractedDelayLose(Map<String, Object> monitorData, List<Map<String, Object>> trend) {
        String delayCur = null;
        String loseCur = null;
        Double delayMax = null, delayMin = null, delaySum = 0.0;
        Double loseMax = null, loseMin = null, loseSum = 0.0;
        int delayCount = 0;
        int loseCount = 0;
        for (Map<String, Object> map : trend) {
            if (Objects.nonNull(map.get("delay"))) {
                double delay = Double.parseDouble(String.valueOf(map.get("delay")));
                if (delay != -1) {
                    delayMax = delayMax != null ? (delayMax > delay ? delayMax : delay) : delay;
                    delayMin = delayMin != null ? (delayMin < delay ? delayMin : delay) : delay;
                    delaySum += delay;
                    delayCount = delayCount + 1;

                }
            }
            if (Objects.nonNull(map.get("lose"))) {
                double lose = Double.parseDouble(String.valueOf(map.get("lose")));
                if (lose != -1) {
                    loseMax = loseMax != null ? (loseMax > lose ? loseMax : lose) : lose;
                    loseMin = loseMin != null ? (loseMin < lose ? loseMin : lose) : lose;
                    loseSum += lose;
                    loseCount = loseCount + 1;
                    delayCur = map.get("delay") == null ? "" : String.valueOf(map.get("delay"));
                    loseCur = String.valueOf(map.get("lose"));
                }
            }
        }
        monitorData.put("delayMax", delayMax == null ? null : new DecimalFormat("0.00").format(delayMax));
        monitorData.put("delayMin", delayMin == null ? null : new DecimalFormat("0.00").format(delayMin));
        monitorData.put("delay", StringUtils.isBlank(delayCur) ? delayCur : new DecimalFormat("0.00").format(Double.parseDouble(delayCur)));
        monitorData.put("loseMax", loseMax);
        monitorData.put("loseMin", loseMin);
        // 统一为0时的输出
        monitorData.put("lose", ("0.0").equals(loseCur) ? "0" : loseCur);
        if (delayCount > 0) {
            double delayAvg = delaySum / delayCount;
            monitorData.put("delayAvg", NumberUtils.keepPrecisionDouble(delayAvg, 2));
        }
        if (loseCount > 0) {
            double loseVag = loseSum / loseCount;
            monitorData.put("loseAvg", NumberUtils.keepPrecisionDouble(loseVag, 2));
        }
    }

    /**
     * 原始数据采集粒度  1 秒，2 分钟，3 小时
     * (0，7天)，原始粒度；
     * (7天，∞天)，1小时粒度；
     *
     * @param startTime 开始时间
     * @param endTime   结束时间
     * @param type
     * @Return java.lang.Integer
     * @date 2021/12/8
     */
    private Integer getLevelBytime(Long startTime, Long endTime, Integer type) {
        int rate = 2;
        if (startTime == null || endTime == null) {
            rate = 2;
        } else {
            // type 类型 1-丢包中断,2-流量与利用率,3-免责可用率
            Long time = endTime - startTime;

            // 粒度统计
            if (time <= FIGURE_180 * FIGURE_60) {
                //30分钟内取原始粒度
                rate = 1;
            } else if (time <= FIGURE_7 * (FIGURE_60 * FIGURE_60 * FIGURE_24)) {
                //七天取原始粒度
                rate = 1;
            } else if (time <= FIGURE_30 * (FIGURE_60 * FIGURE_60 * FIGURE_24)) {
                //30天取小时
                rate = 3;
            } else {
                rate = 3;
            }
        }
        if (type == FIGURE_3) {
            rate = 3;
        }
        return rate;
    }

    private List<String> timeTemplate(SpecialMonitorQuery specialMonitorQuery, Integer level, Integer levelDuration) {


        Integer type = specialMonitorQuery.getType();
        if (type == FIGURE_3) {
            level = 3;
            levelDuration = 1;
        }
        String startTime = specialMonitorQuery.getStartTime();
        String endTime = specialMonitorQuery.getEndTime();

        List<String> dataPoint = new LinkedList<>();
        // level : 1 秒，2 分钟，3 小时，0 天
        if (level == FIGURE_2) {
            // 1:秒，2：分，3：小时，4：天，5：周
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 2, levelDuration);
        } else if (level == FIGURE_3) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 3, levelDuration);
        } else if (level == FIGURE_0) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 4, levelDuration);
        } else if (level == FIGURE_1) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 1, levelDuration);
        }
        return dataPoint;
    }

    /**
     * 专线匹配中继信息接口
     *
     * @return
     */
    /*@PostMapping("/getSnmpFlowIp")


    public Result<?> getSnmpFlowIp(String ids) {
        try {

            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }

            List<Map<String, Object>> data = specialDataService.getSnmpFlowIp(ids.split(","));

            return new Result<>(MessageEnum.SUCCESS, data);
        } catch (Exception e) {
            logger.error("Query SpecialData List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }*/

}
