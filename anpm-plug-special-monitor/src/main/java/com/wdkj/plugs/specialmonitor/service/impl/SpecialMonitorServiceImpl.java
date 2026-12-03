package com.wdkj.plugs.specialmonitor.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.bo.SpecialMonitorQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.specialmonitor.dao.click.ISpecialMonitorDao;
import com.wdkj.plugs.specialmonitor.dao.mysql.ISpecialDataMapper;
import com.wdkj.plugs.specialmonitor.service.ISpecialMonitorService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigInteger;
import java.text.DecimalFormat;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
public class SpecialMonitorServiceImpl implements ISpecialMonitorService {

    @Resource
    private ISpecialDataMapper specialDataMapper;
    @Resource
    private ISpecialMonitorDao specialMonitorDao;

    private static Logger logger = LoggerFactory.getLogger(SpecialMonitorServiceImpl.class);

    @Override
    public PageList<SpecialData> list(User user, SpecialDataQuery specialDataQuery, Integer pageNo,
                                      Integer pageSize) {


        if (!CollectionUtils.isEmpty(specialDataQuery.getGroupIds())) {
            List<Integer> specialIds = specialDataMapper.selectSpecialIdByGroupIds(specialDataQuery.getGroupIds());
            if (CollectionUtils.isEmpty(specialIds)) {
                specialDataQuery.setSpecialIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            } else {
                specialDataQuery.setSpecialIds(specialIds);
            }
        }

        List<Integer> orgIds = null;
        Integer userId = null;
        PageList<SpecialData> pageList = null;
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                userId = user.getId();
            }
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        pageList = specialDataMapper.queryByPage(orgIds, userId, specialDataQuery, pageBounds);
        if (!CollectionUtils.isEmpty(pageList)) {

            List<SpecialTaskGroupPo> groupList = specialDataMapper.selectGroupAll();
            if (CollectionUtils.isEmpty(groupList)) {
                groupList = new ArrayList<>();
            }

            for (SpecialData specialData : pageList) {
                specialData.copyAttribute();
                List<SpecialTaskGroupPo> groupInfosMap = groupList.stream().filter(it -> it.getTaskId().equals(specialData.getId())).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(groupInfosMap)) {
                    List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                    String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                    specialData.setGroupIds(groupIds);
                    specialData.setGroupNames(groupName);
                }
            }
        }
        return pageList;
    }

    @Override
    public PageList<SpecialData> listAndChinese(User user, SpecialMonitorQuery specialMonitorQuery, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);

        PageList<SpecialData> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = specialDataMapper.queryByPageAndChinese(null, null, specialMonitorQuery, pageBounds);

        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = specialDataMapper.queryByPageAndChinese(user.getOrg().getChildrenIds(), null, specialMonitorQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = specialDataMapper.queryByPageAndChinese(user.getOrg().getChildrenIds(), null, specialMonitorQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = specialDataMapper.queryByPageAndChinese(null, user.getId(), specialMonitorQuery, pageBounds);
            }
        }
        if (!CollectionUtils.isEmpty(pageList)) {

            Set<String> citys = Sets.newHashSet();
            pageList.stream().forEach(specialData -> {
                if(StringUtils.isNotBlank(specialData.getCityA())) {
                    citys.add(specialData.getCityA());
                }
                if(StringUtils.isNotBlank(specialData.getCityZ())) {
                    citys.add(specialData.getCityZ());
                }
                if(StringUtils.isNotBlank(specialData.getAreaA())) {
                    citys.add(specialData.getAreaA());
                }
                if(StringUtils.isNotBlank(specialData.getAreaZ())) {
                    citys.add(specialData.getAreaZ());
                }
            });

            Map<String, String> cityDataMap = Maps.newHashMap();
            if (!CollectionUtils.isEmpty(citys)) {
                List<CityPo> cityList = specialDataMapper.queryCityAll(Lists.newArrayList(citys));
                for (CityPo cityPo : cityList) {
                    cityDataMap.put(cityPo.getCityid(), cityPo.getCity());
                }
            }

            for (SpecialData data : pageList) {
                // 替换值
                data.copyAttribute();
                String aCity = data.getCityA();
                String zCity = data.getCityZ();
                String areaA = data.getAreaA();
                String areaZ = data.getAreaZ();
                data.setCityA(cityDataMap.getOrDefault(aCity, ""));
                data.setCityZ(cityDataMap.getOrDefault(zCity, ""));
                data.setAreaA(cityDataMap.getOrDefault(areaA, ""));
                data.setAreaZ(cityDataMap.getOrDefault(areaZ, ""));
            }

        }
        return pageList;
    }

    @Override
    public SysLisk getLinkDataBySpecialId(String id) {
        return specialDataMapper.getLinkDataBySpecialId(id);
    }

    public static String formatDouble(double d) {
        DecimalFormat df = new DecimalFormat("#.00");
        return df.format(d);
    }

    //target Data
    @Override
    public Map<String, Object> getLinkMonitorData(SpecialData specialData, SysLisk link, SpecialMonitorQuery specialMonitorQuery, Map<String, Object> param, List<Map<String, Object>> trend) {
        if (specialMonitorQuery.getType() == FIGURE_1) {
            return specialMonitorDao.getDelayOrLoseViewData(param);
        } else if (specialMonitorQuery.getType() == FIGURE_2) {
            Double flowOutSpeedAvg = trend.stream().mapToDouble(item -> Double.valueOf(String.valueOf(item.get("flowOutSpeed")))).average().getAsDouble();
            Double flowIntoSpeedAvg = trend.stream().mapToDouble(item -> Double.valueOf(String.valueOf(item.get("flowIntoSpeed")))).average().getAsDouble();
            Double flowIntoSpeedMax = trend.stream().mapToDouble(item -> Double.valueOf(String.valueOf(item.get("flowIntoSpeed")))).max().getAsDouble();
            Double flowIntoSpeedMin = trend.stream().mapToDouble(item -> Double.valueOf(String.valueOf(item.get("flowIntoSpeed")))).min().getAsDouble();
            Double flowOutSpeedMax = trend.stream().mapToDouble(item -> Double.valueOf(String.valueOf(item.get("flowOutSpeed")))).max().getAsDouble();
            Double flowOutSpeedMin = trend.stream().mapToDouble(item -> Double.valueOf(String.valueOf(item.get("flowOutSpeed")))).min().getAsDouble();

//            List<Map<String, Object>> devFlowSpeed = specialMonitorDao.devFlowSpeed(specialMonitorQuery);
            Map<String, Object> flowSpeed = new HashMap<>(12);
            flowSpeed.put("flowOutSpeedAvg", formatDouble(flowOutSpeedAvg));
            flowSpeed.put("flowIntoSpeedAvg", formatDouble(flowIntoSpeedAvg));
            flowSpeed.put("flowIntoSpeedMax", formatDouble(flowIntoSpeedMax));
            flowSpeed.put("flowIntoSpeedMin", formatDouble(flowIntoSpeedMin));
            flowSpeed.put("flowOutSpeedMax", formatDouble(flowOutSpeedMax));
            flowSpeed.put("flowOutSpeedMin", formatDouble(flowOutSpeedMin));
//            Map<String, Map<String, Object>> devFlowSpeedMap = this.devFlowSpeed2Map(devFlowSpeed);
//            Map<String, Object> flowSpeed = this.setFlowSpeed(specialData, devFlowSpeedMap, link);
            //                String upstreamBandwidth = specialData.getUpstreamBandwidth();
//                String downstreamBandwidth = specialData.getDownstreamBandwidth();
            BigInteger upstreamBandwidth = convertBW(specialData.getUpstreamBandwidth());
            BigInteger downstreamBandwidth = convertBW(specialData.getDownstreamBandwidth());
            if (upstreamBandwidth.longValue() != -1) {
                if (flowSpeed.get(FLOW_OUT_SPEED_AVG) != null) {
                    flowSpeed.put("useFlowOutSpeedAvg", String.format("%.2f", (Double.valueOf((String) flowSpeed.get("flowOutSpeedAvg"))) * 100 / upstreamBandwidth.doubleValue()));

                }
                if (flowSpeed.get(FLOW_OUT_SPEED_MAX) != null) {
                    flowSpeed.put("useFlowOutSpeedMax", String.format("%.2f", (Double.valueOf((String) flowSpeed.get("flowOutSpeedMax"))) * 100 / upstreamBandwidth.doubleValue()));

                }
                if (flowSpeed.get(FLOW_OUT_SPEED_MIN) != null) {
                    flowSpeed.put("useFlowOutSpeedMin", String.format("%.2f", (Double.valueOf((String) flowSpeed.get("flowOutSpeedMin"))) * 100 / upstreamBandwidth.doubleValue()));

                }
            }
            if (downstreamBandwidth.longValue() != -1) {

                if (flowSpeed.get(FLOW_INTO_SPEED_AVG) != null) {
                    flowSpeed.put("useFlowIntoSpeedAvg", String.format("%.2f", (Double.valueOf((String) flowSpeed.get("flowIntoSpeedAvg"))) * 100 / downstreamBandwidth.longValue()));
                }
                if (flowSpeed.get(FLOW_INTO_SPEED_MAX) != null) {
                    flowSpeed.put("useFlowIntoSpeedMax", String.format("%.2f", (Double.valueOf((String) flowSpeed.get("flowIntoSpeedMax"))) * 100 / downstreamBandwidth.longValue()));
                }
                if (flowSpeed.get(FLOW_INTO_SPEED_MIN) != null) {
                    flowSpeed.put("useFlowIntoSpeedMin", String.format("%.2f", (Double.valueOf((String) flowSpeed.get("flowIntoSpeedMin"))) * 100 / downstreamBandwidth.longValue()));
                }
            }

            return flowSpeed;
        } else if (specialMonitorQuery.getType() == FIGURE_3) {
            return specialMonitorDao.getUseOrFineTarget(specialMonitorQuery);
        }
        return null;
    }


    private BigInteger convertBW(String bandwidth) {
        //将K、M、G、T转为bps
        if (org.apache.commons.lang3.StringUtils.isNotBlank(bandwidth)) {
            List<String> asList = Arrays.asList("k", "m", "g", "t");
            for (int i = 0; i < asList.size(); i++) {
                if (org.apache.commons.lang3.StringUtils.containsIgnoreCase(bandwidth, asList.get(i))) {
                    String b = org.apache.commons.lang3.StringUtils.removeEndIgnoreCase(bandwidth, asList.get(i));
                    if (org.apache.commons.lang3.StringUtils.isNumeric(b)) {
                        BigInteger bigInteger = new BigInteger(b);
                        return bigInteger.multiply(new BigInteger("1024").pow(i + 1));
                    }
                }
            }
            if (org.apache.commons.lang3.StringUtils.isNumeric(bandwidth)) {
                return new BigInteger(bandwidth);
            }
        }
        return new BigInteger("-1");
    }


    @Override
    public List<Map<String, Object>> getTrendData(SpecialMonitorQuery specialMonitorQuery) {
        if (specialMonitorQuery.getType() == FIGURE_1) {
            return specialMonitorDao.getDelayOrLose(specialMonitorQuery);
        } else if (specialMonitorQuery.getType() == FIGURE_2) {
            return specialMonitorDao.getIntoOrOut(specialMonitorQuery);
        } else if (specialMonitorQuery.getType() == FIGURE_3) {
            return specialMonitorDao.getUseOrFine(specialMonitorQuery);
        }
        return null;
    }

    @Override
    public SpecialMatchFlow querySpecialMatchFlow(Integer id) {
        return specialDataMapper.querySpecialMatchFlow(id);
    }

    /**
     * 处理分析对象颗粒度类型和时长
     */
    private Integer handleLevelTypeAndDuration(SpecialData specialData, SpecialMonitorQuery query, int level) {

        Integer taskDialInterval = null;
        Integer queryDataType = query.getType();
        // 匹配的中继信息
        // rateType ： 1 时延 ， 2 流速
        // 目前采集流速就只有分钟的粒度，所有直接算
        if (Objects.isNull(queryDataType)) {
            queryDataType = 1;
        }
        // 查询原始粒度
        if (Objects.nonNull(specialData)) {
            // 专线要分开来查询
            if (Objects.nonNull(specialData.getSnmpRepeatId())) {
                // queryDataType : 1-丢包时延,2-流量与利用率,3-免责可用率
                taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), query);

            } else if (Objects.nonNull(specialData.getDialConfigId())) {
                // 拨测
                if (query.getType() == FIGURE_1) {
                    taskDialInterval = specialDataMapper.getDialConfigMaxDialIntervalByIds(Lists.newArrayList(specialData.getDialConfigId()));
                } else if (query.getType() == FIGURE_2) {
                    taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), query);
                }
            } else {
                // 1-丢包中断,2-流量与利用率,3-免责可用率
                if (query.getType() == FIGURE_2) {
                    // 查询流速信息
                    taskDialInterval = getSpecialTaskDialInterval(FIGURE_2, null, query);
                }
            }
        }
        int dialInterval = 0;
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / 60;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= FIGURE_0) {
                // 原始粒度
                // 如果更具时间判断出来的 粒度 是 分钟，但是数据的采集粒度是 秒的情况
                if (level == 2) {
                    // 分钟粒度
                    taskDialInterval = 1;
                }
                dialInterval = taskDialInterval;
                query.setLevel(1);
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < FIGURE_60) {
                    dialInterval = dialInterval;
                    query.setLevel(2);
                } else {
                    //其他颗粒度一个小时
                    dialInterval = 1;
                    query.setLevel(3);
                }
            }
        } else {
            dialInterval = 1;
        }
        return dialInterval;
    }


    private Integer getSpecialTaskDialInterval(Integer queryDataType, Integer querySnmpRepeatId, SpecialMonitorQuery query) {

        Integer queryDeviceId = query.getDevId();
        Integer taskDialInterval = null;
        SpecialRepeatDialInterval repeatDialInterval = null;
        if (Objects.equals(queryDataType, SNMP_DELAY)) {
            //2025.12.29 判断是否有rping，获取rping的拨测频率
            Integer repeatDialIntervalTemp = specialDataMapper.getRepeatDialIntervalToRping(Lists.newArrayList(querySnmpRepeatId));
            if (null != repeatDialIntervalTemp){
                // 默认为分钟
                query.setLevel(2);
                return repeatDialIntervalTemp;
            }else{
                // 时延
                repeatDialInterval = specialDataMapper.getRepeatDialInterval(Lists.newArrayList(querySnmpRepeatId), queryDataType);
            }
        } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
            // 流量
            repeatDialInterval = specialDataMapper.getFlowDialIntervalByDevId(Lists.newArrayList(queryDeviceId), queryDataType);
        }
        // 采集任务被删除了
        Objects.requireNonNull(repeatDialInterval, EnumTypeHandleUtils.getMessage("snmpTask.TCTHBD"));
        if (Objects.nonNull(repeatDialInterval)) {
            taskDialInterval = repeatDialInterval.getDialInterval();
            if (null != taskDialInterval) {
                if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), SNMP_TASK_RATE_UNIT_MINUTE)) {
                    // 分钟
                    taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL;
                    query.setLevel(2);
                } else if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), SNMP_TASK_RATE_UNIT_HOUR)) {
                    query.setLevel(3);
                    // 小时
                    taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL * TASK_INTERVAL;
                }
            }
        }
        return taskDialInterval;
    }

    @Override
    public List<Map<String, Object>> getTrendMonitorDataBatch(SpecialData specialData, SysLisk link, SpecialMonitorQuery specialMonitorQuery, Map<String, Object> param) {

        try {
            int level = (int) param.get("level");
            Integer duration = 1;
            // 原始粒度 1 秒，2 分钟，3 小时
            if (level == FIGURE_1 || level == FIGURE_2) {
                if (specialMonitorQuery.getType() == FIGURE_3) {
                    // 3-免责可用率 默认为 1小时
                    duration = 1;
                } else {
                    // 时延和流速
                    duration = handleLevelTypeAndDuration(specialData, specialMonitorQuery, level);
                    Integer monitorQueryLevel = specialMonitorQuery.getLevel();
                    if (monitorQueryLevel != null) {
                        level = monitorQueryLevel;
                        param.put("level", level);
                    }
                }
            }
            param.put("levelDuration", duration);
            specialMonitorQuery.setLevelDuration(duration);

            specialMonitorQuery.setLevel(level);
            specialMonitorQuery.setLinkIds(link.getId() + "");
            specialMonitorQuery.setSpecialIds(specialData.getId()+"");

            if (specialMonitorQuery.getType() == FIGURE_1) {
                List<Map<String, Object>> list = specialMonitorDao.getDelayOrLoseDataBatch(param);
                return list;
            } else if (specialMonitorQuery.getType() == FIGURE_2) {
                param.put("specialId", specialData.getId());
                return specialMonitorDao.getIntoOrOutData(param);

            } else if (specialMonitorQuery.getType() == FIGURE_3) {
                // 可用率
                SpecialMonitorGoodUsableQueryServiceImpl goodUsableQueryService =
                        new SpecialMonitorGoodUsableQueryServiceImpl(specialMonitorDao,specialDataMapper);

                goodUsableQueryService.execGoodUsableQuery(specialMonitorQuery);
               return goodUsableQueryService.getGoodUsableDataMap();

//                List<Map<String, Object>> list = specialMonitorDao.getUseOrFine(specialMonitorQuery);
//                return list;
            }
        } catch (Exception e) {
            logger.info("专线查询报错 error - >", e);
        }
        return Collections.EMPTY_LIST;
    }

    @Override
    public SysDialConfig getDailConfigById(Integer dialConfigId) {
        return specialDataMapper.getDailConfigById(dialConfigId);
    }

    /*@Override
    public List<Map<String, Object>> getSnmpFlowIp(String[] ids) {
        List<Map<String, Object>> data = new ArrayList<>();
        List<SpecialData> specialDataList = specialDataMapper.getSpecialDataById(ids);
        List<Map<String, Object>> snmpFlowIpList = specialMonitorDao.getSnmpFlowIpList();
        Map<String, Map<String, Object>> snmpFlowIpMap = this.devFlowSpeed2Map(snmpFlowIpList);
        specialDataList.forEach(specialData -> {
            Map<String, Object> map = this.setFlowSpeed(specialData, snmpFlowIpMap);
            map = map == null ? new HashMap<>(12) : map;
            map.put("id", specialData.getId());
            data.add(map);
        });
        return data;
    }*/

    @Override
    public Map<String, Object> getTarget(SpecialMonitorQuery specialMonitorQuery) {
        if (specialMonitorQuery.getType() == FIGURE_1) {
            return specialMonitorDao.getDelayOrLoseTarget(specialMonitorQuery);
        } else if (specialMonitorQuery.getType() == FIGURE_2) {
            return specialMonitorDao.getIntoOrOutTarget(specialMonitorQuery);
        } else if (specialMonitorQuery.getType() == FIGURE_3) {
            return specialMonitorDao.getUseOrFineTarget(specialMonitorQuery);
        }
        return null;
    }


    private Map<String, Map<String, Object>> devFlowSpeed2Map(List<Map<String, Object>> devFlowSpeed) {
        Map<String, Map<String, Object>> map = new HashMap<>(12);

        devFlowSpeed.forEach(obj -> {
            String devIp = String.valueOf(obj.get("devIp"));
            String interfaceIp = String.valueOf(obj.get("interfaceIp"));
            this.setMap(devIp, obj, map);
            this.setMap(interfaceIp, obj, map);
            this.setMap(devIp.concat(",").concat(interfaceIp), obj, map);
        });
        return map;
    }

    private void setMap(String key, Map<String, Object> value, Map<String, Map<String, Object>> map) {
        Map<String, Object> data = map.get(key);
        if (data == null) {
            map.put(key, value);
        } else {
            data.put(FLAG, "2");
        }
    }


    private Map<String, Object> setFlowSpeed(SpecialData specialData, Map<String, Map<String, Object>> map) {

        String devIp = specialData.getDevIp();
        String specialAIp = specialData.getSpecialAIp();
        String specialZIp = specialData.getSpecialZIp();

        Map<String, Object> obj = null;
        if (specialData != null && StringUtils.isNotEmpty(specialData.getDevIp())) {
            if (StringUtils.isNotEmpty(specialAIp)) {
                obj = map.get(devIp.concat(",").concat(specialAIp));
            }
            if (obj == null) {
                if (StringUtils.isNotEmpty(specialZIp)) {
                    obj = map.get(devIp.concat(",").concat(specialZIp));
                }
            }
            return obj;
        } else {
            if (StringUtils.isNotEmpty(specialAIp)) {
                obj = map.get(specialAIp);
            }
            if (obj == null) {
                if (StringUtils.isNotEmpty(specialZIp)) {
                    obj = map.get(specialZIp);
                    if (obj != null) {
                        return obj;
                    }
                }
            } else {
                return obj;
            }

            if (StringUtils.isNotEmpty(specialData.getDevAIp()) && StringUtils.isNotEmpty(specialData.getDevZIp())) {
                obj = map.get(specialData.getDevZIp().concat(",").concat(specialData.getSpecialZIp()));

                if (obj == null) {
                    obj = map.get(specialData.getDevAIp().concat(",").concat(specialData.getSpecialAIp()));
                    return obj;
                } else {
                    return obj;
                }
            } else if (StringUtils.isNotEmpty(specialData.getDevAIp()) && !StringUtils.isNotEmpty(specialData.getDevZIp())) {
                obj = map.get(specialData.getSpecialAIp());
                if (obj != null && map.get(FLAG) == null) {
                    return obj;
                } else if (obj != null && map.get(FLAG) != null) {
                    obj = map.get(specialData.getDevAIp().concat(",").concat(specialData.getSpecialAIp()));
                    return obj;
                }
            } else if (!StringUtils.isNotEmpty(specialData.getDevAIp()) && StringUtils.isNotEmpty(specialData.getDevZIp())) {
                obj = map.get(specialData.getDevZIp().concat(",").concat(specialData.getSpecialZIp()));
                if (obj == null) {
                    obj = map.get(specialData.getSpecialAIp());
                    if (obj != null && map.get(FLAG) != null) {
                        return obj;
                    }
                } else {
                    return obj;
                }
            } else {
                obj = map.get(specialData.getSpecialAIp());
                if (obj != null && map.get(FLAG) == null) {
                    return obj;
                } else if (obj != null && map.get(FLAG) != null) {
                    obj = map.get(specialData.getSpecialZIp());
                    if (obj != null && map.get(FLAG) == null) {
                        return obj;
                    }
                }
            }
        }

        return null;
    }
}
