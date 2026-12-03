package com.wdkj.plugs.flowAnalysis.service.impl;


import com.google.common.collect.Lists;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.service.ISysDataTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.flowAnalysis.dao.click.ApplicationMappingExpandedClickDao;
import com.wdkj.plugs.flowAnalysis.dao.click.FlowAnalysisClickDao;
import com.wdkj.plugs.flowAnalysis.dao.mysql.FlowAnalysisDao;
import com.wdkj.plugs.flowAnalysis.service.IFlowAnalysisService;
import com.wdkj.plugs.model.bo.FlowAnalysisFlowQuery;
import com.wdkj.plugs.model.bo.FlowAnalysisQuery;
import com.wdkj.plugs.model.po.SflowDevTrendMap;
import com.wdkj.plugs.model.po.SnmpDevPortBandwidth;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.ASC;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_62;


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class FlowAnalysisServiceImpl implements IFlowAnalysisService {

    private static Logger logger = LoggerFactory.getLogger(FlowAnalysisServiceImpl.class);

    @Autowired
    private FlowAnalysisDao flowAnalysisDao;

    @Autowired
    private FlowAnalysisClickDao flowAnalysisClickDao;


    @Autowired
    private ApplicationMappingExpandedClickDao applicationMappingExpandedClickDao;

    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    private ICodeTableQueryService codeTableQueryService;
    @Resource
    private ISysDataTableQueryService sysDataTableQueryService;

    @Override
    public Map<String, Object> getPageList(FlowAnalysisQuery flowAnalysisQuery) {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", flowAnalysisQuery.getPageSize());
        listPages.put("pages", flowAnalysisQuery.getPageNo());
        listPages.put("current", flowAnalysisQuery.getPageNo());
        listPages.put("records", new ArrayList<>());

        String[] groupIds = null;
        if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(flowAnalysisQuery.getGroupIds())) {
            groupIds = flowAnalysisQuery.getGroupIds().split(",");
        }
        List<FlowAnalysisVo> pageList = flowAnalysisDao.getPageList(flowAnalysisQuery, groupIds);
        if (CollectionUtils.isEmpty(pageList)) {
            return listPages;
        }
        // 获取设备 ID 列表
        List<Integer> devIds = pageList.stream().map(FlowAnalysisVo::getDeviceId).filter(Objects::nonNull).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(devIds)) {
            return listPages;
        }
        //查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (null == sysDataTable) {
            return listPages;
        }
        // 构建 sflowDevTableNameMap
        Map<String, SflowDevTrendMap> sflowDevTableNameMap = handleTableNameMap(devIds);
        if (CollectionUtils.isEmpty(sflowDevTableNameMap)) {
            return listPages;
        }
        flowAnalysisQuery.setSflowDevTableNameMap(sflowDevTableNameMap);
        //查询sflow流量采集最近三个周期上报数据中最新周期内所有接口数和采集到flow数之和
        Integer gatherPeriod = Integer.parseInt(sysDataTable.getValue()) / 60;//采集周期
        if (null != gatherPeriod) {
            Date now = new Date();
            String endTime = DateUtil.getTimeStr(now);
            String startTime = DateUtil.currDataAddReduceHMSNum(now, 2, -gatherPeriod * 3);
            Long startTimeLong = DateUtil.dateToStampTwo(startTime);
            Long endTimeLong = DateUtil.dateToStampTwo(endTime);
            flowAnalysisQuery.setStartTime(startTimeLong);
            flowAnalysisQuery.setEndTime(endTimeLong);
        }
        // 并行查询 flow 数和接口数和设备管理接口
        /*CompletableFuture<Map<Integer, Integer>> flowNumsFuture = CompletableFuture.supplyAsync(() -> {
            List<FlowAnalysisDevInfo> flowNums = flowAnalysisClickDao.findFlowNumsGroupByDevId(flowAnalysisQuery);
            return CollectionUtils.isEmpty(flowNums) ? Collections.emptyMap() : flowNums.stream().collect(Collectors.toMap(FlowAnalysisDevInfo::getDeviceId, FlowAnalysisDevInfo::getTotalFlowNum));
        });

        CompletableFuture<Map<Integer, Integer>> interfaceNumsFuture = CompletableFuture.supplyAsync(() -> {
            List<FlowAnalysisDevInfo> interfaceNums = flowAnalysisClickDao.findInterfaceNumsGroupByDevId(flowAnalysisQuery);
            return CollectionUtils.isEmpty(interfaceNums) ? Collections.emptyMap() : interfaceNums.stream().collect(Collectors.toMap(FlowAnalysisDevInfo::getDeviceId, FlowAnalysisDevInfo::getInterfaceCount));
        });*/

        // 等待查询结果
        /*Map<Integer, Integer> devInfoFlowNumsMap;

        Map<Integer, Integer> devInfoInterfaceNumsMap;
        try {
            devInfoFlowNumsMap = flowNumsFuture.get();
            devInfoInterfaceNumsMap = interfaceNumsFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException("Error while fetching flow and interface data", e);
        }*/
        Map<Integer, Integer> devInfoFlowNumsMap = getFlowNumsMap(flowAnalysisQuery);
        Map<Integer, Integer> devInfoInterfaceNumsMap = getInterfaceNumsMap(flowAnalysisQuery);
        //处理设备的接口数量
        // 设置 FlowNum 和 PortNum
        pageList.forEach(flow -> {
            Integer deviceId = flow.getDeviceId();
            flow.setFlowNum(devInfoFlowNumsMap.getOrDefault(deviceId, 0));
            flow.setPortNum(devInfoInterfaceNumsMap.getOrDefault(deviceId, 0));
        });
        List<FlowAnalysisVo> resPagesList = sortVnodeQualityInfo(flowAnalysisQuery.getFieldName(), flowAnalysisQuery.getOrderBy(), pageList);
        // 获取列表数据总数量
        listPages.put("total", resPagesList.size());
        // 列表数据分页
        List<FlowAnalysisVo> finalResList = resPagesList.size() == 0 ? Collections.emptyList() : resPagesList.stream().skip((flowAnalysisQuery.getPageNo() - 1) * flowAnalysisQuery.getPageSize()).limit(flowAnalysisQuery.getPageSize()).collect(Collectors.toList());
        finalResList.forEach(flow -> {
            String deviceName = "";
            if (StringUtils.isBlank(flow.getSysname()) && StringUtils.isBlank(flow.getDeviceName())) {
                deviceName = "--";
            } else if (StringUtils.isNotBlank(flow.getSysname()) && StringUtils.isBlank(flow.getDeviceName())) {
                deviceName = flow.getSysname() + "(--)";
            } else if (StringUtils.isBlank(flow.getSysname()) && StringUtils.isNotBlank(flow.getDeviceName())) {
                deviceName = "--(" + flow.getDeviceName() + ")";
            } else {
                deviceName = flow.getSysname() + "(" + flow.getDeviceName() + ")";
            }
            flow.setDeviceName(deviceName);
        });
        listPages.put("records", finalResList);
        return listPages;
    }



    private Map<Integer, Integer> getFlowNumsMap(FlowAnalysisQuery flowAnalysisQuery) {
        // 获取所有表名和设备ID映射
        Map<String, SflowDevTrendMap> allTableMap = flowAnalysisQuery.getSflowDevTableNameMap();
        if(CollectionUtils.isEmpty(allTableMap)) {
            return Collections.emptyMap();
        }

        // 分5批处理
        int batchSize = (int) Math.ceil(allTableMap.size() / 4.0);
        List<Map<String, SflowDevTrendMap>> batchMaps = new ArrayList<>();
        Map<String, SflowDevTrendMap> currentBatch = new HashMap<>();
        int count = 0;

        // 分批
        for(Map.Entry<String, SflowDevTrendMap> entry : allTableMap.entrySet()) {
            currentBatch.put(entry.getKey(), entry.getValue());
            count++;

            if(count % batchSize == 0 || count == allTableMap.size()) {
                batchMaps.add(new HashMap<>(currentBatch));
                currentBatch.clear();
            }
        }

        // 合并结果Map
        Map<Integer, Integer> resultMap = new HashMap<>();

        // 多线程查询
        ExecutorService executor = TreadPoolUtil.getInstance().getExecutor();
        try {
            List<CompletableFuture<List<FlowAnalysisDevInfo>>> futures = batchMaps.stream()
                    .map(batchMap -> CompletableFuture.supplyAsync(() -> {
                        FlowAnalysisQuery batchQuery = new FlowAnalysisQuery();
                        BeanUtils.copyProperties(flowAnalysisQuery, batchQuery);
                        batchQuery.setSflowDevTableNameMap(batchMap);
                        return flowAnalysisClickDao.findFlowNumsGroupByDevId(batchQuery);
                    }, executor))
                    .collect(Collectors.toList());

            // 等待所有查询完成并合并结果
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            for(CompletableFuture<List<FlowAnalysisDevInfo>> future : futures) {
                List<FlowAnalysisDevInfo> batchResult = future.get();
                if(!CollectionUtils.isEmpty(batchResult)) {
                    batchResult.forEach(info ->
                            resultMap.merge(info.getDeviceId(),
                                    info.getTotalFlowNum(),
                                    Integer::sum));
                }
            }
        } catch(Exception e) {
            logger.error("批量查询流量数据失败", e);
        } finally {
            executor.shutdown();
        }

        return resultMap;
    }

    private Map<Integer, Integer> getInterfaceNumsMap(FlowAnalysisQuery flowAnalysisQuery) {
        // 获取所有表名和设备ID映射
        Map<String, SflowDevTrendMap> allTableMap = flowAnalysisQuery.getSflowDevTableNameMap();
        if(CollectionUtils.isEmpty(allTableMap)) {
            return Collections.emptyMap();
        }

        // 分5批处理
        int batchSize = (int) Math.ceil(allTableMap.size() / 4.0);
        List<Map<String, SflowDevTrendMap>> batchMaps = new ArrayList<>();
        Map<String, SflowDevTrendMap> currentBatch = new HashMap<>();
        int count = 0;

        // 分批
        for(Map.Entry<String, SflowDevTrendMap> entry : allTableMap.entrySet()) {
            currentBatch.put(entry.getKey(), entry.getValue());
            count++;

            if(count % batchSize == 0 || count == allTableMap.size()) {
                batchMaps.add(new HashMap<>(currentBatch));
                currentBatch.clear();
            }
        }

        // 合并结果Map
        Map<Integer, Integer> resultMap = new HashMap<>();

        // 多线程查询
        ExecutorService executor = TreadPoolUtil.getInstance().getExecutor();
        try {
            List<CompletableFuture<List<FlowAnalysisDevInfo>>> futures = batchMaps.stream()
                    .map(batchMap -> CompletableFuture.supplyAsync(() -> {
                        FlowAnalysisQuery batchQuery = new FlowAnalysisQuery();
                        BeanUtils.copyProperties(flowAnalysisQuery, batchQuery);
                        batchQuery.setSflowDevTableNameMap(batchMap);
                        return flowAnalysisClickDao.findInterfaceNumsGroupByDevId(batchQuery);
                    }, executor))
                    .collect(Collectors.toList());

            // 等待所有查询完成并合并结果
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();

            for(CompletableFuture<List<FlowAnalysisDevInfo>> future : futures) {
                List<FlowAnalysisDevInfo> batchResult = future.get();
                if(!CollectionUtils.isEmpty(batchResult)) {
                    batchResult.forEach(info ->
                            resultMap.merge(info.getDeviceId(),
                                    info.getInterfaceCount(),
                                    Integer::sum));
                }
            }
        } catch(Exception e) {
            logger.error("批量查询接口数据失败", e);
        } finally {
            executor.shutdown();
        }

        return resultMap;
    }

    /**
     * 处理设备的接口数量
     *
     * @param devInfoInterfaceNums
     * @param snmpDevPortNameMap
     * @return
     */
    private Map<Integer, Integer> handleDeviceInterfaceNumsMap(List<FlowAnalysisDevInfo> devInfoInterfaceNums, Map<Integer, String> snmpDevPortNameMap) {
        Map<Integer, Integer> devInfoInterfaceNumsMap = new HashMap<>();
        if (CollectionUtils.isEmpty(devInfoInterfaceNums)) {
            return devInfoInterfaceNumsMap;
        }
        for (FlowAnalysisDevInfo devInfo : devInfoInterfaceNums) {
            String portIdsString = devInfo.getPortIds();
            if (StringUtils.isBlank(portIdsString)) {
                continue;
            }
            // 处理 portIds，统计有效的端口数量
            long realPortCount = Arrays.stream(portIdsString.split(","))
                    .map(this::safeParseInteger) // 安全解析 Integer
                    .filter(Objects::nonNull) // 过滤解析失败的值
                    .distinct() // 去重
                    .filter(portId -> StringUtils.isNotBlank(snmpDevPortNameMap.getOrDefault(portId, ""))) // 检查是否有对应接口名称
                    .count(); // 统计有效的端口数量

            if (realPortCount > 0) {
                devInfoInterfaceNumsMap.put(devInfo.getDeviceId(), (int) realPortCount);
            }
        }

        return devInfoInterfaceNumsMap;
    }

    /**
     * 安全解析字符串为 Integer，如果解析失败返回 null
     */
    private Integer safeParseInteger(String portId) {
        try {
            return Integer.parseInt(portId.trim());
        } catch (NumberFormatException e) {
            // 这里可以添加日志输出以便调试问题，例如：
            // log.warn("Invalid portId: {}", portId, e);
            return null;
        }
    }


    /**
     * 排序
     *
     * @param fieldName
     * @param orderBy
     * @param tasks
     * @return
     */
    private List<FlowAnalysisVo> sortVnodeQualityInfo(String fieldName, String orderBy, List<FlowAnalysisVo> tasks) {
        List<FlowAnalysisVo> resTasks = new ArrayList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case "maintainLevel":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getMaintainLevel, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getMaintainLevel, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "portNum":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getPortNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getPortNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "flowNum":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getFlowNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getFlowNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                default:
                    resTasks = tasks;
                    break;
            }
        } else {
            resTasks = tasks.stream().sorted(Comparator.comparing(FlowAnalysisVo::getFlowNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
        }
        return resTasks;
    }

    /**
     * 流量分析-下拉选择-设备列表
     *
     * @param flowAnalysisQuery
     * @return
     */
    @Override
    public List<FlowAnalysisDeviceVo> findDeviceList(FlowAnalysisQuery flowAnalysisQuery) {
        List<FlowAnalysisDeviceVo> flowAnalysisDeviceVos = new ArrayList<>();
        List<FlowAnalysisVo> deviceList = flowAnalysisDao.findDeviceList(flowAnalysisQuery);
        if (CollectionUtils.isEmpty(deviceList)) {
            return flowAnalysisDeviceVos;
        }
        // 设置 FlowNum 和 PortNum
        deviceList.forEach(flow -> {
            FlowAnalysisDeviceVo flowAnalysisDeviceVo = new FlowAnalysisDeviceVo();
            StringUtils.isNotBlank(flow.getSysname());
            String deviceName = "";
            if (StringUtils.isBlank(flow.getSysname()) && StringUtils.isBlank(flow.getDeviceName())) {
                deviceName = "--";
            } else if (StringUtils.isNotBlank(flow.getSysname()) && StringUtils.isBlank(flow.getDeviceName())) {
                deviceName = flow.getSysname() + "(--)";
            } else if (StringUtils.isBlank(flow.getSysname()) && StringUtils.isNotBlank(flow.getDeviceName())) {
                deviceName = "--(" + flow.getDeviceName() + ")";
            } else {
                deviceName = flow.getSysname() + "(" + flow.getDeviceName() + ")";
            }
            flow.setDeviceName(deviceName);
            flowAnalysisDeviceVo.setDeviceId(flow.getDeviceId());
            flowAnalysisDeviceVo.setDeviceName(flow.getDeviceName());
            flowAnalysisDeviceVos.add(flowAnalysisDeviceVo);
        });
        return flowAnalysisDeviceVos;
    }

    /**
     * 流量分析-下拉选择-设备接口列表
     *
     * @param flowAnalysisFlowQuery
     * @return
     */
    @Override
    public List<FlowAnalysisInterfaceVo> findDeviceInterfaceList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {
        // 查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (sysDataTable == null) {
            return new ArrayList<>();
        }
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        // 并行查询 设备对应上报接口ids 和设备对应的接口名称
        CompletableFuture<List<FlowAnalysisInterfaceVo>> flowAnalysisInterfaceVosFuture = CompletableFuture.supplyAsync(() -> {
            try {
                List<FlowAnalysisInterfaceVo> flowAnalysisInterfaceVos = flowAnalysisClickDao.findInterfaceGroupByDevId(flowAnalysisFlowQuery);
                return flowAnalysisInterfaceVos;
            } catch (Exception e) {
                throw new RuntimeException("查询上报的设备接口失败", e);
            }
        });
        // 并行查询：设备接口名称
        CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
            try {
                List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
                return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
            } catch (Exception e) {
                throw new RuntimeException("查询设备接口名称失败", e);
            }
        });

        // 等待查询结果
        List<FlowAnalysisInterfaceVo> flowAnalysisInterfaceVos;
        Map<Integer, String> snmpDevPortNameMap;
        try {
            flowAnalysisInterfaceVos = flowAnalysisInterfaceVosFuture.get();
            snmpDevPortNameMap = snmpDevPortNameFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            throw new RuntimeException("Error while fetching flow and interface data", e);
        }
        List<FlowAnalysisInterfaceVo> resFlowAnalysisInterfaceVos = new ArrayList<>();
        // 设置接口名称
        flowAnalysisInterfaceVos.forEach(flow -> {
            String interfaceName = snmpDevPortNameMap.getOrDefault(flow.getInterfaceId(), "");
            if (StringUtils.isNotBlank(interfaceName)) {
                flow.setInterfaceName(interfaceName);
                resFlowAnalysisInterfaceVos.add(flow);
            }
//			flow.setInterfaceName(snmpDevPortNameMap.getOrDefault(flow.getInterfaceId(), ""));
        });
        return resFlowAnalysisInterfaceVos;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String idsStr) {
        List<Integer> idsList = Arrays.asList(idsStr.split(",")).stream().map(id -> Integer.parseInt(id)).collect(Collectors.toList());
        int groupSize = 50; // 每个组的最大大小50
        List<List<Integer>> idsGroups = new ArrayList<>();
        if (idsList.size() > groupSize) {
            for (int i = 0; i < idsList.size(); i += groupSize) {
                List<Integer> group = idsList.stream().skip(i).limit(groupSize).collect(Collectors.toList());
                idsGroups.add(group);
            }
            for (List<Integer> devIds : idsGroups) {
                handleFlowAnalysisDelData(devIds);
            }
        } else {
            handleFlowAnalysisDelData(idsList);
        }
        LogContent data = new LogContent();
        data.setId(idsStr);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 处理删除数据
     *
     * @param devIds
     */
    private void handleFlowAnalysisDelData(List<Integer> devIds) {
        //删除opengauss对应标记上报的设备
        flowAnalysisDao.updateDeviceFlowReport(devIds, 0);
        FlowAnalysisQuery flowAnalysisQuery = new FlowAnalysisQuery();
        Map<String, SflowDevTrendMap> sflowDevTableNameMap = handleTableNameMap(devIds);
        flowAnalysisQuery.setSflowDevTableNameMap(sflowDevTableNameMap);
//		flowAnalysisQuery.setEndTime(1735365536l);
        flowAnalysisQuery.setEndTime(DateUtil.getDatelineLong());
        //删除ck当前时间之前上报的数据
        flowAnalysisClickDao.deleteFlowAnalysisByDevIds(flowAnalysisQuery);

        flowAnalysisClickDao.deleteSflowDataApplyHourByDevIds(devIds, flowAnalysisQuery.getEndTime());
        flowAnalysisClickDao.deleteSflowDataApplyDayByDevIds(devIds, flowAnalysisQuery.getEndTime());
        flowAnalysisClickDao.deleteSflowDataIpHourByDevIds(devIds, flowAnalysisQuery.getEndTime());
        flowAnalysisClickDao.deleteSflowDataIpDayByDevIds(devIds, flowAnalysisQuery.getEndTime());
    }

    /**
     * 处理设备id对应的分表表名
     *
     * @param devIds
     * @return
     */
    private Map<String, SflowDevTrendMap> handleTableNameMap(List<Integer> devIds) {
        Map<String, SflowDevTrendMap> sflowDevTableNameMap = new HashMap<>(12);
        devIds.forEach(devId -> {
            String tableName = DynamicTableContext.genSflowDataTableName(devId);
            if (null != sflowDevTableNameMap.get(tableName) && !CollectionUtils.isEmpty(sflowDevTableNameMap.get(tableName).getDevIds())) {
                List beforeDevIds = sflowDevTableNameMap.get(tableName).getDevIds();
                beforeDevIds.add(devId);
                SflowDevTrendMap sflowDevTrendMap = new SflowDevTrendMap();
                sflowDevTrendMap.setDevIds(beforeDevIds);
                sflowDevTableNameMap.put(tableName, sflowDevTrendMap);
            } else {
                List newDevIds = new ArrayList();
                newDevIds.add(devId);
                SflowDevTrendMap sflowDevTrendMap = new SflowDevTrendMap();
                sflowDevTrendMap.setDevIds(newDevIds);
                sflowDevTableNameMap.put(tableName, sflowDevTrendMap);
            }
        });
        return sflowDevTableNameMap;
    }

    @Override
    public FlowAnalysisFlowStatisticsVo findFlowanalysisByDevIdAndInterfaceId(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {

        FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo = new FlowAnalysisFlowStatisticsVo();
        // 查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (sysDataTable == null) {
            return flowAnalysisFlowStatisticsVo;
        }
        int collectionIntervalInSeconds = Integer.parseInt(sysDataTable.getValue());
        int defaultLevelDuration = collectionIntervalInSeconds / 60; // 默认分钟间隔
        flowAnalysisFlowQuery.setRealLevelDuration(defaultLevelDuration);
        // 设置开始时间和结束时间的 Long 值
        flowAnalysisFlowQuery.setStartTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime()));
        flowAnalysisFlowQuery.setEndTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime()));
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        // 根据时间范围计算粒度
        getLevelBytime(flowAnalysisFlowQuery, flowAnalysisFlowQuery.getStartTime(), flowAnalysisFlowQuery.getEndTime(), sysDataTable.getValue());
        flowAnalysisFlowStatisticsVo.setLevel(null != flowAnalysisFlowQuery.getLevelType() ? flowAnalysisFlowQuery.getLevelType() : BaseConstant.FIGURE_1);
        // 判断是否有接口 ID
        if (flowAnalysisFlowQuery.getInterfaceId() == null) {
            // 查询设备趋势图数据
            List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos = new ArrayList<>();
            if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
                devInOutFlowSpeedVos = flowAnalysisClickDao.findDevIdFlowByDevId(flowAnalysisFlowQuery);
            } else {
                //查询小时，要先聚合一个周期总数据数据再平均一个小时得数据
                devInOutFlowSpeedVos = flowAnalysisClickDao.findDevIdFlowHourByDevId(flowAnalysisFlowQuery);
            }
            if (CollectionUtils.isEmpty(devInOutFlowSpeedVos)) {
                return flowAnalysisFlowStatisticsVo;
            }
            // 处理流速和趋势图
            processFlowSpeedData(flowAnalysisFlowQuery, flowAnalysisFlowStatisticsVo, devInOutFlowSpeedVos);
            // 查询设备的总流量
            FlowAnalysisFlowSummaryVo devTotalFlowVos = flowAnalysisClickDao.getDevTotalFlowVosByDevId(flowAnalysisFlowQuery);
            if (devTotalFlowVos != null) {
                String inflowTotal = devTotalFlowVos.getInflowTotal() != null ? DataUnitUtils.flowConvertUnit(Double.parseDouble(devTotalFlowVos.getInflowTotal())) : DataUnitUtils.flowConvertUnit(0.0);
                String outflowTotal = devTotalFlowVos.getOutflowTotal() != null ? DataUnitUtils.flowConvertUnit(Double.parseDouble(devTotalFlowVos.getOutflowTotal())) : DataUnitUtils.flowConvertUnit(0.0);
                flowAnalysisFlowStatisticsVo.getFlowAnalysisFlowSummaryVo().setInflowTotal(inflowTotal);
                flowAnalysisFlowStatisticsVo.getFlowAnalysisFlowSummaryVo().setOutflowTotal(outflowTotal);
            }
        } else {
            // 查询设备+接口趋势图数据
            List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos = new ArrayList<>();
            if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
                devInOutFlowSpeedVos = flowAnalysisClickDao.findDevIdFlowByDevIdAndInterfaceId(flowAnalysisFlowQuery);
            } else {
                devInOutFlowSpeedVos = flowAnalysisClickDao.findDevIdFlowHourByDevIdAndInterfaceId(flowAnalysisFlowQuery);
            }
            if (CollectionUtils.isEmpty(devInOutFlowSpeedVos)) {
                return flowAnalysisFlowStatisticsVo;
            }
            // 处理流速和利用率和趋势图
            processFlowSpeedAndRateData(flowAnalysisFlowQuery, flowAnalysisFlowStatisticsVo, devInOutFlowSpeedVos);
        }
        return flowAnalysisFlowStatisticsVo;
    }

    /**
     * 处理:
     * 出入流速最大值最小值平均值
     * 出入流速趋势图
     */
    private void processFlowSpeedData(FlowAnalysisFlowQuery flowAnalysisFlowQuery, FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo, List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos) {
        if (CollectionUtils.isEmpty(devInOutFlowSpeedVos)) {
            return;
        }
        FlowAnalysisFlowSummaryVo flowSummary = new FlowAnalysisFlowSummaryVo();
        // 计算出/入流速最大值、最小值、平均值
        calculateFlowSpeedStatistics(devInOutFlowSpeedVos, flowAnalysisFlowStatisticsVo);
        // 生成趋势图
        generateFlowSpeedTrendData(flowAnalysisFlowQuery, flowAnalysisFlowStatisticsVo, devInOutFlowSpeedVos);
    }

    /**
     * 处理:
     * 出入流速最大值最小值平均值
     * 出入流速趋势图
     * 出入利用率最大值最小值平均值
     * 出入利用率势图
     */
    private void processFlowSpeedAndRateData(FlowAnalysisFlowQuery flowAnalysisFlowQuery, FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo, List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos) {
        if (CollectionUtils.isEmpty(devInOutFlowSpeedVos)) {
            return;
        }
        // 计算出/入利用率最大值、最小值、平均值
        calculateFlowSpeedAndRateStatistics(devInOutFlowSpeedVos, flowAnalysisFlowStatisticsVo);
        // 生成趋势图
        generateFlowSpeedAndRateTrendData(flowAnalysisFlowQuery, flowAnalysisFlowStatisticsVo, devInOutFlowSpeedVos);
    }

    /**
     * 计算:
     * 出/入流速最大值、最小值、平均值
     */
    private void calculateFlowSpeedStatistics(List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos, FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo) {
        FlowAnalysisFlowSummaryVo flowSummary = new FlowAnalysisFlowSummaryVo();
        // 入流速统计
        flowSummary.setInflowMax(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInSpeed).max().orElse(0.0)));
        flowSummary.setInflowMin(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInSpeed).min().orElse(0.0)));
        flowSummary.setInflowAvg(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInSpeed).average().orElse(0.0)));

        // 出流速统计
        flowSummary.setOutflowMax(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutSpeed).max().orElse(0.0)));
        flowSummary.setOutflowMin(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutSpeed).min().orElse(0.0)));
        flowSummary.setOutflowAvg(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutSpeed).average().orElse(0.0)));

        flowAnalysisFlowStatisticsVo.setFlowAnalysisFlowSummaryVo(flowSummary);
    }

    /**
     * 计算:
     * 出/入流速最大值、最小值、平均值
     * 出/入利用率最大值、最小值、平均值
     */
    private void calculateFlowSpeedAndRateStatistics(List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos, FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo) {
        FlowAnalysisFlowSummaryVo flowSummary = new FlowAnalysisFlowSummaryVo();
        // 入流速统计
        flowSummary.setInflowMax(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInSpeed).max().orElse(0.0)));
        flowSummary.setInflowMin(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInSpeed).min().orElse(0.0)));
        flowSummary.setInflowAvg(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInSpeed).average().orElse(0.0)));

        // 出流速统计
        flowSummary.setOutflowMax(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutSpeed).max().orElse(0.0)));
        flowSummary.setOutflowMin(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutSpeed).min().orElse(0.0)));
        flowSummary.setOutflowAvg(DataUnitUtils.flowSpeedConvertUnit(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutSpeed() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutSpeed).average().orElse(0.0)));

        // 入利用率统计
        flowSummary.setInUtilizationRateMax(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInRate() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInRate).max().orElse(0.0));
        flowSummary.setInUtilizationRateMin(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInRate() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInRate).min().orElse(0.0));
        flowSummary.setInUtilizationRateAvg(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowInRate() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowInRate).average().orElse(0.0));

        // 出利用率统计
        flowSummary.setOutUtilizationRateMax(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutRate() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutRate).max().orElse(0.0));
        flowSummary.setOutUtilizationRateMin(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutRate() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutRate).min().orElse(0.0));
        flowSummary.setOutUtilizationRateAvg(devInOutFlowSpeedVos.stream().filter(flow -> flow.getFlowOutRate() >= 0).mapToDouble(FlowInterfaceSpeedAndRate::getFlowOutRate).average().orElse(0.0));

        flowAnalysisFlowStatisticsVo.setFlowAnalysisFlowSummaryVo(flowSummary);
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


    /**
     * 生成出入流速和利用率趋势图数据
     */
    private void generateFlowSpeedAndRateTrendData(FlowAnalysisFlowQuery flowAnalysisFlowQuery, FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo, List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos) {

        // 带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        // 接口带宽
        BigDecimal bandwidth = null;
        // 获取接口的带宽
        Integer queryInterfaceId = flowAnalysisFlowQuery.getInterfaceId();
        if (Objects.nonNull(queryInterfaceId)) {
            SnmpDevPortBandwidth devPirtBandwidth = flowAnalysisDao.querySnmpDevPortBandwidth(queryInterfaceId);
            if (Objects.nonNull(devPirtBandwidth)) {
                List<Integer> list = queryDevicePortVlanTypeConfig();
                if (Objects.nonNull(devPirtBandwidth.getBandwidth()) && !list.contains(devPirtBandwidth.getType())) {
                    bandwidth = new BigDecimal(devPirtBandwidth.getBandwidth());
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
        }


        //出/入流速
        Map<String, FlowAnalysisFlowVo> inflowSpeedTrendMap = new LinkedHashMap<>();
        Map<String, FlowAnalysisFlowVo> outflowSpeedTrendMap = new LinkedHashMap<>();
        //出/入利用率
        Map<String, FlowAnalysisFlowVo> inflowRateTrendMap = new LinkedHashMap<>();
        Map<String, FlowAnalysisFlowVo> outflowRateTrendMap = new LinkedHashMap<>();
        for (FlowInterfaceSpeedAndRate flow : devInOutFlowSpeedVos) {
            if (flow.getFlowInSpeed() >= 0) {
                inflowSpeedTrendMap.put(flow.getReportTs(), new FlowAnalysisFlowVo(flow.getReportTs(), flow.getFlowInSpeed(), String.valueOf(flow.getFlowInSpeed())));
            }
            if (flow.getFlowOutSpeed() >= 0) {
                outflowSpeedTrendMap.put(flow.getReportTs(), new FlowAnalysisFlowVo(flow.getReportTs(), flow.getFlowOutSpeed(), String.valueOf(flow.getFlowOutSpeed())));
            }
            if (flow.getFlowInRate() >= 0) {
                inflowRateTrendMap.put(flow.getReportTs(), new FlowAnalysisFlowVo(flow.getReportTs(), flow.getFlowInRate(), String.valueOf(flow.getFlowInRate())));
            }
            if (flow.getFlowOutRate() >= 0) {
                outflowRateTrendMap.put(flow.getReportTs(), new FlowAnalysisFlowVo(flow.getReportTs(), flow.getFlowOutRate(), String.valueOf(flow.getFlowOutRate())));
            }
        }
        // 处理时间范围，补齐空数据
        fillMissingData(flowAnalysisFlowQuery, inflowSpeedTrendMap);
        fillMissingData(flowAnalysisFlowQuery, outflowSpeedTrendMap);

        fillMissingData(flowAnalysisFlowQuery, inflowRateTrendMap);
        fillMissingData(flowAnalysisFlowQuery, outflowRateTrendMap);

        // 设置到结果对象中
        List<List<Object>> resFlowIntoSpeeds = new LinkedList<>();
        List<List<Object>> resFlowOutSpeeds = new LinkedList<>();
        List<List<Object>> resIntoUsages = new LinkedList<>();
        List<List<Object>> resOutUsages = new LinkedList<>();
        List<List<Object>> bandwidthWarningList = new LinkedList<>();


        // 最大带宽
        BigDecimal[] maxBandwidth = new BigDecimal[]{new BigDecimal("-1")};

        BigDecimal upstreamWarningBandwidthTemp = upstreamWarningBandwidth;
        new ArrayList<>(inflowSpeedTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList())).forEach(flow -> {
            List<Object> point = new LinkedList<>();
            point.add(flow.getTime());
            point.add(flow.getFlow());
            resFlowIntoSpeeds.add(point);
            maxBandwidth[0] = maxBandwidth[0].max(new BigDecimal(flow.getFlowDouble()));
            // 这是警戒线数据
            if (Objects.nonNull(upstreamWarningBandwidthTemp)) {
                point = new LinkedList<>();
                point.add(flow.getTime());
                point.add(upstreamWarningBandwidthTemp);
                bandwidthWarningList.add(point);

            }
        });
        new ArrayList<>(outflowSpeedTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList())).forEach(flow -> {
            List<Object> point = new LinkedList<>();
            point.add(flow.getTime());
            point.add(flow.getFlow());
            resFlowOutSpeeds.add(point);
            maxBandwidth[0] = maxBandwidth[0].max(new BigDecimal(flow.getFlowDouble()));
        });
        new ArrayList<>(inflowRateTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList())).forEach(flow -> {
            List<Object> point = new LinkedList<>();
            point.add(flow.getTime());
            point.add(flow.getFlow());
            resIntoUsages.add(point);
        });
        new ArrayList<>(outflowRateTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList())).forEach(flow -> {
            List<Object> point = new LinkedList<>();
            point.add(flow.getTime());
            point.add(flow.getFlow());
            resOutUsages.add(point);
        });
        flowAnalysisFlowStatisticsVo.setFlowIntoSpeeds(resFlowIntoSpeeds);
        flowAnalysisFlowStatisticsVo.setFlowOutSpeeds(resFlowOutSpeeds);
        flowAnalysisFlowStatisticsVo.setIntoUsages(resIntoUsages);
        flowAnalysisFlowStatisticsVo.setOutUsages(resOutUsages);
        flowAnalysisFlowStatisticsVo.setBandwidthWarningList(bandwidthWarningList);


        // 设置最大带宽
        BigDecimal maxBandwidthResult = maxBandwidth[0];
        // 获取最大带宽
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidthResult = maxBandwidthResult.max(upstreamWarningBandwidth);
        }
        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(bandwidth) && maxBandwidthResult.compareTo(bandwidth) <= 0) {
            maxBandwidthResult = bandwidth;
        }
        flowAnalysisFlowStatisticsVo.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidthResult));

    }

    /**
     * 生成出入流速趋势图数据
     */
    private void generateFlowSpeedTrendData(FlowAnalysisFlowQuery flowAnalysisFlowQuery, FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo, List<FlowInterfaceSpeedAndRate> devInOutFlowSpeedVos) {
        Map<String, FlowAnalysisFlowVo> inflowTrendMap = new LinkedHashMap<>();
        Map<String, FlowAnalysisFlowVo> outflowTrendMap = new LinkedHashMap<>();
        // 最大带宽
        BigDecimal maxBandwidth = new BigDecimal("-1");
        for (FlowInterfaceSpeedAndRate flow : devInOutFlowSpeedVos) {
            if (flow.getFlowInSpeed() >= 0) {
                maxBandwidth = maxBandwidth.max(new BigDecimal(flow.getFlowInSpeed()));
                inflowTrendMap.put(flow.getReportTs(), new FlowAnalysisFlowVo(flow.getReportTs(), flow.getFlowInSpeed(), String.valueOf(flow.getFlowInSpeed())));
            }
            if (flow.getFlowOutSpeed() >= 0) {
                maxBandwidth = maxBandwidth.max(new BigDecimal(flow.getFlowInSpeed()));
                outflowTrendMap.put(flow.getReportTs(), new FlowAnalysisFlowVo(flow.getReportTs(), flow.getFlowOutSpeed(), String.valueOf(flow.getFlowOutSpeed())));
            }
        }
        // 处理时间范围，补齐空数据
        fillMissingData(flowAnalysisFlowQuery, inflowTrendMap);
        fillMissingData(flowAnalysisFlowQuery, outflowTrendMap);
        // 设置到结果对象中
        List<List<Object>> resFlowIntoSpeeds = new LinkedList<>();
        List<List<Object>> resFlowOutSpeeds = new LinkedList<>();
        new ArrayList<>(inflowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList())).forEach(flow -> {
            List<Object> point = new LinkedList<>();
            point.add(flow.getTime());
            point.add(flow.getFlow());
            resFlowIntoSpeeds.add(point);
        });
        flowAnalysisFlowStatisticsVo.setFlowIntoSpeeds(resFlowIntoSpeeds);
        new ArrayList<>(outflowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList())).forEach(flow -> {
            List<Object> point = new LinkedList<>();
            point.add(flow.getTime());
            point.add(flow.getFlow());
            resFlowOutSpeeds.add(point);
        });

        flowAnalysisFlowStatisticsVo.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));
        flowAnalysisFlowStatisticsVo.setFlowOutSpeeds(resFlowOutSpeeds);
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

    /**
     * 补齐缺失的时间点数据
     */
    private void fillMissingData(FlowAnalysisFlowQuery flowAnalysisFlowQuery, Map<String, FlowAnalysisFlowVo> trendMap) {
        Integer levelDuration = flowAnalysisFlowQuery.getLevelDuration();
        String startTime = "";
        String endTime = "";
        if (null != flowAnalysisFlowQuery.getLevelType() && 2 == flowAnalysisFlowQuery.getLevelType()) {
            levelDuration = flowAnalysisFlowQuery.getLevelDuration() * 60;
            startTime = DateUtil.strFormatStr(flowAnalysisFlowQuery.getStartTime(), "yyyy-MM-dd HH:00:00");
            endTime = DateUtil.strFormatStr(flowAnalysisFlowQuery.getEndTime(), "yyyy-MM-dd HH:00:00");
        } else {
            startTime = DateUtil.strFormatStr(flowAnalysisFlowQuery.getStartTime(), "yyyy-MM-dd HH:mm:00");
            endTime = DateUtil.strFormatStr(flowAnalysisFlowQuery.getEndTime(), "yyyy-MM-dd HH:mm:00");
        }
        List<String> timeList = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(startTime, endTime, levelDuration);
        for (String time : timeList) {
            trendMap.putIfAbsent(time, new FlowAnalysisFlowVo(time, 0d, ""));
        }
    }

    /**
     * 根据时间范围和采集间隔设置趋势图的颗粒度类型和时长
     * <p>
     * 原始采集粒度为（0秒，1小时）时：
     * - 查询时间范围选择为：(0分钟，7天]，使用原始采集粒度；
     * - 查询时间范围选择为：(7天，∞]，使用 1 小时粒度；
     * <p>
     * 原始采集粒度为 [1小时，∞] 时：
     * - 查询时间范围选择为：(0分钟，7天]，使用原始采集粒度；
     * - 查询时间范围选择为：(7天，∞]，使用原始采集粒度；
     *
     * @param flowAnalysisFlowQuery   查询条件对象
     * @param startTimeStr            开始时间字符串
     * @param endTimeStr              结束时间字符串
     * @param sflowCollectionInterval 采集间隔（秒）
     */
    private void getLevelBytime(FlowAnalysisFlowQuery flowAnalysisFlowQuery, String startTimeStr, String endTimeStr, String sflowCollectionInterval) {
        // 将采集周期转换为秒数
        int collectionIntervalInSeconds = Integer.parseInt(sflowCollectionInterval);
        // 将开始和结束时间转换为时间戳
        Long startTime = DateUtil.dateToStampTwo(startTimeStr);
        Long endTime = DateUtil.dateToStampTwo(endTimeStr);
        // 默认粒度类型和时长
        int defaultLevelType = 1; // 1：分钟级
        int defaultLevelDuration = collectionIntervalInSeconds / 60; // 默认分钟间隔
        if (collectionIntervalInSeconds >= 3600) { // 如果采集粒度大于等于 1 小时
            flowAnalysisFlowQuery.setLevelType(2); // 2：小时级
            flowAnalysisFlowQuery.setLevelDuration(1); // 每小时
        } else {
            // 如果开始或结束时间为空，则使用默认粒度
            if (startTime == null || endTime == null) {
                flowAnalysisFlowQuery.setLevelType(defaultLevelType);
                flowAnalysisFlowQuery.setLevelDuration(defaultLevelDuration);
                return;
            }
            // 计算查询时间范围（秒）
            long timeRangeInSeconds = endTime - startTime;
            // 如果查询时间范围小于等于 7 天（秒）
            if (timeRangeInSeconds <= 7L * 24 * 60 * 60) {
                flowAnalysisFlowQuery.setLevelType(defaultLevelType); // 分钟级
                flowAnalysisFlowQuery.setLevelDuration(defaultLevelDuration); // 采集周期的分钟值
            } else {
                flowAnalysisFlowQuery.setLevelType(2); // 小时级
                flowAnalysisFlowQuery.setLevelDuration(1); // 每小时
            }
        }
    }


    @Override
    public Map<String, Object> getPageApplyList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", flowAnalysisFlowQuery.getPageSize());
        listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
        listPages.put("current", flowAnalysisFlowQuery.getPageNo());
        listPages.put("records", new ArrayList<>());
        listPages.put("flowTop10", new ArrayList<>());
        //处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
        handleFlowAnalysisFlowQueryStartTimeAndEndTimeTempTwo(flowAnalysisFlowQuery);
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        List<ApplicationMappingExpandedVo> applicationMappingExpandedVos = applicationMappingExpandedClickDao.findApplicationMappingExpandedVo();
        Map<String, String> appNameMap = new HashMap<>();
        Map<String, List<ApplicationMappingExpandedVo>> appMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(applicationMappingExpandedVos)) {
            appNameMap = applicationMappingExpandedVos.stream().collect(Collectors.toMap(ApplicationMappingExpandedVo::getId, ApplicationMappingExpandedVo::getName, (a, b) -> b));
            appMap = applicationMappingExpandedVos.stream().collect(Collectors.groupingBy(item -> item.getIpPrefix() + "_" + item.getPort()));
        }
        // 自定义线程池
        ExecutorService executor = TreadPoolUtil.getInstance().getExecutor();
        // 并行查询：设备接口名称
        CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long c = System.currentTimeMillis();
                List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
                long d = System.currentTimeMillis();
                logger.info("d查询流量分析列表数据时长=" + (d - c));
                return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
            } catch (Exception e) {
                throw new RuntimeException("查询设备接口失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new HashMap<>();
        });
        // 并行查询：获取所有的应用流量数据
        //1当前天当前小时-当前小时的下一个小时的开始结束时间
        Map<String, List<ApplicationMappingExpandedVo>> finalAppMap = appMap;
        CompletableFuture<List<FlowAnalysisApplyVo>> applyPageListCurrHourFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long startTime = System.currentTimeMillis();
                List<FlowAnalysisApplyVo> currHourFlowAnalysisApplyVos = new ArrayList<>();
                if (flowAnalysisFlowQuery.getQueryCurrDay()) {
                    List<SflowDataApply> applyList = flowAnalysisClickDao.findSflowDataApplyList(flowAnalysisFlowQuery);
                    Map<String, FlowAnalysisApplyVo> flowAnalysisApplyVoMap = handleFlowAnalysisApplyVosCurr(finalAppMap, applyList);
                    // 获取所有的 FlowAnalysisApplyVo 对象
                    currHourFlowAnalysisApplyVos = new ArrayList<>(flowAnalysisApplyVoMap.values());
                }
                long endTime = System.currentTimeMillis();
                logger.info("查询流量分析列表数据时长=" + (endTime - startTime));
                return currHourFlowAnalysisApplyVos;
            } catch (Exception e) {
                throw new RuntimeException("查询应用数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //2当前天当天小时-当前天凌晨的开始结束时间
        CompletableFuture<List<FlowAnalysisApplyVo>> applyPageListOldHourFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                List<FlowAnalysisApplyVo> oldHourFlowAnalysisApplyVos = new ArrayList<>();
                if (flowAnalysisFlowQuery.getQueryCurrDay() && flowAnalysisFlowQuery.getQueryOldHour()) {
                    oldHourFlowAnalysisApplyVos = flowAnalysisClickDao.getSflowDataApplyOldHourList(flowAnalysisFlowQuery);
                }
                long f = System.currentTimeMillis();
                logger.info("g查询流量分析列表数据时长=" + (f - e));
                return oldHourFlowAnalysisApplyVos;
            } catch (Exception e) {
                throw new RuntimeException("查询应用数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //3当前天之前的天-当前天凌晨的开始结束时间
        CompletableFuture<List<FlowAnalysisApplyVo>> applyPageListOldDayFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                List<FlowAnalysisApplyVo> oldDayFlowAnalysisApplyVos = new ArrayList<>();
                if (flowAnalysisFlowQuery.getQueryOldDay()) {
                    oldDayFlowAnalysisApplyVos = flowAnalysisClickDao.getSflowDataApplyOldDayList(flowAnalysisFlowQuery);
                }
                long f = System.currentTimeMillis();
                logger.info("h查询流量分析列表数据时长=" + (f - e));
                return oldDayFlowAnalysisApplyVos;
            } catch (Exception e) {
                throw new RuntimeException("查询应用数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        // 等待所有任务完成
        Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
        List<FlowAnalysisApplyVo> applyPageCurrHourList = applyPageListCurrHourFuture.join();
        List<FlowAnalysisApplyVo> applyPageOldHourList = applyPageListOldHourFuture.join();
        List<FlowAnalysisApplyVo> applyPageOldDayList = applyPageListOldDayFuture.join();
        // 关闭线程池
        executor.shutdown();
        List<FlowAnalysisApplyVo> newList = new ArrayList<>(applyPageCurrHourList);
        Map<String, List<FlowAnalysisApplyVo>> infoMap = newList.stream().collect(Collectors.groupingBy(FlowAnalysisApplyVo::getAppId));
        if (!CollectionUtils.isEmpty(applyPageOldHourList)) {
            for (FlowAnalysisApplyVo oldHourFlowAnalysisApplyVo : applyPageOldHourList) {
                String appId = oldHourFlowAnalysisApplyVo.getAppId();
                if (!infoMap.containsKey(appId)) {
                    FlowAnalysisApplyVo newInfo = new FlowAnalysisApplyVo();
                    newInfo.setAppId(appId);
                    newInfo.setAppFlowDouble(0d);
                    newInfo.setPortIds("");
                    infoMap.put(appId, Collections.singletonList(newInfo));
                    applyPageCurrHourList.add(newInfo);
                }
                FlowAnalysisApplyVo info = infoMap.get(appId).get(0);
                if (StringUtils.isNotBlank(oldHourFlowAnalysisApplyVo.getPortIds())) {
                    info.setPortIds(info.getPortIds() + "," + oldHourFlowAnalysisApplyVo.getPortIds());
                }
                info.setAppFlowDouble(info.getAppFlowDouble() + oldHourFlowAnalysisApplyVo.getAppFlowDouble());
            }
        }
        if (!CollectionUtils.isEmpty(applyPageOldDayList)) {
            for (FlowAnalysisApplyVo oldDayFlowAnalysisApplyVo : applyPageOldDayList) {
                String appId = oldDayFlowAnalysisApplyVo.getAppId();
                if (!infoMap.containsKey(appId)) {
                    FlowAnalysisApplyVo newInfo = new FlowAnalysisApplyVo();
                    newInfo.setAppId(appId);
                    newInfo.setAppFlowDouble(0d);
                    newInfo.setPortIds("");
                    infoMap.put(appId, Collections.singletonList(newInfo));
                    applyPageCurrHourList.add(newInfo);
                }
                FlowAnalysisApplyVo info = infoMap.get(appId).get(0);
                if (StringUtils.isNotBlank(oldDayFlowAnalysisApplyVo.getPortIds())) {
                    info.setPortIds(info.getPortIds() + "," + oldDayFlowAnalysisApplyVo.getPortIds());
                }
                info.setAppFlowDouble(info.getAppFlowDouble() + oldDayFlowAnalysisApplyVo.getAppFlowDouble());
            }
        }
        List<FlowAnalysisApplyVo> applyPageList = new ArrayList<>();
        applyPageList.addAll(applyPageCurrHourList);

        // 获取映射应用的所有流量总值
        Double totalAppFlow = applyPageList.stream().filter(flow -> flow != null && flow.getAppFlowDouble() != null && flow.getAppFlowDouble() > 0).mapToDouble(FlowAnalysisApplyVo::getAppFlowDouble).sum();
        // 处理应用名称和百分比
        List<FlowAnalysisApplyVo> resPageList = new ArrayList<>();
        Map<String, String> finalAppNameMap = appNameMap;
        applyPageList.forEach(flow -> {
            // 获取应用名称
            flow.setAppName(finalAppNameMap.getOrDefault(flow.getAppId(), localeMessage.getMessage("flowanalysis.unknown")));
            // 处理百分比，保留两位小数
            double appRatioDouble = (flow.getAppFlowDouble() / totalAppFlow) * 100;
            flow.setAppRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            // 关键词查询过滤
            if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getKeyWords())) {
                if (flow.getAppName().contains(flowAnalysisFlowQuery.getKeyWords())) {
                    resPageList.add(flow);
                }
            } else {
                resPageList.add(flow);
            }
        });

        // 根据应用流量的值排序，取排名前十个的数据
        List<FlowAnalysisApplyVo> top10PageList = new ArrayList<>();
        if (!CollectionUtils.isEmpty(applyPageList) && applyPageList.size() > 10) {//当排行榜超过十个时，把第9个之后的数据设置成其他
            top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getAppRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getAppRatioDouble(), o1.getAppRatioDouble())).limit(9).collect(Collectors.toList());
            Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getAppFlowDouble() != null && flow.getAppFlowDouble() > 0).mapToDouble(FlowAnalysisApplyVo::getAppFlowDouble).sum();
            FlowAnalysisApplyVo otherFlowAnalysisApplyVo = new FlowAnalysisApplyVo();
            // 处理百分比，保留两位小数
            double top10AppFlow = totalAppFlow - top9TotalAppFlow;
            double appRatioDouble = (top10AppFlow / totalAppFlow) * 100;
            otherFlowAnalysisApplyVo.setAppFlowDouble(top10AppFlow);
            otherFlowAnalysisApplyVo.setAppRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            otherFlowAnalysisApplyVo.setAppName(localeMessage.getMessage("flowanalysis.other"));
            top10PageList.add(otherFlowAnalysisApplyVo);
            top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getAppRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getAppRatioDouble(), o1.getAppRatioDouble())).collect(Collectors.toList());
        } else {
            top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getAppRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getAppRatioDouble(), o1.getAppRatioDouble())).limit(10).collect(Collectors.toList());
        }
//		List<FlowAnalysisApplyVo> top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getAppRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getAppRatioDouble(), o1.getAppRatioDouble())).limit(10).collect(Collectors.toList());
        top10PageList.forEach(flow -> {
            // 流量占比设置成字符串百分比
            if (flow.getAppRatioDouble() != null) {
                if (flow.getAppRatioDouble() == 0d) {
                    flow.setAppRatio("<0.01%");
                } else {
                    flow.setAppRatio(flow.getAppRatioDouble() + "%");
                }
            }
            // 流量转换单位设置成字符串
            flow.setAppFlow(flow.getAppFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getAppFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("flowTop10", top10PageList);
        // 获取列表数据总数量
        listPages.put("total", resPageList.size());
        // 列表数据分页
        List<FlowAnalysisApplyVo> finalResList = resPageList.size() == 0 ? Collections.emptyList() : resPageList.stream().skip((flowAnalysisFlowQuery.getPageNo() - 1) * flowAnalysisFlowQuery.getPageSize()).limit(flowAnalysisFlowQuery.getPageSize()).collect(Collectors.toList());
        finalResList.forEach(flow -> {
            // 设置端口名称，有多个时逗号分割
            if (StringUtils.isNotBlank(flow.getPortIds())) {
                List<String> portIds = Arrays.asList(flow.getPortIds().split(",")).stream().distinct().collect(Collectors.toList());
                List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
                portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
                flow.setPortName(String.join(",", portNames));
            }
            // 流量占比设置成字符串百分比
            if (flow.getAppRatioDouble() != null) {
                if (flow.getAppRatioDouble() == 0d) {
                    flow.setAppRatio("<0.01%");
                } else {
                    flow.setAppRatio(flow.getAppRatioDouble() + "%");
                }
            }
            // 流量转换单位设置成字符串
            flow.setAppFlow(flow.getAppFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getAppFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });

        listPages.put("records", finalResList);
        return listPages;
    }


    private Map<String, FlowAnalysisApplyVo> handleFlowAnalysisApplyVosCurr(Map<String, List<ApplicationMappingExpandedVo>> finalAppMap, List<SflowDataApply> applyList) {
        Map<String, FlowAnalysisApplyVo> flowAnalysisApplyVoMap = new HashMap<>();
        // 遍历申请列表
        for (SflowDataApply sflowDataVo : applyList) {
            String srcAppId = null != sflowDataVo.getAppIdSource() ? String.valueOf(sflowDataVo.getAppIdSource()) : "0"; // 默认应用ID
            String destAppId = null != sflowDataVo.getAppIdDest() ? String.valueOf(sflowDataVo.getAppIdDest()) : "0"; // 默认应用ID
            if (srcAppId.equals(destAppId)) {
                // 获取或创建 FlowAnalysisApplyVo 对象
                updateFlowAnalysisApplyVo(flowAnalysisApplyVoMap, sflowDataVo, destAppId);
            } else {
                if (("0").equals(srcAppId) && !("0").equals(destAppId)) {
                    updateFlowAnalysisApplyVo(flowAnalysisApplyVoMap, sflowDataVo, destAppId);
                } else if (!("0").equals(srcAppId) && ("0").equals(destAppId)) {
                    updateFlowAnalysisApplyVo(flowAnalysisApplyVoMap, sflowDataVo, srcAppId);
                } else {
                    updateFlowAnalysisApplyVo(flowAnalysisApplyVoMap, sflowDataVo, srcAppId);
                    updateFlowAnalysisApplyVo(flowAnalysisApplyVoMap, sflowDataVo, destAppId);
                }
            }
        }
        return flowAnalysisApplyVoMap;
    }

    private void updateFlowAnalysisApplyVo(Map<String, FlowAnalysisApplyVo> flowAnalysisApplyVoMap, SflowDataApply sflowDataVo, String appId) {
        FlowAnalysisApplyVo flowAnalysisApplyVo = flowAnalysisApplyVoMap.get(appId);
        if (null != flowAnalysisApplyVo) {
            flowAnalysisApplyVo.setAppFlowDouble(sflowDataVo.getPackageSize() + flowAnalysisApplyVo.getAppFlowDouble());
            if (StringUtils.isNotBlank(sflowDataVo.getPortIds())) {
                if (StringUtils.isNotBlank(flowAnalysisApplyVo.getPortIds())) {
                    flowAnalysisApplyVo.setPortIds(sflowDataVo.getPortIds() + "," + flowAnalysisApplyVo.getPortIds());
                } else {
                    flowAnalysisApplyVo.setPortIds(sflowDataVo.getPortIds());
                }
            }
        } else {
            FlowAnalysisApplyVo newFlowAnalysisApplyVo = new FlowAnalysisApplyVo();
            newFlowAnalysisApplyVo.setAppId(appId);
            newFlowAnalysisApplyVo.setAppFlowDouble(sflowDataVo.getPackageSize());
            newFlowAnalysisApplyVo.setPortIds(sflowDataVo.getPortIds());
            flowAnalysisApplyVoMap.put(appId, newFlowAnalysisApplyVo);
        }
    }

    // 提取的方法：根据IP列表找到对应的应用ID
    private String findAppIdForIp(List<ApplicationMappingExpandedVo> ipApps, long lastSrcIpVal) {
        for (ApplicationMappingExpandedVo ipApp : ipApps) {
            if (lastSrcIpVal >= ipApp.getLastIpMin() && ipApp.getLastIpMax() >= lastSrcIpVal) {
                return ipApp.getParentId();
            }
        }
        return "0";
    }

    /**
     * 处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
     *
     * @param flowAnalysisFlowQuery
     * @throws ParseException
     */
    private void handleFlowAnalysisFlowQueryStartTimeAndEndTime(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        flowAnalysisFlowQuery.setQueryOldHour(false);//是否查询当前天当前小时的之前小时
        flowAnalysisFlowQuery.setQueryOldDay(false);//是否查询当前天的之前的天数
        flowAnalysisFlowQuery.setQueryCurrDay(false);//是否查询当前天
        //1处理当前天凌晨到之前天开始结束时间
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 0, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime());
        long endTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime());
        if (startTime < tDaysTime) {
            flowAnalysisFlowQuery.setQueryOldDay(true);
        }
        if (endTime > tDaysTime) {
            flowAnalysisFlowQuery.setQueryCurrDay(true);
        }
        if (flowAnalysisFlowQuery.getQueryOldDay()) {
            oldStartTime = startTime;
        } else {
            oldStartTime = Math.min(tDaysTime, endTime);
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        flowAnalysisFlowQuery.setStartTimeLongOldDay(oldStartTime);
        flowAnalysisFlowQuery.setEndTimeLongOldDay(oldEndTime);

        //处理查询包含当前天
        if (flowAnalysisFlowQuery.getQueryCurrDay()) {
            //2处理当前天当前小时的开始结束时间
            SimpleDateFormat currDayHourSdf = new SimpleDateFormat("yyyy-MM-dd HH:00:00");
            //处理当前时间
            Calendar currDayHourStartTimeCal = Calendar.getInstance();
            currDayHourStartTimeCal.setTime(currDayHourSdf.parse(currDayHourSdf.format(new Date())));
            if (currDayHourStartTimeCal.get(Calendar.HOUR_OF_DAY) > 0) {
                currDayHourStartTimeCal.add(Calendar.HOUR_OF_DAY, -1);
            }
            int hourCount = currDayHourStartTimeCal.get(Calendar.HOUR_OF_DAY);
            if (hourCount > 0) {
                flowAnalysisFlowQuery.setQueryOldHour(true);
            }
            Long startTimeLongCurrHour = currDayHourStartTimeCal.getTimeInMillis() / 1000;
            flowAnalysisFlowQuery.setStartTimeLong(startTimeLongCurrHour);
            //处理结束时间
            SimpleDateFormat currDayHourSdf2 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Calendar currDayHourEndTimeCal = Calendar.getInstance();
            currDayHourEndTimeCal.setTime(currDayHourSdf2.parse(currDayHourSdf2.format(DateUtil.parseFromTime(flowAnalysisFlowQuery.getEndTime()))));
            Long endTimeLongCurrHour = currDayHourEndTimeCal.getTimeInMillis() / 1000;
            flowAnalysisFlowQuery.setEndTimeLong(endTimeLongCurrHour);

            //3处理当前天凌晨到当前小时得开始结束时间
            SimpleDateFormat sdf3 = new SimpleDateFormat("yyyy-MM-dd 00:00:00");
            Calendar cal3 = Calendar.getInstance();
            cal3.setTime(sdf3.parse(sdf3.format(new Date())));
            flowAnalysisFlowQuery.setStartTimeLongOldHour(cal3.getTimeInMillis() / 1000);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(startTimeLongCurrHour);
        } else {
            flowAnalysisFlowQuery.setEndTimeLongOldDay(oldEndTime + 1);
        }
    }

    private void handleFlowAnalysisFlowQueryStartTimeAndEndTimeTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        if(StringUtils.isBlank(flowAnalysisFlowQuery.getStartTime()) || StringUtils.isBlank(flowAnalysisFlowQuery.getEndTime())){
            flowAnalysisFlowQuery.setOriginalStartTimeLong(0l);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0l);
            flowAnalysisFlowQuery.setStartTimeLong(0l);
            flowAnalysisFlowQuery.setEndTimeLong(0l);
        }
        // 获取传入的开始和结束时间戳
        long startTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime());
        long endTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime());
        if(startTime>=endTime){
            flowAnalysisFlowQuery.setOriginalStartTimeLong(0l);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0l);
            flowAnalysisFlowQuery.setStartTimeLong(0l);
            flowAnalysisFlowQuery.setEndTimeLong(0l);
        }
        // 获取当前时间
        Calendar now = Calendar.getInstance();
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        // 获取当前时间的前一个小时
        Calendar prevHour = (Calendar)now.clone();
        prevHour.add(Calendar.HOUR_OF_DAY, -1);

        long currentHourTime = now.getTimeInMillis() / 1000;
        long prevHourTime = prevHour.getTimeInMillis() / 1000;

        // 如果查询结束时间在当前时间之前
        if(endTime < currentHourTime) {
            flowAnalysisFlowQuery.setOriginalStartTimeLong(0l);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0l);
            flowAnalysisFlowQuery.setStartTimeLong(startTime);
            flowAnalysisFlowQuery.setEndTimeLong(endTime);
        }
        // 如果查询结束时间大于等于当前时间
        else {
            // 如果查询开始时间小于当前时间的前一个小时
            if(startTime < prevHourTime) {
                flowAnalysisFlowQuery.setOriginalStartTimeLong(startTime);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(prevHourTime);
                flowAnalysisFlowQuery.setStartTimeLong(prevHourTime);
                flowAnalysisFlowQuery.setEndTimeLong(endTime);
            }
            // 如果查询开始时间大于等于当前时间的前一个小时
            else {
                flowAnalysisFlowQuery.setOriginalStartTimeLong(0l);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(0l);
                flowAnalysisFlowQuery.setStartTimeLong(startTime);
                flowAnalysisFlowQuery.setEndTimeLong(endTime);
            }
        }
    }


    private void handleFlowAnalysisFlowQueryStartTimeAndEndTimeTempTwo(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        // 1. 参数有效性检查
        if (StringUtils.isBlank(flowAnalysisFlowQuery.getStartTime())
                || StringUtils.isBlank(flowAnalysisFlowQuery.getEndTime())) {
            flowAnalysisFlowQuery.setStartTimeLong(0L);
            flowAnalysisFlowQuery.setEndTimeLong(0L);
            flowAnalysisFlowQuery.setStartTimeLongOldDay(0L);
            flowAnalysisFlowQuery.setEndTimeLongOldDay(0L);
            flowAnalysisFlowQuery.setStartTimeLongOldHour(0L);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0L);
            return;
        }

        // 2. 获取查询时间戳
        long startTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime());
        long endTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime());

        if (startTime >= endTime) {
            flowAnalysisFlowQuery.setStartTimeLong(0L);
            flowAnalysisFlowQuery.setEndTimeLong(0L);
            flowAnalysisFlowQuery.setStartTimeLongOldDay(0L);
            flowAnalysisFlowQuery.setEndTimeLongOldDay(0L);
            flowAnalysisFlowQuery.setStartTimeLongOldHour(0L);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0L);
            return;
        }
        flowAnalysisFlowQuery.setQueryOldHour(true);//是否查询当前天当前小时的之前小时
        flowAnalysisFlowQuery.setQueryOldDay(true);//是否查询当前天的之前的天数
        flowAnalysisFlowQuery.setQueryCurrDay(true);//是否查询当前天
        // 3. 获取当前时间及关键时间点
        Calendar now = Calendar.getInstance();
        now.set(Calendar.MINUTE, 0);
        now.set(Calendar.SECOND, 0);
        now.set(Calendar.MILLISECOND, 0);

        // 获取当天0点时间
        Calendar todayStart = (Calendar)now.clone();
        todayStart.set(Calendar.HOUR_OF_DAY, 0);
        todayStart.set(Calendar.MINUTE, 0);

        // 获取当前时间的前一小时(14:41:00)
        Calendar prevHour = (Calendar)now.clone();
        prevHour.add(Calendar.HOUR_OF_DAY, -1);

        long todayStartTime = todayStart.getTimeInMillis() / 1000;
        long currentTime = now.getTimeInMillis() / 1000;
        long prevHourTime = prevHour.getTimeInMillis() / 1000;

        // 4. 根据时间范围设置参数
        if (endTime <= todayStartTime) {
            // 场景1: 查询范围在今天之前
            flowAnalysisFlowQuery.setStartTimeLong(0L);
            flowAnalysisFlowQuery.setEndTimeLong(0L);
            flowAnalysisFlowQuery.setStartTimeLongOldDay(startTime);
            flowAnalysisFlowQuery.setEndTimeLongOldDay(endTime);
            flowAnalysisFlowQuery.setStartTimeLongOldHour(0L);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0L);
        } else if (endTime <= prevHourTime) {
            // 场景2: 查询结束时间在当天但小于等于前一小时
            if (startTime < todayStartTime) {
                // 跨天查询
                flowAnalysisFlowQuery.setStartTimeLong(0L);
                flowAnalysisFlowQuery.setEndTimeLong(0L);
                flowAnalysisFlowQuery.setStartTimeLongOldDay(startTime);
                flowAnalysisFlowQuery.setEndTimeLongOldDay(todayStartTime);
                flowAnalysisFlowQuery.setStartTimeLongOldHour(todayStartTime);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(endTime);
            } else {
                // 当天内早时段查询
                flowAnalysisFlowQuery.setStartTimeLong(0L);
                flowAnalysisFlowQuery.setEndTimeLong(0L);
                flowAnalysisFlowQuery.setStartTimeLongOldDay(0L);
                flowAnalysisFlowQuery.setEndTimeLongOldDay(0L);
                flowAnalysisFlowQuery.setStartTimeLongOldHour(startTime);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(endTime);
            }
        } else {
            // 场景3: 查询包含当前小时及之后的时间
            if (startTime >= prevHourTime) {
                // 纯实时数据
                flowAnalysisFlowQuery.setStartTimeLong(startTime);
                flowAnalysisFlowQuery.setEndTimeLong(endTime);
                flowAnalysisFlowQuery.setStartTimeLongOldDay(0L);
                flowAnalysisFlowQuery.setEndTimeLongOldDay(0L);
                flowAnalysisFlowQuery.setStartTimeLongOldHour(0L);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(0L);
            } else if (startTime < todayStartTime) {
                // 历史+当天+实时数据
                flowAnalysisFlowQuery.setStartTimeLong(prevHourTime);
                flowAnalysisFlowQuery.setEndTimeLong(endTime);
                flowAnalysisFlowQuery.setStartTimeLongOldDay(startTime);
                flowAnalysisFlowQuery.setEndTimeLongOldDay(todayStartTime);
                flowAnalysisFlowQuery.setStartTimeLongOldHour(todayStartTime);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(prevHourTime);
            } else {
                // 当天+实时数据
                flowAnalysisFlowQuery.setStartTimeLong(prevHourTime);
                flowAnalysisFlowQuery.setEndTimeLong(endTime);
                flowAnalysisFlowQuery.setStartTimeLongOldDay(0L);
                flowAnalysisFlowQuery.setEndTimeLongOldDay(0L);
                flowAnalysisFlowQuery.setStartTimeLongOldHour(startTime);
                flowAnalysisFlowQuery.setEndTimeLongOldHour(prevHourTime);
            }
        }
    }

    @Override
    public Map<String, Object> getPageSourceList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", flowAnalysisFlowQuery.getPageSize());
        listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
        listPages.put("current", flowAnalysisFlowQuery.getPageNo());
        listPages.put("records", new ArrayList<>());
        listPages.put("flowTop10", new ArrayList<>());
        //处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
        handleFlowAnalysisFlowQueryStartTimeAndEndTimeTemp(flowAnalysisFlowQuery);
        /*handleFlowAnalysisFlowQueryStartTimeAndEndTime(flowAnalysisFlowQuery);
        handelStartEndTimeZero(flowAnalysisFlowQuery);*/
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        /*long startTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime());
        flowAnalysisFlowQuery.setOriginalStartTimeLong(startTime);*/
        // 自定义线程池
        ExecutorService executor = TreadPoolUtil.getInstance().getExecutor();
        // 并行查询：设备接口名称
        CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
            try {
                List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
                return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
            } catch (Exception e) {
                throw new RuntimeException("查询设备接口失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new HashMap<>();
        });
        // 并行查询：获取所有的源ip流量数据
        //查询分页条数
        CompletableFuture<List<FlowAnalysisSourceVo>> sourcePageListPageFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*List<FlowAnalysisSourceVo> pageFlowAnalysisSourceVos = flowAnalysisClickDao.findSflowDataSourceIpUnionList(flowAnalysisFlowQuery);*/
                List<FlowAnalysisSourceVo> pageFlowAnalysisSourceVos = flowAnalysisClickDao.findSflowDataSourceIpUnionListTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("all查询流量分析列表数据时长=" + (f - e));
                return pageFlowAnalysisSourceVos;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //查询top
        CompletableFuture<List<FlowAnalysisSourceVo>> sourcePageListTop9Future = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*List<FlowAnalysisSourceVo> top10FlowAnalysisSourceVos = flowAnalysisClickDao.findSflowDataSourceIpTopList(flowAnalysisFlowQuery);*/
                List<FlowAnalysisSourceVo> top10FlowAnalysisSourceVos = flowAnalysisClickDao.findSflowDataSourceIpTopListTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("Top查询流量分析列表数据时长=" + (f - e));
                return top10FlowAnalysisSourceVos;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //查询总流量
        CompletableFuture<Double> sourceTotalFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*Double flowAnalysisSourceTotel = flowAnalysisClickDao.findSflowDataSourceIpTotal(flowAnalysisFlowQuery);*/
                Double flowAnalysisSourceTotel = flowAnalysisClickDao.findSflowDataSourceIpTotalTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("total查询流量分析列表数据时长=" + (f - e));
                return flowAnalysisSourceTotel;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return 0d;
        });
        //查询数量
        CompletableFuture<Double> sourceTotalCountFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*Double flowAnalysisSourceTotalCount = flowAnalysisClickDao.findSflowDataSourceIpTotalCount(flowAnalysisFlowQuery);*/
                Double flowAnalysisSourceTotalCount = flowAnalysisClickDao.findSflowDataSourceIpTotalCountTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("count查询流量分析列表数据时长=" + (f - e));
                return flowAnalysisSourceTotalCount;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return 0d;
        });

        // 等待所有任务完成
        Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
        List<FlowAnalysisSourceVo> sourcePageList = sourcePageListPageFuture.join();
        List<FlowAnalysisSourceVo> sourcePageTop9List = sourcePageListTop9Future.join();
        Double flowAnalysisSourceTotel = sourceTotalFuture.join();
        Double flowAnalysisSourceCount = sourceTotalCountFuture.join();
        // 关闭线程池
        executor.shutdown();

        // 根据源ip的值排序，取排名前十个的数据
        List<FlowAnalysisSourceVo> top10PageList = new ArrayList<>();
        sourcePageTop9List.forEach(flow -> {
            // 处理百分比，保留两位小数
            double appRatioDouble = (flow.getSrcIpFlowDouble() / flowAnalysisSourceTotel) * 100;
            flow.setSrcIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        });
        if (sourcePageTop9List.size() >= 9) {//当排行榜超过十个时，把第9个之后的数据设置成其他
            top10PageList = sourcePageTop9List.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).limit(9).collect(Collectors.toList());
            Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getSrcIpFlowDouble() != null && flow.getSrcIpFlowDouble() > 0).mapToDouble(FlowAnalysisSourceVo::getSrcIpFlowDouble).sum();
            FlowAnalysisSourceVo otherFlowAnalysisApplyVo = new FlowAnalysisSourceVo();
            // 处理百分比，保留两位小数
            double top10AppFlow = flowAnalysisSourceTotel - top9TotalAppFlow;
            double appRatioDouble = (top10AppFlow / flowAnalysisSourceTotel) * 100;
            otherFlowAnalysisApplyVo.setSrcIpFlowDouble(top10AppFlow);
            otherFlowAnalysisApplyVo.setSrcIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            otherFlowAnalysisApplyVo.setSrcIp(localeMessage.getMessage("flowanalysis.other"));
            top10PageList.add(otherFlowAnalysisApplyVo);
            top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).collect(Collectors.toList());
        } else {
            top10PageList = sourcePageTop9List.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).limit(10).collect(Collectors.toList());
        }
        top10PageList.forEach(flow -> {
            // 流量占比设置成字符串百分比
            if (flow.getSrcIpRatioDouble() != null) {
                flow.setSrcIpRatio(flow.getSrcIpRatioDouble() + "%");
            }
            // 流量转换单位设置成字符串
            flow.setSrcIpFlow(flow.getSrcIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getSrcIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("flowTop10", top10PageList);
        // 获取列表数据总数量
        listPages.put("total", flowAnalysisSourceCount);
        // 列表数据分页
        sourcePageList.forEach(flow -> {
            // 处理百分比，保留两位小数
            double appRatioDouble = (flow.getSrcIpFlowDouble() / flowAnalysisSourceTotel) * 100;
            flow.setSrcIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            // 设置端口名称，有多个时逗号分割
            if (StringUtils.isNotBlank(flow.getPortIds())) {
                List<String> portIds = Arrays.asList(flow.getPortIds().split(","));
                List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
                portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
                flow.setPortName(String.join(",", portNames));
            }
            // 流量占比设置成字符串百分比
            if (flow.getSrcIpRatioDouble() != null) {
                flow.setSrcIpRatio(flow.getSrcIpRatioDouble() + "%");
            }
            // 流量转换单位设置成字符串
            flow.setSrcIpFlow(flow.getSrcIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getSrcIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("records", sourcePageList);
        return listPages;
    }

	/*@Override
	public Map<String, Object> getPageSourceList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
		Map<String, Object> listPages = new HashMap<>(12);
		listPages.put("total", 0);
		listPages.put("size", flowAnalysisFlowQuery.getPageSize());
		listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
		listPages.put("current", flowAnalysisFlowQuery.getPageNo());
		listPages.put("records", new ArrayList<>());
		listPages.put("flowTop10", new ArrayList<>());
		//处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
		handleFlowAnalysisFlowQueryStartTimeAndEndTime(flowAnalysisFlowQuery);
		// 设置表名
		String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
		flowAnalysisFlowQuery.setTableName(tableName);
		// 自定义线程池
		ExecutorService executor = Executors.newFixedThreadPool(5);
		// 并行查询：设备接口名称
		CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
			try {
				List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
				return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
			} catch (Exception e) {
				throw new RuntimeException("查询设备接口失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new HashMap<>();
		});
		// 并行查询：获取所有的源ip流量数据
		//1当前天当前小时-当前小时的下一个小时的开始结束时间
		CompletableFuture<List<FlowAnalysisSourceVo>> applyPageListCurrHourFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long a = System.currentTimeMillis();
				List<FlowAnalysisSourceVo> currHourFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryCurrDay()){
					currHourFlowAnalysisApplyVos = flowAnalysisClickDao.getPageSourceList(flowAnalysisFlowQuery);
				}
				long b = System.currentTimeMillis();
				logger.info("当前俩个小时-查询流量分析列表数据时长=" + (b - a) );
				return currHourFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询源数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		//2当前天当天小时-当前天凌晨的开始结束时间
		CompletableFuture<List<FlowAnalysisSourceVo>> applyPageListOldHourFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long c = System.currentTimeMillis();
				List<FlowAnalysisSourceVo> oldHourFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryCurrDay() && flowAnalysisFlowQuery.getQueryOldHour()){
					oldHourFlowAnalysisApplyVos = flowAnalysisClickDao.findIpPageSourceOldHourList(flowAnalysisFlowQuery);
				}
				long d = System.currentTimeMillis();
				logger.info("当前天之前小时-查询流量分析列表数据时长=" + (d - c) );
				return oldHourFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询源数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		//3当前天之前的天-当前天凌晨的开始结束时间
		CompletableFuture<List<FlowAnalysisSourceVo>> applyPageListOldDayFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisSourceVo> oldDayFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryOldDay()){
					oldDayFlowAnalysisApplyVos = flowAnalysisClickDao.findIpPageSourceOldDayList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("之前天-查询流量分析列表数据时长=" + (f - e) );
				return oldDayFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询源数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});

		// 等待所有任务完成
		Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
		List<FlowAnalysisSourceVo> applyPageCurrHourList = applyPageListCurrHourFuture.join();
		List<FlowAnalysisSourceVo> applyPageOldHourList = applyPageListOldHourFuture.join();
		List<FlowAnalysisSourceVo> applyPageOldDayList = applyPageListOldDayFuture.join();
		// 关闭线程池
		executor.shutdown();
		//处理数据拼接
		List<FlowAnalysisSourceVo> newList = new ArrayList<>(applyPageCurrHourList);
		Map<String, List<FlowAnalysisSourceVo>> infoMap = newList.stream().collect(Collectors.groupingBy(FlowAnalysisSourceVo::getSrcIp));
		if(!CollectionUtils.isEmpty(applyPageOldHourList)){
			for (FlowAnalysisSourceVo oldHourFlowAnalysisApplyVo : applyPageOldHourList) {
				String appId = oldHourFlowAnalysisApplyVo.getSrcIp();
				if (!infoMap.containsKey(appId)) {
					FlowAnalysisSourceVo newInfo = new FlowAnalysisSourceVo();
					newInfo.setSrcIp(appId);
					newInfo.setSrcIpFlowDouble(0d);
					newInfo.setPortIds("");
					infoMap.put(appId, Collections.singletonList(newInfo));
					applyPageCurrHourList.add(newInfo);
				}
				FlowAnalysisSourceVo info = infoMap.get(appId).get(0);
				info.setPortIds(info.getPortIds()+","+oldHourFlowAnalysisApplyVo.getPortIds());
				info.setSrcIpFlowDouble(info.getSrcIpFlowDouble()+oldHourFlowAnalysisApplyVo.getSrcIpFlowDouble());
			}
		}
		if(!CollectionUtils.isEmpty(applyPageOldDayList)){
			for (FlowAnalysisSourceVo oldDayFlowAnalysisApplyVo : applyPageOldDayList) {
				String appId = oldDayFlowAnalysisApplyVo.getSrcIp();
				if (!infoMap.containsKey(appId)) {
					FlowAnalysisSourceVo newInfo = new FlowAnalysisSourceVo();
					newInfo.setSrcIp(appId);
					newInfo.setSrcIpFlowDouble(0d);
					newInfo.setPortIds("");
					infoMap.put(appId, Collections.singletonList(newInfo));
					applyPageCurrHourList.add(newInfo);
				}
				FlowAnalysisSourceVo info = infoMap.get(appId).get(0);
				info.setPortIds(info.getPortIds()+","+oldDayFlowAnalysisApplyVo.getPortIds());
				info.setSrcIpFlowDouble(info.getSrcIpFlowDouble()+oldDayFlowAnalysisApplyVo.getSrcIpFlowDouble());
			}
		}
		List<FlowAnalysisSourceVo> applyPageList = new ArrayList<>();
		applyPageList.addAll(applyPageCurrHourList);
		// 获取源ip的所有流量总值
		Double totalAppFlow = applyPageList.stream().filter(flow -> flow != null && flow.getSrcIpFlowDouble() != null && flow.getSrcIpFlowDouble() > 0).mapToDouble(FlowAnalysisSourceVo::getSrcIpFlowDouble).sum();
		List<FlowAnalysisSourceVo> resPageList = new ArrayList<>();
		// 处理源ip百分比
		applyPageList.forEach(flow -> {
			// 处理百分比，保留两位小数
			double appRatioDouble = (flow.getSrcIpFlowDouble() / totalAppFlow) * 100;
			flow.setSrcIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
			// 关键词查询过滤
			if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getKeyWords())) {
				if (flow.getSrcIp().contains(flowAnalysisFlowQuery.getKeyWords())) {
					resPageList.add(flow);
				}
			} else {
				resPageList.add(flow);
			}
		});

		// 根据源ip的值排序，取排名前十个的数据
		List<FlowAnalysisSourceVo> top10PageList = new ArrayList<>();
		if(!CollectionUtils.isEmpty(applyPageList) && applyPageList.size()>10){//当排行榜超过十个时，把第9个之后的数据设置成其他
			top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).limit(9).collect(Collectors.toList());
			Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getSrcIpFlowDouble() != null && flow.getSrcIpFlowDouble() > 0).mapToDouble(FlowAnalysisSourceVo::getSrcIpFlowDouble).sum();
			FlowAnalysisSourceVo otherFlowAnalysisApplyVo = new FlowAnalysisSourceVo();
			// 处理百分比，保留两位小数
			double top10AppFlow = totalAppFlow-top9TotalAppFlow;
			double appRatioDouble = (top10AppFlow / totalAppFlow) * 100;
			otherFlowAnalysisApplyVo.setSrcIpFlowDouble(top10AppFlow);
			otherFlowAnalysisApplyVo.setSrcIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
			otherFlowAnalysisApplyVo.setSrcIp(localeMessage.getMessage("flowanalysis.other"));
			top10PageList.add(otherFlowAnalysisApplyVo);
			top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).collect(Collectors.toList());
		}else{
			top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).limit(10).collect(Collectors.toList());
		}
//		List<FlowAnalysisSourceVo> top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getSrcIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getSrcIpRatioDouble(), o1.getSrcIpRatioDouble())).limit(10).collect(Collectors.toList());
		top10PageList.forEach(flow->{
			// 流量占比设置成字符串百分比
			if (flow.getSrcIpRatioDouble() != null) {
				flow.setSrcIpRatio(flow.getSrcIpRatioDouble() + "%");
			}
			// 流量转换单位设置成字符串
			flow.setSrcIpFlow(flow.getSrcIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getSrcIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
		});
		listPages.put("flowTop10", top10PageList);
		// 获取列表数据总数量
		listPages.put("total", resPageList.size());
		// 列表数据分页
		List<FlowAnalysisSourceVo> finalResList = resPageList.size() == 0 ? Collections.emptyList() : resPageList.stream().skip((flowAnalysisFlowQuery.getPageNo() - 1) * flowAnalysisFlowQuery.getPageSize()).limit(flowAnalysisFlowQuery.getPageSize()).collect(Collectors.toList());
		finalResList.forEach(flow -> {
			// 设置端口名称，有多个时逗号分割
			if (StringUtils.isNotBlank(flow.getPortIds())) {
				List<String> portIds = Arrays.asList(flow.getPortIds().split(","));
				List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
				portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
				flow.setPortName(String.join(",", portNames));
			}
			// 流量占比设置成字符串百分比
			if (flow.getSrcIpRatioDouble() != null) {
				flow.setSrcIpRatio(flow.getSrcIpRatioDouble() + "%");
			}
			// 流量转换单位设置成字符串
			flow.setSrcIpFlow(flow.getSrcIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getSrcIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
		});
		listPages.put("records", finalResList);
		return listPages;
	}*/


    @Override
    public Map<String, Object> getPageDestList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", flowAnalysisFlowQuery.getPageSize());
        listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
        listPages.put("current", flowAnalysisFlowQuery.getPageNo());
        listPages.put("records", new ArrayList<>());
        listPages.put("flowTop10", new ArrayList<>());
        //处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
        handleFlowAnalysisFlowQueryStartTimeAndEndTimeTemp(flowAnalysisFlowQuery);
        /*handleFlowAnalysisFlowQueryStartTimeAndEndTime(flowAnalysisFlowQuery);
        handelStartEndTimeZero(flowAnalysisFlowQuery);*/
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        /*long startTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime());
        flowAnalysisFlowQuery.setOriginalStartTimeLong(startTime);*/
        // 自定义线程池
        ExecutorService executor = TreadPoolUtil.getInstance().getExecutor();
        // 并行查询：设备接口名称
        CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
            try {
                List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
                return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
            } catch (Exception e) {
                throw new RuntimeException("查询设备接口失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new HashMap<>();
        });
        // 并行查询：获取所有的源ip流量数据
        //查询分页条数
        CompletableFuture<List<FlowAnalysisDestVo>> destPageListPageFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*List<FlowAnalysisDestVo> pageFlowAnalysisDestVos = flowAnalysisClickDao.findSflowDataDestIpUnionList(flowAnalysisFlowQuery);*/
                List<FlowAnalysisDestVo> pageFlowAnalysisDestVos = flowAnalysisClickDao.findSflowDataDestIpUnionListTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("all查询流量分析列表数据时长=" + (f - e));
                return pageFlowAnalysisDestVos;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //查询top
        CompletableFuture<List<FlowAnalysisDestVo>> destPageListTop9Future = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*List<FlowAnalysisDestVo> top10FlowAnalysisDestVos = flowAnalysisClickDao.findSflowDataDestIpTopList(flowAnalysisFlowQuery);*/
                List<FlowAnalysisDestVo> top10FlowAnalysisDestVos = flowAnalysisClickDao.findSflowDataDestIpTopListTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("Top查询流量分析列表数据时长=" + (f - e));
                return top10FlowAnalysisDestVos;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //查询总流量
        CompletableFuture<Double> destTotalFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*Double flowAnalysisDestTotel = flowAnalysisClickDao.findSflowDataDestIpTotal(flowAnalysisFlowQuery);*/
                Double flowAnalysisDestTotel = flowAnalysisClickDao.findSflowDataDestIpTotalTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("total查询流量分析列表数据时长=" + (f - e));
                return flowAnalysisDestTotel;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return 0d;
        });
        //查询数量
        CompletableFuture<Double> destTotalCountFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*Double flowAnalysisDestTotalCount = flowAnalysisClickDao.findSflowDataDestIpTotalCount(flowAnalysisFlowQuery);*/
                Double flowAnalysisDestTotalCount = flowAnalysisClickDao.findSflowDataDestIpTotalCountTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("count查询流量分析列表数据时长=" + (f - e));
                return flowAnalysisDestTotalCount;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return 0d;
        });
        // 等待所有任务完成
        Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
        List<FlowAnalysisDestVo> destPageList = destPageListPageFuture.join();
        List<FlowAnalysisDestVo> destPageTop9List = destPageListTop9Future.join();
        Double flowAnalysisDestTotel = destTotalFuture.join();
        Double flowAnalysisDestCount = destTotalCountFuture.join();
        // 关闭线程池
        executor.shutdown();

        // 根据源ip的值排序，取排名前十个的数据
        List<FlowAnalysisDestVo> top10PageList = new ArrayList<>();
        // 处理源ip百分比
        destPageTop9List.forEach(flow -> {
            // 处理百分比，保留两位小数
            double appRatioDouble = (flow.getDestIpFlowDouble() / flowAnalysisDestTotel) * 100;
            flow.setDestIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        });
        if (destPageTop9List.size() >= 9) {//当排行榜超过十个时，把第9个之后的数据设置成其他
            top10PageList = destPageTop9List.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).limit(9).collect(Collectors.toList());
            Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getDestIpFlowDouble() != null && flow.getDestIpFlowDouble() > 0).mapToDouble(FlowAnalysisDestVo::getDestIpFlowDouble).sum();
            FlowAnalysisDestVo otherFlowAnalysisApplyVo = new FlowAnalysisDestVo();
            // 处理百分比，保留两位小数
            double top10AppFlow = flowAnalysisDestTotel - top9TotalAppFlow;
            double appRatioDouble = (top10AppFlow / flowAnalysisDestTotel) * 100;
            otherFlowAnalysisApplyVo.setDestIpFlowDouble(top10AppFlow);
            otherFlowAnalysisApplyVo.setDestIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            otherFlowAnalysisApplyVo.setDestIp(localeMessage.getMessage("flowanalysis.other"));
            top10PageList.add(otherFlowAnalysisApplyVo);
            top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).collect(Collectors.toList());
        } else {
            top10PageList = destPageTop9List.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).limit(10).collect(Collectors.toList());
        }
        //List<FlowAnalysisDestVo> top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).limit(10).collect(Collectors.toList());
        top10PageList.forEach(flow -> {
            // 流量占比设置成字符串百分比
            if (flow.getDestIpRatioDouble() != null) {
                flow.setDestIpRatio(flow.getDestIpRatioDouble() + "%");
            }
            // 流量转换单位设置成字符串
            flow.setDestIpFlow(flow.getDestIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDestIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("flowTop10", top10PageList);
        // 获取列表数据总数量
        listPages.put("total", flowAnalysisDestCount);
        // 列表数据分页
        destPageList.forEach(flow -> {
            // 处理百分比，保留两位小数
            double appRatioDouble = (flow.getDestIpFlowDouble() / flowAnalysisDestTotel) * 100;
            flow.setDestIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            // 设置端口名称，有多个时逗号分割
            if (StringUtils.isNotBlank(flow.getPortIds())) {
                List<String> portIds = Arrays.asList(flow.getPortIds().split(","));
                List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
                portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
                flow.setPortName(String.join(",", portNames));
            }
            // 流量占比设置成字符串百分比
            if (flow.getDestIpRatioDouble() != null) {
                flow.setDestIpRatio(flow.getDestIpRatioDouble() + "%");
            }
            // 流量转换单位设置成字符串
            flow.setDestIpFlow(flow.getDestIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDestIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("records", destPageList);
        return listPages;
    }
	/*@Override
	public Map<String, Object> getPageDestList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
		Map<String, Object> listPages = new HashMap<>(12);
		listPages.put("total", 0);
		listPages.put("size", flowAnalysisFlowQuery.getPageSize());
		listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
		listPages.put("current", flowAnalysisFlowQuery.getPageNo());
		listPages.put("records", new ArrayList<>());
		listPages.put("flowTop10", new ArrayList<>());
		//处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
		handleFlowAnalysisFlowQueryStartTimeAndEndTime(flowAnalysisFlowQuery);
		// 设置表名
		String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
		flowAnalysisFlowQuery.setTableName(tableName);
		// 自定义线程池
		ExecutorService executor = Executors.newFixedThreadPool(4);
		// 并行查询：设备接口名称
		CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
			try {
				List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
				return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
			} catch (Exception e) {
				throw new RuntimeException("查询设备接口失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new HashMap<>();
		});
		// 并行查询：获取所有的源ip流量数据
		//1当前天当前小时-当前小时的下一个小时的开始结束时间
		CompletableFuture<List<FlowAnalysisDestVo>> applyPageListCurrHourFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisDestVo> currHourFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryCurrDay()){
					currHourFlowAnalysisApplyVos = flowAnalysisClickDao.getPageDestList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("f查询流量分析列表数据时长=" + (f - e) );
				return currHourFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询目标数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		//2当前天当天小时-当前天凌晨的开始结束时间
		CompletableFuture<List<FlowAnalysisDestVo>> applyPageListOldHourFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisDestVo> oldHourFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryCurrDay() && flowAnalysisFlowQuery.getQueryOldHour()){
					oldHourFlowAnalysisApplyVos = flowAnalysisClickDao.findIpPageDestOldHourList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("f查询流量分析列表数据时长=" + (f - e) );
				return oldHourFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询目标数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		//3当前天之前的天-当前天凌晨的开始结束时间
		CompletableFuture<List<FlowAnalysisDestVo>> applyPageListOldDayFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisDestVo> oldDayFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryOldDay()){
					oldDayFlowAnalysisApplyVos = flowAnalysisClickDao.findIpPageDestOldDayList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("f查询流量分析列表数据时长=" + (f - e) );
				return oldDayFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询目标数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		// 等待所有任务完成
		Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
		List<FlowAnalysisDestVo> applyPageCurrHourList = applyPageListCurrHourFuture.join();
		List<FlowAnalysisDestVo> applyPageOldHourList = applyPageListOldHourFuture.join();
		List<FlowAnalysisDestVo> applyPageOldDayList = applyPageListOldDayFuture.join();
		// 关闭线程池
		executor.shutdown();
		//处理数据拼接
		List<FlowAnalysisDestVo> newList = new ArrayList<>(applyPageCurrHourList);
		Map<String, List<FlowAnalysisDestVo>> infoMap = newList.stream().collect(Collectors.groupingBy(FlowAnalysisDestVo::getDestIp));
		if(!CollectionUtils.isEmpty(applyPageOldHourList)){
			for (FlowAnalysisDestVo oldHourFlowAnalysisApplyVo : applyPageOldHourList) {
				String appId = oldHourFlowAnalysisApplyVo.getDestIp();
				if (!infoMap.containsKey(appId)) {
					FlowAnalysisDestVo newInfo = new FlowAnalysisDestVo();
					newInfo.setDestIp(appId);
					newInfo.setDestIpFlowDouble(0d);
					newInfo.setPortIds("");
					infoMap.put(appId, Collections.singletonList(newInfo));
					applyPageCurrHourList.add(newInfo);
				}
				FlowAnalysisDestVo info = infoMap.get(appId).get(0);
				info.setPortIds(info.getPortIds()+","+oldHourFlowAnalysisApplyVo.getPortIds());
				info.setDestIpFlowDouble(info.getDestIpFlowDouble()+oldHourFlowAnalysisApplyVo.getDestIpFlowDouble());
			}
		}
		if(!CollectionUtils.isEmpty(applyPageOldDayList)){
			for (FlowAnalysisDestVo oldDayFlowAnalysisApplyVo : applyPageOldDayList) {
				String appId = oldDayFlowAnalysisApplyVo.getDestIp();
				if (!infoMap.containsKey(appId)) {
					FlowAnalysisDestVo newInfo = new FlowAnalysisDestVo();
					newInfo.setDestIp(appId);
					newInfo.setDestIpFlowDouble(0d);
					newInfo.setPortIds("");
					infoMap.put(appId, Collections.singletonList(newInfo));
					applyPageCurrHourList.add(newInfo);
				}
				FlowAnalysisDestVo info = infoMap.get(appId).get(0);
				info.setPortIds(info.getPortIds()+","+oldDayFlowAnalysisApplyVo.getPortIds());
				info.setDestIpFlowDouble(info.getDestIpFlowDouble()+oldDayFlowAnalysisApplyVo.getDestIpFlowDouble());
			}
		}
		List<FlowAnalysisDestVo> applyPageList = new ArrayList<>();
		applyPageList.addAll(applyPageCurrHourList);

		// 获取源ip的所有流量总值
		Double totalAppFlow = applyPageList.stream().filter(flow -> flow != null && flow.getDestIpFlowDouble() != null && flow.getDestIpFlowDouble() > 0).mapToDouble(FlowAnalysisDestVo::getDestIpFlowDouble).sum();
		List<FlowAnalysisDestVo> resPageList = new ArrayList<>();
		// 处理源ip百分比
		applyPageList.forEach(flow -> {
			// 处理百分比，保留两位小数
			double appRatioDouble = (flow.getDestIpFlowDouble() / totalAppFlow) * 100;
			flow.setDestIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
			// 关键词查询过滤
			if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getKeyWords())) {
				if (flow.getDestIp().contains(flowAnalysisFlowQuery.getKeyWords())) {
					resPageList.add(flow);
				}
			} else {
				resPageList.add(flow);
			}
		});
		// 根据源ip的值排序，取排名前十个的数据
		List<FlowAnalysisDestVo> top10PageList = new ArrayList<>();
		if(!CollectionUtils.isEmpty(applyPageList) && applyPageList.size()>10){//当排行榜超过十个时，把第9个之后的数据设置成其他
			top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).limit(9).collect(Collectors.toList());
			Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getDestIpFlowDouble() != null && flow.getDestIpFlowDouble() > 0).mapToDouble(FlowAnalysisDestVo::getDestIpFlowDouble).sum();
			FlowAnalysisDestVo otherFlowAnalysisApplyVo = new FlowAnalysisDestVo();
			// 处理百分比，保留两位小数
			double top10AppFlow = totalAppFlow-top9TotalAppFlow;
			double appRatioDouble = (top10AppFlow / totalAppFlow) * 100;
			otherFlowAnalysisApplyVo.setDestIpFlowDouble(top10AppFlow);
			otherFlowAnalysisApplyVo.setDestIpRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
			otherFlowAnalysisApplyVo.setDestIp(localeMessage.getMessage("flowanalysis.other"));
			top10PageList.add(otherFlowAnalysisApplyVo);
			top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).collect(Collectors.toList());
		}else{
			top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).limit(10).collect(Collectors.toList());
		}
		//List<FlowAnalysisDestVo> top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDestIpRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDestIpRatioDouble(), o1.getDestIpRatioDouble())).limit(10).collect(Collectors.toList());
		top10PageList.forEach(flow->{
			// 流量占比设置成字符串百分比
			if (flow.getDestIpRatioDouble() != null) {
				flow.setDestIpRatio(flow.getDestIpRatioDouble() + "%");
			}
			// 流量转换单位设置成字符串
			flow.setDestIpFlow(flow.getDestIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDestIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
		});
		listPages.put("flowTop10", top10PageList);
		// 获取列表数据总数量
		listPages.put("total", resPageList.size());
		// 列表数据分页
		List<FlowAnalysisDestVo> finalResList = resPageList.size() == 0 ? Collections.emptyList() : resPageList.stream().skip((flowAnalysisFlowQuery.getPageNo() - 1) * flowAnalysisFlowQuery.getPageSize()).limit(flowAnalysisFlowQuery.getPageSize()).collect(Collectors.toList());
		finalResList.forEach(flow -> {
			// 设置端口名称，有多个时逗号分割
			if (StringUtils.isNotBlank(flow.getPortIds())) {
				List<String> portIds = Arrays.asList(flow.getPortIds().split(","));
				List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
				portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
				flow.setPortName(String.join(",", portNames));
			}
			// 流量占比设置成字符串百分比
			if (flow.getDestIpRatioDouble() != null) {
				flow.setDestIpRatio(flow.getDestIpRatioDouble() + "%");
			}
			// 流量转换单位设置成字符串
			flow.setDestIpFlow(flow.getDestIpFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDestIpFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
		});
		listPages.put("records", finalResList);
		return listPages;
	}*/


    @Override
    public Map<String, Object> getPageDialogList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", flowAnalysisFlowQuery.getPageSize());
        listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
        listPages.put("current", flowAnalysisFlowQuery.getPageNo());
        listPages.put("records", new ArrayList<>());
        listPages.put("flowTop10", new ArrayList<>());
        //处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
        handleFlowAnalysisFlowQueryStartTimeAndEndTimeTemp(flowAnalysisFlowQuery);
        /*handleFlowAnalysisFlowQueryStartTimeAndEndTime(flowAnalysisFlowQuery);
        handelStartEndTimeZero(flowAnalysisFlowQuery);*/
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getKeyWords())) {
            List<String> appIds = applicationMappingExpandedClickDao.findApplicationMappingByKeyWords(flowAnalysisFlowQuery.getKeyWords());
            flowAnalysisFlowQuery.setAppIds(appIds);
            flowAnalysisFlowQuery.setAppIdsRegex(generateAppIdsRegex(appIds));
        }
        /*long startTime = DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime());
        flowAnalysisFlowQuery.setOriginalStartTimeLong(startTime);*/
        // 自定义线程池
        ExecutorService executor = TreadPoolUtil.getInstance().getExecutor();
        // 并行查询：映射应用名称
        CompletableFuture<Map<String, String>> appNameFuture = CompletableFuture.supplyAsync(() -> {
            try {
                List<ApplicationMappingExpandedVo> applicationMappingExpandedVos = applicationMappingExpandedClickDao.findApplicationMappingExpandedVo();
                return applicationMappingExpandedVos.stream().collect(Collectors.toMap(ApplicationMappingExpandedVo::getId, ApplicationMappingExpandedVo::getName, (a, b) -> b));
            } catch (Exception e) {
                throw new RuntimeException("查询应用映射失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new HashMap<>();
        });
        // 并行查询：设备接口名称
        CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
            try {
                List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
                return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
            } catch (Exception e) {
                throw new RuntimeException("查询设备接口失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new HashMap<>();
        });
        // 并行查询：获取所有的会话流量数据
        //查询分页条数
        CompletableFuture<List<FlowAnalysisDialogVo>> applyPageListPageFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*List<FlowAnalysisDialogVo> pageFlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpUnionList(flowAnalysisFlowQuery);*/
                List<FlowAnalysisDialogVo> pageFlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpUnionListTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("all查询流量分析列表数据时长=" + (f - e));
                return pageFlowAnalysisApplyVos;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //查询top
        CompletableFuture<List<FlowAnalysisDialogVo>> applyPageListTop9Future = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*List<FlowAnalysisDialogVo> top10FlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpTopList(flowAnalysisFlowQuery);*/
                List<FlowAnalysisDialogVo> top10FlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpTopListTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("Top查询流量分析列表数据时长=" + (f - e));
                return top10FlowAnalysisApplyVos;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return new ArrayList<>();
        });
        //查询总流量
        CompletableFuture<Double> applyTotalFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*Double flowAnalysisApplyTotel = flowAnalysisClickDao.findSflowDataIpTotal(flowAnalysisFlowQuery);*/
                Double flowAnalysisApplyTotel = flowAnalysisClickDao.findSflowDataIpTotalTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("total查询流量分析列表数据时长=" + (f - e));
                return flowAnalysisApplyTotel;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return 0d;
        });
        //查询总条数
        CompletableFuture<Double> applyTotalCountFuture = CompletableFuture.supplyAsync(() -> {
            try {
                long e = System.currentTimeMillis();
                /*Double flowAnalysisApplyTotalCount = flowAnalysisClickDao.findSflowDataIpTotalCount(flowAnalysisFlowQuery);*/
                Double flowAnalysisApplyTotalCount = flowAnalysisClickDao.findSflowDataIpTotalCountTemp(flowAnalysisFlowQuery);
                long f = System.currentTimeMillis();
                logger.info("count查询流量分析列表数据时长=" + (f - e));
                return flowAnalysisApplyTotalCount;
            } catch (Exception e) {
                throw new RuntimeException("查询会话数据失败", e);
            }
        }, executor).exceptionally(e -> {
            e.printStackTrace();
            return 0d;
        });
        // 等待所有任务完成
        Map<String, String> appNameMap = appNameFuture.join();
        Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
        List<FlowAnalysisDialogVo> applyPageList = applyPageListPageFuture.join();
        List<FlowAnalysisDialogVo> applyPageTop9List = applyPageListTop9Future.join();
        Double flowAnalysisApplyTotel = applyTotalFuture.join();
        Double flowAnalysisApplyCount = applyTotalCountFuture.join();
        // 关闭线程池
        executor.shutdown();
        // 根据会话流量的值排序，取排名前十个的数据
        List<FlowAnalysisDialogVo> top10PageList = new ArrayList<>();
        applyPageTop9List.forEach(flow -> {
            // 处理百分比，保留两位小数
            double appRatioDouble = (flow.getDialogFlowDouble() / flowAnalysisApplyTotel) * 100;
            flow.setDialogRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
        });
        if (applyPageTop9List.size() >= 9) {//当排行榜超过十个时，把第9个之后的数据设置成其他
            top10PageList = applyPageTop9List.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).limit(9).collect(Collectors.toList());
            Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getDialogFlowDouble() != null && flow.getDialogFlowDouble() > 0).mapToDouble(FlowAnalysisDialogVo::getDialogFlowDouble).sum();
            FlowAnalysisDialogVo otherFlowAnalysisApplyVo = new FlowAnalysisDialogVo();
            // 处理百分比，保留两位小数
            double top10AppFlow = flowAnalysisApplyTotel - top9TotalAppFlow;
            double appRatioDouble = (top10AppFlow / flowAnalysisApplyTotel) * 100;
            otherFlowAnalysisApplyVo.setDialogFlowDouble(top10AppFlow);
            otherFlowAnalysisApplyVo.setDialogRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
            otherFlowAnalysisApplyVo.setDestIp(localeMessage.getMessage("flowanalysis.other"));
            top10PageList.add(otherFlowAnalysisApplyVo);
            top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).collect(Collectors.toList());
        } else {
            top10PageList = applyPageTop9List.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).limit(10).collect(Collectors.toList());
        }
        //List<FlowAnalysisDialogVo> top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).limit(10).collect(Collectors.toList());
        top10PageList.forEach(flow -> {
            // 流量占比设置成字符串百分比
            if (flow.getDialogRatioDouble() != null) {
                flow.setDialogRatio(flow.getDialogRatioDouble() + "%");
            }
            // 流量转换单位设置成字符串
            flow.setDialogFlow(flow.getDialogFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDialogFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("flowTop10", top10PageList);
        // 获取列表数据总数量
        listPages.put("total", flowAnalysisApplyCount);
        // 列表数据分页
//		List<FlowAnalysisDialogVo> finalResList = resPageList.size() == 0 ? Collections.emptyList() : resPageList.stream().skip((flowAnalysisFlowQuery.getPageNo() - 1) * flowAnalysisFlowQuery.getPageSize()).limit(flowAnalysisFlowQuery.getPageSize()).collect(Collectors.toList());
        Map<String, String> finalAppNameMap = appNameMap;
        applyPageList.forEach(flow -> {
            // 设置应用名称，有多个时逗号分割
            List<String> appIdsAll = new ArrayList<>();
            if (StringUtils.isNotBlank(flow.getSrcAppIds())) {
                List<String> srcAppIds = Arrays.asList(flow.getSrcAppIds().split(","));
                appIdsAll.addAll(srcAppIds);
            }
            if (StringUtils.isNotBlank(flow.getDestAppIds())) {
                List<String> destAppIds = Arrays.asList(flow.getDestAppIds().split(","));
                appIdsAll.addAll(destAppIds);
            }
            if (!CollectionUtils.isEmpty(appIdsAll)) {
                flow.setAppIds(appIdsAll.stream().distinct().collect(Collectors.joining(",")));
                List<String> appNames = appIdsAll.stream().distinct().filter(StringUtils::isNotBlank).map(appId -> finalAppNameMap.getOrDefault(appId, "")).collect(Collectors.toList());
                flow.setAppName(String.join(",", appNames.stream().filter(StringUtils::isNotBlank).collect(Collectors.toList())));
            }
            // 设置端口名称，有多个时逗号分割
            if (StringUtils.isNotBlank(flow.getPortIds())) {
                List<String> portIds = Arrays.asList(flow.getPortIds().split(","));
                List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
                portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
                flow.setPortName(String.join(",", portNames));
            }
            // 流量占比设置成字符串百分比
            if (flow.getDialogRatioDouble() != null) {
                flow.setDialogRatio(flow.getDialogRatioDouble() + "%");
            }
            // 流量转换单位设置成字符串
            flow.setDialogFlow(flow.getDialogFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDialogFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
        });
        listPages.put("records", applyPageList);
        return listPages;
    }

    /**
     * app正则匹配
     *
     * @param appIds
     * @return
     */
    public String generateAppIdsRegex(List<String> appIds) {
        if (appIds == null || appIds.isEmpty()) {
            return null;
        }
        // 转义特殊字符（如 |, (, ) 等）
        List<String> escapedIds = appIds.stream()
                .map(id -> Pattern.quote(id))
                .collect(Collectors.toList());
        // 生成正则表达式：(id1|id2|id3)
        return "(" + String.join("|", escapedIds) + ")";
    }


    private void handelStartEndTimeZero(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {
        if (!flowAnalysisFlowQuery.getQueryCurrDay()) {
            flowAnalysisFlowQuery.setStartTimeLong(0l);
            flowAnalysisFlowQuery.setEndTimeLong(0l);
            flowAnalysisFlowQuery.setStartTimeLongOldHour(0l);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0l);
        }
        if (flowAnalysisFlowQuery.getQueryCurrDay() && !flowAnalysisFlowQuery.getQueryOldHour()) {
            flowAnalysisFlowQuery.setStartTimeLongOldHour(0l);
            flowAnalysisFlowQuery.setEndTimeLongOldHour(0l);
        }
        if (!flowAnalysisFlowQuery.getQueryOldDay()) {
            flowAnalysisFlowQuery.setStartTimeLongOldDay(0l);
            flowAnalysisFlowQuery.setEndTimeLongOldDay(0l);
        }
    }



	/*@Override
	public Map<String, Object> getPageDialogList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException {
		Map<String, Object> listPages = new HashMap<>(12);
		listPages.put("total", 0);
		listPages.put("size", flowAnalysisFlowQuery.getPageSize());
		listPages.put("pages", flowAnalysisFlowQuery.getPageNo());
		listPages.put("current", flowAnalysisFlowQuery.getPageNo());
		listPages.put("records", new ArrayList<>());
		listPages.put("flowTop10", new ArrayList<>());
		//处理查询时间:1当前天当前小时-当前小时的下一个小时的开始结束时间，2当前天当天小时-当前天凌晨的开始结束时间，3当前天之前的天-当前天凌晨的开始结束时间
		handleFlowAnalysisFlowQueryStartTimeAndEndTime(flowAnalysisFlowQuery);
		// 设置表名
		String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
		flowAnalysisFlowQuery.setTableName(tableName);
		// 自定义线程池
		ExecutorService executor = Executors.newFixedThreadPool(6);
		// 并行查询：映射应用名称
		CompletableFuture<Map<String, String>> appNameFuture = CompletableFuture.supplyAsync(() -> {
			try {
				List<ApplicationMappingExpandedVo> applicationMappingExpandedVos = applicationMappingExpandedClickDao.findApplicationMappingExpandedVo();
				return applicationMappingExpandedVos.stream().collect(Collectors.toMap(ApplicationMappingExpandedVo::getId, ApplicationMappingExpandedVo::getName, (a, b) -> b));
			} catch (Exception e) {
				throw new RuntimeException("查询应用映射失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new HashMap<>();
		});
		// 并行查询：设备接口名称
		CompletableFuture<Map<Integer, String>> snmpDevPortNameFuture = CompletableFuture.supplyAsync(() -> {
			try {
				List<SnmpDevPortVo> snmpDevPortVos = flowAnalysisDao.queryPortsByDeviceId(flowAnalysisFlowQuery.getDeviceId());
				return snmpDevPortVos.stream().collect(Collectors.toMap(SnmpDevPortVo::getId, SnmpDevPortVo::getIfName, (a, b) -> b));
			} catch (Exception e) {
				throw new RuntimeException("查询设备接口失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new HashMap<>();
		});
		// 并行查询：获取所有的会话流量数据
		//1当前天当前小时-当前小时的下一个小时的开始结束时间
		CompletableFuture<List<FlowAnalysisDialogVo>> applyPageListCurrHourFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisDialogVo> currHourFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryCurrDay()){
					currHourFlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("q查询流量分析列表数据时长=" + (f - e) );
				return currHourFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询会话数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		//2当前天当天小时-当前天凌晨的开始结束时间
		CompletableFuture<List<FlowAnalysisDialogVo>> applyPageListOldHourFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisDialogVo> oldHourFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryCurrDay() && flowAnalysisFlowQuery.getQueryOldHour()){
					oldHourFlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpOldHourList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("w查询流量分析列表数据时长=" + (f - e) );
				return oldHourFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询会话数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});
		//3当前天之前的天-当前天凌晨的开始结束时间
		CompletableFuture<List<FlowAnalysisDialogVo>> applyPageListOldDayFuture = CompletableFuture.supplyAsync(() -> {
			try {
				long e = System.currentTimeMillis();
				List<FlowAnalysisDialogVo> oldDayFlowAnalysisApplyVos = new ArrayList<>();
				if(flowAnalysisFlowQuery.getQueryOldDay()){
					oldDayFlowAnalysisApplyVos = flowAnalysisClickDao.findSflowDataIpOldDayList(flowAnalysisFlowQuery);
				}
				long f = System.currentTimeMillis();
				logger.info("e查询流量分析列表数据时长=" + (f - e) );
				return oldDayFlowAnalysisApplyVos;
			} catch (Exception e) {
				throw new RuntimeException("查询会话数据失败", e);
			}
		}, executor).exceptionally(e -> {
			e.printStackTrace();
			return new ArrayList<>();
		});

		// 等待所有任务完成
		Map<String, String> appNameMap = appNameFuture.join();
		Map<Integer, String> snmpDevPortNameMap = snmpDevPortNameFuture.join();
		List<FlowAnalysisDialogVo> applyPageCurrHourList = applyPageListCurrHourFuture.join();
		List<FlowAnalysisDialogVo> applyPageOldHourList = applyPageListOldHourFuture.join();
		List<FlowAnalysisDialogVo> applyPageOldDayList = applyPageListOldDayFuture.join();
		// 关闭线程池
		executor.shutdown();
		//处理数据拼接
		List<FlowAnalysisDialogVo> newList = new ArrayList<>(applyPageCurrHourList);
		Map<String, List<FlowAnalysisDialogVo>> infoMap = newList.stream().collect(Collectors.groupingBy(item -> item.getSrcIp() + "_" + item.getDestIp()));
		if(!CollectionUtils.isEmpty(applyPageOldHourList)){
			for (FlowAnalysisDialogVo oldHourFlowAnalysisApplyVo : applyPageOldHourList) {
				String appId = oldHourFlowAnalysisApplyVo.getSrcIp()+ "_" +oldHourFlowAnalysisApplyVo.getDestIp();
				if (!infoMap.containsKey(appId)) {
					FlowAnalysisDialogVo newInfo = new FlowAnalysisDialogVo();
					newInfo.setSrcIp(oldHourFlowAnalysisApplyVo.getSrcIp());
					newInfo.setDestIp(oldHourFlowAnalysisApplyVo.getDestIp());
					newInfo.setDialogFlowDouble(0d);
					newInfo.setPortIds("");
					newInfo.setSrcAppIds("");
					newInfo.setDestAppIds("");
					infoMap.put(appId, Collections.singletonList(newInfo));
					applyPageCurrHourList.add(newInfo);
				}
				FlowAnalysisDialogVo info = infoMap.get(appId).get(0);
				info.setPortIds(info.getPortIds()+","+oldHourFlowAnalysisApplyVo.getPortIds());
				if(StringUtils.isNotBlank(oldHourFlowAnalysisApplyVo.getSrcAppIds())){
					info.setSrcAppIds(info.getSrcAppIds()+","+oldHourFlowAnalysisApplyVo.getSrcAppIds());
				}
				if(StringUtils.isNotBlank(oldHourFlowAnalysisApplyVo.getDestAppIds())){
					info.setDestAppIds(info.getDestAppIds()+","+oldHourFlowAnalysisApplyVo.getDestAppIds());
				}
				info.setDialogFlowDouble(info.getDialogFlowDouble()+oldHourFlowAnalysisApplyVo.getDialogFlowDouble());
			}
		}
		if(!CollectionUtils.isEmpty(applyPageOldDayList)){
			for (FlowAnalysisDialogVo oldDayFlowAnalysisApplyVo : applyPageOldDayList) {
				String appId = oldDayFlowAnalysisApplyVo.getSrcIp()+ "_" +oldDayFlowAnalysisApplyVo.getDestIp();
				if (!infoMap.containsKey(appId)) {
					FlowAnalysisDialogVo newInfo = new FlowAnalysisDialogVo();
					newInfo.setSrcIp(oldDayFlowAnalysisApplyVo.getSrcIp());
					newInfo.setDestIp(oldDayFlowAnalysisApplyVo.getDestIp());
					newInfo.setDialogFlowDouble(0d);
					newInfo.setPortIds("");
					newInfo.setSrcAppIds("");
					newInfo.setDestAppIds("");
					infoMap.put(appId, Collections.singletonList(newInfo));
					applyPageCurrHourList.add(newInfo);
				}
				FlowAnalysisDialogVo info = infoMap.get(appId).get(0);
				info.setPortIds(info.getPortIds()+","+oldDayFlowAnalysisApplyVo.getPortIds());
				if(StringUtils.isNotBlank(oldDayFlowAnalysisApplyVo.getSrcAppIds())){
					info.setSrcAppIds(info.getSrcAppIds()+","+oldDayFlowAnalysisApplyVo.getSrcAppIds());
				}
				if(StringUtils.isNotBlank(oldDayFlowAnalysisApplyVo.getDestAppIds())){
					info.setDestAppIds(info.getDestAppIds()+","+oldDayFlowAnalysisApplyVo.getDestAppIds());
				}
				info.setDialogFlowDouble(info.getDialogFlowDouble()+oldDayFlowAnalysisApplyVo.getDialogFlowDouble());
			}
		}
		List<FlowAnalysisDialogVo> applyPageList = new ArrayList<>();
		applyPageList.addAll(applyPageCurrHourList);
		appNameMap.put("0",localeMessage.getMessage("flowanalysis.unknown"));
		// 获取映射应用的所有流量总值
		Double totalAppFlow = applyPageList.stream().filter(flow -> flow != null && flow.getDialogFlowDouble() != null && flow.getDialogFlowDouble() > 0).mapToDouble(FlowAnalysisDialogVo::getDialogFlowDouble).sum();
		// 处理应用名称和百分比
		List<FlowAnalysisDialogVo> resPageList = new ArrayList<>();
		Map<String, String> finalAppNameMap = appNameMap;
		applyPageList.forEach(flow -> {
			// 设置应用名称，有多个时逗号分割
			List<String> appIdsAll = new ArrayList<>();
			if (StringUtils.isNotBlank(flow.getSrcAppIds())) {
				List<String> srcAppIds = Arrays.asList(flow.getSrcAppIds().split(","));
				appIdsAll.addAll(srcAppIds);
			}
			if (StringUtils.isNotBlank(flow.getDestAppIds())) {
				List<String> destAppIds = Arrays.asList(flow.getDestAppIds().split(","));
				appIdsAll.addAll(destAppIds);
			}
			if(!CollectionUtils.isEmpty(appIdsAll)){
				flow.setAppIds(appIdsAll.stream().distinct().collect(Collectors.joining(",")));
				List<String> appNames = appIdsAll.stream().distinct().filter(StringUtils::isNotBlank).map(appId -> finalAppNameMap.getOrDefault(appId, "")).collect(Collectors.toList());
				flow.setAppName(String.join(",", appNames));
			}
			// 处理百分比，保留两位小数
			double appRatioDouble = (flow.getDialogFlowDouble() / totalAppFlow) * 100;
			flow.setDialogRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
			// 关键词查询过滤
			if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getKeyWords())) {
				if (flow.getAppName().contains(flowAnalysisFlowQuery.getKeyWords()) || flow.getSrcIp().contains(flowAnalysisFlowQuery.getKeyWords()) || flow.getDestIp().contains(flowAnalysisFlowQuery.getKeyWords())) {
					resPageList.add(flow);
				}
			} else {
				resPageList.add(flow);
			}
		});
		// 根据会话流量的值排序，取排名前十个的数据
		List<FlowAnalysisDialogVo> top10PageList = new ArrayList<>();
		if(!CollectionUtils.isEmpty(applyPageList) && applyPageList.size()>10){//当排行榜超过十个时，把第9个之后的数据设置成其他
			top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).limit(9).collect(Collectors.toList());
			Double top9TotalAppFlow = top10PageList.stream().filter(flow -> flow != null && flow.getDialogFlowDouble() != null && flow.getDialogFlowDouble() > 0).mapToDouble(FlowAnalysisDialogVo::getDialogFlowDouble).sum();
			FlowAnalysisDialogVo otherFlowAnalysisApplyVo = new FlowAnalysisDialogVo();
			// 处理百分比，保留两位小数
			double top10AppFlow = totalAppFlow-top9TotalAppFlow;
			double appRatioDouble = (top10AppFlow / totalAppFlow) * 100;
			otherFlowAnalysisApplyVo.setDialogFlowDouble(top10AppFlow);
			otherFlowAnalysisApplyVo.setDialogRatioDouble(BigDecimal.valueOf(appRatioDouble).setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue());
			otherFlowAnalysisApplyVo.setDestIp(localeMessage.getMessage("flowanalysis.other"));
			top10PageList.add(otherFlowAnalysisApplyVo);
			top10PageList = top10PageList.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).collect(Collectors.toList());
		}else{
			top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).limit(10).collect(Collectors.toList());
		}
		//List<FlowAnalysisDialogVo> top10PageList = applyPageList.stream().filter(flow -> flow != null && flow.getDialogRatioDouble() != null).sorted((o1, o2) -> Double.compare(o2.getDialogRatioDouble(), o1.getDialogRatioDouble())).limit(10).collect(Collectors.toList());
		top10PageList.forEach(flow->{
			// 流量占比设置成字符串百分比
			if (flow.getDialogRatioDouble() != null) {
				flow.setDialogRatio(flow.getDialogRatioDouble() + "%");
			}
			// 流量转换单位设置成字符串
			flow.setDialogFlow(flow.getDialogFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDialogFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
		});
		listPages.put("flowTop10", top10PageList);
		// 获取列表数据总数量
		listPages.put("total", resPageList.size());
		// 列表数据分页
		List<FlowAnalysisDialogVo> finalResList = resPageList.size() == 0 ? Collections.emptyList() : resPageList.stream().skip((flowAnalysisFlowQuery.getPageNo() - 1) * flowAnalysisFlowQuery.getPageSize()).limit(flowAnalysisFlowQuery.getPageSize()).collect(Collectors.toList());
		finalResList.forEach(flow -> {
			// 设置端口名称，有多个时逗号分割
			if (StringUtils.isNotBlank(flow.getPortIds())) {
				List<String> portIds = Arrays.asList(flow.getPortIds().split(","));
				List<String> portNames = portIds.stream().distinct().filter(StringUtils::isNotBlank).map(portId -> snmpDevPortNameMap.getOrDefault(Integer.parseInt(portId), "")).collect(Collectors.toList());
				portNames = portNames.stream().distinct().filter(StringUtils::isNotBlank).collect(Collectors.toList());
				flow.setPortName(String.join(",", portNames));
			}
			// 流量占比设置成字符串百分比
			if (flow.getDialogRatioDouble() != null) {
				flow.setDialogRatio(flow.getDialogRatioDouble() + "%");
			}
			// 流量转换单位设置成字符串
			flow.setDialogFlow(flow.getDialogFlowDouble() != null ? DataUnitUtils.flowConvertUnit(flow.getDialogFlowDouble()) : DataUnitUtils.flowConvertUnit(0.0));
		});
		listPages.put("records", finalResList);
		return listPages;
	}*/


    /**
     * 应用趋势图
     *
     * @param flowAnalysisFlowQuery
     * @return
     */
    @Override
    public FlowAnalysisTrendVo findApplyFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {
        FlowAnalysisTrendVo flowAnalysisTrendVo = new FlowAnalysisTrendVo();
        List<List<Object>> trendData = new ArrayList<>();
        // 查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (sysDataTable == null) {
            return flowAnalysisTrendVo;
        }
        int collectionIntervalInSeconds = Integer.parseInt(sysDataTable.getValue());
        int defaultLevelDuration = collectionIntervalInSeconds / 60; // 默认分钟间隔
        flowAnalysisFlowQuery.setRealLevelDuration(defaultLevelDuration);
        // 设置开始时间和结束时间的 Long 值
        flowAnalysisFlowQuery.setStartTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime()));
        flowAnalysisFlowQuery.setEndTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime()));
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        // 根据时间范围计算粒度
        getLevelBytime(flowAnalysisFlowQuery, flowAnalysisFlowQuery.getStartTime(), flowAnalysisFlowQuery.getEndTime(), sysDataTable.getValue());
        flowAnalysisTrendVo.setLevel(null != flowAnalysisFlowQuery.getLevelType() ? flowAnalysisFlowQuery.getLevelType() : BaseConstant.FIGURE_1);
        List<FlowAnalysisFlowVo> flowAnalysisFlowVos = new ArrayList<>();
        if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getAppId()) && !BaseConstant.STRING_0.equals(flowAnalysisFlowQuery.getAppId())) {
            ApplicationMappingExpandedVo applicationMappingExpanded = applicationMappingExpandedClickDao.getApplicationMappingExpandedById(flowAnalysisFlowQuery.getAppId());
            if (null == applicationMappingExpanded) {
                return flowAnalysisTrendVo;
            }
            if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
                flowAnalysisFlowVos = flowAnalysisClickDao.findApplyFlowSpendTrend(flowAnalysisFlowQuery, applicationMappingExpanded);
            } else {
                //查询小时，要先聚合一个周期总数据数据再平均一个小时得数据
                flowAnalysisFlowVos = flowAnalysisClickDao.findApplyFlowSpendHourTrend(flowAnalysisFlowQuery, applicationMappingExpanded);
            }
        } else {
            if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
                flowAnalysisFlowVos = flowAnalysisClickDao.findOtherSflowDataApplyFlowSpendTrend(flowAnalysisFlowQuery);
            } else {
                //查询小时，要先聚合一个周期总数据数据再平均一个小时得数据
                flowAnalysisFlowVos = flowAnalysisClickDao.findOtherSflowDataApplyFlowSpendHourTrend(flowAnalysisFlowQuery);
            }
        }
        if (!CollectionUtils.isEmpty(flowAnalysisFlowVos)) {

            Map<String, FlowAnalysisFlowVo> flowTrendMap = new LinkedHashMap<>();
            for (FlowAnalysisFlowVo flow : flowAnalysisFlowVos) {
                if (flow.getFlowDouble() > 0) {
                    flowTrendMap.put(flow.getTime(), new FlowAnalysisFlowVo(flow.getTime(), flow.getFlowDouble(), String.valueOf(flow.getFlowDouble())));
                }
            }
            // 处理时间范围，补齐空数据
            fillMissingData(flowAnalysisFlowQuery, flowTrendMap);
            List<List<Object>> flowSpeedList = new LinkedList<>();
            flowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList()).forEach(flow -> {
                List<Object> point = new LinkedList<>();
                point.add(flow.getTime());
                point.add(flow.getFlow());
                flowSpeedList.add(point);
            });
            trendData.addAll(flowSpeedList);

            // 查询带宽警戒线
            addBandwidthWarningList(flowAnalysisFlowQuery.getPortId(), flowTrendMap, flowAnalysisTrendVo);
        }
        flowAnalysisTrendVo.setFlows(trendData);
        return flowAnalysisTrendVo;
    }


    /**
     * 源趋势图
     *
     * @param flowAnalysisFlowQuery
     * @return
     */
    @Override
    public FlowAnalysisTrendVo findSourceFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {
        FlowAnalysisTrendVo flowAnalysisTrendVo = new FlowAnalysisTrendVo();
        List<List<Object>> trendData = new ArrayList<>();
        // 查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (sysDataTable == null) {
            return flowAnalysisTrendVo;
        }
        int collectionIntervalInSeconds = Integer.parseInt(sysDataTable.getValue());
        int defaultLevelDuration = collectionIntervalInSeconds / 60; // 默认分钟间隔
        flowAnalysisFlowQuery.setRealLevelDuration(defaultLevelDuration);
        // 设置开始时间和结束时间的 Long 值
        flowAnalysisFlowQuery.setStartTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime()));
        flowAnalysisFlowQuery.setEndTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime()));
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        // 根据时间范围计算粒度
        getLevelBytime(flowAnalysisFlowQuery, flowAnalysisFlowQuery.getStartTime(), flowAnalysisFlowQuery.getEndTime(), sysDataTable.getValue());
        flowAnalysisTrendVo.setLevel(null != flowAnalysisFlowQuery.getLevelType() ? flowAnalysisFlowQuery.getLevelType() : BaseConstant.FIGURE_1);
        List<FlowAnalysisFlowVo> flowAnalysisFlowVos = new ArrayList<>();
        if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
            flowAnalysisFlowVos = flowAnalysisClickDao.findSourceFlowSpendTrend(flowAnalysisFlowQuery);
        } else {
            //查询小时，要先聚合一个周期总数据数据再平均一个小时得数据
            flowAnalysisFlowVos = flowAnalysisClickDao.findSourceFlowSpendHourTrend(flowAnalysisFlowQuery);
        }
        if (!CollectionUtils.isEmpty(flowAnalysisFlowVos)) {
            Map<String, FlowAnalysisFlowVo> flowTrendMap = new LinkedHashMap<>();
            for (FlowAnalysisFlowVo flow : flowAnalysisFlowVos) {
                if (flow.getFlowDouble() > 0) {
                    flowTrendMap.put(flow.getTime(), new FlowAnalysisFlowVo(flow.getTime(), flow.getFlowDouble(), String.valueOf(flow.getFlowDouble())));
                }
            }
            // 处理时间范围，补齐空数据
            fillMissingData(flowAnalysisFlowQuery, flowTrendMap);
            List<List<Object>> flowSpeedList = new LinkedList<>();
            flowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList()).forEach(flow -> {
                List<Object> point = new LinkedList<>();
                point.add(flow.getTime());
                point.add(flow.getFlow());
                flowSpeedList.add(point);

            });
            trendData.addAll(flowSpeedList);

            // 查询带宽警戒线
            addBandwidthWarningList(flowAnalysisFlowQuery.getPortId(), flowTrendMap, flowAnalysisTrendVo);
        }
        flowAnalysisTrendVo.setFlows(trendData);
        return flowAnalysisTrendVo;
    }

    private void addBandwidthWarningList(Integer queryInterfaceId, Map<String, FlowAnalysisFlowVo> flowTrendMap, FlowAnalysisTrendVo flowAnalysisTrendVo) {
        // 查询带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        // 接口带宽
        BigDecimal bandwidth = null;
        // 获取接口的带宽
        if (Objects.nonNull(queryInterfaceId)) {
            SnmpDevPortBandwidth devPirtBandwidth = flowAnalysisDao.querySnmpDevPortBandwidth(queryInterfaceId);
            if (Objects.nonNull(devPirtBandwidth)) {
                List<Integer> list = queryDevicePortVlanTypeConfig();
                if (Objects.nonNull(devPirtBandwidth.getBandwidth()) && !list.contains(devPirtBandwidth.getType())) {
                    bandwidth = new BigDecimal(devPirtBandwidth.getBandwidth());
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
        }

        // 最大带宽
        BigDecimal maxBandwidth = new BigDecimal("-1");
        List<List<Object>> bandwidthWarningList = new LinkedList<>();

        List<FlowAnalysisFlowVo> analysisFlowVos = flowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList());
        for (FlowAnalysisFlowVo analysisFlowVo : analysisFlowVos) {
            if(Objects.nonNull(analysisFlowVo.getFlowDouble())){
                maxBandwidth = maxBandwidth.max(new BigDecimal(analysisFlowVo.getFlowDouble()));
            }
            // 这是警戒线数据
            if (Objects.nonNull(upstreamWarningBandwidth)) {
                List<Object> point = new LinkedList<>();
                point.add(analysisFlowVo.getTime());
                point.add(upstreamWarningBandwidth);
                bandwidthWarningList.add(point);
            }
        }
        // 获取最大带宽
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }
        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(bandwidth) && maxBandwidth.compareTo(bandwidth) <= 0) {
            maxBandwidth = bandwidth;
        }
        flowAnalysisTrendVo.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));
        flowAnalysisTrendVo.setBandwidthWarningList(bandwidthWarningList);
    }

    /**
     * 目标趋势图
     *
     * @param flowAnalysisFlowQuery
     * @return
     */
    @Override
    public FlowAnalysisTrendVo findDestFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {
        FlowAnalysisTrendVo flowAnalysisTrendVo = new FlowAnalysisTrendVo();
        List<List<Object>> trendData = new ArrayList<>();
        // 查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (sysDataTable == null) {
            return flowAnalysisTrendVo;
        }
        int collectionIntervalInSeconds = Integer.parseInt(sysDataTable.getValue());
        int defaultLevelDuration = collectionIntervalInSeconds / 60; // 默认分钟间隔
        flowAnalysisFlowQuery.setRealLevelDuration(defaultLevelDuration);
        // 设置开始时间和结束时间的 Long 值
        flowAnalysisFlowQuery.setStartTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime()));
        flowAnalysisFlowQuery.setEndTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime()));
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        // 根据时间范围计算粒度
        getLevelBytime(flowAnalysisFlowQuery, flowAnalysisFlowQuery.getStartTime(), flowAnalysisFlowQuery.getEndTime(), sysDataTable.getValue());
        flowAnalysisTrendVo.setLevel(null != flowAnalysisFlowQuery.getLevelType() ? flowAnalysisFlowQuery.getLevelType() : BaseConstant.FIGURE_1);
        List<FlowAnalysisFlowVo> flowAnalysisFlowVos = new ArrayList<>();
        if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
            flowAnalysisFlowVos = flowAnalysisClickDao.findDestFlowSpendTrend(flowAnalysisFlowQuery);
        } else {
            //查询小时，要先聚合一个周期总数据数据再平均一个小时得数据
            flowAnalysisFlowVos = flowAnalysisClickDao.findDestFlowSpendHourTrend(flowAnalysisFlowQuery);
        }
        if (!CollectionUtils.isEmpty(flowAnalysisFlowVos)) {
            Map<String, FlowAnalysisFlowVo> flowTrendMap = new LinkedHashMap<>();
            for (FlowAnalysisFlowVo flow : flowAnalysisFlowVos) {
                if (flow.getFlowDouble() > 0) {
                    flowTrendMap.put(flow.getTime(), new FlowAnalysisFlowVo(flow.getTime(), flow.getFlowDouble(), String.valueOf(flow.getFlowDouble())));
                }
            }
            // 处理时间范围，补齐空数据
            fillMissingData(flowAnalysisFlowQuery, flowTrendMap);
            List<List<Object>> flowSpeedList = new LinkedList<>();
            flowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList()).forEach(flow -> {
                List<Object> point = new LinkedList<>();
                point.add(flow.getTime());
                point.add(flow.getFlow());
                flowSpeedList.add(point);
            });
            trendData.addAll(flowSpeedList);

            // 查询带宽警戒线
            addBandwidthWarningList(flowAnalysisFlowQuery.getPortId(), flowTrendMap, flowAnalysisTrendVo);
        }
        flowAnalysisTrendVo.setFlows(trendData);
        return flowAnalysisTrendVo;
    }


    /**
     * 会话趋势图
     *
     * @param flowAnalysisFlowQuery
     * @return
     */
    @Override
    public FlowAnalysisTrendVo findDialogFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery) {
        FlowAnalysisTrendVo flowAnalysisTrendVo = new FlowAnalysisTrendVo();
        List<List<Object>> trendData = new ArrayList<>();
        // 查询采集周期
        SysDataTable sysDataTable = flowAnalysisDao.getSysDataTableByKey("sflowCollectionInterval");
        if (sysDataTable == null) {
            return flowAnalysisTrendVo;
        }
        int collectionIntervalInSeconds = Integer.parseInt(sysDataTable.getValue());
        int defaultLevelDuration = collectionIntervalInSeconds / 60; // 默认分钟间隔
        flowAnalysisFlowQuery.setRealLevelDuration(defaultLevelDuration);
        // 设置开始时间和结束时间的 Long 值
        flowAnalysisFlowQuery.setStartTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getStartTime()));
        flowAnalysisFlowQuery.setEndTimeLong(DateUtil.dateToStampTwo(flowAnalysisFlowQuery.getEndTime()));
        // 设置表名
        String tableName = DynamicTableContext.genSflowDataTableName(flowAnalysisFlowQuery.getDeviceId());
        flowAnalysisFlowQuery.setTableName(tableName);
        // 根据时间范围计算粒度
        getLevelBytime(flowAnalysisFlowQuery, flowAnalysisFlowQuery.getStartTime(), flowAnalysisFlowQuery.getEndTime(), sysDataTable.getValue());
        flowAnalysisTrendVo.setLevel(null != flowAnalysisFlowQuery.getLevelType() ? flowAnalysisFlowQuery.getLevelType() : BaseConstant.FIGURE_1);
        List<FlowAnalysisFlowVo> flowAnalysisFlowVos = new ArrayList<>();
        if (flowAnalysisFlowQuery.getLevelType() == 1) {//查询分钟
            flowAnalysisFlowVos = flowAnalysisClickDao.findDialogFlowSpendTrend(flowAnalysisFlowQuery);
        } else {
            flowAnalysisFlowVos = flowAnalysisClickDao.findDialogFlowSpendHourTrend(flowAnalysisFlowQuery);
        }
        if (!CollectionUtils.isEmpty(flowAnalysisFlowVos)) {
            Map<String, FlowAnalysisFlowVo> flowTrendMap = new LinkedHashMap<>();
            for (FlowAnalysisFlowVo flow : flowAnalysisFlowVos) {
                if (flow.getFlowDouble() > 0) {
                    flowTrendMap.put(flow.getTime(), new FlowAnalysisFlowVo(flow.getTime(), flow.getFlowDouble(), String.valueOf(flow.getFlowDouble())));
                }
            }
            // 处理时间范围，补齐空数据
            fillMissingData(flowAnalysisFlowQuery, flowTrendMap);
            List<List<Object>> flowSpeedList = new LinkedList<>();
            flowTrendMap.values().stream().sorted(Comparator.comparing(FlowAnalysisFlowVo::getTime)).collect(Collectors.toList()).forEach(flow -> {
                List<Object> point = new LinkedList<>();
                point.add(flow.getTime());
                point.add(flow.getFlow());
                flowSpeedList.add(point);
            });
            trendData.addAll(flowSpeedList);

            // 查询带宽警戒线
            addBandwidthWarningList(flowAnalysisFlowQuery.getPortId(), flowTrendMap, flowAnalysisTrendVo);
        }
        flowAnalysisTrendVo.setFlows(trendData);
        return flowAnalysisTrendVo;
    }


    /**
     * 验证传参有效性
     *
     * @param flowAnalysisFlowQuery
     * @param statusFlag
     * @param user
     * @return
     */
    @Override
    public Result<?> checkParameter(FlowAnalysisFlowQuery flowAnalysisFlowQuery, User user) {
        if (flowAnalysisFlowQuery.getDeviceId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
        }
        if (StringUtils.isBlank(flowAnalysisFlowQuery.getStartTime())) {
            return new Result(MessageEnum.FAIL, MessageEnum.DATE_EROOR_EMPTY.lable());
        }
        if (StringUtils.isBlank(flowAnalysisFlowQuery.getEndTime())) {
            return new Result(MessageEnum.FAIL, MessageEnum.DATE_EROOR_EMPTY.lable());
        }
        try {
            if (StringUtils.isNotBlank(flowAnalysisFlowQuery.getStartTime()) && StringUtils.isNotBlank(flowAnalysisFlowQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(flowAnalysisFlowQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(flowAnalysisFlowQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
        } catch (DateTimeParseException e) {
            logger.error("流量分析查询报错时间格式存在问题 ， error => ", e);
            return new Result(MessageEnum.FAIL, MessageEnum.DATETIME_FORMAT_ERROR.lable());
        } catch (Exception e) {
            logger.error("流量分析查询报错时间格式存在问题 ， error => ", e);
            return new Result(MessageEnum.FAIL, MessageEnum.DATETIME_FORMAT_ERROR.lable());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }
}
