package com.wdkj.plugs.devicediscover.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.devicediscover.dao.DevPortDao;
import com.wdkj.plugs.devicediscover.dao.DeviceDetailDao;
import com.wdkj.plugs.devicediscover.dao.click.DeviceDetailClickDao;
import com.wdkj.plugs.devicediscover.service.IDeviceDetailService;
import com.wdkj.plugs.model.bo.FlowQuery;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.InterfaceDataTable;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import com.wdkj.plugs.model.vo.SnmpFlowVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.convertKbs.ConvertKbsUnitUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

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
 * @author penglei
 * @date 2023/03/24
 */
@Service
public class DeviceDetailServiceImpl implements IDeviceDetailService {
    private static Logger logger = LoggerFactory.getLogger(DeviceDetailServiceImpl.class);

    @Resource
    private DeviceDetailDao deviceDetailDao;
    @Autowired
    private DeviceDetailClickDao deviceDetailClickDao;

    @Autowired
    private DevPortDao devPortDao;

    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    private ICodeTableQueryService codeTableQueryService;


    private final List<String> sortFieldNameList = Lists.newArrayList(
            "ifIdx", "ifIp", "ifName", "runLable", "manageLable",
            "typeLable", "bandwidth", "arpCount", "macCount", "bandwidthValue");

    private final List<String> clickSortFieldNameList = Lists.newArrayList(
            "flowIntoSpeed", "flowOutSpeed", "intoUsage", "outUsage",
            "receiveLossPackage", "sendLossPackage", "receiveError", "sendError");


    @Override
    public List<DevPort> queryInterfaceByDeviceId(Integer deviceId, Integer queryManualAddition, List<Integer> orgIds) {

        return deviceDetailDao.queryDevicePorts(deviceId, queryManualAddition, orgIds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> updateFlowCongestionAlarm(Integer portId, Integer flowCongestionAlarm) {
        // 更新数据
        deviceDetailDao.updateFlowCongestionAlarm(portId, flowCongestionAlarm);
        LogContent data = new LogContent();
        if (null != flowCongestionAlarm) {
            data.setName(0 == flowCongestionAlarm ? localeMessage.getMessage("legalresourcepool.illegalAccessAlarmSwitchClose") : localeMessage.getMessage("legalresourcepool.illegalAccessAlarmSwitchOpen"));
        }
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Map<String, Object> getFlowCongestionAlarmByPortId(Integer portId) {
        Map<String, Object> map = deviceDetailDao.getFlowCongestionAlarmByPortId(portId);
        return map;
    }

    /***
     *  查询配置设备端口vlan类型
     */
    private List<Integer> queryDevicePortVlanTypeConfig() {
        String devicePortVlanTypeConfig = deviceDetailDao.findSysDataTableByKey("devicePortVlanTypeConfig");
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

    /**
     * 查询网络邻居数据
     *
     * @param param
     * @return
     */
    @Override
    public PageList<Map<String, Object>> networkNeighbor(Map<String, Object> param, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, Object>> page = deviceDetailDao.networkNeighbor(param, pageBounds);
        return page;
    }

    /**
     * 根据端口id查询Arp
     *
     * @param param
     * @return
     */
    @Override
    public PageList<Map<String, Object>> queryArp(Map<String, Object> param, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, Object>> page = deviceDetailDao.queryArp(param, pageBounds);
        return page;
    }

    /**
     * 根据端口id查询Mac
     *
     * @param param
     * @return
     */
    @Override
    public PageList<Map<String, Object>> queryMac(Map<String, Object> param, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, Object>> page = deviceDetailDao.queryMac(param, pageBounds);
        return page;
    }

    @Override
    public Map<String, List<InterfaceDataTable>> queryInterfaceInfoSelect() {
        List<InterfaceDataTable> lists = deviceDetailDao.queryInterfaceInfoSelect();
        if (CollectionUtils.isEmpty(lists)) {
            return Collections.EMPTY_MAP;
        }
        Map<String, List<InterfaceDataTable>> dataMap = lists.stream().collect(Collectors.groupingBy(InterfaceDataTable::getKey));
        dataMap.put("ifAdminStatus", dataMap.getOrDefault("ifAdminStatus", Lists.newArrayList()).stream().filter(interfaceDataTable -> {
            return StringUtils.equalsAny(interfaceDataTable.getLable(), "down", "up");
        }).collect(Collectors.toList()));

        dataMap.put("ifOperStatus", dataMap.getOrDefault("ifOperStatus", Lists.newArrayList()).stream().filter(interfaceDataTable -> {
            return StringUtils.equalsAny(interfaceDataTable.getLable(), "down", "up");
        }).collect(Collectors.toList()));

        return dataMap;
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveInterfaceRemarks(DevPort devPort) {
        devPortDao.updateRemarks(devPort);
    }

    /**
     * 根据设备id查询端口
     *
     * @param param
     * @param pageNo
     * @param pageSize
     * @return
     */
    @Override
    public PageList<SnmpDevPortVo> queryInterfaceInfo(Map<String, Object> param, Integer pageNo, Integer pageSize) {
        // map.put("fieldName",fieldName);
        // map.put("orderBy",orderBy);
        // 处理排序问题
        Integer pageNoTemp = pageNo;
        Integer pageSizeTemp = pageSize;
        boolean sortClickHouseState = false;
        String fieldName = Objects.nonNull(param.get("fieldName")) ? param.get("fieldName").toString() : "";
        String orderBy = Objects.nonNull(param.get("orderBy")) ? param.get("orderBy").toString() : "";
        if (StringUtils.isBlank(fieldName)) {
            param.put("fieldName", "\"ifIdx\"");
            param.put("orderBy", SORT_ASC);
        } else {
            // 高斯数据库排序
            if (sortFieldNameList.contains(fieldName)) {
                if ("bandwidthValue".equalsIgnoreCase(fieldName)) {
                    param.put("fieldName", "bandwidth");
                } else if ("arpCount".equalsIgnoreCase(fieldName) ||
                        "macCount".equalsIgnoreCase(fieldName)) {
                    param.put("fieldName", fieldName);
                } else {
                    param.put("fieldName", "\"" + fieldName + "\"");
                }
            } else if (clickSortFieldNameList.contains(fieldName)) {
                // clickhouse 排序
                // 查询所有的数据出来排序
                param.put("fieldName", null);
                pageSizeTemp = 10000;
                pageNoTemp = 1;
                sortClickHouseState = true;
            }
        }


        //查询端口信息，分页
        PageBounds pageBounds = new PageBounds(pageNoTemp, pageSizeTemp);
        PageList<SnmpDevPortVo> ports = deviceDetailDao.queryPorts(param, pageBounds);
        if (CollectionUtils.isEmpty(ports)) {
            return ports;
        }

        Object devId = param.get("devId");
        RateVo rate = null;
        if (Objects.nonNull(devId)) {
            // 流速信息时间间隔
            rate = deviceDetailDao.queryRate(Integer.valueOf(devId.toString()), 2);
        }
            //增加判断  bug  27435
        if(rate != null){
            // 3周期的时间
            Date endDateTime = new Date();
            Date startDateTime = new Date();
            try {
                Integer taskDialInterval = null;
                Integer rateUnit = rate.getRateUnit();
                Integer rateRate = rate.getRate();
                if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_MINUTE)) {
                    // 分钟
                    taskDialInterval = rateRate * TASK_INTERVAL;
                } else if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                    // 小时
                    taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
                }
                // 3 个周期
                taskDialInterval = taskDialInterval * 3;

                String addOfSubDateHMS = DateUtil.getAddOfSubDateHMS(DateUtil.formatTime(endDateTime, DateUtil.YYYYMMDDHHMMSS), 6, -taskDialInterval);
                startDateTime = DateUtil.formatTime(addOfSubDateHMS, DateUtil.YYYYMMDDHHMMSS);
            } catch (Exception e) {
                logger.error("转换时间失败，查询设备接口信息在三个周期内失败，devId:{} ,  error =>", devId, e);
            }

        //遍历集合，把id放到一个集合中
        Map<Integer, SnmpFlowVo> snmpFlowDataCacheMap = Maps.newLinkedHashMap();
        Integer devIdTemp = ports.get(0).getDevId();
        // 这里直接查询 clickhouse 的数据 ，在 三个周期内的数据
        List<Integer> interfaceIds = ports.stream().map(SnmpDevPortVo::getId).collect(Collectors.toList());
        int endTime = DateUtil.getTime(endDateTime);
        int startTime = DateUtil.getTime(startDateTime);
        List<SnmpFlowVo> list = new ArrayList<>();
        if(null != devIdTemp){
            String tableName = DynamicTableContext.genSnmpFlowTableName(devIdTemp);
            list = deviceDetailClickDao.queryInterfaceInfoBySnmpFlowTable(startTime, endTime, devIdTemp,tableName, interfaceIds);
        }
        /*List<SnmpFlowVo> list = deviceDetailClickDao.queryInterfaceInfo(startTime, endTime, devIdTemp, interfaceIds);*/
        if (!CollectionUtils.isEmpty(list)) {
            list.forEach(snmpFlowVo -> {
                snmpFlowDataCacheMap.put(snmpFlowVo.getInterfaceId(), snmpFlowVo);
            });
        }
        List<Integer> portVlanTypeConfig = queryDevicePortVlanTypeConfig();
        // 组装对象
        for (SnmpDevPortVo p : ports) {

                if (!portVlanTypeConfig.contains(p.getType())) {
                    if (Objects.nonNull(p.getBandwidth())) {
                        p.setBandwidthValue(ConvertKbsUnitUtil.kbsUnitCount(Double.valueOf(String.valueOf(p.getBandwidth()))));
                    }
                } else {
                    p.setBandwidthValue(null);
                    p.setBandwidth(null);
                }

                SnmpFlowVo flow = snmpFlowDataCacheMap.get(p.getId());
                if (Objects.nonNull(flow)) {

                    flow.setPartitionTime(DateUtil.secondToDateTime(Long.valueOf(flow.getCreateTs())));
                    //入流速
                    p.setFlowIntoSpeed(flow.getFlowIntoSpeed() == null ? null : flow.getFlowIntoSpeed());
                    //出流速
                    p.setFlowOutSpeed(flow.getFlowOutSpeed() == null ? null : flow.getFlowOutSpeed());
                    //接收丢包
                    p.setReceiveLossPackage(flow.getReceiveLossPackage() == null ? null : flow.getReceiveLossPackage());
                    //发送丢包
                    p.setSendLossPackage(flow.getSendLossPackage() == null ? null : flow.getSendLossPackage());
                    //接收错误
                    p.setReceiveError(flow.getReceiveError() == null ? null : flow.getReceiveError());
                    //发送错误
                    p.setSendError(flow.getSendError() == null ? null : flow.getSendError());
                    //入带宽利用率
                    p.setIntoUsage(flow.getIntoBandwithRate() == null ? null : flow.getIntoBandwithRate());
                    //出带宽利用率
                    p.setOutUsage(flow.getOutBandwithRate() == null ? null : flow.getOutBandwithRate());

                }
            }
        }
        // clickHouser 排序
        if (sortClickHouseState) {
            sortClickHouseData(ports, fieldName, orderBy);
            int totalCount = ports.size();
            List<List<SnmpDevPortVo>> partition = Lists.partition(ports, pageSize);
            if (CollectionUtils.isEmpty(partition)) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
            }
            if (pageNo > partition.size()) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
            }
            return new PageList(partition.get(pageNo - 1), new Paginator(pageNo, pageSize, totalCount));
        }
        return ports;
    }

    private void sortClickHouseData(PageList<SnmpDevPortVo> ports, String fieldName, String orderBy) {
        // "flowIntoSpeed", "flowOutSpeed", "intoUsage", "outUsage",
        // "receiveLossPackage", "sendLossPackage", "receiveError", "sendError"
        if ("flowIntoSpeed".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                Double deal = o1.getFlowIntoSpeed(), deal2 = o2.getFlowIntoSpeed();
                if (Objects.isNull(deal)) {
                    deal = -1D;
                }
                if (Objects.isNull(deal2)) {
                    deal2 = -1D;
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        } else if ("flowOutSpeed".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                Double deal = o1.getFlowOutSpeed(), deal2 = o2.getFlowOutSpeed();
                if (Objects.isNull(deal)) {
                    deal = -1D;
                }
                if (Objects.isNull(deal2)) {
                    deal2 = -1D;
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });

        } else if ("intoUsage".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                Double deal = o1.getIntoUsage(), deal2 = o2.getIntoUsage();
                if (Objects.isNull(deal)) {
                    deal = -1D;
                }
                if (Objects.isNull(deal2)) {
                    deal2 = -1D;
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        } else if ("outUsage".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                Double deal = o1.getOutUsage(), deal2 = o2.getOutUsage();
                if (Objects.isNull(deal)) {
                    deal = -1D;
                }
                if (Objects.isNull(deal2)) {
                    deal2 = -1D;
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        } else if ("receiveLossPackage".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                BigDecimal deal = o1.getReceiveLossPackage(), deal2 = o2.getReceiveLossPackage();
                if (Objects.isNull(deal)) {
                    deal = new BigDecimal("-1");
                }
                if (Objects.isNull(deal2)) {
                    deal2 = new BigDecimal("-1");
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        } else if ("sendLossPackage".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                BigDecimal deal = o1.getSendLossPackage(), deal2 = o2.getSendLossPackage();
                if (Objects.isNull(deal)) {
                    deal = new BigDecimal("-1");
                }
                if (Objects.isNull(deal2)) {
                    deal2 = new BigDecimal("-1");
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        } else if ("receiveError".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                BigDecimal deal = o1.getReceiveError(), deal2 = o2.getReceiveError();
                if (Objects.isNull(deal)) {
                    deal = new BigDecimal("-1");
                }
                if (Objects.isNull(deal2)) {
                    deal2 = new BigDecimal("-1");
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        } else if ("sendError".equalsIgnoreCase(fieldName)) {
            Collections.sort(ports, (o1, o2) -> {
                BigDecimal deal = o1.getSendError(), deal2 = o2.getSendError();
                if (Objects.isNull(deal)) {
                    deal = new BigDecimal("-1");
                }
                if (Objects.isNull(deal2)) {
                    deal2 = new BigDecimal("-1");
                }
                if ("asc".equalsIgnoreCase(orderBy)) {
                    return deal.compareTo(deal2);
                }
                return deal2.compareTo(deal);
            });
        }
    }

    /**
     * 查询snmpFlow数据，修改的接口
     *
     * @param flowQuery
     * @return
     */
    @Override
    public Map<String, Object> querySnmpFlow(FlowQuery flowQuery) {
        try {
            DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            Map<String, Object> params = new HashMap<>(12);
            params.put("devId", flowQuery.getDevId());
            params.put("portId", flowQuery.getPortId());
            params.put("startTime", flowQuery.getStartTime().format(df));
            params.put("endTime", flowQuery.getEndTime().format(df));
            //根据设备id查询端口
            List<SnmpDevPortVo> ports = deviceDetailDao.queryPorts(params);
            if (CollectionUtils.isEmpty(ports)) {
                return Collections.EMPTY_MAP;
            }

            SnmpDevPortVo devPortVo = ports.get(0);
            if(Objects.nonNull(devPortVo)){
                List<Integer> portVlanTypeConfig = queryDevicePortVlanTypeConfig();
                if (!portVlanTypeConfig.contains(devPortVo.getType())) {
                    Long bandwidthValue = devPortVo.getBandwidth();
                    if (Objects.nonNull(bandwidthValue)) {
                        flowQuery.setBandwidth(new BigDecimal(bandwidthValue));
                    }
                } else {
                    flowQuery.setBandwidth(null);
                }
            }

            //把查询出来的端口id放入list中
            List<Integer> portList = Lists.newArrayList(flowQuery.getPortId());
            /*
             * 原始数据采集粒度  1 秒，2 分钟，3 小时，0 天
             * (0，180分钟)，原始采集粒度；
             * (180分钟，7天)，1分钟粒度；
             * (7天，∞天)，1小时粒度；
             */
//        level : 1 秒，2 分钟，3 小时，0 天
            Integer level = 0;
            if (Objects.nonNull(flowQuery.getLevel())) {
                level = flowQuery.getLevel();
            } else {
                level = getLevelBytime(flowQuery);
            }
            Integer duration = 1;
            // 原始粒度 1 秒，2 分钟，3 小时
            if (level == FIGURE_1 || level == FIGURE_2) {
                // 获取粒度
                duration = handleLevelTypeAndDuration(flowQuery);
                level = flowQuery.getLevel();
            }
            // levelType： 1 秒，2 分钟，3 小时 ，0 天
            params.put("levelType", level);
            // levelDuration 间隔周期
            params.put("levelDuration", duration);
            //snmp_flow表分表查询
            List<SnmpFlowVo> list = new ArrayList<>();
            if(null != flowQuery.getDevId()){
                String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(flowQuery.getDevId());
                params.put("snmpFlowTableName",snmpFlowTableName);
                list = deviceDetailClickDao.getDataPoints(portList, params);
            }
            //根据查询出来的端口查询snmp_flow
            /*List<SnmpFlowVo> list = deviceDetailClickDao.getDataPoints(portList, params);*/
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_MAP;
            }
            return extractedFlowData(list, flowQuery, level, duration);
        } catch (Exception e) {
            logger.error("查询报错了，error=>", e);
        }
        return Collections.EMPTY_MAP;
    }


    private Map<String, Object> extractedFlowData(List<SnmpFlowVo> list, FlowQuery flowQuery, Integer level, Integer duration) {

        String dateTime = null;
        Map<String, SnmpFlowVo> dataCacheMap = new LinkedHashMap<>();
        for (SnmpFlowVo flowVo : list) {
            dateTime = flowVo.getCreateTsStr();
            if (Objects.nonNull(dateTime)) {
                dataCacheMap.putIfAbsent(dateTime, flowVo);
            }
        }
        List<String> timeList = new ArrayList<>();
        if (level.equals(2)) {
            // 分钟为粒度时，需要挪点进行匹配
            String startTime = list.get(0).getCreateTsStr();
            String endTime = list.get(list.size() - 1).getCreateTsStr();
            Integer intervalTime = duration;
            // 创建一个DateTimeFormatter对象，指定日期时间的格式
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            String startTime2 = flowQuery.getStartTime().format(formatter);
            String endTime2 = flowQuery.getEndTime().format(formatter);

            List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(startTime2, startTime, intervalTime.intValue());
            /*List<String> timeList2 = delayLossDataList.stream().map(dl->dl.getTime()).collect(Collectors.toList());*/
            List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, intervalTime);
            List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, endTime2, intervalTime);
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
            timeList = timeTemplate(flowQuery, level, duration);
        }
        List<Double> flowIntoSpeedCount = new ArrayList<>(timeList.size());
        List<Double> flowOutSpeedCount = new ArrayList<>(timeList.size());
        List<BigDecimal> receiveLossPackageCount = new ArrayList<>(timeList.size());
        List<BigDecimal> sendLossPackageCount = new ArrayList<>(timeList.size());
        List<BigDecimal> receiveErrorCount = new ArrayList<>(timeList.size());
        List<BigDecimal> sendErrorCount = new ArrayList<>(timeList.size());
        List<Double> intoUsageCount = new ArrayList<>(timeList.size());
        List<Double> outUsageCount = new ArrayList<>(timeList.size());

        //入流速
        List<String[]> flowIntoSpeeds = new LinkedList<>();
        //出流速
        List<String[]> flowOutSpeeds = new LinkedList<>();
        //接收丢包
        List<String[]> receiveLossPackages = new LinkedList<>();
        //发送丢包
        List<String[]> sendLossPackages = new LinkedList<>();
        //接收错误
        List<String[]> receiveErrors = new LinkedList<>();
        //发送错误
        List<String[]> sendErrors = new LinkedList<>();
        //入带宽利用率
        List<String[]> intoUsages = new LinkedList<>();
        //出带宽利用率
        List<String[]> outUsages = new LinkedList<>();
        // 警戒线数据
        List<String[]> bandwidthWarningList = new LinkedList<>();

        BigDecimal sumFlowIntoSpeed = new BigDecimal("0.0"),
                sumFlowOutSpeed = new BigDecimal("0.0"),
                sumReceiveLossPackage = new BigDecimal("0.0"),
                sumSendLossPackage = new BigDecimal("0.0"),
                sumReceiveError = new BigDecimal("0.0"),
                sumSendError = new BigDecimal("0.0"),
                sumIntoUsage = new BigDecimal("0.0"),
                sumOutUsage = new BigDecimal("0.0");

        // 最大带宽
        BigDecimal maxBandwidth = new BigDecimal("-1");

        // 组装数据
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        RateVo rateVo = flowQuery.getRateVo();

        // 带宽
        BigDecimal bandwidth = flowQuery.getBandwidth();
        // 带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        if (Objects.nonNull(bandwidth)) {
            Integer monitorRate = queryDeviceMonitorRate();
            if (Objects.nonNull(monitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(bandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(monitorRate)
                                                .divide(new BigDecimal(100), 2, RoundingMode.HALF_UP))
                                .setScale(2, RoundingMode.HALF_UP);
            }
        }

        if (rateVo == null) {
            // 防止为空
            rateVo = deviceDetailDao.queryRate(flowQuery.getDevId(), 2);
        }
        long valTime = DateUtil.getInterValTime(rateVo.getRate(), rateVo.getRateUnit()) * 1000;
        Long beforeTime = null;
        Long currentTime = null;
        Long beforeDelayTime = null;
        for (String date : timeList) {
            SnmpFlowVo flowVo = dataCacheMap.get(date);
            try {
                currentTime = sdf.parse(date).getTime();
            } catch (ParseException e) {
            }
            if (flowVo != null) {
                beforeDelayTime = currentTime;
                beforeTime = currentTime;
                Double flowIntoSpeed = flowVo.getFlowIntoSpeed();
                Double flowOutSpeed = flowVo.getFlowOutSpeed();
                BigDecimal receiveLossPackage = flowVo.getReceiveLossPackage();
                BigDecimal sendLossPackage = flowVo.getSendLossPackage();
                BigDecimal receiveError = flowVo.getReceiveError();
                BigDecimal sendError = flowVo.getSendError();
                Double intoBandwithRate = flowVo.getIntoBandwithRate();
                Double outBandwithRate = flowVo.getOutBandwithRate();

                if (flowIntoSpeed != null) {
                    flowIntoSpeedCount.add(flowIntoSpeed);
                    BigDecimal fint = new BigDecimal(flowIntoSpeed.toString());
                    maxBandwidth = maxBandwidth.max(fint);
                    sumFlowIntoSpeed = sumFlowIntoSpeed.add(fint);
                    flowIntoSpeeds.add(new String[]{date, flowIntoSpeed.toString()});
                } else {
                    flowIntoSpeeds.add(new String[]{date, ""});
                }
                if (flowOutSpeed != null) {
                    flowOutSpeedCount.add(flowOutSpeed);
                    BigDecimal fout = new BigDecimal(flowOutSpeed.toString());
                    maxBandwidth = maxBandwidth.max(fout);
                    sumFlowOutSpeed = sumFlowOutSpeed.add(fout);
                    flowOutSpeeds.add(new String[]{date, flowOutSpeed.toString()});
                } else {
                    flowOutSpeeds.add(new String[]{date, ""});
                }

                if (receiveLossPackage != null) {
                    receiveLossPackageCount.add(receiveLossPackage);
                    sumReceiveLossPackage = sumReceiveLossPackage.add(new BigDecimal(receiveLossPackage.toString()));
                    receiveLossPackages.add(new String[]{date, receiveLossPackage.toString()});
                } else {
                    receiveLossPackages.add(new String[]{date, ""});
                }

                if (sendLossPackage != null) {
                    sendLossPackageCount.add(sendLossPackage);
                    sumSendLossPackage = sumSendLossPackage.add(new BigDecimal(sendLossPackage.toString()));
                    sendLossPackages.add(new String[]{date, sendLossPackage.toString()});
                } else {
                    receiveLossPackages.add(new String[]{date, ""});
                }

                if (receiveError != null) {
                    receiveErrorCount.add(receiveError);
                    sumReceiveError = sumReceiveError.add(new BigDecimal(receiveError.toString()));
                    receiveErrors.add(new String[]{date, receiveError.toString()});
                } else {
                    receiveErrors.add(new String[]{date, ""});
                }

                if (sendError != null) {
                    sendErrorCount.add(sendError);
                    sumSendError = sumSendError.add(new BigDecimal(sendError.toString()));
                    sendErrors.add(new String[]{date, sendError.toString()});
                } else {
                    sendErrors.add(new String[]{date, ""});
                }
                if (intoBandwithRate != null) {
                    intoUsageCount.add(intoBandwithRate);
                    sumIntoUsage = sumIntoUsage.add(new BigDecimal(intoBandwithRate.toString()));
                    intoUsages.add(new String[]{date, intoBandwithRate.toString()});
                } else {
                    intoUsages.add(new String[]{date, ""});
                }

                if (outBandwithRate != null) {
                    outUsageCount.add(outBandwithRate);
                    sumOutUsage = sumOutUsage.add(new BigDecimal(outBandwithRate.toString()));
                    outUsages.add(new String[]{date, outBandwithRate.toString()});
                } else {
                    outUsages.add(new String[]{date, ""});
                }

                // 添加带框警戒线
                if (Objects.nonNull(upstreamWarningBandwidth)) {
                    bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidth.toPlainString()});
                }

            } else {
                if (Objects.nonNull(upstreamWarningBandwidth)) {
                    bandwidthWarningList.add(new String[]{date, upstreamWarningBandwidth.toPlainString()});
                }
                // 默认补点的数据
                if (beforeTime != null && ((beforeTime + valTime) <= currentTime)) {
                    beforeTime = currentTime;
                    flowIntoSpeeds.add(new String[]{date, ""});
                    flowOutSpeeds.add(new String[]{date, ""});
                    intoUsages.add(new String[]{date, ""});
                    outUsages.add(new String[]{date, ""});

                }
                if (beforeDelayTime != null && ((beforeDelayTime + valTime) <= currentTime)) {
                    receiveLossPackages.add(new String[]{date, ""});
                    sendLossPackages.add(new String[]{date, ""});
                    receiveErrors.add(new String[]{date, ""});
                    sendErrors.add(new String[]{date, ""});
                }
            }
        }

        Map<String, Object> result = new HashMap<>(12);


        Double maxFlowIntoSpeed = CollectionUtils.isEmpty(flowIntoSpeedCount) ? null : flowIntoSpeedCount.stream().mapToDouble(value -> value).max().getAsDouble();
        Double maxFlowOutSpeed = CollectionUtils.isEmpty(flowOutSpeedCount) ? null : flowOutSpeedCount.stream().mapToDouble(value -> value).max().getAsDouble();
        Double maxReceiveLossPackage = CollectionUtils.isEmpty(receiveLossPackageCount) ? null : receiveLossPackageCount.stream().mapToDouble(value -> value.doubleValue()).max().getAsDouble();
        Double maxSendLossPackage = CollectionUtils.isEmpty(sendLossPackageCount) ? null : sendLossPackageCount.stream().mapToDouble(value -> value.doubleValue()).max().getAsDouble();
        Double maxReceiveError = CollectionUtils.isEmpty(receiveErrorCount) ? null : receiveErrorCount.stream().mapToDouble(value -> value.doubleValue()).max().getAsDouble();
        Double maxSendError = CollectionUtils.isEmpty(sendErrorCount) ? null : sendErrorCount.stream().mapToDouble(value -> value.doubleValue()).max().getAsDouble();
        Double maxIntoUsage = CollectionUtils.isEmpty(intoUsageCount) ? null : intoUsageCount.stream().mapToDouble(value -> value).max().getAsDouble();
        Double maxOutUsage = CollectionUtils.isEmpty(outUsageCount) ? null : outUsageCount.stream().mapToDouble(value -> value).max().getAsDouble();


        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(bandwidth) && maxBandwidth.compareTo(bandwidth) <= 0) {
            maxBandwidth = bandwidth;
        }

        //入流速平均值
        BigDecimal avgFlowIntoSpeed = null;
        if (flowIntoSpeedCount.size() > 0) {
            avgFlowIntoSpeed = sumFlowIntoSpeed.divide(BigDecimal.valueOf(flowIntoSpeedCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgFlowIntoSpeed", avgFlowIntoSpeed == null ? null : NumberUtils.toScaledBigDecimal(avgFlowIntoSpeed, 2, RoundingMode.HALF_UP));
        //出流速平均值
        BigDecimal avgFlowOutSpeed = null;
        if (flowOutSpeedCount.size() > 0) {
            avgFlowOutSpeed = sumFlowOutSpeed.divide(BigDecimal.valueOf(flowOutSpeedCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgFlowOutSpeed", avgFlowOutSpeed == null ? null : NumberUtils.toScaledBigDecimal(avgFlowOutSpeed, 2, RoundingMode.HALF_UP));
        //接收丢包平均值
        BigDecimal avgReceiveLossPackage = null;
        if (receiveLossPackageCount.size() > 0) {
            avgReceiveLossPackage = sumReceiveLossPackage.divide(BigDecimal.valueOf(receiveLossPackageCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgReceiveLossPackage", avgReceiveLossPackage == null ? null : NumberUtils.toScaledBigDecimal(avgReceiveLossPackage, 2, RoundingMode.HALF_UP));
        //发送丢包平均值
        BigDecimal avgSendLossPackage = null;
        if (sendLossPackageCount.size() > 0) {
            avgSendLossPackage = sumSendLossPackage.divide(BigDecimal.valueOf(sendLossPackageCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgSendLossPackage", avgSendLossPackage == null ? null : NumberUtils.toScaledBigDecimal(avgSendLossPackage, 2, RoundingMode.HALF_UP));
        //接收错误平均值
        BigDecimal avgReceiveError = null;
        if (receiveErrorCount.size() > 0) {
            avgReceiveError = sumReceiveError.divide(BigDecimal.valueOf(receiveErrorCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgReceiveError", avgReceiveError == null ? null : NumberUtils.toScaledBigDecimal(avgReceiveError, 2, RoundingMode.HALF_UP));
        //发送错误平均值
        BigDecimal avgSendError = null;
        if (sendErrorCount.size() > 0) {
            avgSendError = sumSendError.divide(BigDecimal.valueOf(sendErrorCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgSendError", avgSendError == null ? null : NumberUtils.toScaledBigDecimal(avgSendError, 2, RoundingMode.HALF_UP));
        //入带宽利用率平均值
        BigDecimal avgIntoUsage = null;
        if (intoUsageCount.size() > 0) {
            avgIntoUsage = sumIntoUsage.divide(BigDecimal.valueOf(intoUsageCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgIntoUsage", avgIntoUsage == null ? null : NumberUtils.toScaledBigDecimal(avgIntoUsage, 2, RoundingMode.HALF_UP));
        //出带宽利用率平均值
        BigDecimal avgOutUsage = null;
        if (outUsageCount.size() > 0) {
            avgOutUsage = sumOutUsage.divide(BigDecimal.valueOf(outUsageCount.size()), RoundingMode.HALF_UP);
        }
        result.put("avgOutUsage", avgOutUsage == null ? null : NumberUtils.toScaledBigDecimal(avgOutUsage, 2, RoundingMode.HALF_UP));

        Double flowIntoSpeed = null;
        Double flowOutSpeed = null;
        BigDecimal receiveLossPackage = null;
        BigDecimal sendLossPackage = null;
        BigDecimal receiveError = null;
        BigDecimal sendError = null;
        Double intoBandwithRate = null;
        Double outBandwithRate = null;
        if (!CollectionUtils.isEmpty(flowIntoSpeedCount)) {
            flowIntoSpeed = flowIntoSpeedCount.get(flowIntoSpeedCount.size() - 1);
        }
        if (!CollectionUtils.isEmpty(flowOutSpeedCount)) {
            flowOutSpeed = flowOutSpeedCount.get(flowOutSpeedCount.size() - 1);
        }
        if (!CollectionUtils.isEmpty(receiveLossPackageCount)) {
            receiveLossPackage = receiveLossPackageCount.get(receiveLossPackageCount.size() - 1);
        }
        if (!CollectionUtils.isEmpty(sendLossPackageCount)) {
            sendLossPackage = sendLossPackageCount.get(sendLossPackageCount.size() - 1);
        }
        if (!CollectionUtils.isEmpty(receiveErrorCount)) {
            receiveError = receiveErrorCount.get(receiveErrorCount.size() - 1);
        }

        if (!CollectionUtils.isEmpty(sendErrorCount)) {
            sendError = sendErrorCount.get(sendErrorCount.size() - 1);
        }
        if (!CollectionUtils.isEmpty(intoUsageCount)) {
            intoBandwithRate = intoUsageCount.get(intoUsageCount.size() - 1);
        }

        if (!CollectionUtils.isEmpty(outUsageCount)) {
            outBandwithRate = outUsageCount.get(outUsageCount.size() - 1);
        }
        //入流速当前值
        result.put("curFlowIntoSpeed", flowIntoSpeed == null ? null : NumberUtils.keepPrecisionDouble(flowIntoSpeed, 2));
        //出流速当前值
        result.put("curFlowOutSpeed", flowOutSpeed == null ? null : NumberUtils.keepPrecisionDouble(flowOutSpeed, 2));
        //接收丢包当前值
        result.put("curReceiveLossPackage", receiveLossPackage == null ? null : NumberUtils.keepPrecisionDouble(receiveLossPackage, 2));
        //发送丢包当前值
        result.put("curSendLossPackage", sendLossPackage == null ? null : NumberUtils.keepPrecisionDouble(sendLossPackage, 2));
        //接收错误当前值
        result.put("curReceiveError", receiveError == null ? null : NumberUtils.keepPrecisionDouble(receiveError, 2));
        //发送错误当前值
        result.put("curSendError", sendError == null ? null : NumberUtils.keepPrecisionDouble(sendError, 2));
        //入带宽利用率当前值
        result.put("curIntoUsage", intoBandwithRate == null ? null : NumberUtils.keepPrecisionDouble(intoBandwithRate, 2));
        //出带宽利用率当前值
        result.put("curOutUsage", outBandwithRate == null ? null : NumberUtils.keepPrecisionDouble(outBandwithRate, 2));

        //最大值
        //入流速最大值
        result.put("maxFlowIntoSpeed", maxFlowIntoSpeed == null ? null : NumberUtils.keepPrecisionDouble(maxFlowIntoSpeed, 2));
        //出流速最大值
        result.put("maxFlowOutSpeed", maxFlowOutSpeed == null ? null : NumberUtils.keepPrecisionDouble(maxFlowOutSpeed, 2));
        //接收丢包最大值
        result.put("maxReceiveLossPackage", maxReceiveLossPackage == null ? null : NumberUtils.keepPrecisionDouble(maxReceiveLossPackage, 2));
        //发送丢包最大值
        result.put("maxSendLossPackage", maxSendLossPackage == null ? null : NumberUtils.keepPrecisionDouble(maxSendLossPackage, 2));
        //接收错误最大值
        result.put("maxReceiveError", maxReceiveError == null ? null : NumberUtils.keepPrecisionDouble(maxReceiveError, 2));
        //发送错误最大值
        result.put("maxSendError", maxSendError == null ? null : NumberUtils.keepPrecisionDouble(maxSendError, 2));
        //入带宽利用率最大值
        result.put("maxIntoUsage", maxIntoUsage == null || maxIntoUsage < 0 ? null : NumberUtils.keepPrecisionDouble(maxIntoUsage, 2));
        //出带宽利用率最大值
        result.put("maxOutUsage", maxOutUsage == null || maxOutUsage < 0 ? null : NumberUtils.keepPrecisionDouble(maxOutUsage, 2));
        // 最大带宽
        result.put("maxBandwidth", PercentUtils.getPercentCeiling(maxBandwidth));
        //趋势图数据
        //入流速趋势图数据
        result.put("flowIntoSpeeds", flowIntoSpeeds);
        //出流速趋势图数据
        result.put("flowOutSpeeds", flowOutSpeeds);
        //接收丢包趋势图数据
        result.put("receiveLossPackages", receiveLossPackages);
        //发送丢包趋势图数据
        result.put("sendLossPackages", sendLossPackages);
        //接收错误趋势图数据
        result.put("receiveErrors", receiveErrors);
        //发送错误趋势图数据
        result.put("sendErrors", sendErrors);
        //入带宽利用率趋势图数据
        result.put("intoUsages", intoUsages);
        //出带宽利用率趋势图数据
        result.put("outUsages", outUsages);
        // 警戒线数据
        result.put("bandwidthWarningList", bandwidthWarningList);
        result.put("level", level);
        return result;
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

    private List<String> timeTemplate(FlowQuery flowQuery, Integer level, Integer levelDuration) {


        DateTimeFormatter df = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        String startTime = flowQuery.getStartTime().format(df);
        String endTime = flowQuery.getEndTime().format(df);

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
     * 原始数据采集粒度  1 秒，2 分钟，3 小时
     * (0，180分钟)，原始采集粒度；
     * (180分钟，7天)，1分钟粒度；
     * (7天，∞天)，1小时粒度；
     *
     * @param flowQuery
     * @Return java.lang.Integer
     * @date 2021/12/8
     */
    private Integer getLevelBytime(FlowQuery flowQuery) {
        LocalDateTime endLocal = flowQuery.getEndTime();
        LocalDateTime startLocal = flowQuery.getStartTime();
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

    /**
     * 原始数据采集粒度  1 秒，2 分钟，3 小时
     * (0，180分钟)，原始采集粒度；
     * (180分钟，7天)，1分钟粒度；
     * (7天，∞天)，1小时粒度；
     *
     * @param flowQuery 开始时间
     * @Return java.lang.Integer
     * @date 2021/12/8
     */

    private Integer handleLevelTypeAndDuration(FlowQuery flowQuery) {

        // 默认为分钟
        flowQuery.setLevel(2);
        // 0 天,1 小时，2 分钟，3 秒
        Integer taskDialInterval = null;
        // 流速信息时间间隔
        // rateUnit : 2 分钟 ，3 小时 4 天 ， rate 具体的频率数据
        RateVo rate = deviceDetailDao.queryRate(flowQuery.getDevId(), 2);
        // 采集任务被删除了
        Objects.requireNonNull(rate, EnumTypeHandleUtils.getMessage("snmpTask.TCTHBD"));
        if (rate != null) {
            flowQuery.setRateVo(rate);
            Integer rateUnit = rate.getRateUnit();
            Integer rateRate = rate.getRate();
            if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_MINUTE)) {
                // 分钟
                taskDialInterval = rateRate * TASK_INTERVAL;
                // Level： 1分钟，2小时，3天,4秒
                // 0 天,1 小时，2 分钟，3 秒
                flowQuery.setLevel(2);
            } else if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                // 小时
                taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
                // Level： 1分钟，2小时，3天,4秒
                // // 0 天,1 小时，2 分钟，3 秒
                flowQuery.setLevel(1);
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
        return dialInterval;
    }

}
