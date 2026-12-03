package com.wdkj.plugs.specquality.service.impl;

import cn.hutool.core.bean.BeanUtil;
import com.alibaba.excel.EasyExcel;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.excel.MyWriteHandler;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.bo.SpecqualityListQuery;
import com.wdkj.plugs.model.bo.SpecqualityQuery;
import com.wdkj.plugs.model.po.ExtractDialQualityData;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import com.wdkj.plugs.model.po.SpecialTaskGroupPo;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.excel.SpecqualityEventExport;
import com.wdkj.plugs.model.vo.excel.SpecqualityFaultExport;
import com.wdkj.plugs.specquality.dao.click.ISpecqualityClickDao;
import com.wdkj.plugs.specquality.dao.mysql.ISpecqualityDao;
import com.wdkj.plugs.specquality.handle.SpecqualityQualityServiceHandle;
import com.wdkj.plugs.specquality.service.ISpecqualityDataHandleService;
import com.wdkj.plugs.specquality.service.ISpecqualityService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.ExportEnum;
import com.wdkj.plugs.utils.enu.FaultCauseEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.excel.AbstractExcelExporter;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.excel.ExportEntity;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.percent.GoodRateUtil;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * 专线质差分析业务实现
 *
 * @author WuJuncheng
 * @date 2021/08/03
 */
@Service
public class SpecqualityServiceImpl implements ISpecqualityService {
    @Autowired
    private LocaleMessage localeMessage;
    private static final Logger logger = LoggerFactory.getLogger(SpecqualityServiceImpl.class);

    @Resource
    private ISpecqualityDao specqualityDao;
    @Resource
    private ISpecqualityClickDao specqualityClickDao;
    @Resource
    public IOrgQueryService orgQueryService;

    @Autowired
    private HttpServletRequest request;
    @Autowired
    private HttpServletResponse response;

    @Resource
    private InternationalizationControlService internationalizationControlService;

    @Resource
    private ISpecqualityDataHandleService specqualityDataHandleService;

    @Resource
    private SpecqualityQualityServiceHandle specqualityQualityServiceHandle;


    @Override
    public VSpecqualityNumStatistic getSpecNumStatistic(User user, SpecqualityQuery specqualityQuery) {
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                List<Integer> orgIds = user.getOrg().getChildrenIds();
                specqualityQuery.setOrgIdList(orgIds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                specqualityQuery.setUserId(user.getId());
            }
        }
        if (specqualityQuery.getOrgId() != null) {
            specqualityQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specqualityQuery.getOrgId(), user));
        }
        VSpecqualityNumStatistic specNumInfo = getSpecNumber(specqualityQuery);
        // 计算百分比
        Integer total = specNumInfo.getTotalSpecNum() == null ? 0 : specNumInfo.getTotalSpecNum();
        if (specNumInfo.getBrokenSpecNum() != null) {
            specNumInfo.setBrokenPercent(PercentUtils.getPercent(specNumInfo.getBrokenSpecNum(), total));
        }
        if (specNumInfo.getDegradationSpecNum() != null) {
            specNumInfo.setDegradationPercent(PercentUtils.getPercent(specNumInfo.getDegradationSpecNum(), total));
        }
        if (specNumInfo.getNormalSpecNum() != null) {
            specNumInfo.setNormalPercent(PercentUtils.getPercent(specNumInfo.getNormalSpecNum(), total));
        } else {
            specNumInfo.setNormalPercent("0");
        }
        return specNumInfo;
    }

    @Override
    public List<VSpecqualityAnalysisTop> getBrokenSpecTop(User user, SpecqualityQuery specqualityQuery) {
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                List<Integer> orgIds = user.getOrg().getChildrenIds();
                specqualityQuery.setOrgIdList(orgIds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                specqualityQuery.setUserId(user.getId());
            }
        }
        if (specqualityQuery.getOrgId() != null) {
            specqualityQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specqualityQuery.getOrgId(), user));
        }
        specqualityQuery.setKeyWord(null);
        //按条件查询专线
        List<VSpecqualityAnalysisTop> list = specqualityDao.getSpecialList(specqualityQuery);
        if (CollectionUtils.isEmpty(list)) {
            return Collections.EMPTY_LIST;
        }

        Map<Integer, VSpecqualityAnalysisTop> topHashMap = new LinkedHashMap<>();

        list.forEach(top -> {
            topHashMap.put(top.getSpecialId(), top);
        });

        List<Integer> specialIds = Lists.newLinkedList(topHashMap.keySet());

        specqualityQuery.setKeyWord(null);
        // 1-中断，2-劣化
        specqualityQuery.setEventType(1);
        List<VSpecqualityAnalysisTop> brokenSpecTop = null;
        // 事件
        if (specqualityQuery.getStatisticalAngle() == 1) {
            // 事件维度的 中断统计
            brokenSpecTop = specqualityClickDao.getSpecqualityDataTop(specialIds, specqualityQuery);
        } else {
            // 故障维度的 中断统计
            brokenSpecTop = specqualityClickDao.getSpecqualityDataTop(specialIds, specqualityQuery);
        }
        List<Integer> allIds = brokenSpecTop.stream().map(VSpecqualityAnalysisTop::getSpecialId).collect(Collectors.toList());
        //处理获取所有得事件和告警事件数据
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(specqualityQuery, allIds);


        for (VSpecqualityAnalysisTop brokenSpecToplInfo : brokenSpecTop) {
            VSpecqualityAnalysisTop analysisTop = topHashMap.get(brokenSpecToplInfo.getSpecialId());
            if (Objects.isNull(analysisTop)) {
                continue;
            }
            String linkIds = org.apache.commons.lang3.StringUtils.join(
                    StringUtils.analysisManyArr(brokenSpecToplInfo.getLinkIds()), ",");
            brokenSpecToplInfo.setLinkIds(linkIds);
            brokenSpecToplInfo.setSpecialName(analysisTop.getSpecialName());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setUpstreamBandwidth(analysisTop.getUpstreamBandwidth());
            brokenSpecToplInfo.setDownstreamBandwidth(analysisTop.getDownstreamBandwidth());
            brokenSpecToplInfo.setOrgName(analysisTop.getOrgName());
            brokenSpecToplInfo.setOrgId(analysisTop.getOrgId());
            brokenSpecToplInfo.setOperatorName(analysisTop.getOperatorName());

            brokenSpecToplInfo.setDevIp(analysisTop.getDevIp());
            brokenSpecToplInfo.setDevAIp(analysisTop.getDevAIp());
            brokenSpecToplInfo.setDevZIp(analysisTop.getDevZIp());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setDataSource(analysisTop.getDataSource());

            List<VNodeQualityEventInfo> vNodeQualityEventInfos = new LinkedList<>();
            if (null != allEngineEventMap && allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(brokenSpecToplInfo.getSpecialId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            //中断次数
            brokenSpecToplInfo.setTimes(CollectionUtils.isEmpty(brokenEvens) ? 0 : brokenEvens.size());
        }
        return brokenSpecTop;
    }

    @Override
    public List<VSpecqualityAnalysisTop> getDegradationSpecTop(User user, SpecqualityQuery specqualityQuery) throws ParseException {
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                List<Integer> orgIds = user.getOrg().getChildrenIds();
                specqualityQuery.setOrgIdList(orgIds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                specqualityQuery.setUserId(user.getId());
            }
        }
        if (specqualityQuery.getOrgId() != null) {
            specqualityQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specqualityQuery.getOrgId(), user));
        }
        specqualityQuery.setKeyWord(null);
        //按条件查询专线
        List<VSpecqualityAnalysisTop> list = specqualityDao.getSpecialList(specqualityQuery);
        if (CollectionUtils.isEmpty(list)) {
            return Collections.EMPTY_LIST;
        }

        Map<Integer, VSpecqualityAnalysisTop> topHashMap = new LinkedHashMap<>();

        list.forEach(top -> {
            topHashMap.put(top.getSpecialId(), top);
        });
        List<Integer> specialIds = Lists.newLinkedList(topHashMap.keySet());

        specqualityQuery.setKeyWord(null);
        // 1-中断，2-劣化
        specqualityQuery.setEventType(2);
        List<VSpecqualityAnalysisTop> dataList;
        if (specqualityQuery.getStatisticalAngle() == 1) {
            // 事件维度的 劣化统计
            dataList = specqualityClickDao.getSpecqualityDataTop(specialIds, specqualityQuery);
        } else {
            // 故障维度的 劣化统计
            dataList = specqualityClickDao.getSpecqualityDataTop(specialIds, specqualityQuery);
        }

        List<Integer> allIds = dataList.stream().map(VSpecqualityAnalysisTop::getSpecialId).collect(Collectors.toList());
        //处理获取所有得事件和告警事件数据
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(specqualityQuery, allIds);

        for (VSpecqualityAnalysisTop brokenSpecToplInfo : dataList) {
            VSpecqualityAnalysisTop analysisTop = topHashMap.get(brokenSpecToplInfo.getSpecialId());
            if (analysisTop == null) {
                continue;
            }
            String linkIds = org.apache.commons.lang3.StringUtils.join(
                    StringUtils.analysisManyArr(brokenSpecToplInfo.getLinkIds()), ",");
            brokenSpecToplInfo.setLinkIds(linkIds);

            brokenSpecToplInfo.setSpecialName(analysisTop.getSpecialName());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setUpstreamBandwidth(analysisTop.getUpstreamBandwidth());
            brokenSpecToplInfo.setDownstreamBandwidth(analysisTop.getDownstreamBandwidth());
            brokenSpecToplInfo.setOrgName(analysisTop.getOrgName());
            brokenSpecToplInfo.setOperatorName(analysisTop.getOperatorName());
            brokenSpecToplInfo.setOrgId(analysisTop.getOrgId());

            brokenSpecToplInfo.setDevIp(analysisTop.getDevIp());
            brokenSpecToplInfo.setDevAIp(analysisTop.getDevAIp());
            brokenSpecToplInfo.setDevZIp(analysisTop.getDevZIp());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setDataSource(analysisTop.getDataSource());


            List<VNodeQualityEventInfo> vNodeQualityEventInfos = new LinkedList<>();
            if (null != allEngineEventMap && allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(brokenSpecToplInfo.getSpecialId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            //劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType() || 3 == node.getEventType()).collect(Collectors.toList());
            if (0 == brokenSpecToplInfo.getDuration()) {
                brokenSpecToplInfo.setTimes(0);//劣化次数
            } else {
                //劣化次数
                brokenSpecToplInfo.setTimes(CollectionUtils.isEmpty(degradationEvens) ? 0 : degradationEvens.size());
            }

        }
        return dataList;
    }

    @Override
    public VSpecqualityQualityMap getSpecAnalysisList(User user, SpecqualityListQuery specqualityListQuery) throws ParseException {
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                List<Integer> orgIds = user.getOrg().getChildrenIds();
                specqualityListQuery.setOrgIdList(orgIds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                specqualityListQuery.setUserId(user.getId());
            }
        }

        String sortField = "", sortType = "";
        if (!StringUtils.isEmpty(specqualityListQuery.getBrokenCountOrder())) {
            sortField = "brokenCount";
            sortType = specqualityListQuery.getBrokenCountOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getBrokenAvgDurationOrder())) {
            sortField = "brokenAvgDuration";
            sortType = specqualityListQuery.getBrokenAvgDurationOrder();
            specqualityListQuery.setOrderStr(null);
        }


        if (!StringUtils.isEmpty(specqualityListQuery.getDegradationCountOrder())) {
            sortField = "degradationCount";
            sortType = specqualityListQuery.getDegradationCountOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getDegradationAvgDurationOrder())) {
            sortField = "degradationAvgDuration";
            sortType = specqualityListQuery.getDegradationAvgDurationOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getUseableRateOrder())) {
            sortField = "useableRate";
            sortType = specqualityListQuery.getUseableRateOrder();
            specqualityListQuery.setOrderStr(null);
        }
        if (!StringUtils.isEmpty(specqualityListQuery.getGoodRateOrder())) {
            sortField = "goodRate";
            sortType = specqualityListQuery.getGoodRateOrder();
            specqualityListQuery.setOrderStr(null);
        }
        if (!StringUtils.isEmpty(specqualityListQuery.getNrUseRateOrder())) {
            sortField = "nrUseRate";
            sortType = specqualityListQuery.getNrUseRateOrder();
            specqualityListQuery.setOrderStr(null);
        }
        if (!StringUtils.isEmpty(specqualityListQuery.getNrGoodRateOrder())) {

            sortField = "nrGoodRate";
            sortType = specqualityListQuery.getNrGoodRateOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getBrokenDurationOrder())) {

            sortField = "brokenDuration";
            sortType = specqualityListQuery.getBrokenDurationOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getDegradationDurationOrder())) {

            sortField = "degradationDuration";
            sortType = specqualityListQuery.getDegradationDurationOrder();
            specqualityListQuery.setOrderStr(null);
        }


        if (!StringUtils.isEmpty(specqualityListQuery.getPacketLossDegradationCountOrder())) {

            sortField = "packetLossDegradationCount";
            sortType = specqualityListQuery.getPacketLossDegradationCountOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getPacketLossDegradationDurationOrder())) {

            sortField = "packetLossDegradationDuration";
            sortType = specqualityListQuery.getPacketLossDegradationDurationOrder();
            specqualityListQuery.setOrderStr(null);
        }

        if (!StringUtils.isEmpty(specqualityListQuery.getAvgPacketLossDegradationTimeOrder())) {

            sortField = "avgPacketLossDegradationTime";
            sortType = specqualityListQuery.getAvgPacketLossDegradationTimeOrder();
            specqualityListQuery.setOrderStr(null);
        }


        if (specqualityListQuery.getOrgId() != null) {
            specqualityListQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specqualityListQuery.getOrgId(), user));
        }

        if (StringUtils.isNotEmpty(specqualityListQuery.getGroupIds())) {
            List<Integer> specialIds = specqualityDao.selectSpecialIdByGroupIds(ListUtils.StringToList(specqualityListQuery.getGroupIds()));
            if (CollectionUtils.isEmpty(specialIds)) {
                specqualityListQuery.setSpecialIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            } else {
                specqualityListQuery.setSpecialIds(specialIds);
            }
        }


        VSpecqualityQualityMap resultMap = new VSpecqualityQualityMap();
        resultMap.setPages(Collections.EMPTY_LIST);
        resultMap.setBrokenTOPN(Collections.EMPTY_LIST);
        resultMap.setDegradationTOPN(Collections.EMPTY_LIST);
        resultMap.setGraph(new VSpecqualityNumStatistic());
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        //异步查询组织信息
        CompletableFuture<List<VSpecqualityAnalysisTop>> specialDataFuture = CompletableFuture.supplyAsync(() -> {
            long a = System.currentTimeMillis();
            List<Integer> specialIds = specqualityListQuery.getSpecialIds();
            SpecqualityListQuery queryTemp = new SpecqualityListQuery();
            BeanUtils.copyProperties(specqualityListQuery, queryTemp);
            if (!CollectionUtils.isEmpty(specialIds) && specialIds.size() > FIGURE_10000) {
                queryTemp.setSpecialIds(null);
            }
            Long startTimeQuery = null;
            Long endTimeQuery = null;
            try {
                startTimeQuery = sdf.parse(queryTemp.getStartTime()).getTime() / 1000;
                endTimeQuery = sdf.parse(queryTemp.getEndTime()).getTime() / 1000;
            } catch (ParseException e) {
                throw new RuntimeException(e);
            }
            //按条件查询专线
            List<VSpecqualityAnalysisTop> list = specqualityDao.getSpecialDataPageListTemp(queryTemp,startTimeQuery,endTimeQuery);
            logger.info("getSpecialDataPageList == 耗时：{}", System.currentTimeMillis() - a);
            if (!CollectionUtils.isEmpty(list) && !CollectionUtils.isEmpty(specialIds)) {
                list = list.stream().filter(vSpecqualityAnalysisTop -> {
                    return specialIds.contains(vSpecqualityAnalysisTop.getSpecialId());
                }).collect(Collectors.toList());
            }
            return list;
        });

        //异步查询组织信息
        CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
            List<Org> orgList = orgQueryService.queryAllOrg();
            if (!CollectionUtils.isEmpty(orgList)) {
                return orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
            }
            return Collections.EMPTY_MAP;
        });


        // 等待查询完成
        CompletableFuture.allOf(specialDataFuture, orgMapFuture).join();
        List<VSpecqualityAnalysisTop> list;
        Map<Integer, String> orgDataMap;
        try {
            list = specialDataFuture.get();
            orgDataMap = orgMapFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        list.forEach(vSpecqualityAnalysisTop -> {
            vSpecqualityAnalysisTop.setOrgName(orgDataMap.get(vSpecqualityAnalysisTop.getOrgId()));
        });

        Map<Integer, List<VSpecqualityAnalysisTop>> topHashMap =
                list.stream().collect(Collectors.groupingBy(VSpecqualityAnalysisTop::getSpecialId));

        specqualityListQuery.setTaskIds(Lists.newLinkedList(topHashMap.keySet()));

        SpecqualityQualityQueryServiceAdapterImpl queryService =
                new SpecqualityQualityQueryServiceAdapterImpl(specqualityClickDao, specqualityDao);

        long a = System.currentTimeMillis();
        queryService.execQuery(specqualityListQuery);
        logger.info("execQuery == 耗时：{}", System.currentTimeMillis() - a);

        List<VSpecqualityAnalysisInfo> pages = queryService.getPages();
        List<SpecialRunTimeInfoPo> runTimes = queryService.getRunTimes();
        // 运行时间
        Map<Integer, SpecialRunTimeInfoPo> runTimeTaskMap = runTimes.stream().collect(Collectors.toMap(SpecialRunTimeInfoPo::getSpecialId, t -> t));
        List<Integer> allIds = pages.stream().map(VSpecqualityAnalysisInfo::getSpecialId).collect(Collectors.toList());


        //异步查询事件信息
        /*CompletableFuture<Map<Integer, List<VNodeQualityEventInfo>>> allEngineEventFuture = CompletableFuture.supplyAsync(() -> {
            if (CollectionUtils.isEmpty(allIds)) {
                return Collections.EMPTY_MAP;
            }
            //处理获取所有得事件和告警事件数据
            Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(specqualityListQuery, allIds);
            return allEngineEventMap;
        });*/

        /**
         * 查询抽取的事件/告警数据
         */
        CompletableFuture<List<ExtractDialQualityData>>  extractFuture = CompletableFuture.supplyAsync(() -> {
            List<ExtractDialQualityData> extractDialQualityDatas = new LinkedList<>();
            long start = System.currentTimeMillis();
            Long startTimeLong = DateUtil.dateToStampTwo(specqualityListQuery.getStartTime());
            Long endTimeLong = DateUtil.dateToStampTwo(specqualityListQuery.getEndTime());
            if (1 == specqualityListQuery.getStatisticalAngle()) {//事件
                extractDialQualityDatas = specqualityDao.findEventExtractDialQualityData(startTimeLong, endTimeLong);
            } else {//故障
                extractDialQualityDatas = specqualityDao.findAlarmExtractDialQualityData(startTimeLong, endTimeLong);
            }
            logger.info("查询事件表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return extractDialQualityDatas;
        });

        //异步查询流量信息
        CompletableFuture<Map<Integer, SpecialMatchFlow>> specialMatchFlowFuture = CompletableFuture.supplyAsync(() -> {
            if (CollectionUtils.isEmpty(allIds)) {
                return Collections.EMPTY_MAP;
            }

            // 查询流量信息
            List<SpecialMatchFlow> specialMatchFlowAll = specqualityDao.getFlowDev(allIds);
            if (CollectionUtils.isEmpty(specialMatchFlowAll)) {
                return Collections.EMPTY_MAP;
            }
            Map<Integer, SpecialMatchFlow> specialMatchFlowDataMap = new LinkedHashMap<>();
            for (SpecialMatchFlow specialMatchFlow : specialMatchFlowAll) {
                specialMatchFlowDataMap.put(specialMatchFlow.getSpecialId(), specialMatchFlow);
            }
            return specialMatchFlowDataMap;
        });

        //异步查询分组信息
        CompletableFuture<List<SpecialTaskGroupPo>> groupListFuture = CompletableFuture.supplyAsync(() -> {
            if (CollectionUtils.isEmpty(allIds)) {
                return Collections.EMPTY_LIST;
            }
            //查询分组
            List<SpecialTaskGroupPo> groupList = specqualityDao.selectGroupAll();
            if (CollectionUtils.isEmpty(groupList)) {
                return Collections.EMPTY_LIST;
            }
            return groupList;
        });


        // 等待查询完成
        /*CompletableFuture.allOf(allEngineEventFuture, specialMatchFlowFuture, groupListFuture).join();*/
        CompletableFuture.allOf(extractFuture, specialMatchFlowFuture, groupListFuture).join();
        /*Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap;*/
        List<ExtractDialQualityData> extractDialQualityDatas;
        Map<Integer, SpecialMatchFlow> specialMatchFlowDataMap;
        List<SpecialTaskGroupPo> groupList;
        try {
            /*allEngineEventMap = allEngineEventFuture.get();*/
            extractDialQualityDatas = extractFuture.get();
            specialMatchFlowDataMap = specialMatchFlowFuture.get();
            groupList = groupListFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        Map<Integer, ExtractDialQualityData> nodeMap = getExtractDialQualityDataMap(extractDialQualityDatas);

        for (VSpecqualityAnalysisInfo specialInfo : pages) {
            // 设置运行时长、优良率、可用率
            SpecialRunTimeInfoPo runTimeTask = runTimeTaskMap.get(specialInfo.getSpecialId());
            if (null != runTimeTask) {
                Long runTime = null != runTimeTask.getRunTime() ? runTimeTask.getRunTime() : 0L;
                // 中断
                Long brokenDuration = null != specialInfo.getBrokenDuration() ? specialInfo.getBrokenDuration() : 0L;
                // 时延劣化
                /*Long degradationDuration = null != specialInfo.getDegradationDuration() ? specialInfo.getDegradationDuration() : 0L;
                // 丢包劣化
                Long packetLossDegradation = null != specialInfo.getPacketLossDegradationDuration() ? specialInfo.getPacketLossDegradationDuration() : 0L;*/
                //总劣化时长
                Long totalDegradationDuration = null != specialInfo.getTotalDegradationDuration() ? specialInfo.getTotalDegradationDuration() : 0L;
                //
                Long cutTime = null != specialInfo.getCutTime() ? specialInfo.getCutTime() : 0L;
                Long busyTime = null != specialInfo.getBusyTime() ? specialInfo.getBusyTime() : 0L;
                Long pwerDownTime = null != specialInfo.getPowerDownTime() ? specialInfo.getPowerDownTime() : 0L;

                Double goodRate = GoodRateUtil.getGoodRate(runTime, brokenDuration, totalDegradationDuration);
                Double useableRate = GoodRateUtil.getUseRate(runTime, brokenDuration);

                Double nrGoodRate = GoodRateUtil.getNrGoodRate(runTime, brokenDuration,
                        totalDegradationDuration, cutTime, pwerDownTime, busyTime);
                Double nrUseRate = GoodRateUtil.getNrUseRate(runTime, brokenDuration, cutTime, pwerDownTime);

                specialInfo.setGoodRate(RateUtils.processRate(goodRate));
                specialInfo.setUseableRate(RateUtils.processRate(useableRate));
                specialInfo.setNrUseRate(RateUtils.processRate(nrUseRate));
                specialInfo.setNrGoodRate(RateUtils.processRate(nrGoodRate));

            }
            // 设置其他的数据
            VSpecqualityAnalysisTop analysisTop = topHashMap.containsKey(specialInfo.getSpecialId()) ? topHashMap.get(specialInfo.getSpecialId()).get(0) : null;
            if (analysisTop == null) {
                continue;
            }
            List<String> newLinkIds = com.wdkj.plugs.utils.string.StringUtils.analysisManyArr(specialInfo.getLinkIds());
            if (!CollectionUtils.isEmpty(newLinkIds)) {
                specialInfo.setLinkIds(org.apache.commons.lang3.StringUtils.join(newLinkIds, ","));
            }

            specialInfo.setSpecialName(analysisTop.getSpecialName());
            specialInfo.setSpecialAIp(analysisTop.getShowSpecialAIp());
            specialInfo.setSpecialZIp(analysisTop.getShowSpecialZIp());
            specialInfo.setUpstreamBandwidth(analysisTop.getUpstreamBandwidth());
            specialInfo.setDownstreamBandwidth(analysisTop.getDownstreamBandwidth());
            specialInfo.setOrgName(analysisTop.getOrgName());
            specialInfo.setOrgId(analysisTop.getOrgId());
            specialInfo.setOperatorName(analysisTop.getOperatorName());
            specialInfo.setDataSource(analysisTop.getDataSource());
            specialInfo.setDevIp(analysisTop.getDevIp());
            specialInfo.setDevAIp(analysisTop.getShowDevAIp());
            specialInfo.setDevZIp(analysisTop.getShowDevZIp());

            List<SpecialTaskGroupPo> groupInfosMap = groupList.stream().filter(it -> it.getTaskId().equals(specialInfo.getSpecialId())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(groupInfosMap)) {
                List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                specialInfo.setGroupIds(groupIds);
                specialInfo.setGroupNames(groupName);
            }


            /*List<VNodeQualityEventInfo> vNodeQualityEventInfos = new LinkedList<>();
            if (!CollectionUtils.isEmpty(allEngineEventMap)) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(specialInfo.getSpecialId());
                if (!CollectionUtils.isEmpty(taskNodeQualityEventInfos)) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                } else {
                    // 防止专线统计错误，主要是有些时候 查询 clickhouse 有时长，但是 openguass没有次数的统计
                    setSpecqualityValue(specialInfo);
                }
            } else {
                // 防止专线统计错误，主要是有些时候 查询 clickhouse 有时长，但是 openguass没有次数的统计
                setSpecqualityValue(specialInfo);
            }
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            // 时延劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
            // 丢包劣化事件
            List<VNodeQualityEventInfo> packetLossDegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());
            */
            ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(specialInfo.getSpecialId(),null);
            specialInfo.setBrokenCount(0l);
            // 时延劣化次数
            if (Objects.isNull(specialInfo.getDegradationDuration()) || 0 == specialInfo.getDegradationDuration()) {
                //劣化次数
                specialInfo.setDegradationCount(0L);
            }
            // 丢包劣化次数
            if (Objects.isNull(specialInfo.getPacketLossDegradationDuration()) || 0 == specialInfo.getPacketLossDegradationDuration()) {
                //劣化次数
                specialInfo.setPacketLossDegradationCount(0);
            }
            if(null != extractDialQualityData){
                //中断次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getBreakIds())) {
                    Long brokenCount = extractDialQualityData.getBreakIds().stream().distinct().count();
                    specialInfo.setBrokenCount(brokenCount);
                }
                // 时延劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getDegIds())) {
                    Long degCount = extractDialQualityData.getDegIds().stream().distinct().count();
                    specialInfo.setDegradationCount(degCount);
                }
                //丢包劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getLoseIds())) {
                    Long loseCount = extractDialQualityData.getLoseIds().stream().distinct().count();
                    specialInfo.setPacketLossDegradationCount(loseCount.intValue());
                }
            }
            /*//中断次数
            specialInfo.setBrokenCount(CollectionUtils.isEmpty(brokenEvens) ? 0L : brokenEvens.size());

            if (Objects.isNull(specialInfo.getDegradationDuration()) || 0 == specialInfo.getDegradationDuration()) {
                //劣化次数
                specialInfo.setDegradationCount(0L);
            } else {
                //劣化次数
                specialInfo.setDegradationCount(CollectionUtils.isEmpty(degradationEvens) ? 0L : degradationEvens.size());
            }
            // 丢包劣化次数
            if (Objects.isNull(specialInfo.getPacketLossDegradationDuration()) || 0 == specialInfo.getPacketLossDegradationDuration()) {
                //劣化次数
                specialInfo.setPacketLossDegradationCount(0);
            } else {
                //劣化次数
                specialInfo.setPacketLossDegradationCount(CollectionUtils.isEmpty(packetLossDegradationEvens) ? 0 : packetLossDegradationEvens.size());
            }*/

            if (null != specialInfo.getBrokenDuration()) {
                if(null == specialInfo.getBrokenCount()){
                    specialInfo.setBrokenCount(0l);
                }
                specialInfo.setBrokenAvgDuration(specialInfo.getBrokenCount() > 0 ? (specialInfo.getBrokenDuration() / specialInfo.getBrokenCount()) : 0);
                if (specialInfo.getBrokenDuration() > 0) {
                    specialInfo.setBrokenNumTaskId(specialInfo.getSpecialId());
                }
            }
            if (null != specialInfo.getDegradationDuration()) {
                if (null == specialInfo.getDegradationCount()) {
                    specialInfo.setDegradationCount(0l);
                }
                specialInfo.setDegradationAvgDuration(specialInfo.getDegradationCount() > 0 ? (specialInfo.getDegradationDuration() / specialInfo.getDegradationCount()) : 0);
                if (specialInfo.getDegradationDuration() > 0) {
                    specialInfo.setDegradationNumTaskId(specialInfo.getSpecialId());
                }
            }

            if (null != specialInfo.getPacketLossDegradationDuration()) {
                if(null == specialInfo.getPacketLossDegradationCount()){
                    specialInfo.setPacketLossDegradationCount(0);
                }
                specialInfo.setAvgPacketLossDegradationTime(specialInfo.getPacketLossDegradationCount() > 0 ? (specialInfo.getPacketLossDegradationDuration() / specialInfo.getPacketLossDegradationCount()) : 0);
                if (specialInfo.getPacketLossDegradationDuration() > 0) {
                    specialInfo.setPacketLossDegradationNumTaskId(specialInfo.getSpecialId());
                }
            }

            // 故障类型查询:1：中断 2：时延劣化 3：丢包劣化 ，4 时延丢包劣化
            Integer faultType = specqualityListQuery.getFaultType();
            if (Objects.nonNull(faultType)) {
                Long faultTypeResult = null;
                if (TypeEnum.TYPE1.code() == faultType) {
                    faultTypeResult = specialInfo.getBrokenDuration();
                } else if (TypeEnum.TYPE2.code() == faultType) {
                    faultTypeResult = specialInfo.getDegradationDuration();
                } else if (TypeEnum.TYPE3.code() == faultType) {
                    faultTypeResult = specialInfo.getPacketLossDegradationDuration();
                }
                // 等于空，就直接不返回到前端
                if (Objects.isNull(faultTypeResult) || faultTypeResult == 0) {
                    continue;
                }
            }

            // 判断查询条件
            // 是否符合条件(是否包含关键字)
            if (queryService.matchKeyWord(specqualityListQuery.getKeyWord(), specialInfo)) {
                specialInfo.setKeywordQuery(true);
            }
            ;

            SpecialMatchFlow specialMatchFlow = specialMatchFlowDataMap.get(specialInfo.getSpecialId());
            if (Objects.nonNull(specialMatchFlow)) {
                specialInfo.setDevIp(String.valueOf(specialMatchFlow.getDevIp()));
                specialInfo.setInterfaceIp(String.valueOf(specialMatchFlow.getInterfaceIp()));
            }

            if (Objects.nonNull(specialInfo.getGoodRate()) && specialInfo.getGoodRate() < 0) {
                specialInfo.setGoodRate(0.00);
            }
            if (Objects.nonNull(specialInfo.getUseableRate()) && specialInfo.getUseableRate() < 0) {
                specialInfo.setUseableRate(0.00);
            }
        }

        // 当中断时长和劣化时长同时为0或者为空时过滤掉
        List<VSpecqualityAnalysisInfo> pageData = pages.stream().filter(info -> {
            return Objects.nonNull(info.getBrokenNumTaskId()) ||
                    Objects.nonNull(info.getDegradationNumTaskId()) ||
                    Objects.nonNull(info.getPacketLossDegradationNumTaskId());
        }).filter(info -> info.isKeywordQuery()).collect(Collectors.toList());


        // 排序
        List<VSpecqualityAnalysisInfo> lists = sortVnodeQualityInfo(sortField, sortType, pageData);

        if (!specqualityListQuery.isExportState()) {
            List<Integer> ids = Lists.newArrayList(topHashMap.keySet());
            handleTopAndStatistic(specqualityListQuery, resultMap, ids, pages);
        }
        List<VSpecqualityAnalysisInfo> resultList = CollectionUtils.isEmpty(lists) ? Collections.EMPTY_LIST : lists.stream().skip((specqualityListQuery.getPageNo() - 1) * specqualityListQuery.getPageSize()).limit(specqualityListQuery.getPageSize()).collect(Collectors.toList());

        Paginator paginator = new Paginator(specqualityListQuery.getPageNo(), specqualityListQuery.getPageSize(), lists.size());

        MyPage myPage = new MyPage();
        myPage.setCurrent(paginator.getPage());
        myPage.setPages(paginator.getTotalPages());
        myPage.setRecords(resultList);
        myPage.setSize(specqualityListQuery.getPageSize());
        myPage.setTotal(paginator.getTotalCount());

        resultMap.setPages(myPage);

        return resultMap;
    }

    /**
     * 处理抽取的事件/告警数据，进行去重合并
     * @param extractDialQualityDatas
     * @return
     */
    private static Map<Integer, ExtractDialQualityData> getExtractDialQualityDataMap(List<ExtractDialQualityData> extractDialQualityDatas) {
        Map<Integer,ExtractDialQualityData> nodeMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(extractDialQualityDatas)){
            extractDialQualityDatas.forEach(data->{
                ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(data.getTaskId(), null);
                if(null != extractDialQualityData){
                    //中断ids
                    String newBreakIdsStr = data.getBreakIdsStr();
                    List<Integer> breakIds = extractDialQualityData.getBreakIds();
                    if(StringUtils.isNotBlank(newBreakIdsStr)){
                        if(!CollectionUtils.isEmpty(breakIds)){
                            List<Integer> newBreakIds = Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                            breakIds.addAll(newBreakIds);
                        }else{
                            breakIds = Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                        }
                        extractDialQualityData.setBreakIds(breakIds);
                    }
                    //时延劣化ids
                    String newDegIdsStr = data.getDegIdsStr();
                    List<Integer> degIds = extractDialQualityData.getDegIds();
                    if(StringUtils.isNotBlank(newDegIdsStr)){
                        if(!CollectionUtils.isEmpty(degIds)){
                            List<Integer> newDegIds = Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                            degIds.addAll(newDegIds);
                        }else{
                            degIds = Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                        }
                        extractDialQualityData.setDegIds(degIds);
                    }
                    //丢包劣化ids
                    String newLoseIdsStr = data.getLoseIdsStr();
                    List<Integer> loseIds = extractDialQualityData.getLoseIds();
                    if(StringUtils.isNotBlank(newLoseIdsStr)){
                        if(!CollectionUtils.isEmpty(loseIds)){
                            List<Integer> newLoseIds = Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                            loseIds.addAll(newLoseIds);
                        }else{
                            loseIds = Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
                        }
                        extractDialQualityData.setLoseIds(loseIds);
                    }

                    nodeMap.put(data.getTaskId(),extractDialQualityData);
                }else{
                    ExtractDialQualityData newExtractDialQualityData = new ExtractDialQualityData();
                    newExtractDialQualityData.setTaskId(data.getTaskId());
                    //中断ids
                    String newBreakIdsStr = data.getBreakIdsStr();
                    if(StringUtils.isNotBlank(newBreakIdsStr)){
                        newExtractDialQualityData.setBreakIds(Arrays.stream(newBreakIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    //时延劣化ids
                    String newDegIdsStr = data.getDegIdsStr();
                    if(StringUtils.isNotBlank(newDegIdsStr)){
                        newExtractDialQualityData.setDegIds(Arrays.stream(newDegIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    //丢包劣化ids
                    String newLoseIdsStr = data.getLoseIdsStr();
                    if(StringUtils.isNotBlank(newLoseIdsStr)){
                        newExtractDialQualityData.setLoseIds(Arrays.stream(newLoseIdsStr.split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList()));
                    }
                    nodeMap.put(data.getTaskId(),newExtractDialQualityData);
                }
            });
        }
        return nodeMap;
    }

    private void setSpecqualityValue(VSpecqualityAnalysisInfo specialInfo) {
        specialInfo.setDegradationCount(0L);
        specialInfo.setPacketLossDegradationCount(0);
        specialInfo.setBrokenCount(0L);

        specialInfo.setBrokenDuration(0L);
        specialInfo.setPacketLossDegradationDuration(0L);
        specialInfo.setDegradationDuration(0L);
        specialInfo.setTotalDegradationDuration(0L);
    }

    private void handleTopAndStatistic(SpecqualityListQuery query,
                                       VSpecqualityQualityMap qualityMap,
                                       List<Integer> ids,
                                       List<VSpecqualityAnalysisInfo> resPagesList) {

        List<VSpecqualityAnalysisInfo> analysisInfos = Lists.newArrayList(resPagesList);

        Set<Integer> brokenNumTaskIds = new HashSet<>(resPagesList.size());
        Set<Integer> degradationNumTaskIds = new HashSet<>(resPagesList.size());
        // 劣化吧 时延劣化 和 丢包劣化 加起来。
        analysisInfos.forEach(vSnmpQualityInfo -> {

            Long degradationDuration = Objects.isNull(vSnmpQualityInfo.getDegradationDuration()) ? 0 : vSnmpQualityInfo.getDegradationDuration();
            Long degradationCount = Objects.isNull(vSnmpQualityInfo.getDegradationCount()) ? 0 : vSnmpQualityInfo.getDegradationCount();

            Long packetLossDegradationDuration = Objects.isNull(vSnmpQualityInfo.getPacketLossDegradationDuration()) ? 0 : vSnmpQualityInfo.getPacketLossDegradationDuration();
            Integer packetLossDegradationCount = Objects.isNull(vSnmpQualityInfo.getPacketLossDegradationCount()) ? 0 : vSnmpQualityInfo.getPacketLossDegradationCount();

            // 总次数
            vSnmpQualityInfo.setTotalDegradationCount(degradationCount + packetLossDegradationCount);
            /*vSnmpQualityInfo.setTotalDegradationDuration(degradationDuration + packetLossDegradationDuration.intValue());*/

            Integer brokenNumTaskId = vSnmpQualityInfo.getBrokenNumTaskId();
            if (Objects.nonNull(brokenNumTaskId)) {
                brokenNumTaskIds.add(brokenNumTaskId);
            }

            Integer degradationNumTaskId = vSnmpQualityInfo.getDegradationNumTaskId();
            if (Objects.nonNull(degradationNumTaskId)) {
                degradationNumTaskIds.add(degradationNumTaskId);
            }

            Integer packetLossDegradationNumTaskId = vSnmpQualityInfo.getPacketLossDegradationNumTaskId();
            if (Objects.nonNull(packetLossDegradationNumTaskId)) {
                degradationNumTaskIds.add(packetLossDegradationNumTaskId);
            }
        });

        // 中断的统计
        List<VSpecqualityAnalysisInfo> brokenVTaskAnalysisInfoList = analysisInfos.stream()
                .filter(top -> null != top.getBrokenDuration() && top.getBrokenDuration() > 0)
                .sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenDuration,
                        Comparator.nullsFirst(Long::compareTo)).reversed()
                        .thenComparing(VSpecqualityAnalysisInfo::getSpecialId)).limit(5).collect(Collectors.toList());

        List<VSpecqualityAnalysisTop> brokenVTaskAnalysisTopList = new ArrayList<>();
        List<VSpecqualityAnalysisTop> degradationVTaskAnalysisTopList = new ArrayList<>();
        for (VSpecqualityAnalysisInfo analysisTop : brokenVTaskAnalysisInfoList) {

            VSpecqualityAnalysisTop brokenSpecToplInfo = new VSpecqualityAnalysisTop();

            brokenSpecToplInfo.setSpecialId(analysisTop.getSpecialId());
            brokenSpecToplInfo.setLinkIds(analysisTop.getLinkIds());
            brokenSpecToplInfo.setSpecialName(analysisTop.getSpecialName());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setUpstreamBandwidth(analysisTop.getUpstreamBandwidth());
            brokenSpecToplInfo.setDownstreamBandwidth(analysisTop.getDownstreamBandwidth());
            brokenSpecToplInfo.setOrgName(analysisTop.getOrgName());
            brokenSpecToplInfo.setOrgId(analysisTop.getOrgId());
            brokenSpecToplInfo.setOperatorName(analysisTop.getOperatorName());

            brokenSpecToplInfo.setDevIp(analysisTop.getDevIp());
            brokenSpecToplInfo.setDevAIp(analysisTop.getDevAIp());
            brokenSpecToplInfo.setDevZIp(analysisTop.getDevZIp());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setDataSource(analysisTop.getDataSource());

            brokenSpecToplInfo.setTimes(analysisTop.getBrokenCount().intValue());
            brokenSpecToplInfo.setDuration(analysisTop.getBrokenDuration().intValue());

            brokenVTaskAnalysisTopList.add(brokenSpecToplInfo);
        }

        // 劣化
        List<VSpecqualityAnalysisInfo> degradationVTaskAnalysisInfoList = analysisInfos.stream()
                .filter(top -> null != top.getTotalDegradationDuration() && top.getTotalDegradationDuration() > 0)
                .sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getTotalDegradationDuration,
                        Comparator.nullsFirst(Long::compareTo)).reversed()
                        .thenComparing(VSpecqualityAnalysisInfo::getSpecialId)).limit(5).collect(Collectors.toList());


        for (VSpecqualityAnalysisInfo analysisTop : degradationVTaskAnalysisInfoList) {

            VSpecqualityAnalysisTop brokenSpecToplInfo = new VSpecqualityAnalysisTop();

            brokenSpecToplInfo.setLinkIds(analysisTop.getLinkIds());
            brokenSpecToplInfo.setSpecialId(analysisTop.getSpecialId());
            brokenSpecToplInfo.setSpecialName(analysisTop.getSpecialName());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setUpstreamBandwidth(analysisTop.getUpstreamBandwidth());
            brokenSpecToplInfo.setDownstreamBandwidth(analysisTop.getDownstreamBandwidth());
            brokenSpecToplInfo.setOrgName(analysisTop.getOrgName());
            brokenSpecToplInfo.setOrgId(analysisTop.getOrgId());
            brokenSpecToplInfo.setOperatorName(analysisTop.getOperatorName());

            brokenSpecToplInfo.setDevIp(analysisTop.getDevIp());
            brokenSpecToplInfo.setDevAIp(analysisTop.getDevAIp());
            brokenSpecToplInfo.setDevZIp(analysisTop.getDevZIp());
            brokenSpecToplInfo.setSpecialAIp(analysisTop.getSpecialAIp());
            brokenSpecToplInfo.setSpecialZIp(analysisTop.getSpecialZIp());
            brokenSpecToplInfo.setDataSource(analysisTop.getDataSource());

            // 总次数
            brokenSpecToplInfo.setTimes(analysisTop.getTotalDegradationCount().intValue());
            brokenSpecToplInfo.setDuration(analysisTop.getTotalDegradationDuration().intValue());

            degradationVTaskAnalysisTopList.add(brokenSpecToplInfo);
        }

        qualityMap.setBrokenTOPN(brokenVTaskAnalysisTopList);
        qualityMap.setDegradationTOPN(degradationVTaskAnalysisTopList);

        VSpecqualityNumStatistic statistic = new VSpecqualityNumStatistic();

        SpecqualityListQuery specqualityQuery = new SpecqualityListQuery();
        specqualityQuery.setOrgs(query.getOrgs());
        specqualityQuery.setOrgIdList(query.getOrgIdList());
        specqualityQuery.setOperator(query.getOperator());
        specqualityQuery.setUserId(query.getUserId());

        Integer totalNum = specqualityDao.getSpecNumber(specqualityQuery);

        statistic.setTotalSpecNum(totalNum);

        statistic.setBrokenSpecNum(brokenNumTaskIds.size());
        statistic.setDegradationSpecNum(degradationNumTaskIds.size());

        List<Integer> allErroeLinkIds = new ArrayList<>();
        if (null != brokenNumTaskIds && brokenNumTaskIds.size() > 0) {
            allErroeLinkIds.addAll(Lists.newArrayList(brokenNumTaskIds));
        }
        if (null != degradationNumTaskIds && degradationNumTaskIds.size() > 0) {
            allErroeLinkIds.addAll(Lists.newArrayList(degradationNumTaskIds));
        }
        Long errorNodeNum = allErroeLinkIds.stream().distinct().count();
        statistic.setNormalSpecNum((ids.size() - errorNodeNum.intValue()) < 0 ? 0 : (ids.size() - errorNodeNum.intValue()));
        //计算百分比
        statistic.setTotalSpecNum(ids.size());
        Integer total = statistic.getTotalSpecNum();
        total = total == null ? 0 : total;

        if (statistic.getBrokenSpecNum() != null) {
            statistic.setBrokenPercent(PercentUtils.getPercent(statistic.getBrokenSpecNum(), total));
        }

        if (statistic.getDegradationSpecNum() != null) {
            statistic.setDegradationPercent(PercentUtils.getPercent(statistic.getDegradationSpecNum(), total));
        }

        if (statistic.getNormalSpecNum() != null) {
            statistic.setNormalPercent(PercentUtils.getPercent(statistic.getNormalSpecNum(), total));
        } else {
            statistic.setNormalPercent("0");
        }

        qualityMap.setGraph(statistic);
    }

    @Override
    public void exportSpecAnalysisList(User user, HttpServletResponse response, SpecqualityEventListQuery specqualityListQuery) throws IOException {
        SpecAnalysisExport specAnalysisExport = new SpecAnalysisExport(specqualityListQuery, response, user);
        specAnalysisExport.export();
    }

    class SpecAnalysisExport extends AbstractExcelExporter<SpecqualityEventListQuery, List<VSpecqualityEventInfo>> {

        private User user;

        public SpecAnalysisExport(SpecqualityEventListQuery query, HttpServletResponse response, User user) {
            super(query, response);
            this.user = user;
        }

        @Override
        public SpecqualityEventListQuery prepareData(SpecqualityEventListQuery query) {
            query.setPageNo(1);
            query.setPageSize(10000);
            return query;
        }

        @Override
        public List<VSpecqualityEventInfo> queryData(SpecqualityEventListQuery query) {
            return getSpecialEventList(query);
        }

        private String getErrorIp(String errorIp, String preFurthestIp) {


            if (StringUtils.isEmpty(errorIp)) {
                return "";
            }
            return StringUtils.isNotEmpty(preFurthestIp) ?
                    preFurthestIp + "-" + errorIp : errorIp;
        }


        @Override
        public List<? extends ExportEntity> afterData(List<VSpecqualityEventInfo> entity) {
            SpecqualityEventListQuery query = getQuery();
            Integer type = query.getStatisticalAngle();
            boolean isEmpty = false;
            List<ExportEntity> obj = new ArrayList<>();
            if (type == 1) {
                if (!ObjectUtils.isEmpty(entity)) {
                    for (VSpecqualityEventInfo record : entity) {
                        // 事件
                        SpecqualityEventExport specqualityEventExport = new SpecqualityEventExport();
                        specqualityEventExport.setStartTs(record.getStartTs());
                        specqualityEventExport.setLastActiveTs(record.getLastActiveTs());
                        specqualityEventExport.setDurationOfTime(record.getDurationOfTime());
                        specqualityEventExport.setEventType(record.getEventType());
                        specqualityEventExport.setFaultyLink(getErrorIp(record.getErrorIp(), record.getPreFurthestIp()));
                        specqualityEventExport.setCause(record.getEventCauseType());
                        specqualityEventExport.setRecoveryType(record.getRecoveryType());
                        specqualityEventExport.setStatus(record.getStatus());
                        obj.add(specqualityEventExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new SpecqualityEventExport());
                    isEmpty = true;
                }
            } else if (type == 2) {
                if (!ObjectUtils.isEmpty(entity)) {
                    for (VSpecqualityEventInfo record : entity) {
                        // 故障
                        SpecqualityFaultExport specqualityFaultExport = new SpecqualityFaultExport();
                        specqualityFaultExport.setStartTs(record.getStartTs());
                        specqualityFaultExport.setLastActiveTs(record.getLastActiveTs());
                        specqualityFaultExport.setDurationOfTime(record.getDurationOfTime());
                        specqualityFaultExport.setEventType(record.getEventType());
                        specqualityFaultExport.setFaultyLink(getErrorIp(record.getErrorIp(), record.getPreFurthestIp()));
                        specqualityFaultExport.setCause(record.getEventCauseType());
                        specqualityFaultExport.setRecoveryType(record.getRecoveryType());
                        specqualityFaultExport.setStatus(record.getStatus());
                        obj.add(specqualityFaultExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new SpecqualityFaultExport());
                    isEmpty = true;
                }
            }
            if (!ObjectUtils.isEmpty(obj) && !isEmpty) {
                for (ExportEntity page1 : obj) {
                    if (page1 instanceof SpecqualityFaultExport) {
                        SpecqualityFaultExport page = (SpecqualityFaultExport) page1;

                        // 产生原因
                        // 0：未知 1：停电 2：割接  4：拥塞
                        String cause = page.getCause();
                        if ("0".equals(cause)) {
                            page.setCause(FaultCauseEnum.STATUS0.lable());
                        } else if ("1".equals(cause)) {
                            page.setCause((FaultCauseEnum.STATUS1.lable()));
                        } else if ("2".equals(cause)) {
                            page.setCause((FaultCauseEnum.STATUS2.lable()));
                        } else if ("4".equals(cause)) {
                            page.setCause((FaultCauseEnum.STATUS3.lable()));
                        } else {
                            page.setStatus("");
                        }
                        String status = page.getStatus();
                        if ("1".equals(status)) {
                            page.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                        } else if ("0".equals(status)) {
                            page.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                        } else {
                            page.setStatus("");
                        }
                        page.setDurationTime(timeFormat(page.getDurationOfTime()));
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
                    } else if (page1 instanceof SpecqualityEventExport) {
                        SpecqualityEventExport page = (SpecqualityEventExport) page1;
                        String cause = page.getCause();
                        if ("0".equals(cause)) {
                            page.setCause(FaultCauseEnum.STATUS0.lable());
                        } else if ("1".equals(cause)) {
                            page.setCause((FaultCauseEnum.STATUS1.lable()));
                        } else if ("2".equals(cause)) {
                            page.setCause((FaultCauseEnum.STATUS2.lable()));
                        } else if ("4".equals(cause)) {
                            page.setCause((FaultCauseEnum.STATUS3.lable()));
                        } else {
                            page.setStatus("");
                        }
                        String status = page.getStatus();
                        if ("1".equals(status)) {
                            page.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                        } else if ("0".equals(status)) {
                            page.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                        } else {
                            page.setStatus("");
                        }
                        page.setDurationTime(timeFormat(page.getDurationOfTime()));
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
            if (entity.get(0) instanceof SpecqualityEventExport) {
                EasyExcel.write(response.getOutputStream(), SpecqualityEventExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite(entity);
            } else if (entity.get(0) instanceof SpecqualityFaultExport) {
                EasyExcel.write(response.getOutputStream(), SpecqualityFaultExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite(entity);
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

    public String timeFormat(Object scound) {
        Integer seconds = (int) Math.round(Double.parseDouble(scound.toString()));

        if (seconds <= 0) return "";

        long d = seconds / (24 * 3600); // 计算天数
        seconds %= (24 * 3600); // 求余得到剩余秒数

        int h = (int) (seconds / 3600); // 剩余秒数转换为小时
        seconds %= 3600; // 求余得到剩余秒数

        int m = (int) (seconds / 60); // 剩余秒数转换为分钟
        int s = (int) seconds % 60; // 最后剩余的秒数

        if (d != 0) {
            return d + localeMessage.getMessage("common.day") +
                    h + localeMessage.getMessage("analysis.hour") +
                    m + localeMessage.getMessage("nodeQuality.minute") +
                    s + localeMessage.getMessage("common.seconds");
        }
        if (h != 0) {
            return h + localeMessage.getMessage("analysis.hour") +
                    m + localeMessage.getMessage("nodeQuality.minute") +
                    s + localeMessage.getMessage("common.seconds");
        } else if (m != 0) {
            return m + localeMessage.getMessage("nodeQuality.minute") + s + localeMessage.getMessage("common.seconds");
        } else {
            return s + localeMessage.getMessage("common.seconds");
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
    private List<VSpecqualityAnalysisInfo> sortVnodeQualityInfo(String fieldName, String orderBy, List<VSpecqualityAnalysisInfo> tasks) {

        List<VSpecqualityAnalysisInfo> resTasks = new LinkedList<>();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case "brokenCount":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenCount, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenCount, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationCount":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getDegradationCount, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getDegradationCount, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationAvgDuration":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getDegradationAvgDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getDegradationAvgDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenAvgDuration":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenAvgDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenAvgDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;


                case "packetLossDegradationDuration":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getPacketLossDegradationDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getPacketLossDegradationDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "packetLossDegradationCount":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getPacketLossDegradationCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getPacketLossDegradationCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "useableRate":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getUseableRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getUseableRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "goodRate":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getGoodRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getGoodRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "nrUseRate":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getNrUseRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getNrUseRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "nrGoodRate":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getNrGoodRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getNrGoodRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "brokenDuration":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getBrokenDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "degradationDuration":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getDegradationDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getDegradationDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case "avgPacketLossDegradationTime":
                    if (ASC.equalsIgnoreCase(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getAvgPacketLossDegradationTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VSpecqualityAnalysisInfo::getAvgPacketLossDegradationTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                default:
                    resTasks = tasks;
                    break;
            }
        } else {
            resTasks = tasks;
        }
        return resTasks;
    }


    /**
     * 处理获取劣化次数，当有中断在劣化时间范围内，次数多+1次，比如劣化时间是1-10分钟1次劣化，有中断是2-5分钟则劣化次数变成2次
     *
     * @param nodeQualityBrokenEventInfos
     * @param nodeQualityDegradationEventInfos
     * @return
     * @throws ParseException
     */
    public Integer handleDegradationCount(List<VNodeQualityEventInfo> nodeQualityBrokenEventInfos, List<VNodeQualityEventInfo> nodeQualityDegradationEventInfos) throws ParseException {
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        int degradationCount = 0;
        if (CollectionUtils.isEmpty(nodeQualityDegradationEventInfos)) {
            return degradationCount;
        }
        List<VNodeQualityEventInfo> degradationEventInfos = handleBrokenStartAndEndTime(nodeQualityDegradationEventInfos);
        if (!CollectionUtils.isEmpty(degradationEventInfos)) {
            for (VNodeQualityEventInfo nodeQualityDegradationEventInfo : degradationEventInfos) {
                Date degradationStartTime = simpleDateFormat.parse(nodeQualityDegradationEventInfo.getStartTs());
                Date degradationEndTime = simpleDateFormat.parse(nodeQualityDegradationEventInfo.getLastActiveTs());
                degradationCount = degradationCount + 1;
                if (null != nodeQualityBrokenEventInfos && nodeQualityBrokenEventInfos.size() > 0) {
                    for (VNodeQualityEventInfo nodeQualityBrokenEventInfo : nodeQualityBrokenEventInfos) {
                        /*if(nodeQualityDegradationEventInfo.getLinkId().equals(nodeQualityBrokenEventInfo.getLinkId())){*/
                        Date brokenStartTime = simpleDateFormat.parse(nodeQualityBrokenEventInfo.getStartTs());
                        Date brokenEndTime = simpleDateFormat.parse(nodeQualityBrokenEventInfo.getLastActiveTs());
                        if (degradationStartTime.getTime() < brokenStartTime.getTime() &&
                                degradationEndTime.getTime() > brokenEndTime.getTime()) {
                            degradationCount = degradationCount + 1;
                        }
                        /*}*/
                    }
                }
            }
        }
        return degradationCount;
    }

    /**
     * 中断事件时间求合并时间段，比如中断1是4到10分钟，中断2是3到9分钟，中断时间合并为3到10分钟
     *
     * @param nodeQualityEventInfos
     * @return
     * @throws ParseException
     */
    public List<VNodeQualityEventInfo> handleBrokenStartAndEndTime(List<VNodeQualityEventInfo> nodeQualityEventInfos) {
        if (CollectionUtils.isEmpty(nodeQualityEventInfos)) {
            return null;
        }
        nodeQualityEventInfos = nodeQualityEventInfos.stream().sorted(Comparator.comparing(VNodeQualityEventInfo::getStartTsStamp)).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> groupMap = nodeQualityEventInfos.stream().collect(Collectors.groupingBy(p -> {
            return Objects.isNull(p.getLinkId()) ? 0 : p.getLinkId();
        }));
        List<VNodeQualityEventInfo> resNodeQualityEventInfos = new LinkedList<>();
        groupMap.forEach((linkId, list) -> {
            Map dateMap = new ConcurrentSkipListMap<>();
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat(DateUtil.YYYYMMDDHHMMSS);
            for (VNodeQualityEventInfo vNodeQualityEventInfo : list) {
                Date startTime = null;
                Date endTime = null;
                try {
                    startTime = simpleDateFormat.parse(vNodeQualityEventInfo.getStartTs());
                    endTime = simpleDateFormat.parse(vNodeQualityEventInfo.getLastActiveTs());
                } catch (ParseException e) {
                    logger.info("解析时间报错了 error-> ", e);
                }
                if (startTime.after(endTime)) {
                    continue;
                }
                if (null == dateMap || dateMap.size() == 0) {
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

    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(SpecqualityQuery specqualityQuery, List<Integer> taskIds) {
        SpecqualityListQuery specqualityListQuery = new SpecqualityListQuery();
        BeanUtil.copyProperties(specqualityQuery, specqualityListQuery);
        return handleAllEngineEventMap(specqualityListQuery, taskIds);
    }

    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(SpecqualityListQuery specqualityListQuery, List<Integer> taskIds) {
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = Maps.newLinkedHashMap();
        if (!CollectionUtils.isEmpty(taskIds)) {
            List<VNodeQualityEventInfo> allEngineEvent = Lists.newLinkedList();
            Long startTimeLong = DateUtil.dateToStampTwo(specqualityListQuery.getStartTime());
            Long endTimeLong = DateUtil.dateToStampTwo(specqualityListQuery.getEndTime());
            if (1 == specqualityListQuery.getStatisticalAngle()) {
                // 事件
                allEngineEvent = queryEvent(startTimeLong, endTimeLong, taskIds);
            } else {
                //先查询事件数据
                Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap = queryAlarm(startTimeLong, endTimeLong, taskIds);
                Function<Integer, VNodeQualityEventInfo> eventFunction = new Function<Integer, VNodeQualityEventInfo>() {
                    @Override
                    public VNodeQualityEventInfo apply(Integer eventId) {
                        return engineEventDataAllMap.get(eventId);
                    }
                };
                allEngineEvent = queryAlarmDeriveData(Lists.newArrayList(engineEventDataAllMap.keySet()), eventFunction);
            }
            if (!CollectionUtils.isEmpty(allEngineEvent)) {
                try {
                    for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                        int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                        vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                        vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                        allEngineEventMap.putIfAbsent(vNodeQualityEventInfo.getBizDataId(), Lists.newLinkedList());
                        allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId()).add(vNodeQualityEventInfo);
                    }
                } catch (Exception e) {
                    logger.error("专线计算失败 error = >", e);
                }
            }
        }
        return allEngineEventMap;
    }


    private List<VNodeQualityEventInfo> queryEvent(Long startTimeLong, Long endTimeLong, List<Integer> taskIds) {

        Map<Integer, Integer> taskDataMap = new HashMap<>(taskIds.size());
        for (Integer taskId : taskIds) {
            taskDataMap.put(taskId, taskId);
        }
        //异步查询关联任务
        CompletableFuture<List<VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            List<VNodeQualityEventInfo> allEngineEventOne = specqualityDao.findNewAllEngineEventByIds(null, startTimeLong, endTimeLong);
            if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                allEngineEventOne = allEngineEventOne.stream().filter(vNodeQualityEventInfo -> {
                    return taskDataMap.containsKey(vNodeQualityEventInfo.getBizDataId());
                }).collect(Collectors.toList());
            }
            logger.info("findNewAllEngineEventByIds--查询事件维度信息花费时间：{}", System.currentTimeMillis() - startTime);
            return allEngineEventOne;
        });
        CompletableFuture<List<VNodeQualityEventInfo>> historyEngineEventFuture = CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            List<VNodeQualityEventInfo> allEngineEventTwo = specqualityDao.findHistoryAllEngineEventByIds(null, startTimeLong, endTimeLong);
            if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                allEngineEventTwo = allEngineEventTwo.stream().filter(vNodeQualityEventInfo -> {
                    return taskDataMap.containsKey(vNodeQualityEventInfo.getBizDataId());
                }).collect(Collectors.toList());
            }
            logger.info("findHistoryAllEngineEventByIds--查询事件维度信息花费时间：{}", System.currentTimeMillis() - startTime);
            return allEngineEventTwo;
        });
        // 等待查询完成
        CompletableFuture.allOf(engineEventFuture, historyEngineEventFuture).join();

        List<VNodeQualityEventInfo> allEngineEventOne;
        List<VNodeQualityEventInfo> allEngineEventTwo;
        try {
            allEngineEventOne = engineEventFuture.get();
            allEngineEventTwo = historyEngineEventFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        List<VNodeQualityEventInfo> allEngineEvent = new ArrayList<>(taskIds.size());

        if (!CollectionUtils.isEmpty(allEngineEventOne)) {
            allEngineEvent.addAll(allEngineEventOne);
        }
        if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
            allEngineEvent.addAll(allEngineEventTwo);
        }

        return allEngineEvent;
    }


    private Map<Integer, VNodeQualityEventInfo> queryAlarm(Long startTimeLong, Long endTimeLong, List<Integer> taskIds) {

        Map<Integer, Integer> taskDataMap = new HashMap<>(taskIds.size());
        for (Integer taskId : taskIds) {
            taskDataMap.put(taskId, taskId);
        }

        //异步查询关联中继任务
        CompletableFuture<Map<Integer, VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            //第一步根据时间查询产生的事件表engine_event
            List<VNodeQualityEventInfo> allEngineEventData = specqualityDao.findEngineEventData(null, startTimeLong, endTimeLong);
            logger.info("findEngineEventData--查询故障维度信息花费时间：{}", System.currentTimeMillis() - startTime);
            if (!CollectionUtils.isEmpty(allEngineEventData)) {
                Map<Integer, VNodeQualityEventInfo> dataMap = new LinkedHashMap<>();
                allEngineEventData.stream().filter(vNodeQualityEventInfo -> {
                    return taskDataMap.containsKey(vNodeQualityEventInfo.getBizDataId());
                }).forEach(vNodeQualityEventInfo -> {
                    dataMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
                });
                return dataMap;
            }

            return Collections.EMPTY_MAP;
        });
        //异步查询关联任务
        CompletableFuture<Map<Integer, VNodeQualityEventInfo>> historyEngineEventFuture = CompletableFuture.supplyAsync(() -> {
            long startTime = System.currentTimeMillis();
            List<VNodeQualityEventInfo> allEngineEventDataHistory = specqualityDao.findHistoryEngineEventData(null, startTimeLong, endTimeLong);
            logger.info("findHistoryEngineEventData--查询故障维度信息花费时间：{}", System.currentTimeMillis() - startTime);
            if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
                Map<Integer, VNodeQualityEventInfo> dataMap = new LinkedHashMap<>();
                allEngineEventDataHistory.stream().filter(vNodeQualityEventInfo -> {
                    return taskDataMap.containsKey(vNodeQualityEventInfo.getBizDataId());
                }).forEach(vNodeQualityEventInfo -> {
                    dataMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
                });
                return dataMap;
            }

            return Collections.EMPTY_MAP;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineEventFuture, historyEngineEventFuture).join();

        Map<Integer, VNodeQualityEventInfo> allEngineEventData;
        Map<Integer, VNodeQualityEventInfo> allEngineEventDataHistory;
        try {
            allEngineEventData = engineEventFuture.get();
            allEngineEventDataHistory = historyEngineEventFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap = new LinkedHashMap<>();

        if (!CollectionUtils.isEmpty(allEngineEventData)) {
            engineEventDataAllMap.putAll(allEngineEventData);
        }
        if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
            engineEventDataAllMap.putAll(allEngineEventDataHistory);
        }
        return engineEventDataAllMap;
    }

    private List<VNodeQualityEventInfo> queryAlarmDeriveData(List<Integer> eventIds, Function<Integer, VNodeQualityEventInfo> engineEventFunction) {

        List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
        Set<Integer> eventIdAll = Sets.newHashSet(eventIds);
        //异步查询关联专线任务
        CompletableFuture<List<VNodeQualityEventInfo>> alarmFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineAlarmDeriveDataAll =  new LinkedList<>();
            long startTime = System.currentTimeMillis();
            //第二步根据事件类型查询告警故障表engine_alarm_derive
            List<VNodeQualityEventInfo> allEngineAlarmDeriveData = specqualityDao.findEngineAlarmDeriveDataByEventIds(null);
            if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
                allEngineAlarmDeriveData = allEngineAlarmDeriveData.stream().filter(vNodeQualityEventInfo -> {
                    return eventIdAll.contains(vNodeQualityEventInfo.getEventId());
                }).collect(Collectors.toList());
                allEngineAlarmDeriveDataAll.addAll(allEngineAlarmDeriveData);
            }
            logger.info("findEngineAlarmDeriveDataByEventIds--查询故障维度信息花费时间：{}", System.currentTimeMillis() - startTime);
            return allEngineAlarmDeriveDataAll;
        });
        //异步查询关联专线任务
        CompletableFuture<List<VNodeQualityEventInfo>> historyAlarmFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineAlarmDeriveDataHistoryAll =  new LinkedList<>();
            long startTime = System.currentTimeMillis();
            List<VNodeQualityEventInfo> allEngineAlarmDeriveDataHistory = specqualityDao.findHistoryEngineAlarmDeriveDataByEventIds(null);
            if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
                allEngineAlarmDeriveDataHistory = allEngineAlarmDeriveDataHistory.stream().filter(vNodeQualityEventInfo -> {
                    return eventIdAll.contains(vNodeQualityEventInfo.getEventId());
                }).collect(Collectors.toList());
                allEngineAlarmDeriveDataHistoryAll.addAll(allEngineAlarmDeriveDataHistory);
            }
            logger.info("findHistoryEngineAlarmDeriveDataByEventIds--查询故障维度信息花费时间：{}", System.currentTimeMillis() - startTime);
            return allEngineAlarmDeriveDataHistoryAll;
        });

        // 等待查询完成
        CompletableFuture.allOf(alarmFuture, historyAlarmFuture).join();

        List<VNodeQualityEventInfo> allEngineAlarmDeriveData;
        List<VNodeQualityEventInfo> allEngineAlarmDeriveDataHistory;
        try {
            allEngineAlarmDeriveData = alarmFuture.get();
            allEngineAlarmDeriveDataHistory = historyAlarmFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
            allEngineAlarmDeriveData.forEach(vNodeQualityEventInfo -> {
                VNodeQualityEventInfo newVNodeQualityEventInfo = engineEventFunction.apply(vNodeQualityEventInfo.getEventId());
                if (null != newVNodeQualityEventInfo) {
                    newVNodeQualityEventInfo.setId(vNodeQualityEventInfo.getId());
                    newVNodeQualityEventInfo.setBizDataId(vNodeQualityEventInfo.getBizDataId());
                    allEngineEvent.add(newVNodeQualityEventInfo);
                }
            });
        }
        if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
            allEngineAlarmDeriveDataHistory.forEach(vNodeQualityEventInfo -> {
                VNodeQualityEventInfo newVNodeQualityEventInfo = engineEventFunction.apply(vNodeQualityEventInfo.getEventId());
                if (null != newVNodeQualityEventInfo) {
                    newVNodeQualityEventInfo.setId(vNodeQualityEventInfo.getId());
                    newVNodeQualityEventInfo.setBizDataId(vNodeQualityEventInfo.getBizDataId());
                    allEngineEvent.add(newVNodeQualityEventInfo);
                }
            });
        }

        return allEngineEvent;
    }

    @Override
    public void exportSpecAnalysis(SpecqualityListQuery specqualityListQuery) {
        OutputStream os = null;
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return;
            }
            String fileName = localeMessage.getMessage("specquality.DLQDALD");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.getBytes(), "ISO-8859-1");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            // title
            List<String> titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("analysis.PrivateLineName"));
            titleList.add(localeMessage.getMessage("specquality.AsideIP"));
            titleList.add(localeMessage.getMessage("specquality.ZsideIP"));
            titleList.add(localeMessage.getMessage("analysis.Operator"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
            titleList.add(localeMessage.getMessage("common.Group"));

            titleList.add(localeMessage.getMessage("analysis.availability"));
            titleList.add(localeMessage.getMessage("analysis.ExcellentRate"));
            titleList.add(localeMessage.getMessage("specquality.A"));
            titleList.add(localeMessage.getMessage("specquality.EAGR"));

            titleList.add(localeMessage.getMessage("speclineHealthy.NOI"));
            titleList.add(localeMessage.getMessage("nodeQuality.AID"));
            titleList.add(localeMessage.getMessage("analysis.CID"));
//            titleList.add(localeMessage.getMessage("analysis.Deterioration"));
            // 时延劣化
            titleList.add(localeMessage.getMessage("speclineHealthy.Deterioration"));
            titleList.add(localeMessage.getMessage("speclineHealthy.ADOD"));
//            titleList.add(localeMessage.getMessage("nodeQuality.ADOD"));
            titleList.add(localeMessage.getMessage("speclineHealthy.ATOD"));
            // 丢包劣化
            titleList.add(localeMessage.getMessage("speclineHealthy.PLDeterioration"));
            titleList.add(localeMessage.getMessage("speclineHealthy.PLADOD"));
            titleList.add(localeMessage.getMessage("speclineHealthy.PLATOD"));

//            List<VSpecqualityAnalysisInfo> specAnalysisList = getSpecAnalysisList(user, specqualityListQuery);
            List<VSpecqualityAnalysisInfo> specAnalysisList = null;
            VSpecqualityQualityMap qualityMap = getSpecAnalysisList(user, specqualityListQuery);
            if (Objects.isNull(qualityMap)) {
                specAnalysisList = Collections.EMPTY_LIST;
            } else {
                MyPage<VSpecqualityQualityMap> pages = (MyPage<VSpecqualityQualityMap>) qualityMap.getPages();
                if (Objects.isNull(pages)) {
                    specAnalysisList = Collections.EMPTY_LIST;
                } else {
                    specAnalysisList = (List<VSpecqualityAnalysisInfo>) pages.getRecords();
                }
            }
            List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
            Map<String, String> stringMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(internationOperatorList)) {
                for (DataTable dataTable : internationOperatorList) {
                    stringMap.put(dataTable.getValue(), dataTable.getLable());
                }
            }

            List<List<Object>> excelList = new ArrayList<>(specAnalysisList.size());
            if (!CollectionUtils.isEmpty(specAnalysisList)) {

                List<Integer> idList = specqualityListQuery.getIdList();

                if (!CollectionUtils.isEmpty(idList)) {
                    specAnalysisList = specAnalysisList.stream().filter(info -> {
                        return idList.contains(info.getSpecialId());
                    }).collect(Collectors.toList());
                }

                for (VSpecqualityAnalysisInfo specAnalysisInfo : specAnalysisList) {
                    List<Object> list = new ArrayList<>();
                    list.add(specAnalysisInfo.getSpecialName());
                    list.add(specAnalysisInfo.getSpecialAIp());
                    list.add(specAnalysisInfo.getSpecialZIp());
                    list.add(stringMap.getOrDefault(specAnalysisInfo.getOperatorName(), ""));
                    list.add(specAnalysisInfo.getOrgName());
                    list.add(specAnalysisInfo.getGroupNames());

                    list.add(specAnalysisInfo.getUseableRate() == null ? "" : NumberUtils.keepPrecisionString(specAnalysisInfo.getUseableRate(), 2) + "%");
                    list.add(specAnalysisInfo.getGoodRate() == null ? "" : NumberUtils.keepPrecisionString(specAnalysisInfo.getGoodRate(), 2) + "%");
                    list.add(specAnalysisInfo.getNrUseRate() == null ? "" : NumberUtils.keepPrecisionString(specAnalysisInfo.getNrUseRate(), 2) + "%");
                    list.add(specAnalysisInfo.getNrGoodRate() == null ? "" : NumberUtils.keepPrecisionString(specAnalysisInfo.getNrGoodRate(), 2) + "%");

                    list.add(specAnalysisInfo.getBrokenCount());
                    list.add(specAnalysisInfo.getBrokenAvgDuration() == null ? "" : DateUtil.secondToTime(specAnalysisInfo.getBrokenAvgDuration()));
                    list.add(specAnalysisInfo.getBrokenDuration() == null ? "" : DateUtil.secondToTime(specAnalysisInfo.getBrokenDuration()));

                    list.add(specAnalysisInfo.getDegradationCount());
                    list.add(specAnalysisInfo.getDegradationAvgDuration() == null ? "" : DateUtil.secondToTime(specAnalysisInfo.getDegradationAvgDuration()));
                    list.add(specAnalysisInfo.getDegradationDuration() == null ? "" : DateUtil.secondToTime(specAnalysisInfo.getDegradationDuration()));


                    list.add(specAnalysisInfo.getPacketLossDegradationCount());
                    list.add(specAnalysisInfo.getAvgPacketLossDegradationTime() == null ? "" : DateUtil.secondToTime(specAnalysisInfo.getAvgPacketLossDegradationTime()));
                    list.add(specAnalysisInfo.getPacketLossDegradationDuration() == null ? "" : DateUtil.secondToTime(specAnalysisInfo.getPacketLossDegradationDuration()));

                    excelList.add(list);
                }
            }

            os = response.getOutputStream();

            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("specquality.DLQDALD"));
            ExcelUtils.writeDataToWorkbook(titleList, excelList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            logger.error("专线质差分析-导出专线分析列表数据出错-> {}", e.getMessage(), e);
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ee) {
                    logger.error("专线质差分析-导出专线分析列表数据关闭流出错-> {}", ee.getMessage(), ee);
                }
            }
        }
    }

    @Override
    public PageList<VSpecqualityEventInfo> getSpecEventList(User user, SpecqualityEventListQuery specEventListQuery) {
        StringBuffer orderStr = new StringBuffer();
        // 排序处理
        if (!StringUtils.isEmpty(specEventListQuery.getLastEventTimeOrder())) {
            if (ASC.equalsIgnoreCase(specEventListQuery.getLastEventTimeOrder()) || DESC.equalsIgnoreCase(specEventListQuery.getLastEventTimeOrder())) {
                orderStr.append(",");
                orderStr.append("\"alarmStartTimeSort\" ");
                orderStr.append(specEventListQuery.getLastEventTimeOrder());
            }
        }

        if (!StringUtils.isEmpty(specEventListQuery.getEventDurationOrder())) {
            if (ASC.equalsIgnoreCase(specEventListQuery.getEventDurationOrder()) || DESC.equalsIgnoreCase(specEventListQuery.getEventDurationOrder())) {
                orderStr.append(",");
                orderStr.append("\"durationOfTime\" ");
                orderStr.append(specEventListQuery.getEventDurationOrder());
            }
        }
        if (orderStr.length() > 0) {
            specEventListQuery.setOrderStr(orderStr.substring(1, orderStr.length()));
        }
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange()) {
            specEventListQuery.setCreatorId(user.getId());
        }
        PageList<VSpecqualityEventInfo> result = getSpecialEventList(specEventListQuery);
        return result;
    }


    /***
     *
     * @param query
     */
    private PageList<VSpecqualityEventInfo> getSpecialEventList(SpecqualityEventListQuery query) {

        PageList<VSpecqualityEventInfo> page = null;
        if (query.getStatisticalAngle() == FIGURE_2) {
            // 故障
            page = specqualityQualityServiceHandle.getSpecialAlarmEventList(query);
        } else if (query.getStatisticalAngle() == 1) {
            // 事件
            page = specqualityQualityServiceHandle.getSpecialEventList(query);
        }
        // 这里的时长 durationOfTime 值，不能查询openGauss的时长，现在查询clickhouse。
        if (!CollectionUtils.isEmpty(page)) {
            specqualityDataHandleService.durationOfTimeHandle(query, page);
        }
        return page;
    }


    /**
     * 获取专线数据
     *
     * @param specqualityQuery 专线质差分析请求对象
     * @return 专线统计视图对象
     */
    @Deprecated
    private VSpecqualityNumStatistic getSpecNumber(SpecqualityQuery specqualityQuery) {
        VSpecqualityNumStatistic statisticInfo = new VSpecqualityNumStatistic();
        Integer totalNum = specqualityDao.getSpecNumber(specqualityQuery);
        if (Objects.isNull(totalNum) || totalNum == 0) {
            statisticInfo.setTotalSpecNum(0);
            statisticInfo.setBrokenSpecNum(0);
            statisticInfo.setDegradationSpecNum(0);
            return statisticInfo;
        }
        statisticInfo.setTotalSpecNum(totalNum);
        //按条件查询专线id
        List<Integer> specialIds = specqualityDao.getSpecialId(specqualityQuery);
        Integer brokenNum = 0, degradationNum = 0, errorTaskNum = 0;

        // statisticalAngle 统计角度：1-事件，2-故障
        // eventType 统计指标：1-中断，2-劣化
        if (!CollectionUtils.isEmpty(specialIds)) {

            List<Integer> allErrorTaskIds = new LinkedList<>();
            specqualityQuery.setEventType(1);
            //中断任务数
            List<Integer> brokenNumTaskIds = specqualityClickDao.getBrokenOrDegradTaskNum(specqualityQuery, specialIds);
            if (null != brokenNumTaskIds && brokenNumTaskIds.size() > 0) {
                brokenNum = brokenNumTaskIds.size();
                allErrorTaskIds.addAll(brokenNumTaskIds);
            }
            specqualityQuery.setEventType(2);
            //劣化任务数量
            List<Integer> degradationNumTaskIds = specqualityClickDao.getBrokenOrDegradTaskNum(specqualityQuery, specialIds);
            if (null != degradationNumTaskIds && degradationNumTaskIds.size() > 0) {
                degradationNum = degradationNumTaskIds.size();
                allErrorTaskIds.addAll(degradationNumTaskIds);
            }
            //总的质差任务数量
            if (null != allErrorTaskIds && allErrorTaskIds.size() > 0) {
                Long errorTaskNumLong = allErrorTaskIds.stream().distinct().count();
                errorTaskNum = errorTaskNumLong.intValue();
            }
        }
        statisticInfo.setBrokenSpecNum(brokenNum == null ? 0 : brokenNum);
        statisticInfo.setDegradationSpecNum(degradationNum == null ? 0 : degradationNum);
        int num = specialIds == null ? 0 : specialIds.size();
        statisticInfo.setNormalSpecNum((num - errorTaskNum) < 0 ? 0 : (num - errorTaskNum));
        return statisticInfo;
    }
}
