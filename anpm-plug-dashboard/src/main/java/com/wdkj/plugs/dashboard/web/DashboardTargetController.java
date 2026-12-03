package com.wdkj.plugs.dashboard.web;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.dashboard.service.IDashboardService;
import com.wdkj.plugs.dashboard.service.IDashboardTargetService;
import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DashboardTargetIndicatorType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TaskRateType;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;


import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;


@RestController
@RequestMapping(value = "/dashboard/target")
public class DashboardTargetController extends MController {

    private static Logger logger = LoggerFactory.getLogger(DashboardTargetController.class);

    @Resource
    private IDashboardTargetService dashboardTargetService;
    @Resource
    private IDashboardService dashboardService;
    @Resource
    private ICodeTableQueryService codeTableQueryService;

    private static final DateTimeFormatter DF = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);

    @PostMapping("/getDatas")
    
    public Result<?> getDatas(String jsonStr, HttpServletRequest request) {
        if (StringUtils.isBlank(jsonStr)) {
            return new Result<>(MessageEnum.SUCCESS, Collections.EMPTY_LIST);
        }
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<DashboardTargetQuery> list = JsonUtils.jsonToList(jsonStr, DashboardTargetQuery.class);
        if (CollectionUtils.isEmpty(list)) {
            return new Result<>(MessageEnum.SUCCESS, Collections.EMPTY_LIST);
        }
        List<Integer> orgIds = Lists.newArrayList();
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            }
        }
        Integer portMonitorRate = null;
        Integer specialMonitorRate = null;
        List<Integer> vlanTypeConfig = new ArrayList<>();
        // 是否显示警戒线判断。
        boolean warningLine = showWarningLine(list);
        if (warningLine) {
            portMonitorRate = queryPortMonitorRate();
            specialMonitorRate = querySpecialMonitorRate();
            vlanTypeConfig = dashboardTargetService.queryDevicePortVlanTypeConfig();
        }
        try {
            // 缓存， 防止多次查询告警表
            Map<String, Integer> faultTypeDataCache = Maps.newHashMap();
            long time = System.currentTimeMillis() / 1000;
            List<Map<String, Object>> datas = Lists.newLinkedList();
            BigDecimal maxBandwidth = new BigDecimal("-1");
            List<BigDecimal> bandwidthWarningList = Lists.newLinkedList();
            boolean existsBandwidthWarning = false;
            for (DashboardTargetQuery query : list) {
                query.setOrgIds(orgIds);
                // 设置是否显示警戒线的数据
                query.setShowWarningLine(warningLine);
                query.setPortMonitorRate(portMonitorRate);
                query.setSpecialMonitorRate(specialMonitorRate);
                query.setExistsBandwidthWarning(existsBandwidthWarning);
                query.setVlanTypeConfig(vlanTypeConfig);

                if (StringUtils.isNotBlank(query.getCurrentStartTime()) && StringUtils.isNotBlank(query.getCurrentEndTime())) {
                    LocalDateTime startTime = LocalDateTime.parse(query.getCurrentStartTime(), DF);
                    LocalDateTime endTime = LocalDateTime.parse(query.getCurrentEndTime(), DF);
                    query.setStartTime(startTime.toEpochSecond(ZoneOffset.of("+8")));
                    query.setEndTime(endTime.toEpochSecond(ZoneOffset.of("+8")));
                } else {
                    query.setStartTime(time - 3600 * 4);
                    query.setEndTime(time);
                    LocalDateTime endTimeLocal = LocalDateTime.ofEpochSecond(time, 0, ZoneOffset.ofHours(8));
                    LocalDateTime startTimeLocal = endTimeLocal.minusHours(4);
                    query.setCurrentStartTime(startTimeLocal.format(DF));
                    query.setCurrentEndTime(endTimeLocal.format(DF));
                }
                Map<String, Object> data = mergeData(query);
                if (Objects.nonNull(query.getMaxBandwidth())) {
                    maxBandwidth = maxBandwidth.max(query.getMaxBandwidth());
                }

                if (!CollectionUtils.isEmpty(query.getBandwidthWarningList())) {
                    existsBandwidthWarning = true;
                    bandwidthWarningList = query.getBandwidthWarningList();
                }

                String key = query.getObjectType() + "_" + query.getObjectId();
                Integer faultType = faultTypeDataCache.getOrDefault(key, null);
                if (Objects.isNull(faultType)) {
                    faultType = dashboardService.getAlarmType(query);
                    if (Objects.isNull(faultType)) {
                        faultTypeDataCache.put(key, -1);
                    } else {
                        faultTypeDataCache.put(key, faultType);
                    }
                } else {
                    faultType = faultType == -1 ? null : faultType;
                }
                query.setSql(null);
                query.setFaultType(faultType);
                data.put("info", query);
                datas.add(data);
            }
            Map<String, Object> resultMap = Maps.newHashMap();
            resultMap.put("data", datas);
            resultMap.put("maxBandwidth", PercentUtils.getPercentCeiling(maxBandwidth));
            resultMap.put("bandwidthWarningList", bandwidthWarningList);
            return new Result<>(MessageEnum.SUCCESS, resultMap);
        } catch (Exception e) {
            logger.error("Query dashboard view List Error=>", e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    /***
     *  是否显示 警戒线
     */
    private boolean showWarningLine(List<DashboardTargetQuery> list) {
        if (CollectionUtils.isEmpty(list)) {
            return false;
        }

        int size = list.size();
        // 是否全部选择了流量的指标信息（入流速、出流速、入利用率、出利用率）
        List<DashboardTargetQuery> queryList = list.stream().filter(query -> DashboardTargetIndicatorType.isFlow(query.getIndicatorType())).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(queryList) || queryList.size() != size) {
            return false;
        }

        // 判断是否都选择的是 统一种类型
        Map<Integer, List<DashboardTargetQuery>> groupData = queryList.stream().collect(Collectors.groupingBy(DashboardTargetQuery::getObjectType));
        if (CollectionUtils.isEmpty(groupData)) {
            return false;
        }
        if (groupData.size() == BaseConstant.FIGURE_1) {
            // 1、同种类型，有些只有一个选择的流量(入流速、出流速)
            queryList = queryList.stream().filter(query -> DashboardTargetIndicatorType.isFlow2(query.getIndicatorType())).collect(Collectors.toList());
            if (CollectionUtils.isEmpty(queryList)) {
                return false;
            }
            if (queryList.size() == BaseConstant.FIGURE_1) {
                return true;
            }

            // 2、同种类型。不同任务也不显示
            long count = queryList.stream().map(query -> {
                String taskId = String.valueOf(Objects.isNull(query.getObjectId()) ? -1 : query.getObjectId());
                if (BaseConstant.FIGURE_4 == query.getObjectType()) {
                    taskId += "_";
                    taskId += query.getPortId();
                }
                return taskId;
            }).collect(Collectors.toSet()).size();


            if (count > BaseConstant.FIGURE_1) {
                return false;
            }
            return true;
        }
        return false;
    }

    private Integer queryPortMonitorRate() {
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


    @PostMapping("/getData")
    @Deprecated
    
    public Result<?> getData(DashboardTargetQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = Lists.newArrayList();
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {

                }
            }
            query.setOrgIds(orgIds);
            long time = System.currentTimeMillis() / 1000;
            query.setStartTime(time - 3600 * 4);
            query.setEndTime(time);
            Map<String, Object> data = mergeData(query);
            query.setSql(null);
            return new Result<>(MessageEnum.SUCCESS, data);

        } catch (Exception e) {
            logger.error("Query dashboard view List Error=>", e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }


    private Map<String, Object> mergeData(DashboardTargetQuery query) {
        // 拨测任务（拨测需要  频率间隔）
        dashboardTargetService.dialInterval(query);

        Map<String, Object> data = Maps.newLinkedHashMap();
        Map<String, Object> target = Maps.newLinkedHashMap();

        // 查询数据
        List<Map<String, Object>> trendList = dashboardTargetService.getData(query, query.getOrgIds());

        if (!CollectionUtils.isEmpty(trendList)) {
            //
            Map<String, Object> dataCacheMap = Maps.newLinkedHashMap();
            Double max = -1D, min = 99999999D, sum = 0.0;
            int dataCount = 0;
            Object value = null, key = null;
            for (Map<String, Object> map : trendList) {

                value = map.get("val");
                key = map.get("dateTime");
                if (Objects.nonNull(key)) {
                    dataCacheMap.put(key.toString(), value);
                }
                if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                    double val = Double.parseDouble(value.toString());
                    if (val < 0) {
                        continue;
                    }
                    max = Math.max(max, val);
                    min = Math.min(min, val);
                    sum += val;
                    dataCount += 1;
                }
            }

            target.put("valMax", max != -1 ? max.toString() : "--");
            target.put("valMin", min != 99999999D ? min.toString() : "--");
            target.put("valAvg", dataCount > 0 ? NumberUtils.keepPrecisionDouble(sum / dataCount, 2) : null);

            int size = trendList.size();
            Object newVal = null;
            if (size > 1) {
                // 获取最后 一个没有值 ， 就获取倒数第二个数据。
                Map<String, Object> newDataMap = trendList.get(size - 1);
                newVal = newDataMap.getOrDefault("val", null);
                if (newVal == null) {
                    newDataMap = trendList.get(size - 2);
                    newVal = newDataMap.getOrDefault("val", null);
                }
            }
            target.put("val", newVal);


            // 查询数据
            List<String> timeTemplate = getDataTimeTemplate(query);
            List<Map<String, Object>> timeData = Lists.newLinkedList();
            for (String time : timeTemplate) {
                Map<String, Object> map = Maps.newHashMap();
                map.put("dateTime", time);
                map.put("val", dataCacheMap.getOrDefault(time, ""));
                timeData.add(map);
            }

            // 这里只争对流量指标
            if (DashboardTargetIndicatorType.isFlow(query.getIndicatorType())) {

                BigDecimal maxBandwidth = new BigDecimal(-1);
                // 最大值
                if (Objects.nonNull(max) && max != -1D) {
                    BigDecimal maxDecimal = new BigDecimal(max).setScale(2, RoundingMode.HALF_UP);
                    maxBandwidth = maxBandwidth.max(maxDecimal);
                }

                if (query.isShowWarningLine()) {


                    if (!query.isExistsBandwidthWarning()) {
                        // 带宽警戒线阀值
                        BigDecimal upstreamWarningBandwidth = dashboardTargetService.queryWarningBandwidth(query);
                        if (Objects.nonNull(upstreamWarningBandwidth)) {

                            BigDecimal maxUpstreamWarningBandW = query.getUpstreamWarningBandwidth();
                            if (Objects.nonNull(maxUpstreamWarningBandW)) {
                                query.setUpstreamWarningBandwidth(maxUpstreamWarningBandW.max(upstreamWarningBandwidth));
                            } else {
                                query.setUpstreamWarningBandwidth(upstreamWarningBandwidth);
                            }

                            List<BigDecimal> bandwidthWarningList = Lists.newLinkedList();
                            timeTemplate.forEach(s -> {
                                // 带宽警戒线
                                bandwidthWarningList.add(upstreamWarningBandwidth);
                            });
                            query.setBandwidthWarningList(bandwidthWarningList);

                            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
                        }
                    }

                    // 流量数据小于等于带宽时，纵坐标最大值为带宽
                    if (Objects.nonNull(query.getBandwidth()) && maxBandwidth.compareTo(query.getBandwidth()) <= 0) {
                        maxBandwidth = query.getBandwidth();
                    }
                }
                query.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));
            }
            data.put("trend", timeData);
        } else {
            data.put("trend", Collections.EMPTY_LIST);
        }
        data.put("target", target);
        return data;
    }

    private List<String> getDataTimeTemplate(DashboardTargetQuery query) {

        Integer rateUnit = 0, rate = query.getLevelDuration();
        Integer level = query.getLevel();
        // 1:秒，2：分，3：小时，4：天，5：周
        if (TaskRateType.MINUTE.getCode().equals(level)) {
            rateUnit = 2;
        } else if (TaskRateType.HOUR.getCode().equals(level)) {
            rateUnit = 3;
        } else if (TaskRateType.DAY.getCode().equals(level)) {
            rateUnit = 4;
        } else if (TaskRateType.SECOND.getCode().equals(level)) {
            rateUnit = 1;
        }
        List<String> dateTimeList = DateUtil.getDateTimeList(query.getCurrentStartTime(), query.getCurrentEndTime(), rateUnit, rate);
        return dateTimeList;
    }
}
