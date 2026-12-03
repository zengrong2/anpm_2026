package com.wdkj.plugs.nodequality.service.impl;

import com.alibaba.excel.EasyExcel;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.excel.MyWriteHandler;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.model.bo.NodeQualityEventListQuery;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.model.vo.VTaskNodeQualityTargetNumberInfo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.model.vo.excel.NodeQualityTargetNumberEventListExport;
import com.wdkj.plugs.model.vo.excel.NodeQualityTargetNumberFaultListExport;
import com.wdkj.plugs.nodequality.dao.mysql.INodeQualityDao;
import com.wdkj.plugs.nodequality.handle.NodeQualityServiceHandle;
import com.wdkj.plugs.nodequality.service.INodeQualityTargetNumberService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.excel.AbstractExcelExporter;
import com.wdkj.plugs.utils.excel.ExportEntity;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/7/2
 * 描述：拨测质差分析 影响目标导出服务类
 */
@Service
public class NodeQualityTargetNumberServiceImpl implements INodeQualityTargetNumberService {

    private static Logger logger = LoggerFactory.getLogger(NodeQualityServiceImpl.class);

    @Resource
    private LocaleMessage localeMessage;

    @Resource
    private NodeQualityRestTemplateAware nodeQualityRestTemplateAware;

    @Resource
    private NodeQualityServiceHandle nodeQualityServiceHandle;

    @Resource
    private INodeQualityDao nodeQualityDao;

    @Override
    public MyPage<VTaskNodeQualityTargetNumberInfo> getTaskEventList(NodeQualityEventListQuery query) {
        MyPage<VTaskNodeQualityTargetNumberInfo> myPage = new MyPage<>();

        myPage.setCurrent(query.getPageNo());
        myPage.setPages(query.getPageNo());
        myPage.setSize(query.getPageSize());
        myPage.setTotal(0);
        myPage.setRecords(new QualityTargetNumberInfoList());
        if (StringUtils.isEmpty(query.getEventIds())) {
            return myPage;
        }

        QualityTargetNumberInfoList resultDataMap = new QualityTargetNumberInfoList();

        TaskNodeQualityTargetNumberInfoObject info = queryList(query);
        List<VNodeQualityEventInfo> resPages = info.getResPages();
        Map<Integer, Integer> eventDataMap = info.getEventDataMap();

        queryTaskDestIpName(resPages, query.getOrgIdList());

        if (Objects.isNull(query.getExportState()) || query.getExportState() == TypeEnum.TYPE0.code()) {
            // 下拉列表的数据
            List<Map<String, Object>> selectDataList = resPages.stream().map(vNodeQualityEventInfo -> {
                Map<String, Object> data = Maps.newHashMap();
                data.put("id", vNodeQualityEventInfo.getTaskId());
                data.put("destIp", vNodeQualityEventInfo.getDestIp());
                data.put("destIpName", vNodeQualityEventInfo.getDestName());
                return data;
            }).collect(Collectors.toList());
            resultDataMap.setSelectDataList(selectDataList);
        }

        int total = resPages.size();
        List<VNodeQualityEventInfo> resultPages = resPages.stream().skip((query.getPageNo() - 1) * query.getPageSize()).limit(query.getPageSize()).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(resultPages)) {
            List<VTaskNodeQualityTargetNumberInfo> targetNumberInfos = resultPages.stream().map(vNodeQualityEventInfo -> {
                VTaskNodeQualityTargetNumberInfo targetNumberInfo = new VTaskNodeQualityTargetNumberInfo();
                BeanUtils.copyProperties(vNodeQualityEventInfo, targetNumberInfo);
                Integer count = eventDataMap.getOrDefault(vNodeQualityEventInfo.getTaskId(), 0);
                targetNumberInfo.setEventNumber(count == null ? 0 : count);
                return targetNumberInfo;
            }).collect(Collectors.toList());

            resultDataMap.setDataList(targetNumberInfos);
        }
        myPage.setRecords(resultDataMap);
        myPage.setTotal(total);
        return myPage;
    }

    private void queryTaskDestIpName(List<VNodeQualityEventInfo> resPages, List<Integer> orgIdList) {
        if (CollectionUtils.isEmpty(resPages)) {
            return;
        }
        Set<Integer> taskIds = resPages.stream().map(VNodeQualityEventInfo::getTaskId).collect(Collectors.toSet());
        DestIpDeviceNameQuery nameQuery = new DestIpDeviceNameQuery();
        nameQuery.setTaskIds(Lists.newArrayList(taskIds));
        nameQuery.setOrgIds(orgIdList);
        List<NodeIpDeviceName> destIpNamePos = nodeQualityRestTemplateAware.queryTaskDestIpName(nameQuery);
        if (CollectionUtils.isEmpty(destIpNamePos)) {
            return;
        }
        for (NodeIpDeviceName destIpNamePo : destIpNamePos) {
            VNodeQualityEventInfo qualityEventInfo = resPages.stream().filter(vNodeQualityEventInfo -> {
                return Objects.equals(vNodeQualityEventInfo.getTaskId(), destIpNamePo.getTaskId());
            }).findFirst().orElse(null);
            if (qualityEventInfo != null) {
                qualityEventInfo.setDestName(destIpNamePo.getDeviceName());
            }
        }
    }


    private TaskNodeQualityTargetNumberInfoObject queryList(NodeQualityEventListQuery query) {
        List<String> eventIds = ListUtils.StringToListStr(query.getEventIds());

        Long startTimeStamp = DateUtil.dateToStampTwo(query.getStartTime());
        Long endTimeStamp = DateUtil.dateToStampTwo(query.getEndTime());
        query.setStartTimeStamp(startTimeStamp);
        query.setEndTimeStamp(endTimeStamp);

        List<VNodeQualityEventInfo> pages = null;
        if (1 == query.getType()) {
            pages = nodeQualityServiceHandle.getTaskEventListByTarget(query, query.getType(), eventIds);
        } else {
            pages = nodeQualityServiceHandle.getTaskAlarmtListByTarget(query, query.getType(), eventIds);
        }

        if (CollectionUtils.isEmpty(pages)) {
            return new TaskNodeQualityTargetNumberInfoObject(Collections.EMPTY_LIST);
        }

        List<Integer> taskIds = pages.stream().map(VNodeQualityEventInfo::getTaskId).collect(Collectors.toList());
        //查询拨测任务信息
        CompletableFuture<Map<Integer, VNodeQualityEventInfo>> dialTaskConfigTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, VNodeQualityEventInfo> dialTaskConfigTypeMap = new HashMap<>();
            List<VNodeQualityEventInfo> dialTaskConfigTypes = nodeQualityDao.findDialTaskConfigTypesByTaskId(taskIds);
            logger.info("查询拨测任务信息耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(dialTaskConfigTypes)) {
                dialTaskConfigTypeMap = dialTaskConfigTypes.stream().collect(Collectors.toMap(VNodeQualityEventInfo::getTaskId, t -> t));
                return dialTaskConfigTypeMap;
            }
            return dialTaskConfigTypeMap;
        });
        //查询路径数据信息
        CompletableFuture<Map<Integer, VNodeQualityEventInfo>> engineRouteMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, VNodeQualityEventInfo> engineRouteMap = new HashMap<>();
            List<VNodeQualityEventInfo> engineRoutes = nodeQualityDao.findEngineRouteByTaskId(taskIds);
            logger.info("查询路径数据信息耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(engineRoutes)) {
                engineRouteMap = engineRoutes.stream().collect(Collectors.toMap(VNodeQualityEventInfo::getLinkId, route -> route));
                return engineRouteMap;
            }
            return engineRouteMap;
        });

        // 等待查询完成
        CompletableFuture.allOf(dialTaskConfigTypeMapFuture, engineRouteMapFuture).join();
        Map<Integer, VNodeQualityEventInfo> dialTaskConfigTypeMap;
        Map<Integer, VNodeQualityEventInfo> engineRouteMap;
        try {

            dialTaskConfigTypeMap = dialTaskConfigTypeMapFuture.get();
            engineRouteMap = engineRouteMapFuture.get();

            for (VNodeQualityEventInfo page : pages) {
                Integer taskId = page.getTaskId();
                VNodeQualityEventInfo info = dialTaskConfigTypeMap.getOrDefault(taskId, null);
                if (info != null) {
                    page.setTaskType(info.getTaskType());
                    page.setDestMac(info.getDestMac());
                }

                Integer linkId = page.getLinkId();
                VNodeQualityEventInfo qualityEventInfo = engineRouteMap.get(linkId);
                if (qualityEventInfo != null) {
                    page.setDevIp(qualityEventInfo.getDevIp());
                    page.setSourceIp(qualityEventInfo.getSourceIp());
                    page.setDestIp(qualityEventInfo.getDestIp());
                }

                String errorIp = page.getErrorIp();
                String destIp = page.getDestIp();
                if (StringUtils.isNotBlank(destIp)) {
                    destIp = IpVerify.getShortIPv6(destIp);
                }
                if (StringUtils.equals(destIp, errorIp)) {
                    page.setErrorIp(page.getDestIp());
                }

            }

        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }


        return new TaskNodeQualityTargetNumberInfoObject(pages);
    }

    @Override
    public void exportTaskEventList(NodeQualityEventListQuery nodeQualityEventListQuery, HttpServletResponse response) throws IOException {
        NodeQualityTargetNumberExport taskEventExcelExporter = new NodeQualityTargetNumberExport(nodeQualityEventListQuery, response);
        taskEventExcelExporter.export();
    }


    private String getStr(String... strs) {
        if (strs == null || strs.length == 0) {
            return BaseConstant.BARRE;
        }
        List<String> result = new ArrayList<>(strs.length * 2);
        for (String str : strs) {
            result.add(org.apache.commons.lang3.StringUtils.defaultIfBlank(str, BaseConstant.BARRE));
        }

        return CollectionUtils.isEmpty(result) ? BaseConstant.BARRE : org.apache.commons.lang3.StringUtils.join(result, BaseConstant.COLON_SEPARATOR_2);
    }

    private String getDestIpAndMac(String destIp, String destMac) {
        StringBuffer buffer = new StringBuffer();

        buffer.append(org.apache.commons.lang3.StringUtils.defaultIfBlank(destIp, BaseConstant.BARRE));
        buffer.append(BaseConstant.COLON_SEPARATOR_5);
        buffer.append(org.apache.commons.lang3.StringUtils.defaultIfBlank(destMac, BaseConstant.BARRE));
        buffer.append(BaseConstant.COLON_SEPARATOR_6);
        return buffer.toString();
    }


    private class NodeQualityTargetNumberExport extends AbstractExcelExporter<NodeQualityEventListQuery, List<VTaskNodeQualityTargetNumberInfo>> {


        public NodeQualityTargetNumberExport(NodeQualityEventListQuery query, HttpServletResponse response) {
            super(query, response);
        }

        @Override
        public NodeQualityEventListQuery prepareData(NodeQualityEventListQuery query) {
            query.setPageNo(1);
            query.setPageSize(10000);
            query.setExportState(TypeEnum.TYPE1.code());
            return query;
        }

        @Override
        public List<VTaskNodeQualityTargetNumberInfo> queryData(NodeQualityEventListQuery query) {

            List<VTaskNodeQualityTargetNumberInfo> taskEventList = null;
            try {
                MyPage<VTaskNodeQualityTargetNumberInfo> result = getTaskEventList(query);
                QualityTargetNumberInfoList infoList = (QualityTargetNumberInfoList) result.getRecords();
                taskEventList = infoList.getDataList();
            } catch (Exception e) {
                logger.error("获取列表结果集错误=>", e);
            }
            return taskEventList;
        }

        @Override
        public List<? extends ExportEntity> afterData(List<VTaskNodeQualityTargetNumberInfo> entity) {
            // 处理数据
            NodeQualityEventListQuery query = getQuery();
            Integer type = query.getType();
            List<ExportEntity> obj = new LinkedList<>();
            if (CollectionUtils.isEmpty(entity)) {
                // 为空 放置一个空对象 防止excel导出异常
                if (type == 1) {
                    obj.add(new NodeQualityTargetNumberEventListExport());
                } else {
                    obj.add(new NodeQualityTargetNumberFaultListExport());
                }
                return obj;
            }
            if (type == 1) {

                for (VTaskNodeQualityTargetNumberInfo record : entity) {
                    // 事件
                    NodeQualityTargetNumberEventListExport taskEventExport = new NodeQualityTargetNumberEventListExport();
                    taskEventExport.setDestName(record.getDestName());
                    taskEventExport.setEventNumber(record.getEventNumber());
                    taskEventExport.setSourceIp(record.getSourceIp());
                    taskEventExport.setErrorRoute(getStr(record.getPreFurthestIp(), record.getErrorIp()));
                    taskEventExport.setDestIpAndMac(getDestIpAndMac(record.getDestIp(), record.getDestMac()));
                    taskEventExport.setTaskType(ConfigTypeEnum.lable(record.getTaskType()));
                    obj.add(taskEventExport);
                }
            } else {
                for (VTaskNodeQualityTargetNumberInfo record : entity) {
                    // 故障
                    NodeQualityTargetNumberFaultListExport taskFaultExport = new NodeQualityTargetNumberFaultListExport();
                    taskFaultExport.setDestName(record.getDestName());
                    taskFaultExport.setFaultNumber(record.getEventNumber());
                    taskFaultExport.setSourceIp(record.getSourceIp());
                    taskFaultExport.setErrorRoute(getStr(record.getPreFurthestIp(), record.getErrorIp()));
                    taskFaultExport.setDestIpAndMac(getDestIpAndMac(record.getDestIp(), record.getDestMac()));
                    taskFaultExport.setTaskType(ConfigTypeEnum.lable(record.getTaskType()));
                    obj.add(taskFaultExport);
                }
            }
            return obj;
        }

        @Override
        public void writeToFile(List<? extends ExportEntity> entity, HttpServletResponse response) throws IOException {
            // 使用EasyExcel生成Excel文件并将其写入到输出流
            if (entity.get(0) instanceof NodeQualityTargetNumberEventListExport) {
                EasyExcel.write(response.getOutputStream(), NodeQualityTargetNumberEventListExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage))
                        .sheet("Sheet 1").doWrite(entity);
            } else if (entity.get(0) instanceof NodeQualityTargetNumberFaultListExport) {
                EasyExcel.write(response.getOutputStream(), NodeQualityTargetNumberFaultListExport.class
                ).registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite(entity);
            }
        }
    }


    private static class QualityTargetNumberInfoList {

        private List<VTaskNodeQualityTargetNumberInfo> dataList;
        private List<Map<String, Object>> selectDataList;

        public QualityTargetNumberInfoList() {
            this.dataList = Collections.EMPTY_LIST;
            this.selectDataList = Collections.EMPTY_LIST;
        }

        public List<VTaskNodeQualityTargetNumberInfo> getDataList() {
            return dataList;
        }

        public void setDataList(List<VTaskNodeQualityTargetNumberInfo> dataList) {
            this.dataList = dataList;
        }

        public List<Map<String, Object>> getSelectDataList() {
            return selectDataList;
        }

        public void setSelectDataList(List<Map<String, Object>> selectDataList) {
            this.selectDataList = selectDataList;
        }
    }

    private static class TaskNodeQualityTargetNumberInfoObject {
        private Map<Integer, Integer> eventDataMap = Collections.EMPTY_MAP;
        private List<VNodeQualityEventInfo> resPages = Collections.EMPTY_LIST;

        public TaskNodeQualityTargetNumberInfoObject(List<VNodeQualityEventInfo> pages) {
            // 分组计算故障和事件数
            // 不在数据库里面分组,会查询数据量太大，内存溢出
            if (!CollectionUtils.isEmpty(pages)) {
                this.eventDataMap = new HashMap<>(pages.size());
                this.resPages = new ArrayList<>(pages.size());

                pages.stream().collect(Collectors.groupingBy(VNodeQualityEventInfo::getTaskId)).forEach((key, values) -> {
                    eventDataMap.put(key, values.size());
                    resPages.add(values.get(0));
                });
            }
        }

        public Map<Integer, Integer> getEventDataMap() {
            return eventDataMap;
        }

        public void setEventDataMap(Map<Integer, Integer> eventDataMap) {
            this.eventDataMap = eventDataMap;
        }

        public List<VNodeQualityEventInfo> getResPages() {
            return resPages;
        }

        public void setResPages(List<VNodeQualityEventInfo> resPages) {
            this.resPages = resPages;
        }
    }
}
