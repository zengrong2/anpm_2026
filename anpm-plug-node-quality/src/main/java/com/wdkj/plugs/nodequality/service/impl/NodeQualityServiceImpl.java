package com.wdkj.plugs.nodequality.service.impl;

import cn.hutool.core.map.MapUtil;
import com.alibaba.excel.EasyExcel;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.excel.MyWriteHandler;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.excel.TaskEventExport;
import com.wdkj.plugs.model.vo.excel.TaskFaultExport;
import com.wdkj.plugs.nodequality.dao.click.INodeQualityClickDao;
import com.wdkj.plugs.nodequality.dao.mysql.INodeQualityDao;
import com.wdkj.plugs.nodequality.dao.mysql.IRunTimeDataDao;
import com.wdkj.plugs.nodequality.handle.NodeQualityServiceHandle;
import com.wdkj.plugs.nodequality.service.INodeQualityService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.ExportEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.excel.AbstractExcelExporter;
import com.wdkj.plugs.utils.excel.ExportEntity;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import java.io.IOException;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@Service
public class NodeQualityServiceImpl implements INodeQualityService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(NodeQualityServiceImpl.class);
    @Autowired
    private INodeQualityDao nodeQualityDao;

    @Autowired
    private INodeQualityClickDao nodeQualityClickDao;

    @Autowired
    private IRunTimeDataDao runTimeDataDao;

    @Resource
    private NodeQualityServiceHandle nodeQualityServiceHandle;


    @Override
    public VNodeQualityStatistic getTaskNumber(List<Integer> orgIds, NodeQualityQuery nodeQualityQuery) {
        // 时间类型1：中断，2:劣化
        final Integer brokenType = 1;
        final Integer degradationType = 2;
        VNodeQualityStatistic nodeQualityStatistic = new VNodeQualityStatistic();
        // 根据机构查询任务id集合
        long a = System.currentTimeMillis();
        List<Integer> tasksIds = nodeQualityDao.findTaskIdsByOrgIds(nodeQualityQuery.getOrgIdList());
        if (null == tasksIds || tasksIds.size() == 0) {
            return nodeQualityStatistic;
        }
        nodeQualityQuery.setTaskIds(tasksIds);
        long b = System.currentTimeMillis();
        logger.info("拨测分析-链路质差耗时=" + (b - a));
//        nodeQualityQuery.setTaskIds(taskIdList);
        // 所有任务数
        // 只受自身权限控制，不受其他条件约束 -- 目前规则更改，也同时受筛选机构限制
        Integer nodeSize = nodeQualityDao.getTaskNumberAll(orgIds, null);
        long c = System.currentTimeMillis();
        logger.info("22拨测分析-链路质差耗时=" + (c - b));
        nodeQualityStatistic.setTotalTaskNum(nodeSize == null ? 0 : nodeSize);
        List<VNodeQualityInfo> allBrokenDegradationLinkIds = new ArrayList<>();
        // 中断任务数/劣化任务数
        if (nodeQualityQuery.getType() == TypeEnum.TYPE1.code()) { // 事件
            allBrokenDegradationLinkIds = nodeQualityClickDao.getBrokenOrDegradTaskNumTemp(nodeQualityQuery, null);
//            handleMapStatistic(nodeQualityQuery,allBrokenDegradationLinkIds);
            if (null != allBrokenDegradationLinkIds && allBrokenDegradationLinkIds.size() > 0) {
                Long brokenNumLong = allBrokenDegradationLinkIds.stream().filter(link -> link.getBrokenDuration() > 0).count();
                Long degradationNumLong = allBrokenDegradationLinkIds.stream().filter(link -> link.getDegradationDuration() > 0).count();
                nodeQualityStatistic.setBrokenTaskNum(brokenNumLong.intValue());
                nodeQualityStatistic.setDegradationTaskNum(degradationNumLong.intValue());
            } else {
                nodeQualityStatistic.setBrokenTaskNum(0);
                nodeQualityStatistic.setDegradationTaskNum(0);
            }
        } else if (nodeQualityQuery.getType() == TypeEnum.TYPE2.code()) { // 故障
            allBrokenDegradationLinkIds = nodeQualityClickDao.getBrokenOrDegradTaskNumTemp(nodeQualityQuery, null);
//            handleMapStatistic(nodeQualityQuery,allBrokenDegradationLinkIds);
            if (null != allBrokenDegradationLinkIds && allBrokenDegradationLinkIds.size() > 0) {
                Long brokenNumLong = allBrokenDegradationLinkIds.stream().filter(link -> link.getBrokenDuration() > 0).count();
                Long degradationNumLong = allBrokenDegradationLinkIds.stream().filter(link -> link.getDegradationDuration() > 0).count();
                nodeQualityStatistic.setBrokenTaskNum(brokenNumLong.intValue());
                nodeQualityStatistic.setDegradationTaskNum(degradationNumLong.intValue());
            } else {
                nodeQualityStatistic.setBrokenTaskNum(0);
                nodeQualityStatistic.setDegradationTaskNum(0);
            }
        }
        // 查询不正常链路数 计算正常链路数
        Integer errorNodeNum = allBrokenDegradationLinkIds.size();
        long e = System.currentTimeMillis();
        long f = System.currentTimeMillis();
        logger.info("33拨测分析-链路质差耗时=" + (f - e));
        nodeQualityStatistic.setNormalTaskNum((nodeSize - errorNodeNum) < 0 ? 0 : (nodeSize - errorNodeNum));
        return nodeQualityStatistic;
    }

    private void handleMapStatistic(NodeQualityQuery nodeQualityQuery, List<VNodeQualityInfo> pages) {
        List<VNodeQualityInfo> brokenPages = nodeQualityClickDao.getBrokenTaskBrokenOrDegradTaskNum(nodeQualityQuery, null);
        List<VNodeQualityInfo> degradationPages = nodeQualityClickDao.getDegradationTaskBrokenOrDegradTaskNum(nodeQualityQuery, null);
        Map<String, VNodeQualityInfo> mapPages = new HashMap<>();
        for (VNodeQualityInfo vNodeQualityInfo : brokenPages) {
            vNodeQualityInfo.setDegradationDuration(0);
            mapPages.put(vNodeQualityInfo.getLinkIds(), vNodeQualityInfo);
        }
        for (VNodeQualityInfo degradationVNodeQualityInfo : degradationPages) {
            if (null != mapPages) {
                VNodeQualityInfo brokenVNodeQualityInfo = mapPages.get(degradationVNodeQualityInfo.getLinkIds());
                if (null != brokenVNodeQualityInfo) {
                    brokenVNodeQualityInfo.setDegradationDuration(degradationVNodeQualityInfo.getDegradationDuration());
                    brokenVNodeQualityInfo.setEventIds(brokenVNodeQualityInfo.getEventIds() + degradationVNodeQualityInfo.getEventIds());
                    mapPages.put(degradationVNodeQualityInfo.getLinkIds(), brokenVNodeQualityInfo);
                } else {
                    degradationVNodeQualityInfo.setBrokenDuration(0);
                    mapPages.put(degradationVNodeQualityInfo.getLinkIds(), degradationVNodeQualityInfo);
                }
            }
        }
        for (Map.Entry<String, VNodeQualityInfo> entry : mapPages.entrySet()) {
            pages.add(entry.getValue());
        }
    }


    /*@Override
    public List<VNodeQualityTop> getBrokenAndDegradTaskTop(NodeQualityTopQuery nodeQualityTopQuery, Integer eventType) {
        List<VNodeQualityTop> dataList = new ArrayList<VNodeQualityTop>();
//        获取事件及故障中断数据
        // 根据机构查询任务id集合
        if(null == nodeQualityTopQuery.getType()){
            return dataList;
        }
        if (nodeQualityTopQuery.getType() == TypeEnum.TYPE1.code()) {//事件
            dataList = nodeQualityClickDao.getBrokenAndDegradTaskTop(nodeQualityTopQuery, eventType);
        } else if (nodeQualityTopQuery.getType() == TypeEnum.TYPE2.code()) {//故障
            dataList = nodeQualityClickDao.getBrokenAndDegradTaskTop(nodeQualityTopQuery, eventType);
        }
        // 去空格
        for(int i = 0; i < dataList.size(); i++){
        	try {
                List<String> eventIdList = new ArrayList<>();
                List<String> destIpList = new ArrayList<>();

                if(StringUtils.isNotEmpty(dataList.get(i).getEventIds())){
                    String eventIdStr=dataList.get(i).getEventIds();
                    eventIdStr=eventIdStr.replace("]", "");
                    eventIdStr=eventIdStr.replace("[", "");
                    String[] eventIdStrList=eventIdStr.split(",");
                    for(String eventId:eventIdStrList) {
                   	 if(StringUtils.isEmpty(eventId)) {
                   		 continue;
                   	 }
                   	 if(!eventIdList.contains(eventId)) {
                   		eventIdList.add(eventId);
                   	 }
                    }
               }

                if(StringUtils.isNotEmpty(dataList.get(i).getDestIps())){
                     String destIpStr=dataList.get(i).getDestIps();
                     destIpStr=destIpStr.replace("]", "");
                     destIpStr=destIpStr.replace("[", "");
                     String[] destIpStrList=destIpStr.split(",");
                     for(String destIp:destIpStrList) {
                    	 if(StringUtils.isEmpty(destIp)) {
                    		 continue;
                    	 }
                    	 if(!destIpList.contains(destIp)) {
                    		 destIpList.add(destIp);
                    	 }
                     }
                }

                 dataList.get(i).setAffectEventNum(eventIdList.size());
                 dataList.get(i).setEventIds(eventIdList.toString());
                 dataList.get(i).setDestIpNum(destIpList.size());
        		 dataList.get(i).setPreIp(dataList.get(i).getPreIp().trim());
                 dataList.get(i).setCurIp(dataList.get(i).getCurIp().trim());
                 dataList.get(i).setProbeIp(dataList.get(i).getProbeIp().trim());
                dataList.get(i).setBrokenAllDuration(dataList.get(i).getBrokenDuration() * destIpList.size());
                dataList.get(i).setDegradationAllDuration(dataList.get(i).getDegradationDuration() * destIpList.size());
			} catch (Exception e) {
			     e.printStackTrace();
			}
        }
        if (TypeEnum.TYPE1.code() == eventType) {
            dataList = dataList.stream().sorted(Comparator.comparing(VNodeQualityTop::getBrokenAllDuration).reversed()).collect(Collectors.toList());
        }else{
            dataList = dataList.stream().sorted(Comparator.comparing(VNodeQualityTop::getDegradationAllDuration).reversed()).collect(Collectors.toList());
        }
        return dataList;
    }*/
    @Override
    public List<VNodeQualityTop> getBrokenAndDegradTaskTop(NodeQualityTopQuery nodeQualityTopQuery, Integer eventType) {
        List<VNodeQualityTop> dataList = new ArrayList<VNodeQualityTop>();
////        获取事件及故障中断数据
//        // 根据机构查询任务id集合
//        if (null == nodeQualityTopQuery.getType()) {
//            return dataList;
//        }
//        //根据条件获取拨测任务
//        List<Integer> tasksIds = nodeQualityDao.findTaskIdsByOrgIds(nodeQualityTopQuery.getOrgIdList());
//        if (null == tasksIds || tasksIds.size() == 0) {
//            return dataList;
//        }
//        nodeQualityTopQuery.setTaskIds(tasksIds);
//        if (nodeQualityTopQuery.getType() == TypeEnum.TYPE1.code()) {//事件
//            dataList = nodeQualityClickDao.getBrokenAndDegradTaskTopTemp(nodeQualityTopQuery, eventType);
////            handleMapTopPages(nodeQualityTopQuery,eventType, dataList);
//
//        } else if (nodeQualityTopQuery.getType() == TypeEnum.TYPE2.code()) {//故障
//            dataList = nodeQualityClickDao.getBrokenAndDegradTaskTopTemp(nodeQualityTopQuery, eventType);
////            handleMapTopPages(nodeQualityTopQuery,eventType, dataList);
//        }
//        //处理获取所有链路得影响目标数
//        /*List<String> linkIds = dataList.stream().distinct().map(da->da.getLinkIds()).collect(Collectors.toList());
//        Map<String, EngineLinkVo> engineLinkVosMap = handleEngineLinkVosMap(linkIds);*/
//        //处理获取所有得事件和告警事件数据
//        List<String> allIds = dataList.stream().distinct().map(da -> da.getEventIds()).collect(Collectors.toList());
////        Map<String, VNodeQualityEventInfo> allEngineEventMap = handleAllEngineEventMap(nodeQualityTopQuery.getType(), allIds,nodeQualityTopQuery.getStartTime(),nodeQualityTopQuery.getEndTime());
//        Map<String, VNodeQualityEventInfo> allEngineEventMap = handleAllEngineEventMap(nodeQualityTopQuery.getType(), null, nodeQualityTopQuery.getStartTime(), nodeQualityTopQuery.getEndTime());
//        // 去空格
//        for (int i = 0; i < dataList.size(); i++) {
//            try {
//                List<String> newLinkIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(dataList.get(i).getLinkIds());
//                if (null != newLinkIds && newLinkIds.size() > 0) {
//                    dataList.get(i).setLinkIds(newLinkIds.stream().collect(Collectors.joining(",")));
//                }
//                /*if(null == engineLinkVosMap || null == engineLinkVosMap.get(dataList.get(i).getLinkIds())){
//                    continue;
//                }*/
//                List<String> eventIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(dataList.get(i).getEventIds());
//                //获取该链路的所有事件数据
//                List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
//                if (null != allEngineEventMap && allEngineEventMap.size() > 0 && null != eventIds && eventIds.size() > 0) {
//                    for (String eventId : eventIds) {
//                        VNodeQualityEventInfo vNodeQualityEventInfo = allEngineEventMap.get(eventId);
//                        if (null != vNodeQualityEventInfo) {
//                            vNodeQualityEventInfos.add(vNodeQualityEventInfo);
//                        }
//                    }
//                }
//                long destIpNumLong = null != vNodeQualityEventInfos ? vNodeQualityEventInfos.stream().map(node -> node.getDestIp()).distinct().count() : 0;
//                int destIpNum = Integer.parseInt(String.valueOf(destIpNumLong));
//                dataList.get(i).setEventIds(vNodeQualityEventInfos.stream().map(node -> String.valueOf(node.getId())).collect(Collectors.joining(", ")));//事件ids
//                /*String currentNodeIp = null != engineLinkVosMap  && null != engineLinkVosMap.get(dataList.get(i).getLinkIds())? engineLinkVosMap.get(dataList.get(i).getLinkIds()).getCurrentNodeIp():"";
//                String nextNodeIp = null != engineLinkVosMap  && null != engineLinkVosMap.get(dataList.get(i).getLinkIds())? engineLinkVosMap.get(dataList.get(i).getLinkIds()).getNextNodeIp():"";*/
//                dataList.get(i).setDestIpNum(destIpNum);
//                /*dataList.get(i).setPreIp(currentNodeIp);
//                dataList.get(i).setCurIp(nextNodeIp);
//                String sourceIp = null != engineLinkVosMap && null != engineLinkVosMap.get(dataList.get(i).getLinkIds())? engineLinkVosMap.get(dataList.get(i).getLinkIds()).getSourceIp():"";
//                dataList.get(i).setProbeIp(sourceIp);*/
//                dataList.get(i).setBrokenAllDuration(null != dataList.get(i).getBrokenDuration() ? dataList.get(i).getBrokenDuration() * destIpNum : 0);
//                dataList.get(i).setDegradationAllDuration(null != dataList.get(i).getDegradationDuration() ? dataList.get(i).getDegradationDuration() * destIpNum : 0);
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
//        }
//        if (TypeEnum.TYPE1.code() == eventType) {
//            dataList = dataList.stream().filter(top -> null != top.getBrokenDuration() && top.getBrokenDuration() > 0).sorted(Comparator.comparing(VNodeQualityTop::getBrokenAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
//        } else {
//            dataList = dataList.stream().filter(top -> null != top.getDegradationDuration() && top.getDegradationDuration() > 0).sorted(Comparator.comparing(VNodeQualityTop::getDegradationAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
//        }
//        //处理显示链路ip信息
//        List<String> linkIds = dataList.stream().distinct().map(da -> da.getLinkIds()).collect(Collectors.toList());
//        Map<String, EngineLinkVo> engineLinkVosMap = handleEngineLinkVosMap(linkIds);
//        for (int i = 0; i < dataList.size(); i++) {
//            try {
//                String currentNodeIp = null != engineLinkVosMap && null != engineLinkVosMap.get(dataList.get(i).getLinkIds()) ? engineLinkVosMap.get(dataList.get(i).getLinkIds()).getCurrentNodeIp() : "";
//                String nextNodeIp = null != engineLinkVosMap && null != engineLinkVosMap.get(dataList.get(i).getLinkIds()) ? engineLinkVosMap.get(dataList.get(i).getLinkIds()).getNextNodeIp() : "";
//                dataList.get(i).setPreIp(currentNodeIp);
//                dataList.get(i).setCurIp(nextNodeIp);
//                String sourceIp = null != engineLinkVosMap && null != engineLinkVosMap.get(dataList.get(i).getLinkIds()) ? engineLinkVosMap.get(dataList.get(i).getLinkIds()).getSourceIp() : "";
//                dataList.get(i).setProbeIp(sourceIp);
//            } catch (Exception e) {
//                e.printStackTrace();
//            }
//        }
        return dataList;
    }

    private void handleMapTopPages(NodeQualityTopQuery nodeQualityListQuery, Integer eventType, List<VNodeQualityTop> pages) {
        List<VNodeQualityTop> brokenPages = nodeQualityClickDao.getBrokenTaskBrokenAndDegradTaskTop(nodeQualityListQuery, eventType);
        List<VNodeQualityTop> degradationPages = nodeQualityClickDao.getDegradationTaskBrokenAndDegradTaskTop(nodeQualityListQuery, eventType);
        Map<String, VNodeQualityTop> mapPages = new HashMap<>();
        for (VNodeQualityTop vNodeQualityInfo : brokenPages) {
            vNodeQualityInfo.setDegradationDuration(0);
            mapPages.put(vNodeQualityInfo.getLinkIds(), vNodeQualityInfo);
        }
        for (VNodeQualityTop degradationVNodeQualityInfo : degradationPages) {
            if (null != mapPages) {
                VNodeQualityTop brokenVNodeQualityInfo = mapPages.get(degradationVNodeQualityInfo.getLinkIds());
                if (null != brokenVNodeQualityInfo) {
                    brokenVNodeQualityInfo.setDegradationDuration(degradationVNodeQualityInfo.getDegradationDuration());
                    brokenVNodeQualityInfo.setEventIds(brokenVNodeQualityInfo.getEventIds() + degradationVNodeQualityInfo.getEventIds());
                    mapPages.put(degradationVNodeQualityInfo.getLinkIds(), brokenVNodeQualityInfo);
                } else {
                    degradationVNodeQualityInfo.setBrokenDuration(0);
                    mapPages.put(degradationVNodeQualityInfo.getLinkIds(), degradationVNodeQualityInfo);
                }
            }
        }
        for (Map.Entry<String, VNodeQualityTop> entry : mapPages.entrySet()) {
            pages.add(entry.getValue());
        }
    }

    /**
     * 　* @description: 故障统计指标
     * 　* @param
     * 　* @return
     */
    /*@Override
    public PageList<VNodeQualityInfo> getTaskAnalysisList(NodeQualityListQuery nodeQualityListQuery) throws ParseException {
        if (nodeQualityListQuery.getPageNo() == null) {
            nodeQualityListQuery.setPageNo(1);
        }
        if (nodeQualityListQuery.getPageSize() == null) {
            nodeQualityListQuery.setPageSize(5);
        }
        PageBounds pageBounds = new PageBounds(nodeQualityListQuery.getPageNo(), nodeQualityListQuery.getPageSize());
        PageList<VNodeQualityInfo> pages = new PageList<>();
        if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
            pages = nodeQualityClickDao.getTaskAnalysisList(nodeQualityListQuery, pageBounds);
        } else {
            nodeQualityListQuery.setType(null == nodeQualityListQuery.getType()?TypeEnum.TYPE2.code():nodeQualityListQuery.getType());
            pages = nodeQualityClickDao.getTaskAnalysisList(nodeQualityListQuery, pageBounds);
        }
        // 去空格
        for(int i = 0; i < pages.size(); i++){
            try {
                List<String> eventIdList = new ArrayList<>();
                List<String> destIpList = new ArrayList<>();
                if(StringUtils.isNotEmpty(pages.get(i).getEventIds())){
                    String eventIdStr=pages.get(i).getEventIds();
                    eventIdStr=eventIdStr.replace("]", "");
                    eventIdStr=eventIdStr.replace("[", "");
                    String[] eventIdStrList=eventIdStr.split(",");
                    for(String eventId:eventIdStrList) {
                   	 if(StringUtils.isEmpty(eventId)) {
                   		 continue;
                   	 }
                   	 if(!eventIdList.contains(eventId)) {
                   		eventIdList.add(eventId);
                   	 }
                    }
               }

                if(StringUtils.isNotEmpty(pages.get(i).getDestIps())){
                    String destIpStr=pages.get(i).getDestIps();
                    destIpStr=destIpStr.replace("]", "");
                    destIpStr=destIpStr.replace("[", "");
                    String[] destIpStrList=destIpStr.split(",");
                    for(String destIp:destIpStrList) {
                   	 if(StringUtils.isEmpty(destIp)) {
                   		 continue;
                   	 }
                   	 if(!destIpList.contains(destIp)) {
                   		destIpList.add(destIp);
                   	 }
                    }
               }

                pages.get(i).setAffectEventNum(eventIdList.size());
                pages.get(i).setEventIds(eventIdList.toString());
                pages.get(i).setDestIpNum(destIpList.size());
                pages.get(i).setBrokenAllDuration(pages.get(i).getBrokenDuration() * destIpList.size());
                pages.get(i).setDegradationAllDuration(pages.get(i).getDegradationDuration() * destIpList.size());
                pages.get(i).setQualityAllDuration((pages.get(i).getBrokenDuration() + pages.get(i).getDegradationDuration()) * destIpList.size());
                pages.get(i).setPreIp(pages.get(i).getPreIp().trim());
                pages.get(i).setCurIp(pages.get(i).getCurIp().trim());
                pages.get(i).setProbeIp(pages.get(i).getProbeIp().trim());
                //计算中断和劣化平均时长
                if(pages.get(i).getBrokenDuration()!=null  &&
                   pages.get(i).getEventNum()!=null &&
                   pages.get(i).getEventNum()!=0) {
                	pages.get(i).setBrokenAverageDuration(pages.get(i).getBrokenDuration()/pages.get(i).getEventNum());
                }

                if(pages.get(i).getDegradationDuration()!=null  &&
                        pages.get(i).getDegradationEventNum()!=null &&
                        pages.get(i).getDegradationEventNum()!=0) {
                     	pages.get(i).setDegradationAverageDuration(pages.get(i).getDegradationDuration()/pages.get(i).getDegradationEventNum());
                     }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if(("qualityDuration").equals(nodeQualityListQuery.getSortName())){
            pages.sort(Comparator.comparing(VNodeQualityInfo::getQualityAllDuration).reversed());
        }
        return pages;
    }*/
    /*@Override
    public PageList<VNodeQualityInfo> getTaskAnalysisList(NodeQualityListQuery nodeQualityListQuery) throws ParseException {
        if (nodeQualityListQuery.getPageNo() == null) {
            nodeQualityListQuery.setPageNo(1);
        }
        if (nodeQualityListQuery.getPageSize() == null) {
            nodeQualityListQuery.setPageSize(5);
        }
        PageBounds pageBounds = new PageBounds(nodeQualityListQuery.getPageNo(), nodeQualityListQuery.getPageSize());
        PageList<VNodeQualityInfo> pages = new PageList<>();
        if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
            pages = nodeQualityClickDao.getTaskAnalysisList(nodeQualityListQuery, pageBounds);
        } else {
            nodeQualityListQuery.setType(null == nodeQualityListQuery.getType()?TypeEnum.TYPE2.code():nodeQualityListQuery.getType());
            pages = nodeQualityClickDao.getTaskAnalysisList(nodeQualityListQuery, pageBounds);
        }
        Map<String,EngineLinkVo> engineLinkVosMap = new HashMap<>(12);
        List<String> linkIds = pages.stream().distinct().map(da->da.getLinkIds()).collect(Collectors.toList());
        if(null != linkIds && linkIds.size() > 0){
            List<String> allLinkIds = new ArrayList<>();
            for (String linkId:linkIds) {
                List<String> routeIdss = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(linkId);
                allLinkIds.addAll(routeIdss);
            }
            List<EngineLinkVo> engineLinkVos = nodeQualityDao.findEngineLinkByLinkIds(allLinkIds);
            for (EngineLinkVo engineLinkVo:engineLinkVos) {
                engineLinkVosMap.put(String.valueOf(engineLinkVo.getLinkId()),engineLinkVo);
            }
        }
        // 去空格
        for(int i = 0; i < pages.size(); i++){
            try {
                List<String> newLinkIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(pages.get(i).getLinkIds());
                if(null != newLinkIds && newLinkIds.size() >0){
                    pages.get(i).setLinkIds(newLinkIds.stream().collect(Collectors.joining(",")));
                }
                int destIpNum = null != engineLinkVosMap  && null != engineLinkVosMap.get(pages.get(i).getLinkIds())? engineLinkVosMap.get(pages.get(i).getLinkIds()).getDestIps():0;
                List<String> brokenDegradationEventIds = new ArrayList<>();
                List<String> brokenEventIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(pages.get(i).getBrokenEventIds());
                int brokenEventIdsNum = StringUtils.analysisManyArrNum(pages.get(i).getBrokenEventIds());
                pages.get(i).setEventNum(brokenEventIdsNum);//次数
                brokenDegradationEventIds.addAll(brokenEventIds);
                List<String> degradationEventIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(pages.get(i).getDegradationEventIds());
                List<String> degradationDelayEventIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(pages.get(i).getDegradationDelayEventIds());
                List<String> degradationIdsAll = new ArrayList<>();
                if(null != degradationEventIds && degradationEventIds.size() > 0){
                    degradationIdsAll.addAll(degradationEventIds);
                }
                if(null != degradationDelayEventIds && degradationDelayEventIds.size() > 0){
                    degradationIdsAll.addAll(degradationDelayEventIds);
                }
                long  degradationIdsAllCount = degradationIdsAll.stream().distinct().count();
                pages.get(i).setDegradationEventNum(Integer.parseInt(String.valueOf(degradationIdsAllCount)));//次数
                brokenDegradationEventIds.addAll(degradationIdsAll);
                pages.get(i).setAffectEventNum(brokenDegradationEventIds.size());//关联事件数
                pages.get(i).setEventIds(brokenDegradationEventIds.toString());//事件ids
                String currentNodeIp = null != engineLinkVosMap && null != engineLinkVosMap.get(pages.get(i).getLinkIds())? engineLinkVosMap.get(pages.get(i).getLinkIds()).getCurrentNodeIp():"";
                String nextNodeIp = null != engineLinkVosMap && null != engineLinkVosMap.get(pages.get(i).getLinkIds())? engineLinkVosMap.get(pages.get(i).getLinkIds()).getNextNodeIp():"";
                int routeIdsNum = com.wdkj.plugs.utils.string.StringUtils.analysisManyArrNum(pages.get(i).getRouteId());//影响路径数
                pages.get(i).setLinkNum(routeIdsNum);
                pages.get(i).setDestIpNum(destIpNum);
                int brokenDuration = null != pages.get(i).getBrokenDuration() ? pages.get(i).getBrokenDuration().intValue():0;
                int degradationDuration = null != pages.get(i).getDegradationDuration() ? pages.get(i).getDegradationDuration().intValue():0;
                pages.get(i).setBrokenAllDuration(brokenDuration * destIpNum);
                pages.get(i).setDegradationAllDuration(degradationDuration * destIpNum);
                pages.get(i).setQualityAllDuration((brokenDuration + degradationDuration) * destIpNum);
                pages.get(i).setPreIp(currentNodeIp);
                pages.get(i).setCurIp(nextNodeIp);
                String sourceIp = null != engineLinkVosMap && null != engineLinkVosMap.get(pages.get(i).getLinkIds())? engineLinkVosMap.get(pages.get(i).getLinkIds()).getSourceIp():"";
                pages.get(i).setProbeIp(sourceIp);
                *//*pages.get(i).setProbeIp(pages.get(i).getProbeIp().trim());*//*
                //计算中断和劣化平均时长
                if(pages.get(i).getBrokenDuration()!=null  &&
                        pages.get(i).getEventNum()!=null &&
                        pages.get(i).getEventNum()!=0) {
                    pages.get(i).setBrokenAverageDuration(brokenDuration/pages.get(i).getEventNum());
                }

                if(pages.get(i).getDegradationDuration()!=null  &&
                        pages.get(i).getDegradationEventNum()!=null &&
                        pages.get(i).getDegradationEventNum()!=0) {
                    pages.get(i).setDegradationAverageDuration(degradationDuration/pages.get(i).getDegradationEventNum());
                }

            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        if(("qualityDuration").equals(nodeQualityListQuery.getSortName())){
            pages.sort(Comparator.comparing(VNodeQualityInfo::getQualityAllDuration).reversed());
        }
        return pages;
    }*/
    @Override
    public Map<String, Object> getTaskAnalysisList(NodeQualityListQuery nodeQualityListQuery) {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", nodeQualityListQuery.getPageSize());
        listPages.put("pages", nodeQualityListQuery.getPageNo());
        listPages.put("current", nodeQualityListQuery.getPageNo());
        listPages.put("records", new ArrayList<>());

        listPages.put("brokenTop", new ArrayList<>());
        listPages.put("degradationTop", new ArrayList<>());
        listPages.put("statistic", new VNodeQualityStatistic());

        if (nodeQualityListQuery.getPageNo() == null) {
            nodeQualityListQuery.setPageNo(1);
        }
        if (nodeQualityListQuery.getPageSize() == null) {
            nodeQualityListQuery.setPageSize(5);
        }
        //取消拨测任务条件
//        List<Integer> tasksIds = nodeQualityDao.findTaskIdsByOrgIds(nodeQualityListQuery.getOrgIdList());
//        if (null == tasksIds || tasksIds.size() == 0) {
//            return listPages;
//        }
//        nodeQualityListQuery.setTaskIds(tasksIds);
        List<VNodeQualityInfo> resPages = new PageList<>();
        List<VNodeQualityInfo> resPagesTemp = new PageList<>();
        List<VNodeQualityInfo> pages = new PageList<>();
        long a = System.currentTimeMillis();
        //获取两天前的0点
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = Long.parseLong(nodeQualityListQuery.getStartTime());
        long endTime = Long.parseLong(nodeQualityListQuery.getEndTime());
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;
        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);


        Map<Integer, Object> eventIdMap = new HashMap<>();
        Map<String, Map<String, Object>> allEngineEventMap = new HashMap<>();
        Map<String, EngineLinkVo> engineLinkVosMap = new HashMap<>();

        //查询ck实时数据,实时新数据
        long finalStartTime = startTime;
        // 查询旧的运行时长数据
        long finalOldStartTime = oldStartTime;
        final boolean searchKey = StringUtils.isNotBlank(nodeQualityListQuery.getKeyWord());

        CompletableFuture<List<VNodeQualityInfo>> taskPageFuture = CompletableFuture.supplyAsync(() -> {
            //查询最新数据
            long queryStartTimeLong = System.currentTimeMillis();
            List<VNodeQualityInfo> pageTemp = new LinkedList<>();
            if (queryNew) {
                if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
                    pageTemp = nodeQualityClickDao.getTaskAnalysisListTemp(nodeQualityListQuery, finalStartTime, endTime);
                } else {
                    nodeQualityListQuery.setType(null == nodeQualityListQuery.getType() ? TypeEnum.TYPE2.code() : nodeQualityListQuery.getType());
                    pageTemp = nodeQualityClickDao.getTaskAnalysisListTemp(nodeQualityListQuery, finalStartTime, endTime);
                }
            }
            logger.info("ck查询耗时:" + (System.currentTimeMillis() - queryStartTimeLong));

            //组合数据,主要是把旧数据组合到最新数据中
            if (queryOld) {
                queryStartTimeLong = System.currentTimeMillis();
                List<RunTimeDataPo> runTimeList = runTimeDataDao.getRunTimeDataList(finalOldStartTime, oldEndTime, TypeEnum.TYPE3.code());
                logger.info("查询旧历史事件数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
                List<VNodeQualityInfo> newList = new ArrayList<>(pageTemp);
                Map<String, List<VNodeQualityInfo>> infoMap = newList.stream().collect(Collectors.groupingBy(VNodeQualityInfo::getLinkIds));
                for (RunTimeDataPo runTimeData : runTimeList) {
                    String linkIds = runTimeData.getDataId().toString();
                    if (!infoMap.containsKey(linkIds)) {
                        VNodeQualityInfo newInfo = new VNodeQualityInfo();
                        newInfo.setLinkIds(linkIds);
                        newInfo.setBrokenDuration(0);
                        newInfo.setDegradationDuration(0);
                        infoMap.put(linkIds, Collections.singletonList(newInfo));
                        pageTemp.add(newInfo);
                    }
                    VNodeQualityInfo info = infoMap.get(linkIds).get(0);
                    if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {
                        info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                        info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDegradationDuration().intValue());
                        //处理id
                        if (runTimeData.getEventIds() != null) {
                            String[] eventIds = runTimeData.getEventIds().split(",");
                            info.getIdList().addAll(handleIds(eventIds));
                        }
                    } else {
                        info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getAlarmBrokenDuration().intValue());
                        info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getAlarmDegradationDuration().intValue());
                        //处理id
                        if (runTimeData.getAlarmIds() != null) {
                            String[] alarmIds = runTimeData.getAlarmIds().split(",");
                            for (String alarmId : alarmIds) {
                                info.getIdList().add(alarmId);
                            }
                        }
                    }
                }
            }

            return pageTemp;
        });

        // 使用 thenCompose 确保 taskPageFuture 完成后再执行其他任务，并且 taskRunTimeFuture 需要使用 taskPageFuture 的返回值 pageTemp
        CompletableFuture<Void> allTasksFuture = taskPageFuture.thenCompose(pageTemp -> {
            // 查询 eventId数据
            CompletableFuture<Map<Integer, Object>> eventIdMapFuture = CompletableFuture.supplyAsync(() -> {
                Map<Integer, Object> eventIdMapTemp = new LinkedHashMap();
                if (nodeQualityListQuery.getType() != 1) {
                    long queryStartTimeLong = System.currentTimeMillis();
                    eventIdMapTemp = nodeQualityServiceHandle.getLinkAlarmIdList(nodeQualityListQuery);
                    logger.info("查询告警link数据总耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
                } else {
                    long queryStartTimeLong = System.currentTimeMillis();
                    eventIdMapTemp = nodeQualityServiceHandle.getLinkEventIdList(nodeQualityListQuery);
                    logger.info("查询事件link数据总耗时--:" + (System.currentTimeMillis() - queryStartTimeLong));
                }
                return eventIdMapTemp;
            });

            // 更具关键字查询
            CompletableFuture<Map<String, EngineLinkVo>> engineLinkVosMapFuture = CompletableFuture.supplyAsync(() -> {
                long c = System.currentTimeMillis();
                Map<String, EngineLinkVo> engineLinkVosMapTemp = new LinkedHashMap<>();
                if (searchKey) {
                    List<String> linkIds = pageTemp.stream().distinct().map(VNodeQualityInfo::getLinkIds).collect(Collectors.toList());
                    if (CollectionUtils.isEmpty(linkIds)) {
                        return Collections.EMPTY_MAP;
                    }
                    engineLinkVosMapTemp = handleEngineLinkVosMap(linkIds);
                }
                logger.info("链路质差查询 findEngineLinkByLinkIds =" + (System.currentTimeMillis() - c));
                return engineLinkVosMapTemp;
            });

            // 查询故障数
            CompletableFuture<Map<String, Map<String, Object>>> allEngineEventFuture = CompletableFuture.supplyAsync(() -> {
                if (CollectionUtils.isEmpty(pageTemp)) {
                    return Collections.EMPTY_MAP;
                }
                return handleAllEngineEventMap(nodeQualityListQuery.getType(), Long.parseLong(nodeQualityListQuery.getStartTime()), Long.parseLong(nodeQualityListQuery.getEndTime()));
            });

            return CompletableFuture.allOf(eventIdMapFuture, engineLinkVosMapFuture, allEngineEventFuture)
                    .thenApply(v -> {
                        // 获取查询结果
                        pages.addAll(getFutureResult(taskPageFuture));
                        eventIdMap.putAll(getFutureResult(eventIdMapFuture));
                        allEngineEventMap.putAll(getFutureResult(allEngineEventFuture));
                        engineLinkVosMap.putAll(getFutureResult(engineLinkVosMapFuture));

                        // 处理事件/告警id
                        if (!CollectionUtils.isEmpty(eventIdMap)) {
                            for (VNodeQualityInfo page : pages) {
                                Integer intLinkId = Integer.parseInt(page.getLinkIds());
                                if (eventIdMap.containsKey(intLinkId)) {
                                    String eventIds = MapUtil.getStr(eventIdMap, intLinkId, "");
                                    page.setIdList(StringUtils.getList(eventIds));
                                }
                            }
                        }
                        return null; // 最终返回处理结果
                    });

        });
        // 执行所有任务并等待完成
        allTasksFuture.join();

        List<String> brokenNumLinkIds = Lists.newLinkedList();
        List<String> degradationNumLinkIds = Lists.newLinkedList();
        // 去空格
        for (int i = 0, size = pages.size(); i < size; i++) {
            try {
                List<String> newLinkIds = StringUtils.analysisManyArr(pages.get(i).getLinkIds());
                if (CollectionUtils.isEmpty(newLinkIds)) {
                    pages.get(i).setLinkIds(String.join(",", newLinkIds));
                }
                if (searchKey) {
                    if (null == engineLinkVosMap.get(pages.get(i).getLinkIds())) {
                        continue;
                    }
                }
                List<String> eventIds = Lists.newArrayList(Sets.newHashSet(pages.get(i).getIdList()));
                //获取该链路的所有事件数据
                List<Map<String, Object>> vNodeQualityEventInfos = new ArrayList<>();
                if (!CollectionUtils.isEmpty(eventIds)) {
                    for (String eventId : eventIds) {
                        Map<String, Object> vNodeQualityEventInfo = allEngineEventMap.get(eventId);
                        if (null != vNodeQualityEventInfo) {
                            vNodeQualityEventInfos.add(vNodeQualityEventInfo);
                        }
                    }
                }
                long destIpNumLong = vNodeQualityEventInfos.stream().filter(qe -> StringUtils.isNoneBlank(MapUtil.getStr(qe, "taskId"))).map(data -> MapUtil.getStr(data, "taskId")).distinct().count();
                int destIpNum = Integer.parseInt(String.valueOf(destIpNumLong));
                //中断事件
                List<Map<String, Object>> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> {
                    Integer eventType = MapUtil.getInt(node, "eventType", -1);
                    return 1 == eventType;
                }).collect(Collectors.toList());
                //劣化事件  这里可以分开查询
                List<Map<String, Object>> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> {
                    Integer eventType = MapUtil.getInt(node, "eventType", -1);
                    return (2 == eventType || 3 == eventType);
                }).collect(Collectors.toList());
                //处理获取劣化次数
                //1中断和劣化统一时间发生，劣化事件id被覆盖后处理后，还有得所有劣化事件ids
                List<Map<String, Object>> vNodeQualityBrokenMixedEventInfos = handleBrokenStartAndEndTime(brokenEvens);
                pages.get(i).setEventNum(null == vNodeQualityBrokenMixedEventInfos ? 0 : vNodeQualityBrokenMixedEventInfos.size());//中断次数
                int degradationCount = handleDegradationCount(vNodeQualityBrokenMixedEventInfos, degradationEvens);
                if (0 == pages.get(i).getDegradationDuration()) {
                    pages.get(i).setDegradationEventNum(0);//次数
                } else {
                    pages.get(i).setDegradationEventNum(degradationCount);//次数
                }

                // 时延劣化
                Long degradationEventNum = vNodeQualityEventInfos.stream().filter(node -> {
                    Integer eventType = MapUtil.getInt(node, "eventType", -1);
                    return 2 == eventType;
                }).count();
                pages.get(i).setQueryDegradationEventNum(degradationEventNum == null ? 0 : degradationEventNum.intValue());
                // 丢包劣化
                Long packetLossDegradationEventNum = vNodeQualityEventInfos.stream().filter(node -> {
                    Integer eventType = MapUtil.getInt(node, "eventType", -1);
                    return 3 == eventType;
                }).count();
                pages.get(i).setQueryPacketLossDegradationEventNum(packetLossDegradationEventNum == null ? 0 : packetLossDegradationEventNum.intValue());


                Long affectEventNum = vNodeQualityEventInfos.stream().filter(qe -> StringUtils.isNoneBlank(MapUtil.getStr(qe, "taskId"))).count();
                pages.get(i).setAffectEventNum(affectEventNum.intValue());//该链路所有的关联事件数
                pages.get(i).setEventIds(vNodeQualityEventInfos.stream().map(node -> MapUtil.getStr(node, "id")).collect(Collectors.joining(", ")));//事件ids
                pages.get(i).setDestIpNum(destIpNum);//影响目标数
                int brokenDuration = null != pages.get(i).getBrokenDuration() ? pages.get(i).getBrokenDuration() : 0;
                int degradationDuration = null != pages.get(i).getDegradationDuration() ? pages.get(i).getDegradationDuration() : 0;
                pages.get(i).setBrokenAllDuration(brokenDuration * destIpNum);
                pages.get(i).setDegradationAllDuration(degradationDuration * destIpNum);
                pages.get(i).setQualityDuration((brokenDuration + degradationDuration));
                pages.get(i).setQualityAllDuration((brokenDuration + degradationDuration) * destIpNum);
                //计算中断和劣化平均时长
                if (pages.get(i).getBrokenDuration() != null &&
                        pages.get(i).getEventNum() != null &&
                        pages.get(i).getEventNum() != 0) {
                    pages.get(i).setBrokenAverageDuration(brokenDuration / pages.get(i).getEventNum());
                }

                if (pages.get(i).getDegradationDuration() != null &&
                        pages.get(i).getDegradationEventNum() != null &&
                        pages.get(i).getDegradationEventNum() != 0) {
                    pages.get(i).setDegradationAverageDuration(degradationDuration / pages.get(i).getDegradationEventNum());
                }
                Integer degradationNum = pages.get(i).getDegradationEventNum();
                Integer brokenDurationNum = pages.get(i).getEventNum();
                if (degradationNum == 0 && brokenDurationNum == 0) {
                    continue;
                }

                boolean faultTypeQueryCondition = false;
                // 故障类型查询:1：中断 2：时延劣化 3：丢包劣化 ，4 时延丢包劣化
                Integer faultType = nodeQualityListQuery.getFaultType();
                if (Objects.nonNull(faultType)) {
                    Integer faultTypeResult = null;
                    if (TypeEnum.TYPE1.code() == faultType) {
                        faultTypeResult = pages.get(i).getEventNum();
                    } else if (TypeEnum.TYPE2.code() == faultType) {
                        faultTypeResult = pages.get(i).getQueryDegradationEventNum();
                    } else if (TypeEnum.TYPE3.code() == faultType) {
                        faultTypeResult = pages.get(i).getQueryPacketLossDegradationEventNum();
                    }
                    // 等于空，就直接不返回到前端
                    if (Objects.isNull(faultTypeResult) || faultTypeResult == 0) {
//                        continue;
                        faultTypeQueryCondition = true;
                    }
                }

                if (pages.get(i).getBrokenDuration() > 0) {
                    brokenNumLinkIds.add(pages.get(i).getLinkIds());
                }
                if (pages.get(i).getDegradationDuration() > 0) {
                    degradationNumLinkIds.add(pages.get(i).getLinkIds());
                }
                if (searchKey) {
                    String currentNodeIp = null != engineLinkVosMap.get(pages.get(i).getLinkIds()) ? engineLinkVosMap.get(pages.get(i).getLinkIds()).getCurrentNodeIp() : "";
                    String nextNodeIp = null != engineLinkVosMap.get(pages.get(i).getLinkIds()) ? engineLinkVosMap.get(pages.get(i).getLinkIds()).getNextNodeIp() : "";
                    pages.get(i).setPreIp(currentNodeIp);
                    pages.get(i).setCurIp(nextNodeIp);
                    String sourceIp = null != engineLinkVosMap.get(pages.get(i).getLinkIds()) ? engineLinkVosMap.get(pages.get(i).getLinkIds()).getSourceIp() : "";
                    pages.get(i).setProbeIp(sourceIp);
                    String nodeIp = currentNodeIp + "-" + nextNodeIp;
                    if ((sourceIp.contains(nodeQualityListQuery.getKeyWord()) || nodeIp.contains(nodeQualityListQuery.getKeyWord())) && !faultTypeQueryCondition) {
                        resPages.add(pages.get(i));
                    }
                } else {
                    if (!faultTypeQueryCondition) {
                        resPages.add(pages.get(i));
                    }
                }

                resPagesTemp.add(pages.get(i));
            } catch (Exception e) {
            }
        }
        long queryStartTimeLong = System.currentTimeMillis();

        List<VNodeQualityInfo> resPagesList = sortVnodeQualityInfo(nodeQualityListQuery.getSortName(), nodeQualityListQuery.getSort(), resPages);
        int totalSize = resPagesList.size();
        listPages.put("total", totalSize);
        handleTopAndStatistic(nodeQualityListQuery, listPages, brokenNumLinkIds, degradationNumLinkIds, resPagesTemp);
        List<VNodeQualityInfo> records = totalSize == 0 ? Collections.EMPTY_LIST : resPagesList.stream().skip((long) (nodeQualityListQuery.getPageNo() - 1) * nodeQualityListQuery.getPageSize()).limit(nodeQualityListQuery.getPageSize()).collect(Collectors.toList());
        //处理显示链路ip信息
        if (!searchKey) {
            handleShowPreIpAndSourceIp(records);
        }
        listPages.put("records", records);
        logger.info("其他查询耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
        return listPages;
    }

    @Override
    public Map<String, Object> getTaskAnalysisListTemp(NodeQualityListQuery nodeQualityListQuery){
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", nodeQualityListQuery.getPageSize());
        listPages.put("pages", nodeQualityListQuery.getPageNo());
        listPages.put("current", nodeQualityListQuery.getPageNo());
        listPages.put("records", new ArrayList<>());

        listPages.put("brokenTop", new ArrayList<>());
        listPages.put("degradationTop", new ArrayList<>());
        listPages.put("statistic", new VNodeQualityStatistic());

        if (nodeQualityListQuery.getPageNo() == null) {
            nodeQualityListQuery.setPageNo(1);
        }
        if (nodeQualityListQuery.getPageSize() == null) {
            nodeQualityListQuery.setPageSize(5);
        }
//        List<VNodeQualityInfo> resPages = new PageList<>();
//        List<VNodeQualityInfo> resPagesTemp = new PageList<>();
        List<VNodeQualityInfo> pages = new PageList<>();
        long a = System.currentTimeMillis();
        //获取两天前的0点
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = Long.parseLong(nodeQualityListQuery.getStartTime());
        long endTime = Long.parseLong(nodeQualityListQuery.getEndTime());
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;
        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        //查询最新数据
        long queryStartTimeLong = System.currentTimeMillis();
        /*if (queryNew) {
            if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
                pages = nodeQualityClickDao.getTaskAnalysisListTemp(nodeQualityListQuery, startTime, endTime);
            } else {
                nodeQualityListQuery.setType(null == nodeQualityListQuery.getType() ? TypeEnum.TYPE2.code() : nodeQualityListQuery.getType());
                pages = nodeQualityClickDao.getTaskAnalysisListTemp(nodeQualityListQuery, startTime, endTime);
            }
        }*/
        /**
         * 查询最新告警/事件数据
         */
        long finalStartTime = startTime;
        CompletableFuture<List<VNodeQualityInfo>> pagesTempFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityInfo> pagesTemp = new LinkedList<>();
            if (queryNew) {
                long start = System.currentTimeMillis();
                List<VNodeQualityInfo> dbPagesTemp = new LinkedList<>();
                if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
                    dbPagesTemp = nodeQualityClickDao.getTaskAnalysisListTemp(nodeQualityListQuery, finalStartTime, endTime);
                } else {
                    nodeQualityListQuery.setType(null == nodeQualityListQuery.getType() ? TypeEnum.TYPE2.code() : nodeQualityListQuery.getType());
                    dbPagesTemp = nodeQualityClickDao.getTaskAnalysisListTemp(nodeQualityListQuery, finalStartTime, endTime);
                }
                logger.info("查询拨测最新时间段质差数据=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(dbPagesTemp)) {
                    pagesTemp.addAll(dbPagesTemp);
                    return pagesTemp;
                }
            }
            return pagesTemp;
        });
        /**
         * 查询事件/告警id
         */
        /*CompletableFuture<Map<Integer, List<VLinkEventIdsInfo>>> eventIdMapFuture = CompletableFuture.supplyAsync(() -> {
            Map<Integer, List<VLinkEventIdsInfo>> eventIdMap = Maps.newHashMap();
            long start = System.currentTimeMillis();
            if (nodeQualityListQuery.getType() != 1) {
                List<VLinkEventIdsInfo> linkAlarmIdList = nodeQualityDao.getLinkAlarmIdList(nodeQualityListQuery);
                if (!CollectionUtils.isEmpty(linkAlarmIdList)) {
                    eventIdMap = linkAlarmIdList.stream().collect(Collectors.groupingBy(VLinkEventIdsInfo::getLinkId));
                }
            } else {
                List<VLinkEventIdsInfo> linkEventIdList = nodeQualityDao.getLinkEventIdList(nodeQualityListQuery);
                if (!CollectionUtils.isEmpty(linkEventIdList)) {
                    eventIdMap = linkEventIdList.stream().collect(Collectors.groupingBy(VLinkEventIdsInfo::getLinkId));
                }
            }
            logger.info("查询查询事件/告警id数据=" + (System.currentTimeMillis() - start));
            return eventIdMap;
        });*/

        CompletableFuture<List<VLinkEventIdsInfo>> linkListRealTimeFuture = CompletableFuture.supplyAsync(() -> {
            List<VLinkEventIdsInfo> linkList = new ArrayList<>();
            long start = System.currentTimeMillis();
            if (nodeQualityListQuery.getType() != 1) {
                linkList = nodeQualityDao.getLinkRealTimeAlarmIdList(nodeQualityListQuery);
            } else {
                linkList = nodeQualityDao.getLinkRealTimeEventIdList(nodeQualityListQuery);
            }
            logger.info("查询实时事件/告警id数据=" + (System.currentTimeMillis() - start));
            return linkList;
        });

        CompletableFuture<List<VLinkEventIdsInfo>> linkListHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VLinkEventIdsInfo> linkList = new ArrayList<>();
            long start = System.currentTimeMillis();
            if (nodeQualityListQuery.getType() != 1) {
                linkList = nodeQualityDao.getLinkHistoryAlarmIdList(nodeQualityListQuery);
            } else {
                linkList = nodeQualityDao.getLinkHistoryEventIdList(nodeQualityListQuery);
            }
            logger.info("查询历史查询事件/告警id数据=" + (System.currentTimeMillis() - start));
            return linkList;
        });

        /*Map<Integer, List<VLinkEventIdsInfo>> eventIdMap = Maps.newHashMap();
        if (nodeQualityListQuery.getType() != 1) {
            queryStartTimeLong = System.currentTimeMillis();
            List<VLinkEventIdsInfo> linkAlarmIdList = nodeQualityDao.getLinkAlarmIdList(nodeQualityListQuery);
            logger.error("查询告警数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
            if (!CollectionUtils.isEmpty(linkAlarmIdList)) {
                eventIdMap = linkAlarmIdList.stream().collect(Collectors.groupingBy(VLinkEventIdsInfo::getLinkId));
            }
        } else {
            queryStartTimeLong = System.currentTimeMillis();
            List<VLinkEventIdsInfo> linkEventIdList = nodeQualityDao.getLinkEventIdList(nodeQualityListQuery);
            logger.error("查询事件数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
            if (!CollectionUtils.isEmpty(linkEventIdList)) {
                eventIdMap = linkEventIdList.stream().collect(Collectors.groupingBy(VLinkEventIdsInfo::getLinkId));
            }
        }*/
        /**
         * 查询抽取旧的告警/事件数据
         */
        long finalOldStartTime = startTime;
        CompletableFuture<List<RunTimeDataPo>> runTimeListFuture = CompletableFuture.supplyAsync(() -> {
            List<RunTimeDataPo> runTimeList = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (queryOld) {//组合数据,主要是把旧数据组合到最新数据中
                runTimeList = runTimeDataDao.getRunTimeDataList(finalOldStartTime, oldEndTime, TypeEnum.TYPE3.code());
                if (!CollectionUtils.isEmpty(runTimeList)) {
                    runTimeList.addAll(runTimeList);
                    return runTimeList;
                }
            }
            logger.info("查询抽取旧的告警/事件数据耗时=" + (System.currentTimeMillis() - start));
            return runTimeList;
        });
        /**
         * 查询所有事件/告警数据
         */
        long finalStartTime1 = startTime;
       /* CompletableFuture<List<VNodeQualityEventInfo>> allEngineEventFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {//事件
                List<VNodeQualityEventInfo> allEngineEventOne = nodeQualityDao.findNewAllEngineEventByIds(finalStartTime1, endTime);
                List<VNodeQualityEventInfo> allEngineEventTwo = nodeQualityDao.findHistoryAllEngineEventByIds(finalStartTime1, endTime);
                if (null != allEngineEventOne && allEngineEventOne.size() > 0) {
                    allEngineEvent.addAll(allEngineEventOne);
                }
                if (null != allEngineEventTwo && allEngineEventTwo.size() > 0) {
                    allEngineEvent.addAll(allEngineEventTwo);
                }
            } else {
                allEngineEvent = nodeQualityDao.findAllAlarmEngineEventByIds(null, finalStartTime1, endTime);
            }
            logger.info("查询所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return allEngineEvent;
        });*/


        CompletableFuture<List<VNodeQualityEventInfo>> eventRealTimeFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {//事件
                allEngineEvent = nodeQualityDao.findNewAllEngineEventByIds(finalStartTime1, endTime);
            } else {
                allEngineEvent = nodeQualityDao.findAllEventRealTimeByTime(null, finalStartTime1, endTime);
            }
            logger.info("查询事件表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return allEngineEvent;
        });
        CompletableFuture<List<VNodeQualityEventInfo>> eventHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (TypeEnum.TYPE1.code() != nodeQualityListQuery.getType()) {//事件
                allEngineEvent = nodeQualityDao.findAllEventHistoryByTime(null, finalStartTime1, endTime);
            }
            logger.info("查询故障维度-事件表历史所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return allEngineEvent;
        });

        CompletableFuture<List<VNodeQualityEventInfo>> alarmRealTimeuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {//事件
                allEngineEvent = nodeQualityDao.findHistoryAllEngineEventByIds(finalStartTime1, endTime);
            } else {
                /*allEngineEvent = nodeQualityDao.findAllAlarmRealTimeByTime(null, finalStartTime1, endTime);*/
                List<Map<String, Object>> mapList = nodeQualityDao.findAllAlarmRealTimeByTimeMap(null, finalStartTime1, endTime);
                if (!CollectionUtils.isEmpty(mapList)) {
                    for (Map<String, Object> m : mapList) {
                        try {
                            Object evObj = m.get("eventId");
                            Object alObj = m.get("id");
                            if (evObj == null || alObj == null) continue;
                            Integer eventId = Integer.parseInt(String.valueOf(evObj));
                            Integer alarmId = Integer.parseInt(String.valueOf(alObj));
                            VNodeQualityEventInfo nodeQualityEventInfo = new VNodeQualityEventInfo();
                            nodeQualityEventInfo.setId(alarmId);
                            nodeQualityEventInfo.setEventId(eventId);
                            allEngineEvent.add(nodeQualityEventInfo);
                        } catch (Exception ignore) {
                        }
                    }
                }
            }
            logger.info("查询告警表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return allEngineEvent;
        });
        CompletableFuture<List<VNodeQualityEventInfo>> alarmHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (TypeEnum.TYPE1.code() != nodeQualityListQuery.getType()) {//事件
//                allEngineEvent = nodeQualityDao.findAllAlarmHistoryByTime(null, finalStartTime1, endTime);
                List<Map<String, Object>> mapList = nodeQualityDao.findAllAlarmHistoryByTimeMap(null, finalStartTime1, endTime);
                if (!CollectionUtils.isEmpty(mapList)) {
                    for (Map<String, Object> m : mapList) {
                        try {
                            Object evObj = m.get("eventId");
                            Object alObj = m.get("id");
                            if (evObj == null || alObj == null) continue;
                            Integer eventId = Integer.parseInt(String.valueOf(evObj));
                            Integer alarmId = Integer.parseInt(String.valueOf(alObj));
                            VNodeQualityEventInfo nodeQualityEventInfo = new VNodeQualityEventInfo();
                            nodeQualityEventInfo.setId(alarmId);
                            nodeQualityEventInfo.setEventId(eventId);
                            allEngineEvent.add(nodeQualityEventInfo);
                        } catch (Exception ignore) {
                        }
                    }
                }
            }
            logger.info("查询故障维度-告警表历史所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return allEngineEvent;
        });

        // 等待查询完成
        CompletableFuture.allOf(pagesTempFuture,linkListRealTimeFuture,linkListHistoryFuture,runTimeListFuture,eventRealTimeFuture,eventHistoryFuture,alarmRealTimeuture,alarmHistoryFuture).join();
        List<RunTimeDataPo> runTimeList;
        List<VNodeQualityEventInfo> allEngineEventOne;
        List<VNodeQualityEventInfo> allEngineEventTwo;
        List<VNodeQualityEventInfo> allEngineEventThree;
        List<VNodeQualityEventInfo> allEngineEventFour;
        List<VLinkEventIdsInfo> eventIdOne;
        List<VLinkEventIdsInfo> eventIdTwo;
        try {
            pages = pagesTempFuture.get();
            eventIdOne = linkListRealTimeFuture.get();
            eventIdTwo = linkListHistoryFuture.get();
            runTimeList = runTimeListFuture.get();
            allEngineEventOne = eventRealTimeFuture.get();
            allEngineEventTwo = eventHistoryFuture.get();
            allEngineEventThree = alarmRealTimeuture.get();
            allEngineEventFour = alarmHistoryFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        //处理事件/告警id
        List<VLinkEventIdsInfo> eventIdList = new ArrayList<>();
        if(!CollectionUtils.isEmpty(eventIdOne)){
            eventIdList.addAll(eventIdOne);
        }
        if(!CollectionUtils.isEmpty(eventIdTwo)){
            eventIdList.addAll(eventIdTwo);
        }
        Map<Integer, List<VLinkEventIdsInfo>> eventIdMap;
        if(!CollectionUtils.isEmpty(eventIdList)){
            eventIdMap = eventIdList.stream().collect(Collectors.groupingBy(VLinkEventIdsInfo::getLinkId));
            eventIdMap.forEach((key, value) -> {;
                Set<String> eventIdsSet = new HashSet<>();
                for (VLinkEventIdsInfo info : value) {
                    String[] eventIdsArray = info.getEventIds().split(",");
                    eventIdsSet.addAll(Arrays.asList(eventIdsArray));
                }
                VLinkEventIdsInfo mergedInfo = new VLinkEventIdsInfo();
                mergedInfo.setLinkId(key);
                mergedInfo.setEventIds(String.join(",", eventIdsSet));
                List<VLinkEventIdsInfo> mergedList = new ArrayList<>();
                mergedList.add(mergedInfo);
                eventIdMap.put(key, mergedList);
            });
        } else {
            eventIdMap = new HashMap<>();
        }
        //处理事件/故障信息
        List<VNodeQualityEventInfo> allEngineEvent =new LinkedList<>();;
        if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {//事件
            if(!CollectionUtils.isEmpty(allEngineEventOne)){
                allEngineEvent.addAll(allEngineEventOne);
            }
            if(!CollectionUtils.isEmpty(allEngineEventThree)){
                allEngineEvent.addAll(allEngineEventThree);
            }
        }else{
                Map<Integer,VNodeQualityEventInfo> mapEvent=new HashMap<>();
                if(!CollectionUtils.isEmpty(allEngineEventOne)){
                    allEngineEventOne.forEach(item->{
                        mapEvent.put(item.getEventId(),item);
                    });
                }
                if(!CollectionUtils.isEmpty(allEngineEventTwo)){
                    allEngineEventTwo.forEach(item->{
                        mapEvent.put(item.getEventId(),item);
                    });
                }
                if(!CollectionUtils.isEmpty(allEngineEventThree)){
                    allEngineEventThree.forEach(item->{
                        VNodeQualityEventInfo vNodeQualityEventInfo = mapEvent.get(item.getEventId());
                        if(null != vNodeQualityEventInfo){
                            vNodeQualityEventInfo.setId(item.getId());
                            allEngineEvent.add(vNodeQualityEventInfo);
                        }
                    });
                }
                if(!CollectionUtils.isEmpty(allEngineEventFour)){
                    allEngineEventFour.forEach(item->{
                        VNodeQualityEventInfo vNodeQualityEventInfo = mapEvent.get(item.getEventId());
                        if(null != vNodeQualityEventInfo){
                            vNodeQualityEventInfo.setId(item.getId());
                            allEngineEvent.add(vNodeQualityEventInfo);
                        }
                    });
                }
        }
        //处理事件/告警id
        for (VNodeQualityInfo page : pages) {
            Integer intLinkId = Integer.parseInt(page.getLinkIds());
            if (eventIdMap.containsKey(intLinkId)) {
                page.setIdList(StringUtils.getList(eventIdMap.get(intLinkId).get(0).getEventIds()));
            }
        }
        if (queryOld) {//组合数据,主要是把旧数据组合到最新数据中
            queryStartTimeLong = System.currentTimeMillis();
            /*List<RunTimeDataPo> runTimeList = runTimeDataDao.getRunTimeDataList(oldStartTime, oldEndTime, TypeEnum.TYPE3.code());*/
            logger.error("查询事件数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
            List<VNodeQualityInfo> newList = new ArrayList<>(pages);
            Map<String, List<VNodeQualityInfo>> infoMap = newList.stream().collect(Collectors.groupingBy(VNodeQualityInfo::getLinkIds));
            for (RunTimeDataPo runTimeData : runTimeList) {
                String linkIds = runTimeData.getDataId().toString();
                if (!infoMap.containsKey(linkIds)) {
                    VNodeQualityInfo newInfo = new VNodeQualityInfo();
                    newInfo.setLinkIds(linkIds);
                    newInfo.setBrokenDuration(0);
                    newInfo.setDegradationDuration(0);
                    infoMap.put(linkIds, Collections.singletonList(newInfo));
                    pages.add(newInfo);
                }
                VNodeQualityInfo info = infoMap.get(linkIds).get(0);
                if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {
                    info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                    info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDegradationDuration().intValue());
                    //处理id
                    if (runTimeData.getEventIds() != null) {
                        String[] eventIds = runTimeData.getEventIds().split(",");
                        info.getIdList().addAll(handleIds(eventIds));
                    }
                } else {
                    info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getAlarmBrokenDuration().intValue());
                    info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getAlarmDegradationDuration().intValue());
                    //处理id
                    if (runTimeData.getAlarmIds() != null) {
                        String[] alarmIds = runTimeData.getAlarmIds().split(",");
                        for (String alarmId : alarmIds) {
                            info.getIdList().add(alarmId);
                        }
                    }
                }
            }
        }
        long b = System.currentTimeMillis();
        logger.info("链路质差查询ck=" + (b - a));
        boolean searchKey;
        Map<String, EngineLinkVo> engineLinkVosMap = new HashMap<>(12);
        if (org.apache.commons.lang3.StringUtils.isNotBlank(nodeQualityListQuery.getKeyWord())) {
            searchKey = true;
            List<String> linkIds = pages.stream().distinct().map(VNodeQualityInfo::getLinkIds).collect(Collectors.toList());
            engineLinkVosMap = handleEngineLinkVosMap(linkIds);
        } else {
            searchKey = false;
        }
        Map<String, VNodeQualityEventInfo> allEngineEventMap = handleAllEngineEventMapTemp(allEngineEvent);
        long c = System.currentTimeMillis();
        logger.info("链路质差查询事件表=" + (c - b));
        /*List<String> brokenNumLinkIds = new ArrayList<>();
        List<String> degradationNumLinkIds = new ArrayList<>();
        // 去空格
        for (int i = 0, size = pages.size(); i < size; i++) {
            try {
                List<String> newLinkIds = StringUtils.analysisManyArr(pages.get(i).getLinkIds());
                if (CollectionUtils.isEmpty(newLinkIds)) {
                    pages.get(i).setLinkIds(String.join(",", newLinkIds));
                }
                if (searchKey) {
                    if (null == engineLinkVosMap.get(pages.get(i).getLinkIds())) {
                        continue;
                    }
                }
                List<String> eventIds = Lists.newArrayList(Sets.newHashSet(pages.get(i).getIdList()));
                //获取该链路的所有事件数据
                List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>(eventIds.size());
                if (!CollectionUtils.isEmpty(eventIds)) {
                    for (String eventId : eventIds) {
                        VNodeQualityEventInfo vNodeQualityEventInfo = allEngineEventMap.get(eventId);
                        if (null != vNodeQualityEventInfo) {
                            vNodeQualityEventInfos.add(vNodeQualityEventInfo);
                        }
                    }
                }
                long destIpNumLong = vNodeQualityEventInfos.stream().filter(qe -> null != qe.getTaskId()).map(VNodeQualityEventInfo::getTaskId).distinct().count();
                int destIpNum = Integer.parseInt(String.valueOf(destIpNumLong));
                //中断事件
                List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> null != node.getEventType() && 1 == node.getEventType()).collect(Collectors.toList());
                //劣化事件  这里可以分开查询
                List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> null != node.getEventType() && (2 == node.getEventType() || 3 == node.getEventType())).collect(Collectors.toList());
                //处理获取劣化次数
                //1中断和劣化统一时间发生，劣化事件id被覆盖后处理后，还有得所有劣化事件ids
                List<VNodeQualityEventInfo> vNodeQualityBrokenMixedEventInfos = handleBrokenStartAndEndTimeTemp(brokenEvens);
                pages.get(i).setEventNum(null == vNodeQualityBrokenMixedEventInfos ? 0 : vNodeQualityBrokenMixedEventInfos.size());//中断次数
                int degradationCount = handleDegradationCountTemp(vNodeQualityBrokenMixedEventInfos, degradationEvens);
                if (0 == pages.get(i).getDegradationDuration()) {
                    pages.get(i).setDegradationEventNum(0);//次数
                } else {
                    pages.get(i).setDegradationEventNum(degradationCount);//次数
                }

                // 时延劣化
                List<VNodeQualityEventInfo> eventInfos = vNodeQualityEventInfos.stream().filter(node -> null != node.getEventType() && (2 == node.getEventType())).collect(Collectors.toList());
                pages.get(i).setQueryDegradationEventNum(CollectionUtils.isEmpty(eventInfos) ? 0 : eventInfos.size());
                // 丢包劣化
                eventInfos = vNodeQualityEventInfos.stream().filter(node -> null != node.getEventType() && (3 == node.getEventType())).collect(Collectors.toList());
                pages.get(i).setQueryPacketLossDegradationEventNum(CollectionUtils.isEmpty(eventInfos) ? 0 : eventInfos.size());


                Long affectEventNum = vNodeQualityEventInfos.stream().filter(qe -> null != qe.getTaskId()).count();
                pages.get(i).setAffectEventNum(affectEventNum.intValue());//该链路所有的关联事件数
                pages.get(i).setEventIds(vNodeQualityEventInfos.stream().map(node -> String.valueOf(node.getId())).collect(Collectors.joining(", ")));//事件ids
                pages.get(i).setDestIpNum(destIpNum);//影响目标数
                int brokenDuration = null != pages.get(i).getBrokenDuration() ? pages.get(i).getBrokenDuration() : 0;
                int degradationDuration = null != pages.get(i).getDegradationDuration() ? pages.get(i).getDegradationDuration() : 0;
                pages.get(i).setBrokenAllDuration(brokenDuration * destIpNum);
                pages.get(i).setDegradationAllDuration(degradationDuration * destIpNum);
                pages.get(i).setQualityDuration((brokenDuration + degradationDuration));
                pages.get(i).setQualityAllDuration((brokenDuration + degradationDuration) * destIpNum);
                //计算中断和劣化平均时长
                if (pages.get(i).getBrokenDuration() != null &&
                        pages.get(i).getEventNum() != null &&
                        pages.get(i).getEventNum() != 0) {
                    pages.get(i).setBrokenAverageDuration(brokenDuration / pages.get(i).getEventNum());
                }

                if (pages.get(i).getDegradationDuration() != null &&
                        pages.get(i).getDegradationEventNum() != null &&
                        pages.get(i).getDegradationEventNum() != 0) {
                    pages.get(i).setDegradationAverageDuration(degradationDuration / pages.get(i).getDegradationEventNum());
                }
                Integer degradationNum = pages.get(i).getDegradationEventNum();
                Integer brokenDurationNum = pages.get(i).getEventNum();
                if (degradationNum == 0 && brokenDurationNum == 0) {
                    continue;
                }

                boolean faultTypeQueryCondition = false;
                // 故障类型查询:1：中断 2：时延劣化 3：丢包劣化 ，4 时延丢包劣化
                Integer faultType = nodeQualityListQuery.getFaultType();
                if (Objects.nonNull(faultType)) {
                    Integer faultTypeResult = null;
                    if (TypeEnum.TYPE1.code() == faultType) {
                        faultTypeResult = pages.get(i).getEventNum();
                    } else if (TypeEnum.TYPE2.code() == faultType) {
                        faultTypeResult = pages.get(i).getQueryDegradationEventNum();
                    } else if (TypeEnum.TYPE3.code() == faultType) {
                        faultTypeResult = pages.get(i).getQueryPacketLossDegradationEventNum();
                    }
                    // 等于空，就直接不返回到前端
                    if (Objects.isNull(faultTypeResult) || faultTypeResult == 0) {
                        faultTypeQueryCondition = true;
                    }
                }

                if (pages.get(i).getBrokenDuration() > 0) {
                    brokenNumLinkIds.add(pages.get(i).getLinkIds());
                }
                if (pages.get(i).getDegradationDuration() > 0) {
                    degradationNumLinkIds.add(pages.get(i).getLinkIds());
                }
                if (searchKey) {
                    String currentNodeIp = null != engineLinkVosMap.get(pages.get(i).getLinkIds()) ? engineLinkVosMap.get(pages.get(i).getLinkIds()).getCurrentNodeIp() : "";
                    String nextNodeIp = null != engineLinkVosMap.get(pages.get(i).getLinkIds()) ? engineLinkVosMap.get(pages.get(i).getLinkIds()).getNextNodeIp() : "";
                    pages.get(i).setPreIp(currentNodeIp);
                    pages.get(i).setCurIp(nextNodeIp);
                    String sourceIp = null != engineLinkVosMap.get(pages.get(i).getLinkIds()) ? engineLinkVosMap.get(pages.get(i).getLinkIds()).getSourceIp() : "";
                    pages.get(i).setProbeIp(sourceIp);
                    String nodeIp = currentNodeIp + "-" + nextNodeIp;
                    if ((sourceIp.contains(nodeQualityListQuery.getKeyWord()) || nodeIp.contains(nodeQualityListQuery.getKeyWord())) && !faultTypeQueryCondition) {
                        resPages.add(pages.get(i));
                    }
                } else {
                    if (!faultTypeQueryCondition) {
                        resPages.add(pages.get(i));
                    }
                }

                resPagesTemp.add(pages.get(i));
            } catch (Exception e) {
            }
        }*/
        // 使用线程安全的集合
        Set<String> brokenNumLinkIds = ConcurrentHashMap.newKeySet();
        Set<String> degradationNumLinkIds = ConcurrentHashMap.newKeySet();
        List<VNodeQualityInfo> resPages = new CopyOnWriteArrayList<>();
        List<VNodeQualityInfo> resPagesTemp = new CopyOnWriteArrayList<>();
        // 使用并行流处理
        Map<String, EngineLinkVo> finalEngineLinkVosMap = engineLinkVosMap;
        pages.parallelStream().forEach(page -> {
            try {
                List<String> newLinkIds = StringUtils.analysisManyArr(page.getLinkIds());
                if (CollectionUtils.isEmpty(newLinkIds)) {
                    page.setLinkIds(String.join(",", newLinkIds));
                }

                if (searchKey) {
                    if (null == finalEngineLinkVosMap.get(page.getLinkIds())) {
                        return; // 相当于 continue
                    }
                }

                List<String> eventIds = Lists.newArrayList(Sets.newHashSet(page.getIdList()));
                List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>(eventIds.size());

                if (!CollectionUtils.isEmpty(eventIds)) {
                    for (String eventId : eventIds) {
                        VNodeQualityEventInfo vNodeQualityEventInfo = allEngineEventMap.get(eventId);
                        if (null != vNodeQualityEventInfo) {
                            vNodeQualityEventInfos.add(vNodeQualityEventInfo);
                        }
                    }
                }

                long destIpNumLong = vNodeQualityEventInfos.stream()
                        .filter(qe -> null != qe.getTaskId())
                        .map(VNodeQualityEventInfo::getTaskId)
                        .distinct()
                        .count();

                int destIpNum = Integer.parseInt(String.valueOf(destIpNumLong));

                // 中断事件
                List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream()
                        .filter(node -> null != node.getEventType() && 1 == node.getEventType())
                        .collect(Collectors.toList());

                // 劣化事件
                List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream()
                        .filter(node -> null != node.getEventType() && (2 == node.getEventType() || 3 == node.getEventType()))
                        .collect(Collectors.toList());

                // 处理获取劣化次数
                List<VNodeQualityEventInfo> vNodeQualityBrokenMixedEventInfos = handleBrokenStartAndEndTimeTemp(brokenEvens);
                page.setEventNum(null == vNodeQualityBrokenMixedEventInfos ? 0 : vNodeQualityBrokenMixedEventInfos.size());

                int degradationCount = handleDegradationCountTemp(vNodeQualityBrokenMixedEventInfos, degradationEvens);
                if (0 == page.getDegradationDuration()) {
                    page.setDegradationEventNum(0);
                } else {
                    page.setDegradationEventNum(degradationCount);
                }

                // 时延劣化
                List<VNodeQualityEventInfo> eventInfos = vNodeQualityEventInfos.stream()
                        .filter(node -> null != node.getEventType() && (2 == node.getEventType()))
                        .collect(Collectors.toList());
                page.setQueryDegradationEventNum(CollectionUtils.isEmpty(eventInfos) ? 0 : eventInfos.size());

                // 丢包劣化
                eventInfos = vNodeQualityEventInfos.stream()
                        .filter(node -> null != node.getEventType() && (3 == node.getEventType()))
                        .collect(Collectors.toList());
                page.setQueryPacketLossDegradationEventNum(CollectionUtils.isEmpty(eventInfos) ? 0 : eventInfos.size());

                Long affectEventNum = vNodeQualityEventInfos.stream()
                        .filter(qe -> null != qe.getTaskId())
                        .count();
                page.setAffectEventNum(affectEventNum.intValue());

                page.setEventIds(vNodeQualityEventInfos.stream()
                        .map(node -> String.valueOf(node.getId()))
                        .collect(Collectors.joining(", ")));

                page.setDestIpNum(destIpNum);

                int brokenDuration = null != page.getBrokenDuration() ? page.getBrokenDuration() : 0;
                int degradationDuration = null != page.getDegradationDuration() ? page.getDegradationDuration() : 0;

                page.setBrokenAllDuration(brokenDuration * destIpNum);
                page.setDegradationAllDuration(degradationDuration * destIpNum);
                page.setQualityDuration((brokenDuration + degradationDuration));
                page.setQualityAllDuration((brokenDuration + degradationDuration) * destIpNum);

                // 计算中断和劣化平均时长
                if (page.getBrokenDuration() != null &&
                        page.getEventNum() != null &&
                        page.getEventNum() != 0) {
                    page.setBrokenAverageDuration(brokenDuration / page.getEventNum());
                }

                if (page.getDegradationDuration() != null &&
                        page.getDegradationEventNum() != null &&
                        page.getDegradationEventNum() != 0) {
                    page.setDegradationAverageDuration(degradationDuration / page.getDegradationEventNum());
                }

                Integer degradationNum = page.getDegradationEventNum();
                Integer brokenDurationNum = page.getEventNum();
                if (degradationNum == 0 && brokenDurationNum == 0) {
                    return; // 相当于 continue
                }

                boolean faultTypeQueryCondition = false;
                Integer faultType = nodeQualityListQuery.getFaultType();
                if (Objects.nonNull(faultType)) {
                    Integer faultTypeResult = null;
                    if (TypeEnum.TYPE1.code() == faultType) {
                        faultTypeResult = page.getEventNum();
                    } else if (TypeEnum.TYPE2.code() == faultType) {
                        faultTypeResult = page.getQueryDegradationEventNum();
                    } else if (TypeEnum.TYPE3.code() == faultType) {
                        faultTypeResult = page.getQueryPacketLossDegradationEventNum();
                    }

                    if (Objects.isNull(faultTypeResult) || faultTypeResult == 0) {
                        faultTypeQueryCondition = true;
                    }
                }

                if (page.getBrokenDuration() > 0) {
                    brokenNumLinkIds.add(page.getLinkIds());
                }

                if (page.getDegradationDuration() > 0) {
                    degradationNumLinkIds.add(page.getLinkIds());
                }

                if (searchKey) {
                    String currentNodeIp = null != finalEngineLinkVosMap.get(page.getLinkIds()) ?
                            finalEngineLinkVosMap.get(page.getLinkIds()).getCurrentNodeIp() : "";
                    String nextNodeIp = null != finalEngineLinkVosMap.get(page.getLinkIds()) ?
                            finalEngineLinkVosMap.get(page.getLinkIds()).getNextNodeIp() : "";
                    page.setPreIp(currentNodeIp);
                    page.setCurIp(nextNodeIp);

                    String sourceIp = null != finalEngineLinkVosMap.get(page.getLinkIds()) ?
                            finalEngineLinkVosMap.get(page.getLinkIds()).getSourceIp() : "";
                    page.setProbeIp(sourceIp);

                    String nodeIp = currentNodeIp + "-" + nextNodeIp;
                    if ((sourceIp.contains(nodeQualityListQuery.getKeyWord()) ||
                            nodeIp.contains(nodeQualityListQuery.getKeyWord())) &&
                            !faultTypeQueryCondition) {
                        resPages.add(page);
                    }
                } else {
                    if (!faultTypeQueryCondition) {
                        resPages.add(page);
                    }
                }

                // 所有处理过的 page 都添加到 resPagesTemp
                resPagesTemp.add(page);

            } catch (Exception e) {
                // 异常处理
            }
        });
        long d = System.currentTimeMillis();
        logger.info("链路质差查询组装数据处理=" + (d - c));

        List<VNodeQualityInfo> resPagesList = sortVnodeQualityInfo(nodeQualityListQuery.getSortName(), nodeQualityListQuery.getSort(), resPages);
        int totalSize = resPagesList.size();
        listPages.put("total", totalSize);
        handleTopAndStatisticTemp(nodeQualityListQuery, listPages, brokenNumLinkIds, degradationNumLinkIds, resPagesTemp);
        List<VNodeQualityInfo> records = totalSize == 0 ? Collections.EMPTY_LIST : resPagesList.stream().skip((long) (nodeQualityListQuery.getPageNo() - 1) * nodeQualityListQuery.getPageSize()).limit(nodeQualityListQuery.getPageSize()).collect(Collectors.toList());
        //处理显示链路ip信息
        if (!searchKey) {
            handleShowPreIpAndSourceIp(records);
        }
        listPages.put("records", records);
        logger.info("其他查询耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
        return listPages;
    }




    @Override
    public Map<String, Object> getTaskAnalysisListTempOptimize(NodeQualityListQuery nodeQualityListQuery){
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", nodeQualityListQuery.getPageSize());
        listPages.put("pages", nodeQualityListQuery.getPageNo());
        listPages.put("current", nodeQualityListQuery.getPageNo());
        listPages.put("records", new ArrayList<>());

        listPages.put("brokenTop", new ArrayList<>());
        listPages.put("degradationTop", new ArrayList<>());
        listPages.put("statistic", new VNodeQualityStatistic());

        if (nodeQualityListQuery.getPageNo() == null) {
            nodeQualityListQuery.setPageNo(1);
        }
        if (nodeQualityListQuery.getPageSize() == null) {
            nodeQualityListQuery.setPageSize(5);
        }
        List<VNodeQualityInfoOptimize> pages = new PageList<>();
        long a = System.currentTimeMillis();
        //获取两天前的0点
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = Long.parseLong(nodeQualityListQuery.getStartTime());
        long endTime = Long.parseLong(nodeQualityListQuery.getEndTime());
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;
        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        //查询最新数据
        long queryStartTimeLong = System.currentTimeMillis();
        /**
         * 查询最新告警/事件数据
         */
        long finalStartTime = startTime;
        CompletableFuture<List<VNodeQualityInfoOptimize>> pagesTempFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityInfoOptimize> pagesTemp = new LinkedList<>();
            if (queryNew) {
                long start = System.currentTimeMillis();
                List<VNodeQualityInfoOptimize> dbPagesTemp = new LinkedList<>();
                if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
                    dbPagesTemp = nodeQualityClickDao.getTaskAnalysisListTempOptimize(nodeQualityListQuery, finalStartTime, endTime);
                } else {
                    nodeQualityListQuery.setType(null == nodeQualityListQuery.getType() ? TypeEnum.TYPE2.code() : nodeQualityListQuery.getType());
                    dbPagesTemp = nodeQualityClickDao.getTaskAnalysisListTempOptimize(nodeQualityListQuery, finalStartTime, endTime);
                }
                logger.info("查询拨测最新时间段质差数据=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(dbPagesTemp)) {
                    pagesTemp.addAll(dbPagesTemp);
                    return pagesTemp;
                }
            }
            return pagesTemp;
        });
        //统计总的链路数
        CompletableFuture<Integer> countTotalLinkIdsFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Integer totalLinkIds = nodeQualityDao.getCountTotalLinkIds(nodeQualityListQuery);
            logger.info("统计总的链路数=" + (System.currentTimeMillis() - start));
            return totalLinkIds;
        });

        /**
         * 查询抽取旧的告警/事件数据
         */
        long finalOldStartTime = startTime;
        CompletableFuture<List<VNodeQualityInfoOptimize>> extractOldDataListFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityInfoOptimize> runTimeList = new LinkedList<>();
            long start = System.currentTimeMillis();
            if (queryOld) {//组合数据,主要是把旧数据组合到最新数据中
                if (TypeEnum.TYPE1.code() == nodeQualityListQuery.getType()) {// 事件
                    runTimeList = runTimeDataDao.findExtractNodeQualityData(finalOldStartTime, oldEndTime, TypeEnum.TYPE1.code(),nodeQualityListQuery.getOrgIdList());
                } else {
                    runTimeList = runTimeDataDao.findExtractNodeQualityData(finalOldStartTime, oldEndTime, TypeEnum.TYPE2.code(),nodeQualityListQuery.getOrgIdList());
                }
            }
            logger.info("查询抽取旧的告警/事件数据耗时=" + (System.currentTimeMillis() - start));
            return runTimeList;
        });

        // 等待查询完成
        CompletableFuture.allOf(pagesTempFuture,countTotalLinkIdsFuture,extractOldDataListFuture).join();
        List<VNodeQualityInfoOptimize> extractOldDataList;
        Integer countTotalLinkIds = 0;
        try {
            pages = pagesTempFuture.get();
            countTotalLinkIds = countTotalLinkIdsFuture.get();
            extractOldDataList = extractOldDataListFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        if(!CollectionUtils.isEmpty(pages)){
            for (VNodeQualityInfoOptimize realTimeData : pages) {
                realTimeData.setBrokenIds(handleArrayIds(realTimeData.getBrokenIds(),""));
                realTimeData.setDelayIds(handleArrayIds(realTimeData.getDelayIds(),""));
                realTimeData.setPackLossIds(handleArrayIds(realTimeData.getPackLossIds(),""));
                realTimeData.setEventAlarmIds(handleArrayIds(realTimeData.getEventAlarmIds(),""));
                realTimeData.setTaskIds(handleArrayIds(realTimeData.getTaskIds(),""));
                //次数
                /*realTimeData.setBrokenCount(handleStrIdsCount(realTimeData.getBrokenIds()));
                realTimeData.setDelayCount(handleStrIdsCount(realTimeData.getDelayIds()));
                realTimeData.setPackLossCount(handleStrIdsCount(realTimeData.getPackLossIds()));
                realTimeData.setEventAlarmCount(handleStrIdsCount(realTimeData.getEventAlarmIds()));
                realTimeData.setTaskCount(handleStrIdsCount(realTimeData.getTaskIds()));*/
            }
        }
        if (queryOld) {//组合数据,主要是把旧数据组合到最新数据中
            queryStartTimeLong = System.currentTimeMillis();
            /*List<RunTimeDataPo> runTimeList = runTimeDataDao.getRunTimeDataList(oldStartTime, oldEndTime, TypeEnum.TYPE3.code());*/
            logger.error("查询事件数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
            List<VNodeQualityInfoOptimize> newList = new ArrayList<>(pages);
            Map<Integer, List<VNodeQualityInfoOptimize>> realTimeDataMap = newList.stream().collect(Collectors.groupingBy(VNodeQualityInfoOptimize::getLinkId));
            for (VNodeQualityInfoOptimize extractOldData : extractOldDataList) {
                Integer linkId = extractOldData.getLinkId();
                if (!realTimeDataMap.containsKey(linkId)) {
                    VNodeQualityInfoOptimize newInfo = new VNodeQualityInfoOptimize();
                    newInfo.setLinkId(linkId);
                    //时长
                    newInfo.setBrokenDuration(0);
                    newInfo.setDegradationDuration(0);
                    newInfo.setDelayDuration(0);
                    newInfo.setPackLossDuration(0);
                    //次数
                    newInfo.setBrokenCount(0);
                    newInfo.setDelayCount(0);
                    newInfo.setPackLossCount(0);
                    newInfo.setEventAlarmCount(0);
                    newInfo.setTaskCount(0);
                    realTimeDataMap.put(linkId, Collections.singletonList(newInfo));
                    pages.add(newInfo);
                }
                VNodeQualityInfoOptimize realTimeData = realTimeDataMap.get(linkId).get(0);
                //时长
                realTimeData.setBrokenDuration(realTimeData.getBrokenDuration() + extractOldData.getBrokenDuration());
                realTimeData.setDegradationDuration(realTimeData.getDegradationDuration() + extractOldData.getDegradationDuration());
                realTimeData.setDelayDuration(realTimeData.getDelayDuration() + extractOldData.getDelayDuration());
                realTimeData.setPackLossDuration(realTimeData.getPackLossDuration() + extractOldData.getPackLossDuration());
                //id
                realTimeData.setBrokenIds(handleTwoArrayStrIds(realTimeData.getBrokenIds(), extractOldData.getBrokenIds()));
                realTimeData.setDelayIds(handleTwoArrayStrIds(realTimeData.getDelayIds(), extractOldData.getDelayIds()));
                realTimeData.setPackLossIds(handleTwoArrayStrIds(realTimeData.getPackLossIds(), extractOldData.getPackLossIds()));
                realTimeData.setEventAlarmIds(handleTwoArrayStrIds(realTimeData.getEventAlarmIds(), extractOldData.getEventAlarmIds()));
                realTimeData.setTaskIds(handleTwoArrayStrIds(realTimeData.getTaskIds(), extractOldData.getTaskIds()));
                //次数
                /*realTimeData.setBrokenCount(realTimeData.getBrokenCount()+handleStrIdsCount(extractOldData.getBrokenIds()));
                realTimeData.setDelayCount(realTimeData.getDelayCount()+handleStrIdsCount(extractOldData.getDelayIds()));
                realTimeData.setPackLossCount(realTimeData.getPackLossCount()+handleStrIdsCount(extractOldData.getPackLossIds()));
                realTimeData.setEventAlarmCount(realTimeData.getEventAlarmCount()+handleStrIdsCount(extractOldData.getEventAlarmIds()));
                realTimeData.setTaskCount(realTimeData.getTaskCount()+handleStrIdsCount(extractOldData.getTaskIds()));*/

            }
        }
        long b = System.currentTimeMillis();
        logger.info("链路质差查询ck=" + (b - a));
        boolean searchKey;
        Map<Integer, EngineLinkVo> engineLinkVosMap = new HashMap<>(12);
        if (org.apache.commons.lang3.StringUtils.isNotBlank(nodeQualityListQuery.getKeyWord())) {
            searchKey = true;
            List<Integer> linkIds = pages.stream().distinct().map(VNodeQualityInfoOptimize::getLinkId).collect(Collectors.toList());
            engineLinkVosMap = handleEngineLinkVosMapOptimize(linkIds);
        } else {
            searchKey = false;
        }
        long c = System.currentTimeMillis();
        logger.info("链路质差查询事件表=" + (c - b));

        // 使用线程安全的集合
        Set<Integer> brokenNumLinkIds = ConcurrentHashMap.newKeySet();
        Set<Integer> degradationNumLinkIds = ConcurrentHashMap.newKeySet();
        List<VNodeQualityInfoOptimize> resPages = new CopyOnWriteArrayList<>();
        List<VNodeQualityInfoOptimize> resPagesTemp = new CopyOnWriteArrayList<>();
        // 使用并行流处理
        Map<Integer, EngineLinkVo> finalEngineLinkVosMap = engineLinkVosMap;
        pages.parallelStream().forEach(page -> {
            try {
                //次数
                page.setBrokenCount(handleStrIdsCount(page.getBrokenIds()));
                page.setDelayCount(handleStrIdsCount(page.getDelayIds()));
                page.setPackLossCount(handleStrIdsCount(page.getPackLossIds()));
                page.setEventAlarmCount(handleStrIdsCount(page.getEventAlarmIds()));
                page.setTaskCount(handleStrIdsCount(page.getTaskIds()));
                if (searchKey) {
                    if (null == finalEngineLinkVosMap.get(page.getLinkId())) {
                        return; // 相当于 continue
                    }
                }
                if (page.getBrokenDuration() > 0) {
                    brokenNumLinkIds.add(page.getLinkId());
                }

                if (page.getDegradationDuration() > 0) {
                    degradationNumLinkIds.add(page.getLinkId());
                }
                boolean faultTypeQueryCondition = false;
                Integer faultType = nodeQualityListQuery.getFaultType();
                if (Objects.nonNull(faultType)) {
                    Integer faultTypeResult = null;
                    if (TypeEnum.TYPE1.code() == faultType) {
                        faultTypeResult = page.getBrokenCount();
                    } else if (TypeEnum.TYPE2.code() == faultType) {
                        faultTypeResult = page.getDelayCount();
                    } else if (TypeEnum.TYPE3.code() == faultType) {
                        faultTypeResult = page.getPackLossCount();
                    }

                    if (Objects.isNull(faultTypeResult) || faultTypeResult == 0) {
                        faultTypeQueryCondition = true;
                    }
                }
                if (searchKey) {
                    String currentNodeIp = null != finalEngineLinkVosMap.get(page.getLinkId()) ?
                            finalEngineLinkVosMap.get(page.getLinkId()).getCurrentNodeIp() : "";
                    String nextNodeIp = null != finalEngineLinkVosMap.get(page.getLinkId()) ?
                            finalEngineLinkVosMap.get(page.getLinkId()).getNextNodeIp() : "";
                    page.setPreIp(currentNodeIp);
                    page.setCurIp(nextNodeIp);

                    String sourceIp = null != finalEngineLinkVosMap.get(page.getLinkId()) ?
                            finalEngineLinkVosMap.get(page.getLinkId()).getSourceIp() : "";
                    page.setProbeIp(sourceIp);

                    String nodeIp = currentNodeIp + "-" + nextNodeIp;
                    if ((sourceIp.contains(nodeQualityListQuery.getKeyWord()) ||
                            nodeIp.contains(nodeQualityListQuery.getKeyWord())) &&
                            !faultTypeQueryCondition) {
                        resPages.add(page);
                    }
                } else {
                    if (!faultTypeQueryCondition) {
                        resPages.add(page);
                    }
                }

                // 所有处理过的 page 都添加到 resPagesTemp
                resPagesTemp.add(page);

            } catch (Exception e) {
                // 异常处理
            }
        });
        long d = System.currentTimeMillis();
        logger.info("链路质差查询组装数据处理=" + (d - c));

        List<VNodeQualityInfoOptimize> resPagesList = sortVnodeQualityInfoOptimize(nodeQualityListQuery.getSortName(), nodeQualityListQuery.getSort(), resPages);
        int totalSize = resPagesList.size();
        listPages.put("total", totalSize);
        handleTopAndStatisticTempOptimize(listPages, brokenNumLinkIds, degradationNumLinkIds, resPagesTemp,countTotalLinkIds);
        List<VNodeQualityInfoOptimize> records = totalSize == 0 ? Collections.EMPTY_LIST : resPagesList.stream().skip((long) (nodeQualityListQuery.getPageNo() - 1) * nodeQualityListQuery.getPageSize()).limit(nodeQualityListQuery.getPageSize()).collect(Collectors.toList());
        //处理显示链路ip信息
        if (!searchKey) {
            handleShowPreIpAndSourceIpOptimize(records);
        }
        listPages.put("records", records);
        logger.info("其他查询耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
        return listPages;
    }

    /**
     * 合并若干 id 字符串（可能为逗号串），去重后返回数量
     * @param idStrings
     * @return
     */
    private int countDistinctIds(String... idStrings) {
        if (idStrings == null || idStrings.length == 0) {
            return 0;
        }
        return Arrays.stream(idStrings)
                .filter(Objects::nonNull)
                .filter(com.wdkj.plugs.utils.string.StringUtils::isNotBlank)
                .flatMap(s -> com.wdkj.plugs.utils.string.StringUtils.getList(s).stream())
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toSet())
                .size();
    }

    /**
     * 合并两个字符串（可能为逗号串），去重后返回合并后的字符串
     * @param oldEventId
     * @param newEventId
     * @return
     */
    private String handleArrayIds(String oldEventId, String newEventId) {
        if (StringUtils.isBlank(oldEventId) && StringUtils.isBlank(newEventId)) {
            return "";
        }

        oldEventId = org.apache.commons.lang3.StringUtils.defaultIfBlank(oldEventId, "");
        oldEventId = oldEventId.replaceAll("\\[", "").replaceAll("]", "");

        newEventId = org.apache.commons.lang3.StringUtils.defaultIfBlank(newEventId, "");
        newEventId = newEventId.replaceAll("\\[", "").replaceAll("]", "");
        Set<String> ids = new HashSet<>();
        if (org.apache.commons.lang3.StringUtils.isNoneBlank(oldEventId)) {
            ids.addAll(Sets.newHashSet(oldEventId.split(",")));
        }
        if (org.apache.commons.lang3.StringUtils.isNoneBlank(newEventId)) {
            ids.addAll(Sets.newHashSet(newEventId.split(",")));
        }
        return org.apache.commons.lang3.StringUtils.join(ids, ",");

    }

    /**
     * 计算字符串中逗号分隔的 id 数量，去重后返回数量
     * @param idsStr
     * @return
     */
    private Integer handleStrIdsCount(String idsStr) {
        if(StringUtils.isBlank(idsStr)){
            return 0;
        }
        idsStr = idsStr.replaceAll("\\[", "").replaceAll("]", "");
        Set<String> ids = Sets.newHashSet(idsStr.split(","));
        return ids.stream().filter(id->StringUtils.isNotBlank(id)).distinct().toList().size();
    }
    /**
     * 合并两个字符串（可能为逗号串），返回合并后的字符串
     * @param oldEventId
     * @param newEventId
     * @return
     */
    private String handleTwoArrayStrIds(String oldEventId, String newEventId) {
        if (StringUtils.isBlank(oldEventId) && StringUtils.isBlank(newEventId)) {
            return "";
        }
        List<String> ids = new ArrayList<>();
        if(StringUtils.isNotBlank(oldEventId)){
            List<String> oldEventIds = Arrays.asList(oldEventId.split(",")).stream().filter(id->StringUtils.isNotBlank(id)).distinct().toList();
            if(!CollectionUtils.isEmpty(oldEventIds)){
                ids.addAll(oldEventIds);
            }
        }
        if(StringUtils.isNotBlank(newEventId)){
            List<String> newEventIds = Arrays.asList(newEventId.split(",")).stream().filter(id->StringUtils.isNotBlank(id)).distinct().toList();
            if(!CollectionUtils.isEmpty(newEventIds)){
                ids.addAll(newEventIds);
            }
        }
        return ids.stream().distinct().collect(Collectors.joining(","));

    }
    /**
     * 处理获取劣化次数，当有中断在劣化时间范围内，次数多+1次，比如劣化时间是1-10分钟1次劣化，有中断是2-5分钟则劣化次数变成2次
     *
     * @param nodeQualityBrokenEventInfos
     * @param nodeQualityDegradationEventInfos
     * @return
     * @throws ParseException
     */
    public static Integer handleDegradationCountTemp(List<VNodeQualityEventInfo> nodeQualityBrokenEventInfos, List<VNodeQualityEventInfo> nodeQualityDegradationEventInfos) throws ParseException {
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        int degradationCount = 0;
        if (null == nodeQualityDegradationEventInfos || nodeQualityDegradationEventInfos.size() == 0) {
            return degradationCount;
        }
        List<VNodeQualityEventInfo> degradationEventInfos = handleBrokenStartAndEndTimeTemp(nodeQualityDegradationEventInfos);
        for (VNodeQualityEventInfo nodeQualityDegradationEventInfo : degradationEventInfos) {
            Date degradationStartTime = simpleDateFormat.parse(nodeQualityDegradationEventInfo.getStartTs());
            Date degradationEndTime = simpleDateFormat.parse(nodeQualityDegradationEventInfo.getLastActiveTs());
            degradationCount = degradationCount + 1;
            if (null != nodeQualityBrokenEventInfos && nodeQualityBrokenEventInfos.size() > 0) {
                for (VNodeQualityEventInfo nodeQualityBrokenEventInfo : nodeQualityBrokenEventInfos) {
                    Date brokenStartTime = simpleDateFormat.parse(nodeQualityBrokenEventInfo.getStartTs());
                    Date brokenEndTime = simpleDateFormat.parse(nodeQualityBrokenEventInfo.getLastActiveTs());
                    if (degradationStartTime.getTime() < brokenStartTime.getTime() &&
                            degradationEndTime.getTime() > brokenEndTime.getTime()) {
                        degradationCount = degradationCount + 1;
                    }
                }
            }
        }
        return degradationCount;
    }

    public static List<VNodeQualityEventInfo> handleBrokenStartAndEndTimeTemp(List<VNodeQualityEventInfo> nodeQualityEventInfos) {
        if (null == nodeQualityEventInfos || nodeQualityEventInfos.size() == 0) {
            return null;
        }
        nodeQualityEventInfos = nodeQualityEventInfos.stream().sorted(Comparator.comparing(VNodeQualityEventInfo::getStartTsLong)).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> groupMap = nodeQualityEventInfos.stream().collect(Collectors.groupingBy(p -> 0));
        List<VNodeQualityEventInfo> resNodeQualityEventInfos = new ArrayList<>();
        groupMap.forEach((linkId, list) -> {
            Map dateMap = new ConcurrentSkipListMap<>();
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            for (VNodeQualityEventInfo vNodeQualityEventInfo : list) {
                Date startTime = new Date(vNodeQualityEventInfo.getStartTsLong());
                Date endTime = vNodeQualityEventInfo.getLastActiveTsLong() == null ? new Date() : new Date(vNodeQualityEventInfo.getLastActiveTsLong());
                if (startTime.after(endTime)) continue;
                if (dateMap.size() == 0) {
                    dateMap.put(startTime, endTime);
                    continue;
                }
                //TreeMap能自动根据Key排序，只需要合并交集
                //1、有交集则合并
                //2、没有交集则添加
                Iterator iterator = dateMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry entry = (Map.Entry) iterator.next();
                    Date start = (Date) entry.getKey();
                    Date end = (Date) entry.getValue();
                    if (startTime.before(start) && (endTime.after(start) ||
                            endTime.equals(start)) && (endTime.before(end) || endTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(startTime, end);
                    } else if (startTime.before(start) && endTime.after(end)) {
                        iterator.remove();
                        dateMap.put(startTime, endTime);
                    } else if (endTime.after(end) && (startTime.after(start) ||
                            startTime.equals(start)) && (startTime.before(end) || startTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(start, endTime);
                    } else if (endTime.before(start) || startTime.after(end)) {
                        if (!iterator.hasNext())
                            dateMap.put(startTime, endTime);
                    }
                }
            }
            Iterator<Map.Entry<Date, Date>> entries = dateMap.entrySet().iterator();
            List<VNodeQualityEventInfo> mixedNodeQualityEventInfos = new ArrayList<>();
            while (entries.hasNext()) {
                Map.Entry<Date, Date> entry = entries.next();
                Date mapKey = entry.getKey();
                Date mapValue = entry.getValue();
                VNodeQualityEventInfo vNodeQualityEventInfo = new VNodeQualityEventInfo();
                vNodeQualityEventInfo.setStartTs(simpleDateFormat.format(mapKey));
                vNodeQualityEventInfo.setLastActiveTs(simpleDateFormat.format(mapValue));
                vNodeQualityEventInfo.setLinkId(linkId);
                mixedNodeQualityEventInfos.add(vNodeQualityEventInfo);
            }
            resNodeQualityEventInfos.addAll(mixedNodeQualityEventInfos);
        });

        return resNodeQualityEventInfos;
    }

    private Map<String, VNodeQualityEventInfo> handleAllEngineEventMapTemp(List<VNodeQualityEventInfo> allEngineEvent) {
        Map<String, VNodeQualityEventInfo> allEngineEventMap = new HashMap<>(12);
        if (null != allEngineEvent && allEngineEvent.size() > 0) {
            for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                try {
                    vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                } catch (Exception e) {
                }
                allEngineEventMap.put(String.valueOf(vNodeQualityEventInfo.getId()), vNodeQualityEventInfo);
            }
        }

        return allEngineEventMap;
    }


    private <T> T getFutureResult(CompletableFuture<T> future) {
        try {
            return future.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }

    private List<String> handleIds(String[] eventIds) {
        List<String> newList = new ArrayList<>();
        for (String eventId : eventIds) {
            try {
                newList.add(eventId);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return newList;
    }

    /**
     * 处理显示链路ip
     *
     * @param records
     */
    private void handleShowPreIpAndSourceIp(List<VNodeQualityInfo> records) {
        List<String> linkIds = records.stream().distinct().map(da -> da.getLinkIds()).collect(Collectors.toList());
        Map<String, EngineLinkVo> engineLinkVosMapTwo = handleEngineLinkVosMap(linkIds);
        for (int i = 0, size = records.size(); i < size; i++) {
            try {
                String currentNodeIp = null != engineLinkVosMapTwo && null != engineLinkVosMapTwo.get(records.get(i).getLinkIds()) ? engineLinkVosMapTwo.get(records.get(i).getLinkIds()).getCurrentNodeIp() : "";
                String nextNodeIp = null != engineLinkVosMapTwo && null != engineLinkVosMapTwo.get(records.get(i).getLinkIds()) ? engineLinkVosMapTwo.get(records.get(i).getLinkIds()).getNextNodeIp() : "";
                records.get(i).setPreIp(currentNodeIp);
                records.get(i).setCurIp(nextNodeIp);
                String sourceIp = null != engineLinkVosMapTwo && null != engineLinkVosMapTwo.get(records.get(i).getLinkIds()) ? engineLinkVosMapTwo.get(records.get(i).getLinkIds()).getSourceIp() : "";
                records.get(i).setProbeIp(sourceIp);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }


    private void handleShowPreIpAndSourceIpOptimize(List<VNodeQualityInfoOptimize> records) {
        List<Integer> linkIds = records.stream().distinct().map(da -> da.getLinkId()).collect(Collectors.toList());
        Map<Integer, EngineLinkVo> engineLinkVosMapTwo = handleEngineLinkVosMapOptimize(linkIds);
        for (int i = 0, size = records.size(); i < size; i++) {
            try {
                String currentNodeIp = null != engineLinkVosMapTwo && null != engineLinkVosMapTwo.get(records.get(i).getLinkId()) ? engineLinkVosMapTwo.get(records.get(i).getLinkId()).getCurrentNodeIp() : "";
                String nextNodeIp = null != engineLinkVosMapTwo && null != engineLinkVosMapTwo.get(records.get(i).getLinkId()) ? engineLinkVosMapTwo.get(records.get(i).getLinkId()).getNextNodeIp() : "";
                records.get(i).setPreIp(currentNodeIp);
                records.get(i).setCurIp(nextNodeIp);
                String sourceIp = null != engineLinkVosMapTwo && null != engineLinkVosMapTwo.get(records.get(i).getLinkId()) ? engineLinkVosMapTwo.get(records.get(i).getLinkId()).getSourceIp() : "";
                records.get(i).setProbeIp(sourceIp);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }

    /**
     * 处理回显top和环形统计
     *
     * @param nodeQualityListQuery
     * @param listPages
     * @param brokenNumLinkIds
     * @param degradationNumLinkIds
     * @param resPagesList
     */
    private void handleTopAndStatistic(NodeQualityListQuery nodeQualityListQuery, Map<String, Object> listPages, List<String> brokenNumLinkIds, List<String> degradationNumLinkIds, List<VNodeQualityInfo> resPagesList) {
        List<VNodeQualityInfo> brokenVNodeQualityInfoList = resPagesList.stream().filter(top -> null != top.getBrokenDuration() && top.getBrokenDuration() > 0).sorted(Comparator.comparing(VNodeQualityInfo::getBrokenAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
        handleShowPreIpAndSourceIp(brokenVNodeQualityInfoList);
        List<VNodeQualityTop> brokenNodeQualityTopList = new ArrayList<>();
        List<VNodeQualityTop> degradationVNodeQualityTopList = new ArrayList<>();
        for (VNodeQualityInfo brokenVNodeQualityInfo : brokenVNodeQualityInfoList) {
            VNodeQualityTop newVNodeQualityTop = new VNodeQualityTop();
            newVNodeQualityTop.setCurIp(brokenVNodeQualityInfo.getCurIp());
            newVNodeQualityTop.setPreIp(brokenVNodeQualityInfo.getPreIp());
            newVNodeQualityTop.setProbeIp(brokenVNodeQualityInfo.getProbeIp());
            newVNodeQualityTop.setBrokenDuration(brokenVNodeQualityInfo.getBrokenDuration());
            newVNodeQualityTop.setBrokenAllDuration(brokenVNodeQualityInfo.getBrokenAllDuration());
            newVNodeQualityTop.setDestIpNum(brokenVNodeQualityInfo.getDestIpNum());
            newVNodeQualityTop.setEventIds(brokenVNodeQualityInfo.getEventIds());
            brokenNodeQualityTopList.add(newVNodeQualityTop);
        }
        List<VNodeQualityInfo> degradationVNodeQualityInfoList = resPagesList.stream().filter(top -> null != top.getDegradationDuration() && top.getDegradationDuration() > 0).sorted(Comparator.comparing(VNodeQualityInfo::getDegradationAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
        handleShowPreIpAndSourceIp(degradationVNodeQualityInfoList);
        for (VNodeQualityInfo degradationVNodeQualityInfo : degradationVNodeQualityInfoList) {
            VNodeQualityTop newVNodeQualityTop = new VNodeQualityTop();
            newVNodeQualityTop.setCurIp(degradationVNodeQualityInfo.getCurIp());
            newVNodeQualityTop.setPreIp(degradationVNodeQualityInfo.getPreIp());
            newVNodeQualityTop.setProbeIp(degradationVNodeQualityInfo.getProbeIp());
            newVNodeQualityTop.setDegradationDuration(degradationVNodeQualityInfo.getDegradationDuration());
            newVNodeQualityTop.setDegradationAllDuration(degradationVNodeQualityInfo.getDegradationAllDuration());
            newVNodeQualityTop.setDestIpNum(degradationVNodeQualityInfo.getDestIpNum());
            newVNodeQualityTop.setEventIds(degradationVNodeQualityInfo.getEventIds());
            degradationVNodeQualityTopList.add(newVNodeQualityTop);
        }
        listPages.put("brokenTop", brokenNodeQualityTopList);
        listPages.put("degradationTop", degradationVNodeQualityTopList);
        VNodeQualityStatistic vTaskNumStatistic = new VNodeQualityStatistic();
        Integer nodeSize = nodeQualityDao.getTaskNumberAll(nodeQualityListQuery.getOrgIdList(), null);

        vTaskNumStatistic.setBrokenTaskNum(brokenNumLinkIds.size());
        vTaskNumStatistic.setDegradationTaskNum(degradationNumLinkIds.size());
        Set<String> allErroeLinkIds = new HashSet<>();
        if (null != brokenNumLinkIds && brokenNumLinkIds.size() > 0) {
            allErroeLinkIds.addAll(Sets.newHashSet(brokenNumLinkIds));
        }
        if (null != degradationNumLinkIds && degradationNumLinkIds.size() > 0) {
            allErroeLinkIds.addAll(Sets.newHashSet(degradationNumLinkIds));
        }
        int errorNodeNum = allErroeLinkIds.size();
        vTaskNumStatistic.setNormalTaskNum((nodeSize - errorNodeNum) < 0 ? 0 : (nodeSize - errorNodeNum));
        //计算百分比
        vTaskNumStatistic.setTotalTaskNum(nodeSize);
        Integer total = vTaskNumStatistic.getTotalTaskNum();
        total = total == null ? 0 : total;
        if (vTaskNumStatistic.getBrokenTaskNum() != null) {
            vTaskNumStatistic.setBrokenPercent(PercentUtils.getPercent(vTaskNumStatistic.getBrokenTaskNum(), total));
        }

        if (vTaskNumStatistic.getDegradationTaskNum() != null) {
            vTaskNumStatistic.setDegradationPercent(PercentUtils.getPercent(vTaskNumStatistic.getDegradationTaskNum(), total));
        }

        if (vTaskNumStatistic.getNormalTaskNum() != null) {
            vTaskNumStatistic.setNormalPercent(PercentUtils.getPercent(vTaskNumStatistic.getNormalTaskNum(), total));
        } else {
            vTaskNumStatistic.setNormalPercent("0");
        }
        listPages.put("statistic", vTaskNumStatistic);
    }


    private void handleTopAndStatisticTemp(NodeQualityListQuery nodeQualityListQuery, Map<String, Object> listPages, Set<String> brokenNumLinkIds, Set<String> degradationNumLinkIds, List<VNodeQualityInfo> resPagesList) {
        List<VNodeQualityInfo> brokenVNodeQualityInfoList = resPagesList.stream().filter(top -> null != top.getBrokenDuration() && top.getBrokenDuration() > 0).sorted(Comparator.comparing(VNodeQualityInfo::getBrokenAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
        handleShowPreIpAndSourceIp(brokenVNodeQualityInfoList);
        List<VNodeQualityTop> brokenNodeQualityTopList = new ArrayList<>();
        List<VNodeQualityTop> degradationVNodeQualityTopList = new ArrayList<>();
        for (VNodeQualityInfo brokenVNodeQualityInfo : brokenVNodeQualityInfoList) {
            VNodeQualityTop newVNodeQualityTop = new VNodeQualityTop();
            newVNodeQualityTop.setCurIp(brokenVNodeQualityInfo.getCurIp());
            newVNodeQualityTop.setPreIp(brokenVNodeQualityInfo.getPreIp());
            newVNodeQualityTop.setProbeIp(brokenVNodeQualityInfo.getProbeIp());
            newVNodeQualityTop.setBrokenDuration(brokenVNodeQualityInfo.getBrokenDuration());
            newVNodeQualityTop.setBrokenAllDuration(brokenVNodeQualityInfo.getBrokenAllDuration());
            newVNodeQualityTop.setDestIpNum(brokenVNodeQualityInfo.getDestIpNum());
            newVNodeQualityTop.setEventIds(brokenVNodeQualityInfo.getEventIds());
            brokenNodeQualityTopList.add(newVNodeQualityTop);
        }
        List<VNodeQualityInfo> degradationVNodeQualityInfoList = resPagesList.stream().filter(top -> null != top.getDegradationDuration() && top.getDegradationDuration() > 0).sorted(Comparator.comparing(VNodeQualityInfo::getDegradationAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
        handleShowPreIpAndSourceIp(degradationVNodeQualityInfoList);
        for (VNodeQualityInfo degradationVNodeQualityInfo : degradationVNodeQualityInfoList) {
            VNodeQualityTop newVNodeQualityTop = new VNodeQualityTop();
            newVNodeQualityTop.setCurIp(degradationVNodeQualityInfo.getCurIp());
            newVNodeQualityTop.setPreIp(degradationVNodeQualityInfo.getPreIp());
            newVNodeQualityTop.setProbeIp(degradationVNodeQualityInfo.getProbeIp());
            newVNodeQualityTop.setDegradationDuration(degradationVNodeQualityInfo.getDegradationDuration());
            newVNodeQualityTop.setDegradationAllDuration(degradationVNodeQualityInfo.getDegradationAllDuration());
            newVNodeQualityTop.setDestIpNum(degradationVNodeQualityInfo.getDestIpNum());
            newVNodeQualityTop.setEventIds(degradationVNodeQualityInfo.getEventIds());
            degradationVNodeQualityTopList.add(newVNodeQualityTop);
        }
        listPages.put("brokenTop", brokenNodeQualityTopList);
        listPages.put("degradationTop", degradationVNodeQualityTopList);
        VNodeQualityStatistic vTaskNumStatistic = new VNodeQualityStatistic();
        Integer nodeSize = nodeQualityDao.getTaskNumberAll(nodeQualityListQuery.getOrgIdList(), null);

        vTaskNumStatistic.setBrokenTaskNum(brokenNumLinkIds.size());
        vTaskNumStatistic.setDegradationTaskNum(degradationNumLinkIds.size());
        Set<String> allErroeLinkIds = new HashSet<>();
        if (null != brokenNumLinkIds && brokenNumLinkIds.size() > 0) {
            allErroeLinkIds.addAll(Sets.newHashSet(brokenNumLinkIds));
        }
        if (null != degradationNumLinkIds && degradationNumLinkIds.size() > 0) {
            allErroeLinkIds.addAll(Sets.newHashSet(degradationNumLinkIds));
        }
        int errorNodeNum = allErroeLinkIds.size();
        vTaskNumStatistic.setNormalTaskNum((nodeSize - errorNodeNum) < 0 ? 0 : (nodeSize - errorNodeNum));
        //计算百分比
        vTaskNumStatistic.setTotalTaskNum(nodeSize);
        Integer total = vTaskNumStatistic.getTotalTaskNum();
        total = total == null ? 0 : total;
        if (vTaskNumStatistic.getBrokenTaskNum() != null) {
            vTaskNumStatistic.setBrokenPercent(PercentUtils.getPercent(vTaskNumStatistic.getBrokenTaskNum(), total));
        }

        if (vTaskNumStatistic.getDegradationTaskNum() != null) {
            vTaskNumStatistic.setDegradationPercent(PercentUtils.getPercent(vTaskNumStatistic.getDegradationTaskNum(), total));
        }

        if (vTaskNumStatistic.getNormalTaskNum() != null) {
            vTaskNumStatistic.setNormalPercent(PercentUtils.getPercent(vTaskNumStatistic.getNormalTaskNum(), total));
        } else {
            vTaskNumStatistic.setNormalPercent("0");
        }
        listPages.put("statistic", vTaskNumStatistic);
    }


    private void handleTopAndStatisticTempOptimize(Map<String, Object> listPages, Set<Integer> brokenNumLinkIds, Set<Integer> degradationNumLinkIds, List<VNodeQualityInfoOptimize> resPagesList,Integer countTotalLinkIds) {
        List<VNodeQualityInfoOptimize> brokenVNodeQualityInfoList = resPagesList.stream().filter(top -> null != top.getBrokenDuration() && top.getBrokenDuration() > 0).sorted(Comparator.comparing(VNodeQualityInfoOptimize::getBrokenDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
        handleShowPreIpAndSourceIpOptimize(brokenVNodeQualityInfoList);
        List<VNodeQualityTop> brokenNodeQualityTopList = new ArrayList<>();
        List<VNodeQualityTop> degradationVNodeQualityTopList = new ArrayList<>();
        for (VNodeQualityInfoOptimize brokenVNodeQualityInfo : brokenVNodeQualityInfoList) {
            VNodeQualityTop newVNodeQualityTop = new VNodeQualityTop();
            newVNodeQualityTop.setCurIp(brokenVNodeQualityInfo.getCurIp());
            newVNodeQualityTop.setPreIp(brokenVNodeQualityInfo.getPreIp());
            newVNodeQualityTop.setProbeIp(brokenVNodeQualityInfo.getProbeIp());
            newVNodeQualityTop.setBrokenDuration(brokenVNodeQualityInfo.getBrokenDuration());
            newVNodeQualityTop.setBrokenAllDuration(brokenVNodeQualityInfo.getBrokenDuration());
            newVNodeQualityTop.setDestIpNum(brokenVNodeQualityInfo.getTaskCount());
            newVNodeQualityTop.setEventIds(brokenVNodeQualityInfo.getEventAlarmIds());
            newVNodeQualityTop.setEventAlarmIds(brokenVNodeQualityInfo.getEventAlarmIds());
            newVNodeQualityTop.setTaskIds(brokenVNodeQualityInfo.getTaskIds());
            brokenNodeQualityTopList.add(newVNodeQualityTop);
        }
        List<VNodeQualityInfoOptimize> degradationVNodeQualityInfoList = resPagesList.stream().filter(top -> null != top.getDegradationDuration() && top.getDegradationDuration() > 0).sorted(Comparator.comparing(VNodeQualityInfoOptimize::getDegradationDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).limit(5).collect(Collectors.toList());
        handleShowPreIpAndSourceIpOptimize(degradationVNodeQualityInfoList);
        for (VNodeQualityInfoOptimize degradationVNodeQualityInfo : degradationVNodeQualityInfoList) {
            VNodeQualityTop newVNodeQualityTop = new VNodeQualityTop();
            newVNodeQualityTop.setCurIp(degradationVNodeQualityInfo.getCurIp());
            newVNodeQualityTop.setPreIp(degradationVNodeQualityInfo.getPreIp());
            newVNodeQualityTop.setProbeIp(degradationVNodeQualityInfo.getProbeIp());
            newVNodeQualityTop.setDegradationDuration(degradationVNodeQualityInfo.getDegradationDuration());
            newVNodeQualityTop.setDegradationAllDuration(degradationVNodeQualityInfo.getDegradationDuration());
            newVNodeQualityTop.setDestIpNum(degradationVNodeQualityInfo.getTaskCount());
            newVNodeQualityTop.setEventIds(degradationVNodeQualityInfo.getEventAlarmIds());
            newVNodeQualityTop.setEventAlarmIds(degradationVNodeQualityInfo.getEventAlarmIds());
            newVNodeQualityTop.setTaskIds(degradationVNodeQualityInfo.getTaskIds());
            degradationVNodeQualityTopList.add(newVNodeQualityTop);
        }
        listPages.put("brokenTop", brokenNodeQualityTopList);
        listPages.put("degradationTop", degradationVNodeQualityTopList);
        VNodeQualityStatistic vTaskNumStatistic = new VNodeQualityStatistic();
        Integer nodeSize = countTotalLinkIds;

        vTaskNumStatistic.setBrokenTaskNum(brokenNumLinkIds.size());
        vTaskNumStatistic.setDegradationTaskNum(degradationNumLinkIds.size());
        Set<Integer> allErroeLinkIds = new HashSet<>();
        if (null != brokenNumLinkIds && brokenNumLinkIds.size() > 0) {
            allErroeLinkIds.addAll(Sets.newHashSet(brokenNumLinkIds));
        }
        if (null != degradationNumLinkIds && degradationNumLinkIds.size() > 0) {
            allErroeLinkIds.addAll(Sets.newHashSet(degradationNumLinkIds));
        }
        int errorNodeNum = allErroeLinkIds.size();
        vTaskNumStatistic.setNormalTaskNum((nodeSize - errorNodeNum) < 0 ? 0 : (nodeSize - errorNodeNum));
        //计算百分比
        vTaskNumStatistic.setTotalTaskNum(nodeSize);
        Integer total = vTaskNumStatistic.getTotalTaskNum();
        total = total == null ? 0 : total;
        if (vTaskNumStatistic.getBrokenTaskNum() != null) {
            vTaskNumStatistic.setBrokenPercent(PercentUtils.getPercent(vTaskNumStatistic.getBrokenTaskNum(), total));
        }

        if (vTaskNumStatistic.getDegradationTaskNum() != null) {
            vTaskNumStatistic.setDegradationPercent(PercentUtils.getPercent(vTaskNumStatistic.getDegradationTaskNum(), total));
        }

        if (vTaskNumStatistic.getNormalTaskNum() != null) {
            vTaskNumStatistic.setNormalPercent(PercentUtils.getPercent(vTaskNumStatistic.getNormalTaskNum(), total));
        } else {
            vTaskNumStatistic.setNormalPercent("0");
        }
        listPages.put("statistic", vTaskNumStatistic);
    }

    private void handleMapPages(NodeQualityListQuery nodeQualityListQuery, List<VNodeQualityInfo> pages) {
        List<VNodeQualityInfo> brokenPages = nodeQualityClickDao.getBrokenTaskAnalysisList(nodeQualityListQuery);
        List<VNodeQualityInfo> degradationPages = nodeQualityClickDao.getDegradationTaskAnalysisList(nodeQualityListQuery);
        Map<String, VNodeQualityInfo> mapPages = new HashMap<>();
        for (VNodeQualityInfo vNodeQualityInfo : brokenPages) {
            vNodeQualityInfo.setDegradationDuration(0);
            mapPages.put(vNodeQualityInfo.getLinkIds(), vNodeQualityInfo);
        }
        for (VNodeQualityInfo degradationVNodeQualityInfo : degradationPages) {
            if (null != mapPages) {
                VNodeQualityInfo brokenVNodeQualityInfo = mapPages.get(degradationVNodeQualityInfo.getLinkIds());
                if (null != brokenVNodeQualityInfo) {
                    brokenVNodeQualityInfo.setDegradationDuration(degradationVNodeQualityInfo.getDegradationDuration());
                    brokenVNodeQualityInfo.setEventIds(brokenVNodeQualityInfo.getEventIds() + degradationVNodeQualityInfo.getEventIds());
                    mapPages.put(degradationVNodeQualityInfo.getLinkIds(), brokenVNodeQualityInfo);
                } else {
                    degradationVNodeQualityInfo.setBrokenDuration(0);
                    mapPages.put(degradationVNodeQualityInfo.getLinkIds(), degradationVNodeQualityInfo);
                }
            }
        }
        for (Map.Entry<String, VNodeQualityInfo> entry : mapPages.entrySet()) {
            pages.add(entry.getValue());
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
    private List<VNodeQualityInfo> sortVnodeQualityInfo(String fieldName, String orderBy, List<VNodeQualityInfo> tasks) {
        List<VNodeQualityInfo> resTasks = new ArrayList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case "eventNum":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getEventNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getEventNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getBrokenDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getBrokenDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationEventNum":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationEventNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationEventNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "qualityDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getQualityDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getQualityDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "affectEventNum":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getAffectEventNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getAffectEventNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "destIpNum":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDestIpNum, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDestIpNum, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenAverageDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getBrokenAverageDuration, Comparator.nullsFirst(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getBrokenAverageDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationAverageDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationAverageDuration, Comparator.nullsFirst(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationAverageDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenAllDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getBrokenAllDuration, Comparator.nullsFirst(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getBrokenAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationAllDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationAllDuration, Comparator.nullsFirst(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getDegradationAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "qualityAllDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getQualityAllDuration, Comparator.nullsFirst(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getQualityAllDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                default:
                    resTasks = tasks;
                    break;
            }
        } else {
            resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfo::getQualityDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
        }
        return resTasks;
    }


    /**
     * 排序
     *
     * @param fieldName
     * @param orderBy
     * @param tasks
     * @return
     */
    private List<VNodeQualityInfoOptimize> sortVnodeQualityInfoOptimize(String fieldName, String orderBy, List<VNodeQualityInfoOptimize> tasks) {
        List<VNodeQualityInfoOptimize> resTasks = new ArrayList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case "eventAlarmCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getEventAlarmCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getEventAlarmCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "taskCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getTaskCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getTaskCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getBrokenCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getBrokenCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getBrokenDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getBrokenDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case "delayCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getDelayCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getDelayCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "delayDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getDelayDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getDelayDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case "packLossCount":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getPackLossCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getPackLossCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "packLossDuration":
                    if (ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getPackLossDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getPackLossDuration, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                default:
                    resTasks = tasks;
                    break;
            }
        } else {
            resTasks = tasks.stream().sorted(Comparator.comparing(VNodeQualityInfoOptimize::getBrokenDuration, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
        }
        return resTasks;
    }

    /**
     * 处理获取所有链路得影响目标数
     *
     * @param linkIds
     * @return
     */
    /*private Map<String, EngineLinkVo> handleEngineLinkVosMap(List<String> linkIds) {
        Map<String, EngineLinkVo> engineLinkVosMap = new HashMap<>(12);
        if (null != linkIds && linkIds.size() > 0) {
            List<String> allLinkIds = new ArrayList<>();
            Map<String,String> linkIdsMap = new HashMap<>();
            for (String linkId : linkIds) {
                List<String> routeIdss = StringUtils.analysisManyArr(linkId);
                allLinkIds.addAll(routeIdss);
                for (String routeIds:routeIdss) {
                    linkIdsMap.put(routeIds,routeIds);
                }
            }
            List<EngineLinkVo> engineLinkVos = nodeQualityDao.findEngineLink();
            for (EngineLinkVo engineLinkVo : engineLinkVos) {
                if(null != linkIdsMap.get(String.valueOf(engineLinkVo.getLinkId()))){
                    engineLinkVosMap.put(String.valueOf(engineLinkVo.getLinkId()), engineLinkVo);
                }
            }
        }
        return engineLinkVosMap;
    }*/
    private Map<String, EngineLinkVo> handleEngineLinkVosMap(List<String> linkIds) {
        Map<String, EngineLinkVo> engineLinkVosMap = new HashMap<>(255);
        if (!CollectionUtils.isEmpty(linkIds)) {
            List<String> allLinkIds = new ArrayList<>(linkIds.size());
            for (String linkId : linkIds) {
                List<String> routeIdss = StringUtils.analysisManyArr(linkId);
                allLinkIds.addAll(routeIdss);
            }
            //分页查询，因为1拼接太多id会报内存溢出，2如果不拼接id查询全部会消耗很大性能
            int groupSize = 1000; // 每个组的最大大小1000
            List<List<String>> messageAlarmIdsGroups = Lists.partition(allLinkIds, groupSize);
            // 打印每个组的元素
            List<EngineLinkVo> allEngineLinkVos = new ArrayList<>(255);
            for (List<String> routeIdsGroup : messageAlarmIdsGroups) {
                List<EngineLinkVo> engineLinkVos = nodeQualityDao.findEngineLinkByLinkIds(routeIdsGroup);
                allEngineLinkVos.addAll(engineLinkVos);
            }
            for (EngineLinkVo engineLinkVo : allEngineLinkVos) {
                engineLinkMatchIp(engineLinkVo);
                engineLinkVosMap.put(String.valueOf(engineLinkVo.getLinkId()), engineLinkVo);
            }
        }
        return engineLinkVosMap;
    }


    private Map<Integer, EngineLinkVo> handleEngineLinkVosMapOptimize(List<Integer> linkIds) {
        Map<Integer, EngineLinkVo> engineLinkVosMap = new HashMap<>(255);
        if (!CollectionUtils.isEmpty(linkIds)) {
            //分页查询，因为1拼接太多id会报内存溢出，2如果不拼接id查询全部会消耗很大性能
            int groupSize = 1000; // 每个组的最大大小1000
            List<List<Integer>> messageAlarmIdsGroups = Lists.partition(linkIds, groupSize);
            // 打印每个组的元素
            List<EngineLinkVo> allEngineLinkVos = new ArrayList<>(255);
            for (List<Integer> linkIdsGroup : messageAlarmIdsGroups) {
                List<EngineLinkVo> engineLinkVos = nodeQualityDao.findEngineLinkByLinkIdsOptimize(linkIdsGroup);
                allEngineLinkVos.addAll(engineLinkVos);
            }
            for (EngineLinkVo engineLinkVo : allEngineLinkVos) {
                engineLinkMatchIp(engineLinkVo);
                engineLinkVosMap.put(engineLinkVo.getLinkId(), engineLinkVo);
            }
        }
        return engineLinkVosMap;
    }

    /**
     * 链路的ip匹配成展示ip字段
     *
     * @param engineLinkVo
     */
    private void engineLinkMatchIp(EngineLinkVo engineLinkVo) {
        List<String> currentNodeIps = new ArrayList<>();
        if (StringUtils.isNotEmpty(engineLinkVo.getCurrentNodeIp())) {
            currentNodeIps = Arrays.asList(engineLinkVo.getCurrentNodeIp().split(","));
        }
        List<String> nextNodeIps = new ArrayList<>();
        if (StringUtils.isNotEmpty(engineLinkVo.getNextNodeIp())) {
            nextNodeIps = Arrays.asList(engineLinkVo.getNextNodeIp().split(","));
        }
        if (StringUtils.isNotEmpty(engineLinkVo.getSourceIp())) {
            List<String> sourceIps = Arrays.asList(engineLinkVo.getSourceIp().split(","));
            for (int i = 0; i < currentNodeIps.size(); i++) {
                for (String sourceIp : sourceIps) {
                    if (IpVerify.getShortIPv6(sourceIp).equals(currentNodeIps.get(i))) {
                        currentNodeIps.set(i, sourceIp);
                    }
                }
            }
            engineLinkVo.setCurrentNodeIp(currentNodeIps.stream().collect(Collectors.joining(",")));
        }
        if (StringUtils.isNotEmpty(engineLinkVo.getDestIp())) {
            List<String> destIps = Arrays.asList(engineLinkVo.getDestIp().split(","));
            for (int i = 0; i < nextNodeIps.size(); i++) {
                for (String destIp : destIps) {
                    if (IpVerify.getShortIPv6(destIp).equals(nextNodeIps.get(i))) {
                        nextNodeIps.set(i, destIp);
                    }
                }
            }
            engineLinkVo.setNextNodeIp(nextNodeIps.stream().collect(Collectors.joining(",")));
        }
    }

    private Map<String, VNodeQualityEventInfo> handleAllEngineEventMap2(Integer type, List<List<String>> allIds, Long startTimeLong, Long endTimeLong) {
        Map<String, VNodeQualityEventInfo> allEngineEventMap = new HashMap<>(12);
        if (!CollectionUtils.isEmpty(allIds)) {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            if (TypeEnum.TYPE1.code() == type) {
                //事件
                long queryStartTimeLong = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventOne = nodeQualityDao.findNewAllEngineEventByIds(startTimeLong, endTimeLong);
                List<VNodeQualityEventInfo> allEngineEventTwo = nodeQualityDao.findHistoryAllEngineEventByIds(startTimeLong, endTimeLong);
                logger.error("查询事件数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
                if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                    allEngineEvent.addAll(allEngineEventOne);
                }
                if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                    allEngineEvent.addAll(allEngineEventTwo);
                }
            } else {
                long queryStartTimeLong = System.currentTimeMillis();
//                allEngineEvent = nodeQualityServiceHandle.findAllAlarmEngineEventByIds(null, startTimeLong, endTimeLong);
                logger.error("查询故障数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
            }
            if (!CollectionUtils.isEmpty(allEngineEvent)) {
                for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                    int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                    try {
                        vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                    } catch (Exception e) {
                    }
                    allEngineEventMap.put(String.valueOf(vNodeQualityEventInfo.getId()), vNodeQualityEventInfo);
                }
            }
        }
        return allEngineEventMap;
    }


    private Map<String, Map<String, Object>> handleAllEngineEventMap(Integer type, Long startTimeLong, Long endTimeLong) {
        if (TypeEnum.TYPE1.code() == type) {
            //事件
            CompletableFuture<List<Map<String, Object>>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
                long queryStartTimeLong = System.currentTimeMillis();
                List<Map<String, Object>> allEngineEventData = nodeQualityDao.findNewAllEngineEventByIdsMap(startTimeLong, endTimeLong);
                logger.info("查询事件数据-- findNewAllEngineEventByIdsMap 耗时:{}", (System.currentTimeMillis() - queryStartTimeLong));
                return allEngineEventData;
            });
            CompletableFuture<List<Map<String, Object>>> engineHistoryEventFuture = CompletableFuture.supplyAsync(() -> {
                long queryStartTimeLong = System.currentTimeMillis();
                List<Map<String, Object>> allEngineEventDataHistory = nodeQualityDao.findHistoryAllEngineEventByIdsMap(startTimeLong, endTimeLong);
                logger.info("查询事件数据--findHistoryAllEngineEventByIdsMap耗时:{}", (System.currentTimeMillis() - queryStartTimeLong));
                return allEngineEventDataHistory;
            });

            CompletableFuture.allOf(engineEventFuture, engineHistoryEventFuture).join();
            try {

                Map<String, Map<String, Object>> dataMap = new LinkedHashMap<>();
                List<Map<String, Object>> allEngineEventData = engineEventFuture.get();
                List<Map<String, Object>> allEngineEventDataHistory = engineHistoryEventFuture.get();

                if (!CollectionUtils.isEmpty(allEngineEventData)) {
                    allEngineEventData.forEach(data -> {
                        Integer eventId = MapUtil.getInt(data, "id", -1);
                        dataMap.put(String.valueOf(eventId), data);
                    });
                }
                if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
                    allEngineEventDataHistory.forEach(data -> {
                        Integer eventId = MapUtil.getInt(data, "id", -1);
                        dataMap.put(String.valueOf(eventId), data);
                    });
                }
                return dataMap;

            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }

//            long queryStartTimeLong = System.currentTimeMillis();
//            List<VNodeQualityEventInfo> allEngineEventOne = nodeQualityDao.findNewAllEngineEventByIds(startTimeLong, endTimeLong);
//            List<VNodeQualityEventInfo> allEngineEventTwo = nodeQualityDao.findHistoryAllEngineEventByIds(startTimeLong, endTimeLong);
//            logger.error("查询事件数据耗时:" + (System.currentTimeMillis() - queryStartTimeLong));
//            if (!CollectionUtils.isEmpty(allEngineEventOne)) {
//                allEngineEvent.addAll(allEngineEventOne);
//            }
//            if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
//                allEngineEvent.addAll(allEngineEventTwo);
//            }
        } else {
            long queryStartTimeLong = System.currentTimeMillis();
            Map<String, Map<String, Object>> allEngineEventMap = nodeQualityServiceHandle.findAllAlarmEngineEventByIds(null, startTimeLong, endTimeLong);
            logger.error("查询故障数据耗时{}", (System.currentTimeMillis() - queryStartTimeLong));

            return allEngineEventMap;
        }
    }

    /**
     * 处理获取劣化次数，当有中断在劣化时间范围内，次数多+1次，比如劣化时间是1-10分钟1次劣化，有中断是2-5分钟则劣化次数变成2次
     *
     * @param nodeQualityBrokenEventInfos
     * @param nodeQualityDegradationEventInfos
     * @return
     * @throws ParseException
     */
    public static Integer handleDegradationCount(List<Map<String, Object>> nodeQualityBrokenEventInfos, List<Map<String, Object>> nodeQualityDegradationEventInfos) throws ParseException {
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        int degradationCount = 0;
        if (null == nodeQualityDegradationEventInfos || nodeQualityDegradationEventInfos.size() == 0) {
            return degradationCount;
        }
        List<Map<String, Object>> degradationEventInfos = handleBrokenStartAndEndTime(nodeQualityDegradationEventInfos);
        for (Map<String, Object> nodeQualityDegradationEventInfo : degradationEventInfos) {
            Date degradationStartTime = simpleDateFormat.parse(MapUtil.getStr(nodeQualityDegradationEventInfo, "startTs"));
            Date degradationEndTime = simpleDateFormat.parse(MapUtil.getStr(nodeQualityDegradationEventInfo, "lastActiveTs"));
            degradationCount = degradationCount + 1;
            if (null != nodeQualityBrokenEventInfos && nodeQualityBrokenEventInfos.size() > 0) {
                for (Map<String, Object> nodeQualityBrokenEventInfo : nodeQualityBrokenEventInfos) {
                    Date brokenStartTime = simpleDateFormat.parse(MapUtil.getStr(nodeQualityBrokenEventInfo, "startTs"));
                    Date brokenEndTime = simpleDateFormat.parse(MapUtil.getStr(nodeQualityBrokenEventInfo, "lastActiveTs"));
                    if (degradationStartTime.getTime() < brokenStartTime.getTime() &&
                            degradationEndTime.getTime() > brokenEndTime.getTime()) {
                        degradationCount = degradationCount + 1;
                    }
                }
            }
        }
        return degradationCount;
    }

    public static List<VNodeQualityEventInfo> handleBrokenStartAndEndTime2(List<VNodeQualityEventInfo> nodeQualityEventInfos) {
        if (null == nodeQualityEventInfos || nodeQualityEventInfos.size() == 0) {
            return null;
        }
        nodeQualityEventInfos = nodeQualityEventInfos.stream().sorted(Comparator.comparing(VNodeQualityEventInfo::getStartTsLong)).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> groupMap = nodeQualityEventInfos.stream().collect(Collectors.groupingBy(p -> 0));
        List<VNodeQualityEventInfo> resNodeQualityEventInfos = new ArrayList<>();
        groupMap.forEach((linkId, list) -> {
            Map dateMap = new ConcurrentSkipListMap<>();
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            for (VNodeQualityEventInfo vNodeQualityEventInfo : list) {
                Date startTime = new Date(vNodeQualityEventInfo.getStartTsLong());
                Date endTime = vNodeQualityEventInfo.getLastActiveTsLong() == null ? new Date() : new Date(vNodeQualityEventInfo.getLastActiveTsLong());
                if (startTime.after(endTime)) continue;
                if (dateMap.size() == 0) {
                    dateMap.put(startTime, endTime);
                    continue;
                }
                //TreeMap能自动根据Key排序，只需要合并交集
                //1、有交集则合并
                //2、没有交集则添加
                Iterator iterator = dateMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry entry = (Map.Entry) iterator.next();
                    Date start = (Date) entry.getKey();
                    Date end = (Date) entry.getValue();
                    if (startTime.before(start) && (endTime.after(start) ||
                            endTime.equals(start)) && (endTime.before(end) || endTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(startTime, end);
                    } else if (startTime.before(start) && endTime.after(end)) {
                        iterator.remove();
                        dateMap.put(startTime, endTime);
                    } else if (endTime.after(end) && (startTime.after(start) ||
                            startTime.equals(start)) && (startTime.before(end) || startTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(start, endTime);
                    } else if (endTime.before(start) || startTime.after(end)) {
                        if (!iterator.hasNext())
                            dateMap.put(startTime, endTime);
                    }
                }
            }
            Iterator<Map.Entry<Date, Date>> entries = dateMap.entrySet().iterator();
            List<VNodeQualityEventInfo> mixedNodeQualityEventInfos = new ArrayList<>();
            while (entries.hasNext()) {
                Map.Entry<Date, Date> entry = entries.next();
                Date mapKey = entry.getKey();
                Date mapValue = entry.getValue();
                VNodeQualityEventInfo vNodeQualityEventInfo = new VNodeQualityEventInfo();
                vNodeQualityEventInfo.setStartTs(simpleDateFormat.format(mapKey));
                vNodeQualityEventInfo.setLastActiveTs(simpleDateFormat.format(mapValue));
                vNodeQualityEventInfo.setLinkId(linkId);
                mixedNodeQualityEventInfos.add(vNodeQualityEventInfo);
            }
            resNodeQualityEventInfos.addAll(mixedNodeQualityEventInfos);
        });

        return resNodeQualityEventInfos;
    }

    public static List<Map<String, Object>> handleBrokenStartAndEndTime(List<Map<String, Object>> nodeQualityEventInfos) {
        if (CollectionUtils.isEmpty(nodeQualityEventInfos)) {
            return Collections.EMPTY_LIST;
        }
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        Date currDate = new Date();
        nodeQualityEventInfos = nodeQualityEventInfos.stream().sorted(Comparator.comparing(data -> {
            return MapUtil.getInt(data, "startTsLong", -1);
        })).collect(Collectors.toList());
        Map<Integer, List<Map<String, Object>>> groupMap = nodeQualityEventInfos.stream().collect(Collectors.groupingBy(p -> 0));
        List<Map<String, Object>> resNodeQualityEventInfos = new ArrayList<>(nodeQualityEventInfos.size());
        groupMap.forEach((linkId, list) -> {
            Map dateMap = new ConcurrentSkipListMap<>();
            for (Map<String, Object> vNodeQualityEventInfo : list) {
                Integer startTsLong = MapUtil.getInt(vNodeQualityEventInfo, "startTsLong", -1);
                Integer lastActiveTsLong = MapUtil.getInt(vNodeQualityEventInfo, "lastActiveTsLong", null);
                Date startTime = new Date(startTsLong);
                Date endTime = lastActiveTsLong == null ? currDate : new Date(lastActiveTsLong);
                if (startTime.after(endTime)) {
                    continue;
                }
                if (dateMap.size() == 0) {
                    dateMap.put(startTime, endTime);
                    continue;
                }
                //TreeMap能自动根据Key排序，只需要合并交集
                //1、有交集则合并
                //2、没有交集则添加
                Iterator iterator = dateMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry entry = (Map.Entry) iterator.next();
                    Date start = (Date) entry.getKey();
                    Date end = (Date) entry.getValue();
                    if (startTime.before(start) && (endTime.after(start) ||
                            endTime.equals(start)) && (endTime.before(end) || endTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(startTime, end);
                    } else if (startTime.before(start) && endTime.after(end)) {
                        iterator.remove();
                        dateMap.put(startTime, endTime);
                    } else if (endTime.after(end) && (startTime.after(start) ||
                            startTime.equals(start)) && (startTime.before(end) || startTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(start, endTime);
                    } else if (endTime.before(start) || startTime.after(end)) {
                        if (!iterator.hasNext()) {
                            dateMap.put(startTime, endTime);
                        }
                    }
                }
            }
            Iterator<Map.Entry<Date, Date>> entries = dateMap.entrySet().iterator();
            List<Map<String, Object>> mixedNodeQualityEventInfos = new ArrayList<>();
            while (entries.hasNext()) {
                Map.Entry<Date, Date> entry = entries.next();
                Date mapKey = entry.getKey();
                Date mapValue = entry.getValue();
                Map<String, Object> map = new HashMap<>();
                map.put("startTs", simpleDateFormat.format(mapKey));
                map.put("lastActiveTs", simpleDateFormat.format(mapValue));
                map.put("linkId", linkId);
                mixedNodeQualityEventInfos.add(map);
            }
            resNodeQualityEventInfos.addAll(mixedNodeQualityEventInfos);
        });

        return resNodeQualityEventInfos;
    }


    public static void main(String[] args) throws ParseException {
//        List<VNodeQualityEventInfo> nodeQualityEventInfos = new ArrayList<>();
//        VNodeQualityEventInfo vNodeQualityEventInfo1 = new VNodeQualityEventInfo();
//        vNodeQualityEventInfo1.setStartTs("2023-04-11 10:00:00");
//        vNodeQualityEventInfo1.setLastActiveTs("2023-04-11 16:00:00");
//        vNodeQualityEventInfo1.setLinkId(1);
//        nodeQualityEventInfos.add(vNodeQualityEventInfo1);
//        VNodeQualityEventInfo vNodeQualityEventInfo2 = new VNodeQualityEventInfo();
//        vNodeQualityEventInfo2.setStartTs("2023-04-11 12:00:00");
//        vNodeQualityEventInfo2.setLastActiveTs("2023-04-11 14:00:00");
//        vNodeQualityEventInfo2.setLinkId(1);
//        nodeQualityEventInfos.add(vNodeQualityEventInfo2);
//        VNodeQualityEventInfo vNodeQualityEventInfo3 = new VNodeQualityEventInfo();
//        vNodeQualityEventInfo3.setStartTs("2023-04-11 12:00:00");
//        vNodeQualityEventInfo3.setLastActiveTs("2023-04-11 17:00:00");
//        vNodeQualityEventInfo3.setLinkId(1);
//        nodeQualityEventInfos.add(vNodeQualityEventInfo3);
//        VNodeQualityEventInfo vNodeQualityEventInfo4 = new VNodeQualityEventInfo();
//        vNodeQualityEventInfo4.setStartTs("2023-04-11 20:00:00");
//        vNodeQualityEventInfo4.setLastActiveTs("2023-04-11 22:00:00");
//        vNodeQualityEventInfo4.setLinkId(1);
//        nodeQualityEventInfos.add(vNodeQualityEventInfo4);
//
//        VNodeQualityEventInfo vNodeQualityEventInfo5 = new VNodeQualityEventInfo();
//        vNodeQualityEventInfo5.setStartTs("2023-04-11 10:00:00");
//        vNodeQualityEventInfo5.setLastActiveTs("2023-04-11 16:00:00");
//        vNodeQualityEventInfo5.setLinkId(2);
//        nodeQualityEventInfos.add(vNodeQualityEventInfo5);
//        VNodeQualityEventInfo vNodeQualityEventInfo6 = new VNodeQualityEventInfo();
//        vNodeQualityEventInfo6.setStartTs("2023-04-11 12:00:00");
//        vNodeQualityEventInfo6.setLastActiveTs("2023-04-11 14:00:00");
//        vNodeQualityEventInfo6.setLinkId(2);
//        nodeQualityEventInfos.add(vNodeQualityEventInfo6);
//
//        List<VNodeQualityEventInfo> resNodeQualityEventInfos = handleBrokenStartAndEndTime(nodeQualityEventInfos);
//        List<VNodeQualityEventInfo> nodeQualityDegradationEventInfos = new ArrayList<>();
//        VNodeQualityEventInfo nodeQualityDegradationEventInfo1 = new VNodeQualityEventInfo();
//        nodeQualityDegradationEventInfo1.setStartTs("2023-04-11 12:00:00");
//        nodeQualityDegradationEventInfo1.setLastActiveTs("2023-04-11 14:00:00");
//        nodeQualityDegradationEventInfo1.setLinkId(2);
//        nodeQualityDegradationEventInfos.add(nodeQualityDegradationEventInfo1);
//
//        VNodeQualityEventInfo nodeQualityDegradationEventInfo2 = new VNodeQualityEventInfo();
//        nodeQualityDegradationEventInfo2.setStartTs("2023-04-11 9:00:00");
//        nodeQualityDegradationEventInfo2.setLastActiveTs("2023-04-11 18:00:00");
//        nodeQualityDegradationEventInfo2.setLinkId(1);
//        nodeQualityDegradationEventInfos.add(nodeQualityDegradationEventInfo2);
//
//        int count = handleDegradationCount(resNodeQualityEventInfos, nodeQualityDegradationEventInfos);
//        System.out.println(count);

    }

    @Override
    public Map<String, Object> getTaskEventList(NodeQualityEventListQuery nodeQualityEventListQuery) {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", nodeQualityEventListQuery.getPageSize());
        listPages.put("pages", nodeQualityEventListQuery.getPageNo());
        listPages.put("current", nodeQualityEventListQuery.getPageNo());
        listPages.put("records", new ArrayList<>());

        List<VNodeQualityEventInfo> pages = null;
        List<VNodeQualityEventInfo> resPages = null;
        List<String> eventIds = new ArrayList<>();
        if (StringUtils.isEmpty(nodeQualityEventListQuery.getEventIds())) {
            return listPages;
        }
        if (StringUtils.isNotEmpty(nodeQualityEventListQuery.getEventIds())) {
            eventIds = Arrays.asList(nodeQualityEventListQuery.getEventIds().split(","));
        }
        Integer beokenType = 0;
        Integer degradationType = 0;
        Integer loseType = 0;
        Long startTimeStamp = DateUtil.dateToStampTwo(nodeQualityEventListQuery.getStartTime());
        Long endTimeStamp = DateUtil.dateToStampTwo(nodeQualityEventListQuery.getEndTime());
        nodeQualityEventListQuery.setStartTimeStamp(startTimeStamp);
        nodeQualityEventListQuery.setEndTimeStamp(endTimeStamp);
        if (1 == nodeQualityEventListQuery.getType()) {
            pages = nodeQualityServiceHandle.getTaskEventListTemp(nodeQualityEventListQuery, nodeQualityEventListQuery.getType(),
                    eventIds, beokenType, degradationType, loseType);
        } else {
            pages = nodeQualityServiceHandle.getTaskAlarmtListTemp(nodeQualityEventListQuery, nodeQualityEventListQuery.getType(),
                    eventIds, beokenType, degradationType, loseType);
        }
        resPages = pages.stream().skip((nodeQualityEventListQuery.getPageNo() - 1) * nodeQualityEventListQuery.getPageSize()).limit(nodeQualityEventListQuery.getPageSize()).collect(Collectors.toList());
        int linkId = 0;
        int linkId2 = 0;
        int linkId3 = 0;
        for (VNodeQualityEventInfo vNodeQualityEventInfo : pages) {
            if (vNodeQualityEventInfo.getLinkId() != null) {
                if (vNodeQualityEventInfo.getEventType() == 1) {
                    linkId += 1;
                } else if (vNodeQualityEventInfo.getEventType() == 2) {
                    linkId2 += 1;
                } else if (vNodeQualityEventInfo.getEventType() == 3) {
                    linkId3 += 1;
                }
            }
        }
        for (int i = 0; i < pages.size(); i++) {
            if (pages.get(i).getEventType() == 1) {
                pages.get(i).setLinkNum(linkId);
            } else if (pages.get(i).getEventType() == 2) {
                pages.get(i).setLinkNum(linkId2);
            } else if (pages.get(i).getEventType() == 3) {
                pages.get(i).setLinkNum(linkId3);
            }
        }
        listPages.put("total", pages.size());
        listPages.put("records", resPages);
        return listPages;
    }

    @Override
    public void exportTaskEventList(NodeQualityEventListQuery nodeQualityEventListQuery, HttpServletResponse response) throws IOException {
        TaskEventExcelExporter taskEventExcelExporter = new TaskEventExcelExporter(nodeQualityEventListQuery, response);
        taskEventExcelExporter.export();
    }

    public class TaskEventExcelExporter extends AbstractExcelExporter<NodeQualityEventListQuery, Map<String, Object>> {

        TaskEventExcelExporter(NodeQualityEventListQuery query, HttpServletResponse response) {
            super(query, response);
        }

        @Override
        public NodeQualityEventListQuery prepareData(NodeQualityEventListQuery query) {
            query.setPageNo(1);
            query.setPageSize(10000);
            return query;
        }

        @Override
        public Map<String, Object> queryData(NodeQualityEventListQuery query) {
            Map<String, Object> taskEventList = getTaskEventList(query);
            taskEventList.put("type", query.getType());
            return taskEventList;
        }

        @Override
        public List<? extends ExportEntity> afterData(Map<String, Object> entity) {
            Integer type = (Integer) entity.get("type");
            List<VNodeQualityEventInfo> records = (List<VNodeQualityEventInfo>) entity.get("records");
            boolean isEmpty = false;
            List<ExportEntity> obj = new ArrayList<>();
            if (type == 1) {
                if (!ObjectUtils.isEmpty(records)) {
                    for (VNodeQualityEventInfo record : records) {
                        // 事件
                        TaskEventExport taskEventExport = new TaskEventExport();
                        taskEventExport.setStartTs(record.getStartTs());
                        taskEventExport.setDurationOfTime(record.getDurationOfTime());
                        taskEventExport.setLastActiveTs(record.getLastActiveTs());
                        taskEventExport.setEventType(record.getEventType());
                        taskEventExport.setTargeIp(record.getDestIp());
                        taskEventExport.setRecoveryType(record.getRecoveryType());
                        taskEventExport.setStatus(record.getStatus());
                        taskEventExport.setTaskType(ConfigTypeEnum.lable(record.getTaskType()));
                        obj.add(taskEventExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new TaskEventExport());
                    isEmpty = true;
                }
            } else {
                if (!ObjectUtils.isEmpty(records)) {
                    for (VNodeQualityEventInfo record : records) {
                        // 故障
                        TaskFaultExport taskFaultExport = new TaskFaultExport();
                        taskFaultExport.setStartTs(record.getStartTs());
                        taskFaultExport.setDurationOfTime(record.getDurationOfTime());
                        taskFaultExport.setLastActiveTs(record.getLastActiveTs());
                        taskFaultExport.setEventType(record.getEventType());
                        taskFaultExport.setTargeIp(record.getDestIp());
                        taskFaultExport.setRecoveryType(record.getRecoveryType());
                        taskFaultExport.setStatus(record.getStatus());
                        taskFaultExport.setTaskType(ConfigTypeEnum.lable(record.getTaskType()));
                        obj.add(taskFaultExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new TaskFaultExport());
                    isEmpty = true;
                }
            }
            if (!ObjectUtils.isEmpty(obj) && !isEmpty) {
                for (ExportEntity page1 : obj) {
                    if (page1 instanceof TaskFaultExport) {
                        TaskFaultExport page = (TaskFaultExport) page1;
                        String status = page.getStatus();
                        if ("1".equals(status)) {
                            page.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                        } else if ("0".equals(status)) {
                            page.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                        } else {
                            page.setStatus("");
                        }
                        page.setDurationTime(DateUtil.secondToTime(page.getDurationOfTime()));
                        Integer eventType = page.getEventType();
                        if (eventType == 1) {
                            page.setEventTypeName(ExportEnum.EXCEL_INTERRUPT.lable());
                        } else if (eventType == 2) {
                            page.setEventTypeName(ExportEnum.EXCEL_DEGRADATION.lable());
                        } else if (eventType == 3) {
                            page.setEventTypeName(ExportEnum.EXCEL_LOSS.lable());
                        } else {
                            page.setEventTypeName("");
                        }
                        String recoveryType = page.getRecoveryType();
                        if ("0".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_UPGRADE.lable());
                        } else if ("1".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_DOWN.lable());
                        } else if ("2".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_SWITCHING.lable());
                        } else if ("3".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_RECOVERY.lable());
                        } else if ("4".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_OTHER.lable());
                        } else if ("5".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_FAILED_LINK_RECOVERY.lable());
                        }
                        // 转换时间戳
                        if (!ObjectUtils.isEmpty(page.getLastActiveTs())) {
                            String formattedDateTime = convertTimestamp(page.getLastActiveTs());
                            page.setLastActiveTs(formattedDateTime);
                        }
                    } else if (page1 instanceof TaskEventExport) {
                        TaskEventExport page = (TaskEventExport) page1;
                        String status = page.getStatus();
                        if ("1".equals(status)) {
                            page.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                        } else if ("0".equals(status)) {
                            page.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                        } else {
                            page.setStatus("");
                        }
                        page.setDurationTime(DateUtil.secondToTime(page.getDurationOfTime()));
                        Integer eventType = page.getEventType();
                        if (eventType == 1) {
                            page.setEventTypeName(ExportEnum.EXCEL_INTERRUPT.lable());
                        } else if (eventType == 2) {
                            page.setEventTypeName(ExportEnum.EXCEL_DEGRADATION.lable());
                        } else if (eventType == 3) {
                            page.setEventTypeName(ExportEnum.EXCEL_LOSS.lable());
                        } else {
                            page.setEventTypeName("");
                        }
                        String recoveryType = page.getRecoveryType();
                        if ("0".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_UPGRADE.lable());
                        } else if ("1".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_DOWN.lable());
                        } else if ("2".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_SWITCHING.lable());
                        } else if ("3".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_RECOVERY.lable());
                        } else if ("4".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_OTHER.lable());
                        } else if ("5".equals(recoveryType)) {
                            page.setRecoveryType(ExportEnum.EXCEL_FAILED_LINK_RECOVERY.lable());
                        }
                        // 转换时间戳
                        if (!ObjectUtils.isEmpty(page.getLastActiveTs())) {
                            String formattedDateTime = convertTimestamp(page.getLastActiveTs());
                            page.setLastActiveTs(formattedDateTime);
                        }
                    }
                }
            }
            return obj;
        }

        @Override
        public void writeToFile(List<? extends ExportEntity> entity, HttpServletResponse response) throws IOException {
            // 使用EasyExcel生成Excel文件并将其写入到输出流
            if (entity.get(0) instanceof TaskEventExport) {
                EasyExcel.write(response.getOutputStream(), TaskEventExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage))
                        .sheet("Sheet 1").doWrite(entity);
            } else if (entity.get(0) instanceof TaskFaultExport) {
                EasyExcel.write(response.getOutputStream(), TaskFaultExport.class
                ).registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite(entity);
            }
        }
    }

    private String convertTimestamp(String lastActiveTs) {
        Long timestamp = Long.parseLong(lastActiveTs);
        Instant instant = Instant.ofEpochMilli(timestamp * 1000L);
        LocalDateTime localDateTime = LocalDateTime.ofInstant(instant, ZoneId.systemDefault());
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        return localDateTime.format(formatter);
    }

    @Override
    public List<VTaskRouteTopology> getRouteTopology(TaskAnalysisTopologyQuery taskAnalysisTopologyQuery) {
        // 查出所有的专线
        List<SpecialData> specialDataList = nodeQualityDao.getSpecialData();
        Map<String, SpecialData> specialMap = new HashMap<>(12);
        for (SpecialData specialData : specialDataList) {
            if (null != specialData) {
                specialMap.put(specialData.getSpecialZIp(), specialData);
            }
        }
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>(12);
        Link link = this.nodeQualityDao.getLinkById(taskAnalysisTopologyQuery.getLinkId());
        if (link != null) {
            if (link.getUntrustNodes() != null) {
                String[] nodes = link.getUntrustNodes().split(",");
                for (String nodeIp : nodes) {
                    untrustNodes.put(nodeIp, true);
                }
            }
        }

        //获取拓扑图
        List<VTaskRouteTopology> linkGraphList = new ArrayList<>();
        LogEventRoute logEventRoute = nodeQualityDao.getTopologyByTracertId(Integer.valueOf(taskAnalysisTopologyQuery.getLogTracertId()));
        JSONArray jsonArray = JSON.parseArray(logEventRoute.getTraceData());
        //添加源ip
        linkGraphList.add(new VTaskRouteTopology(taskAnalysisTopologyQuery.getSourceIp(), "0.00", "0.00", 0, 0, 0, false));// 添加源
        TraceRouteData traceRouteData = null;
        for (int i = 0; i < jsonArray.size(); i++) {
            //转化为封装的对象
            traceRouteData = JSONObject.toJavaObject((JSONObject) jsonArray.get(i), TraceRouteData.class);

//            VTaskRouteTopology linkGraph = getEventLinkGraphDelayOrLoss(taskAnalysisTopologyQuery,traceRouteData.getIp());
            VTaskRouteTopology linkGraph = null;
            if (linkGraph == null)
                linkGraph = new VTaskRouteTopology(null, String.format("%.2f", traceRouteData.getDelay()), String.format("%.2f", traceRouteData.getLose_rate() * 100), 0, 0, 0, untrustNodes.get(traceRouteData.getIp()) == null ? false : true);
            linkGraph.setIp1(traceRouteData.getIp());
            if (taskAnalysisTopologyQuery.getTaskType() != null && taskAnalysisTopologyQuery.getTaskType() == 3)
                linkGraph.setAvgLossValue(String.format("%.2f", traceRouteData.getLose_rate() * 100));
            if (specialMap.get(traceRouteData.getIp()) != null) {// 判断是否是专线ip
                linkGraph.setIsSpecial(1);
            }
            if (traceRouteData.getType() == 2) {
                linkGraph.setIsBuquan(1);
            } else if (traceRouteData.getType() == 4 || traceRouteData.getType() == 6) {
                linkGraph.setIsBroken(2);
            } else if (traceRouteData.getType() == 3) {
                linkGraph.setIsBroken(1);
                linkGraph.setIsBuquan(1);
            } else if (traceRouteData.getType() == 5) {
                linkGraph.setIsBroken(1);
            }
            linkGraphList.add(linkGraph);
        }

        if (traceRouteData != null && !taskAnalysisTopologyQuery.getDestIp().equals(traceRouteData.getIp())) {// 如果最后一个点不是目的地，添加目的地节点
            VTaskRouteTopology linkGraph = getEventLinkGraphDelayOrLoss(taskAnalysisTopologyQuery, taskAnalysisTopologyQuery.getDestIp());
            if (linkGraph == null) {
                linkGraph = new VTaskRouteTopology(null, "", "", 0, 0, 0, false);
            }
            linkGraph.setIp1(taskAnalysisTopologyQuery.getDestIp());
            linkGraphList.add(linkGraph);// 添加目的节点
        }

        return linkGraphList;

    }


    public VTaskRouteTopology getEventLinkGraphDelayOrLoss(TaskAnalysisTopologyQuery taskAnalysisTopologyQuery, String curIp) {
        Map<String, Object> param = new HashMap<>(12);
        String tableName = DynamicTableContext.genTraceDataTableName(curIp, taskAnalysisTopologyQuery.getLinkId(), 3, false);
        param.put("tableName", tableName);
        param.put("startTime", taskAnalysisTopologyQuery.getStartTime());
        param.put("endTime", taskAnalysisTopologyQuery.getEndTime());
        param.put("linkId", taskAnalysisTopologyQuery.getLinkId());
        param.put("curIp", StringUtils.ip2int(curIp));
        param.put("createTs", taskAnalysisTopologyQuery.getCreateTs());

        return nodeQualityClickDao.getEventLinkGraphDelayOrLoss(param);
    }


    @Override
    public Map<String, Map<String, String>> getDevMap() {
        List<SnmpRepeat> snmpRepeatList = nodeQualityDao.getSnmpReatInfo();
        Map<String, Map<String, String>> map = new HashMap<>(12);
        for (SnmpRepeat snmpRepeat : snmpRepeatList) {
            Map<String, String> devInfo = new HashMap<>(12);
            devInfo.put("ip", snmpRepeat.getSrcIp().trim());
            devInfo.put("dev_ip", snmpRepeat.getDevIp());
            devInfo.put("dev", snmpRepeat.getDevName());
            devInfo.put("name", snmpRepeat.getSrcName());
            devInfo.put("factory", snmpRepeat.getDevFactory());
            devInfo.put("port", snmpRepeat.getDevPort());
            this.setDevMap(map, devInfo);

            Map<String, String> peerInfo = new HashMap<>(12);
            peerInfo.put("ip", snmpRepeat.getDestIp().trim());
            peerInfo.put("dev_ip", snmpRepeat.getPeerIp());
            peerInfo.put("dev", snmpRepeat.getPeerName());
            peerInfo.put("name", snmpRepeat.getDestName());
            peerInfo.put("factory", snmpRepeat.getPeerFactory());
            peerInfo.put("port", snmpRepeat.getPeerPort());
            this.setDevMap(map, peerInfo);
        }


//        List<SpecialData> list = nodeQualityDao.getSpecialData();
//        for (SpecialData specialData : list){
//            Map<String,String> devInfo = new HashMap<>(12);
//            devInfo.put("ip",specialData.getSpecialZIp().trim());
////            devInfo.put("name",specialData.getSpecialZIpName());
////            devInfo.put("dev",specialData.getSpecialZEquipment());
////            devInfo.put("port",specialData.getSpecialZIpPort());
//            this.setDevMap(map,devInfo);
//        }

        List<Map<String, String>> dialconfigList = nodeQualityDao.getDialConfig();
        for (Map<String, String> sysDialConfig : dialconfigList) {
            this.setDevMap(map, sysDialConfig);
        }

        return map;
    }

    private void setDevMap(Map<String, Map<String, String>> devMap, Map<String, String> devInfo) {
        Map<String, String> dev = devMap.get(devInfo.get("ip"));

        if (dev == null) dev = new HashMap<>(FIGURE_12);

        if (StringUtils.isEmpty(dev.get(DEV_IP2)))
            dev.put("dev_ip", StringUtils.isEmpty(devInfo.get("dev_ip")) ? "" : devInfo.get("dev_ip"));
        if (StringUtils.isEmpty(dev.get(DEV)))
            dev.put("dev", StringUtils.isEmpty(devInfo.get("dev")) ? "" : devInfo.get("dev"));
        if (StringUtils.isEmpty(dev.get(NAME)))
            dev.put("name", StringUtils.isEmpty(devInfo.get("name")) ? "" : devInfo.get("name"));
        if (StringUtils.isEmpty(dev.get(FACTORY)))
            dev.put("factory", StringUtils.isEmpty(devInfo.get("factory")) ? "" : devInfo.get("factory"));
        if (StringUtils.isEmpty(dev.get(PORT)))
            dev.put("port", StringUtils.isEmpty(devInfo.get("port")) ? "" : devInfo.get("port"));

        devMap.put(devInfo.get("ip"), dev);

    }

    //获取节点名称集合
    @Override
    public Map<String, BizIpRPort> getNodesNameMap() {
        List<BizIpRPort> specialNodeNameList = nodeQualityDao.getNodesName();
        Map<String, BizIpRPort> nodesNameMapNew = new HashMap<>(12);
        specialNodeNameList.forEach(nodeNameMap -> {
            if (nodeNameMap != null) {
                nodesNameMapNew.put(nodeNameMap.getIp(), nodeNameMap);
            }
        });
        return nodesNameMapNew;
    }


}
