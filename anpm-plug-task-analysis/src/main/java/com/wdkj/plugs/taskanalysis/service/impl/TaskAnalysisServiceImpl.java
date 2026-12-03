package com.wdkj.plugs.taskanalysis.service.impl;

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
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.bo.device.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.model.vo.excel.TaskEventExport;
import com.wdkj.plugs.model.vo.excel.TaskEventListExport;
import com.wdkj.plugs.model.vo.excel.TaskFaultListExport;
import com.wdkj.plugs.taskanalysis.dao.click.ITaskAnalysisClickDao;
import com.wdkj.plugs.taskanalysis.dao.mysql.ITaskAnalysisDao;
import com.wdkj.plugs.taskanalysis.dao.mysql.TaskRunTimeDataDao;
import com.wdkj.plugs.taskanalysis.service.ITaskAnalysisHandleService;
import com.wdkj.plugs.taskanalysis.service.ITaskAnalysisService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.AbstractExcelExporter;
import com.wdkj.plugs.utils.excel.ExportEntity;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import java.io.IOException;
import java.math.BigDecimal;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@Service
public class TaskAnalysisServiceImpl implements ITaskAnalysisService {

    private static Logger logger = LoggerFactory.getLogger(TaskAnalysisServiceImpl.class);
    @Resource
    private ITaskAnalysisDao taskAnalysisDao;

    @Resource
    private ITaskAnalysisClickDao taskAnalysisClickMapper;

    @Resource
    private TaskRunTimeDataDao runTimeDataDao;

    @Resource
    private TaskAnalysisRestTemplateAware taskAnalysisRestTemplateAware;

    @Autowired
    private IOrgQueryService orgQueryService;

    @Autowired(required = false)
    private ILanguageConfigService languageConfigService;

    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    private ITaskAnalysisHandleService taskAnalysisHandleService;

    @Autowired
    private InternationalizationControlService internationalizationControlService;

    @Autowired
    private TaskAnalysisSpecialDataRestTemplateAware taskAnalysisSpecialDataRestTemplateAware;

    @Override
    public VTaskNumStatistic getTaskNumber(List<Integer> orgIds, TaskAnalysisQuery taskAnalysisQuery) {
        //时间类型1：中断，2:劣化
        final Integer brokenType = 1;
        final Integer degradationType = 2;
        VTaskNumStatistic vTaskNumStatistic = new VTaskNumStatistic();
        //所有任务数
        //只受自身权限控制，不受其他条件约束
        List<Integer> tasksAll = taskAnalysisDao.getTaskNumberAll(orgIds, taskAnalysisQuery);
        vTaskNumStatistic.setTotalTaskNum(tasksAll == null ? 0 : tasksAll.size());
        //当前任务数
        List<Integer> tasks = taskAnalysisDao.getTaskNumber(orgIds, taskAnalysisQuery);
        if (tasks == null || tasks.size() == 0) {
            vTaskNumStatistic.setNormalTaskNum(0);
            vTaskNumStatistic.setBrokenTaskNum(0);
            vTaskNumStatistic.setDegradationTaskNum(0);
            return vTaskNumStatistic;
        }
        //中断任务数
        /*List<Integer> brokenNumTaskIds = taskAnalysisClickMapper.getBrokenOrDegradTaskNum(taskAnalysisQuery, tasks, brokenType);*/
        List<VTaskAnalysisInfo> brokenDegradationTaskIds = taskAnalysisClickMapper.getBrokenOrDegradTask(taskAnalysisQuery, tasks, brokenType);
        Integer brokenNum = 0;
        if (null != brokenDegradationTaskIds && brokenDegradationTaskIds.size() > 0) {
            List<Integer> brokenNumTaskIds = brokenDegradationTaskIds.stream().filter(bd -> bd.getBrokenDuration() > 0).map(db -> db.getTaskId()).distinct().collect(Collectors.toList());
            brokenNum = brokenNumTaskIds.size();
        }
        vTaskNumStatistic.setBrokenTaskNum(brokenNum);
        //劣化任务数量
        /*List<Integer> degradationNumTaskIds = taskAnalysisClickMapper.getBrokenOrDegradTaskNum(taskAnalysisQuery, tasks, degradationType);*/
        Integer degradationNum = 0;
        if (null != brokenDegradationTaskIds && brokenDegradationTaskIds.size() > 0) {
            List<Integer> degradationNumTaskIds = brokenDegradationTaskIds.stream().filter(bd -> bd.getDegradationDuration() > 0).map(db -> db.getTaskId()).distinct().collect(Collectors.toList());
            degradationNum = degradationNumTaskIds.size();
        }
        vTaskNumStatistic.setDegradationTaskNum(degradationNum);
        //总的质差任务数量
        Integer errorTaskNum = 0;
        if (null != brokenDegradationTaskIds && brokenDegradationTaskIds.size() > 0) {
            Long errorTaskNumLong = brokenDegradationTaskIds.stream().map(db -> db.getTaskId()).distinct().count();
            errorTaskNum = Integer.parseInt(String.valueOf(errorTaskNumLong));
        }
        vTaskNumStatistic.setNormalTaskNum((tasks.size() - errorTaskNum) < 0 ? 0 : (tasks.size() - errorTaskNum));
        return vTaskNumStatistic;
    }


    /**
     * 　* @description: 中断或劣化top5
     * 　* @param
     * 　* @return
     * 　* @author
     * 　* @date 2021/10/09 10:30
     */
    @Override
    public List<VTaskAnalysisTop> getBrokenAndDegradTaskTop(TaskAnalysisTopQuery taskAnalysisTopQuery, Integer eventType) throws ParseException {
        List<VTaskAnalysisTop> dataList = new LinkedList<>();
        //根据条件获取拨测任务
        taskAnalysisTopQuery.setKeyWord(null);
        List<Map<String, String>> tasks = taskAnalysisDao.getTaskIdAndLink(taskAnalysisTopQuery);
        if (tasks.size() == 0) {
            return dataList;
        }
        List<String> ids = tasks.stream().map(dataMap -> dataMap.getOrDefault("id", "")).collect(Collectors.toList());
//        获取事件及故障中断数据
        if (taskAnalysisTopQuery.getType() == TypeEnum.TYPE1.code()) {//事件
            dataList = taskAnalysisClickMapper.getBrokenAndDegradTaskTop(ids, taskAnalysisTopQuery, eventType, null);
        } else if (taskAnalysisTopQuery.getType() == TypeEnum.TYPE2.code()) {//故障
            dataList = taskAnalysisClickMapper.getBrokenAndDegradTaskTop(ids, taskAnalysisTopQuery, eventType, 1);
        }
        //处理获取所有得事件和告警事件数据
        List<Integer> allIds = dataList.stream().distinct().map(da -> da.getTaskId()).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(taskAnalysisTopQuery.getType(), allIds, taskAnalysisTopQuery.getStartTime(), taskAnalysisTopQuery.getEndTime());
//    	根据id拼接数据
        for (VTaskAnalysisTop vTaskAnalysisTop : dataList) {
            String analysisTopTaskId = String.valueOf(vTaskAnalysisTop.getTaskId());
            for (Map<String, String> task : tasks) {
                if (task.getOrDefault("id", "").equals(analysisTopTaskId)) {
                    vTaskAnalysisTop.setLinkIds(task.get("linkids"));
                    vTaskAnalysisTop.setTaskName(task.get("tasknum"));
                    vTaskAnalysisTop.setSourceIp(task.get("sourceip"));
                    vTaskAnalysisTop.setDestIp(task.get("destip"));
                    vTaskAnalysisTop.setDestName(task.get("destipname"));
                    vTaskAnalysisTop.setOrgName(task.get("orgname"));
                }
            }
            List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
            if (null != allEngineEventMap && allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(vTaskAnalysisTop.getTaskId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            /*List<VNodeQualityEventInfo> vNodeQualityBrokenMixedEventInfos= handleBrokenStartAndEndTime(brokenEvens);*/
            if (eventType == 1) {//中断事件
                vTaskAnalysisTop.setTimes(null == brokenEvens ? 0 : brokenEvens.size());//中断次数
            } else {
                //劣化事件
                List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType() || 3 == node.getEventType()).collect(Collectors.toList());
                /*int degradationCount = handleDegradationCount(vNodeQualityBrokenMixedEventInfos,degradationEvens);*/
                if (0 == vTaskAnalysisTop.getDuration()) {
                    vTaskAnalysisTop.setTimes(0);//劣化次数
                } else {
                    vTaskAnalysisTop.setTimes(null == degradationEvens ? 0 : degradationEvens.size());//劣化次数
                }
            }

        }
        return dataList;
    }


    /**
     * 　* @description: 故障统计指标
     * 　* @param
     * 　* @return
     * 　* @author zmh
     * 　* @date 2021/10/09 14:01
     */
//    @Override
    public Map<String, Object> getTaskAnalysisListTwo(TaskAnalysisListQuery taskAnalysisListQuery) throws ParseException {
        long countStartTime = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        if (taskAnalysisListQuery.getPageNo() == null) {
            taskAnalysisListQuery.setPageNo(1);
        }
        if (taskAnalysisListQuery.getPageSize() == null) {
            taskAnalysisListQuery.setPageSize(5);
        }
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", taskAnalysisListQuery.getPageSize());
        listPages.put("pages", taskAnalysisListQuery.getPageNo());
        listPages.put("current", taskAnalysisListQuery.getPageNo());
        listPages.put("records", new ArrayList<>());
        listPages.put("brokenTop", new ArrayList<>());
        listPages.put("degradationTop", new ArrayList<>());
        listPages.put("statistic", new VTaskNumStatistic());
        //根据条件获取拨测任务
        long start1 = System.currentTimeMillis();
        List<Map<String, String>> tasks = taskAnalysisDao.getTaskIdAndLink2(taskAnalysisListQuery);
        logger.info("查询任务花费时间：{}", System.currentTimeMillis() - start1);
        if (CollectionUtils.isEmpty(tasks)) {
            return listPages;
        }
        Map<String, Map<String, String>> taskMap = getTaskMap(tasks);
        List<String> ids = Lists.newArrayList(taskMap.keySet());
        List<VTaskAnalysisInfo> pages = new PageList<>();
        List<VTaskAnalysisInfo> pagesTemp = new PageList<>();
        List<VTaskAnalysisInfo> runTimePages = Lists.newLinkedList();
        String fieldName = "";
        if (StringUtils.isNotEmpty(taskAnalysisListQuery.getSortName())) {
            if (BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_COUNT.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_COUNT.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_DEGRADATION_TIME.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_BROKEN_TIME.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_USEABLE_RATE.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_GOOD_RATE.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_DURATION.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_DURATION.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_COUNT.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_PACKET_LOSS_DEGRADATION_TIME.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_DURATION.equals(taskAnalysisListQuery.getSortName())) {
                fieldName = taskAnalysisListQuery.getSortName();
                taskAnalysisListQuery.setSortName(null);
            }
        }
        //获取两天前的0点
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = sdf.parse(taskAnalysisListQuery.getStartTime()).getTime() / 1000;
        long endTime = sdf.parse(taskAnalysisListQuery.getEndTime()).getTime() / 1000;
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;
        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        if (queryNew) {
            if (taskAnalysisListQuery.getType() == TypeEnum.TYPE1.code()) {//事件
                pagesTemp = taskAnalysisClickMapper.getTaskAnalysisListTemp(ids, startTime, endTime, 0);
            } else {
                pagesTemp = taskAnalysisClickMapper.getTaskAnalysisListTemp(ids, startTime, endTime, 1);
            }
            // 查询新数据总运行时长数据
            runTimePages = taskAnalysisClickMapper.getRunTimeTaskAnalysisListTemp(null, startTime, endTime);
        }
        if (CollectionUtils.isEmpty(pagesTemp)) {
            pagesTemp = new ArrayList<>();
        }

        if (CollectionUtils.isEmpty(runTimePages)) {
            runTimePages = new ArrayList<>();
        }

        pagesTemp = pagesTemp.stream().filter(trt -> null != trt.getTaskId() && ids.contains(String.valueOf(trt.getTaskId()))).collect(Collectors.toList());

        runTimePages = runTimePages.stream().filter(trt -> null != trt.getTaskId() && ids.contains(String.valueOf(trt.getTaskId()))).collect(Collectors.toList());

        if (queryOld) {
            long startL = System.currentTimeMillis();
            //查询旧数据的总运行时长
            List<VTaskAnalysisInfo> oldRunTimeTaskAnalysisListTemp = taskAnalysisClickMapper.getOldRunTimeTaskAnalysisListTemp(null, oldStartTime, oldEndTime);
            logger.info("查询时间：{}", System.currentTimeMillis() - startL);

            if (!CollectionUtils.isEmpty(oldRunTimeTaskAnalysisListTemp)) {
                oldRunTimeTaskAnalysisListTemp = oldRunTimeTaskAnalysisListTemp.stream().filter(runTimeDataPo -> {
                    if (Objects.nonNull(runTimeDataPo.getTaskId())) {
                        String dataId = String.valueOf(runTimeDataPo.getTaskId());
                        return ids.contains(dataId);
                    }
                    return true;
                }).collect(Collectors.toList());
            }
            List<VTaskAnalysisInfo> newRunTimeList = new ArrayList<>(runTimePages);
            Map<Integer, List<VTaskAnalysisInfo>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(VTaskAnalysisInfo::getTaskId));
            for (VTaskAnalysisInfo oidRunTimeData : oldRunTimeTaskAnalysisListTemp) {
                Integer taskId = oidRunTimeData.getTaskId();
                if (!runTimeInfoMap.containsKey(taskId)) {
                    VTaskAnalysisInfo newInfo = new VTaskAnalysisInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setRunTime(0L);
                    runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                    runTimePages.add(newInfo);
                }
                VTaskAnalysisInfo info = runTimeInfoMap.get(taskId).get(0);
                info.setRunTime(info.getRunTime() + oidRunTimeData.getRunTime());
            }

            // 旧数据
            //组合数据,主要是把旧数据组合到最新数据中
            long start2 = System.currentTimeMillis();
            List<RunTimeDataPo> runTimeList = runTimeDataDao.getRunTimeDataList(oldStartTime, oldEndTime, TypeEnum.TYPE0.code(), taskAnalysisListQuery.getGroupId());
            logger.info("查询任务花费时间：{}", System.currentTimeMillis() - start2);
            // 过滤掉 不属于 条件的任务，没有放在 SQL 语句中去查， 防止查询数据库的时候，内存溢出了。
            if (!CollectionUtils.isEmpty(runTimeList)) {
                runTimeList = runTimeList.stream().filter(runTimeDataPo -> {
                    if (Objects.nonNull(runTimeDataPo.getDataId())) {
                        String dataId = String.valueOf(runTimeDataPo.getDataId());
                        return ids.contains(dataId);
                    }
                    return true;
                }).collect(Collectors.toList());
            }
            List<VTaskAnalysisInfo> newList = new ArrayList<>(pagesTemp);
            Map<Integer, List<VTaskAnalysisInfo>> infoMap = newList.stream().collect(Collectors.groupingBy(VTaskAnalysisInfo::getTaskId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    VTaskAnalysisInfo newInfo = new VTaskAnalysisInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setBrokenDuration(0L);
                    newInfo.setDegradationDuration(0L);
                    // 丢包劣化
                    newInfo.setPacketLossDegradationDuration(0L);
                    //总劣化时长
                    newInfo.setTotalDegradationDuration(0L);
                    infoMap.put(taskId, Collections.singletonList(newInfo));
                    pagesTemp.add(newInfo);
                }
                VTaskAnalysisInfo info = infoMap.get(taskId).get(0);
                if (TypeEnum.TYPE1.code() == taskAnalysisListQuery.getType()) {
                    info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                    info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDelayDuration().intValue());
                    info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationDuration()) {
                        info.setTotalDegradationDuration(0L);
                    }
                    info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getDegradationDuration());

                } else {
                    info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getAlarmBrokenDuration().intValue());
                    info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getAlarmDelayDuration().intValue());
                    info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getAlarmPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationDuration()) {
                        info.setTotalDegradationDuration(0L);
                    }
                    info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getAlarmDegradationDuration());
                }
            }
        }

//        List<VTaskAnalysisInfo> runTimePages = taskAnalysisClickMapper.getRunTimeTaskAnalysisList(null, taskAnalysisListQuery);
        Map<String, Long> runTimeTaskMap = new HashMap<>(12);
        if (!CollectionUtils.isEmpty(runTimePages)) {
            runTimePages.forEach(info -> {
                runTimeTaskMap.put(String.valueOf(info.getTaskId()), info.getRunTime());
            });
        }

        //处理获取所有得事件和告警事件数据
        List<Integer> allIds = pagesTemp.stream().distinct().map(VTaskAnalysisInfo::getTaskId).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMap(taskAnalysisListQuery.getType(), allIds, taskAnalysisListQuery.getStartTime(), taskAnalysisListQuery.getEndTime());
        List<Integer> brokenNumTaskIds = new ArrayList<>(255);
        List<Integer> degradationNumTaskIds = new ArrayList<>(255);
        for (
                VTaskAnalysisInfo page : pagesTemp) {
            String analysisInfoTaskId = String.valueOf(page.getTaskId());
            Long runTimeLong = runTimeTaskMap.get(analysisInfoTaskId);
            if (null != runTimeLong) {
                double runTime = null != runTimeLong ? runTimeLong.doubleValue() : 0d;
                double brokenDuration = null != page.getBrokenDuration() ? page.getBrokenDuration().doubleValue() : 0d;
                // 时延劣化
                /*double degradationDuration = null != page.getDegradationDuration() ? page.getDegradationDuration().doubleValue() : 0d;
                // 丢包劣化
                double packetLossDegradation = null != page.getPacketLossDegradationDuration() ? page.getPacketLossDegradationDuration().doubleValue() : 0d;*/
                double totalDegradationDuration = null != page.getTotalDegradationDuration() ? page.getTotalDegradationDuration().doubleValue() : 0d;
                double goodRateValue = ((runTime - brokenDuration - totalDegradationDuration) / runTime) * 100d;
                double useableRateValue = ((runTime - brokenDuration) / runTime) * 100d;
                //优良率
                BigDecimal goodRateBigDecimal = new BigDecimal(goodRateValue);
                double goodRate = goodRateBigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                //可用率
                BigDecimal useableRateBigDecimal = new BigDecimal(useableRateValue);
                double useableRate = useableRateBigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                page.setGoodRate(goodRate);
                page.setUseableRate(useableRate);
            }
            if (null != taskMap.get(analysisInfoTaskId)) {
                page.setGoodRate(RateUtils.processRate(page.getGoodRate()));
                page.setUseableRate(RateUtils.processRate(page.getUseableRate()));
                page.setTaskNum(taskMap.get(analysisInfoTaskId).getOrDefault("taskNum", ""));
                page.setSourceIp(taskMap.get(analysisInfoTaskId).getOrDefault("sourceIp", ""));
                page.setDestIp(taskMap.get(analysisInfoTaskId).getOrDefault("destIp", ""));
                page.setDestName(taskMap.get(analysisInfoTaskId).getOrDefault("destIpName", ""));
                page.setOrgName(taskMap.get(analysisInfoTaskId).getOrDefault("orgName", ""));
            }

            List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
            if (allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(page.getTaskId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            //时延劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
            // 丢包劣化事件
            List<VNodeQualityEventInfo> packetLossDegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());

            //中断次数
            page.setBrokenCount(brokenEvens.size());

            // 时延劣化次数
            if (0 == page.getDegradationDuration()) {
                page.setDegradationCount(0);
            } else {
                page.setDegradationCount(degradationEvens.size());
            }

            // 丢包劣化次数
            if (0 == page.getPacketLossDegradationDuration()) {
                page.setPacketLossDegradationCount(0);
            } else {
                page.setPacketLossDegradationCount(packetLossDegradationEvens.size());
            }

            boolean isBrokenDurationNotVal = false;
            if (null != page.getBrokenDuration()) {
                page.setAvgBrokenTime(page.getBrokenCount() > 0 ? (page.getBrokenDuration() / page.getBrokenCount()) : 0);
                if (page.getBrokenDuration() > 0) {
                    brokenNumTaskIds.add(page.getTaskId());
                } else {
                    isBrokenDurationNotVal = true;
                }
            } else {
                isBrokenDurationNotVal = true;
            }
            boolean isDegradationDurationNotVal = false;
            if (null != page.getDegradationDuration()) {
                page.setAvgDegradationTime(page.getDegradationCount() > 0 ? (page.getDegradationDuration() / page.getDegradationCount()) : 0);
                if (page.getDegradationDuration() > 0) {
                    degradationNumTaskIds.add(page.getTaskId());
                } else {
                    isDegradationDurationNotVal = true;
                }
            } else {
                isDegradationDurationNotVal = true;
            }
            boolean isPacketLossDegradationDurationNotVal = false;
            if (null != page.getPacketLossDegradationDuration()) {
                page.setAvgPacketLossDegradationTime(page.getPacketLossDegradationCount() > 0 ? (page.getPacketLossDegradationDuration() / page.getPacketLossDegradationCount()) : 0);
                if (page.getPacketLossDegradationDuration() > 0) {
                    degradationNumTaskIds.add(page.getTaskId());
                } else {
                    isPacketLossDegradationDurationNotVal = true;
                }
            } else {
                isPacketLossDegradationDurationNotVal = true;
            }
            // 故障类型查询:1：中断 2：时延劣化 3：丢包劣化 ，4 时延丢包劣化
            Integer faultType = taskAnalysisListQuery.getFaultType();
            if (Objects.nonNull(faultType)) {
                boolean faultTypeResult = false;
                if (TypeEnum.TYPE1.code() == faultType) {
                    faultTypeResult = isBrokenDurationNotVal;
                } else if (TypeEnum.TYPE2.code() == faultType) {
                    faultTypeResult = isDegradationDurationNotVal;
                } else if (TypeEnum.TYPE3.code() == faultType) {
                    faultTypeResult = isPacketLossDegradationDurationNotVal;
                }
                // 等于空，就直接不返回
                if (faultTypeResult) {
                    continue;
                }
            }
            //当中断时长和劣化时长同时为0或者为空时过滤掉
            if (isBrokenDurationNotVal && isDegradationDurationNotVal && isPacketLossDegradationDurationNotVal) {
                continue;
            }
            //关键词过滤
            if (matchKeyWord(taskAnalysisListQuery.getKeyWord(), page)) {
                continue;
            }
            pages.add(page);
        }

        List<VTaskAnalysisInfo> resPagesList = sortVnodeQualityInfo(fieldName, taskAnalysisListQuery.getSort(), pages);

        handleTopAndStatistic(taskAnalysisListQuery, listPages, ids, brokenNumTaskIds, degradationNumTaskIds, pagesTemp);

        int totalSize = resPagesList.size();
        listPages.put("total", totalSize);
        List<VTaskAnalysisInfo> finalResList = totalSize == 0 ? Collections.EMPTY_LIST : resPagesList.stream().skip((taskAnalysisListQuery.getPageNo() - 1) * taskAnalysisListQuery.getPageSize()).limit(taskAnalysisListQuery.getPageSize()).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(finalResList)) {
            List<Integer> taskIds = finalResList.stream().map(VTaskAnalysisInfo::getTaskId).collect(Collectors.toList());
            long startl2 = System.currentTimeMillis();
            List<GroupTaskInfo> groupMapList = taskAnalysisDao.findGroupInfosByTaskIds(taskIds);
            logger.info("查询时间：{}", System.currentTimeMillis() - startl2);
            for (VTaskAnalysisInfo vTaskAnalysisInfo : finalResList) {
                GroupTaskInfo groupInfos = groupMapList.stream().filter(it -> Objects.equals(vTaskAnalysisInfo.getTaskId(), it.getTaskId())).findFirst().orElse(null);
                if (Objects.nonNull(groupInfos)) {
                    vTaskAnalysisInfo.setGroupNames(groupInfos.getGroupName());
                } else {
                    vTaskAnalysisInfo.setGroupNames("--");
                }
            }
        }
        listPages.put("records", finalResList);
        logger.info("总耗时:" + (System.currentTimeMillis() - countStartTime) + ",ck查询耗时:" + (endTime - startTime));
        return listPages;
    }

    /**
     * @param taskAnalysisListQuery
     * @return
     * @throws ParseException
     */
    @Override
    public Map<String, Object> getTaskAnalysisList(TaskAnalysisListQuery taskAnalysisListQuery) throws ParseException {
        long countStartTime = System.currentTimeMillis();
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        if (taskAnalysisListQuery.getPageNo() == null) {
            taskAnalysisListQuery.setPageNo(1);
        }
        if (taskAnalysisListQuery.getPageSize() == null) {
            taskAnalysisListQuery.setPageSize(5);
        }
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", taskAnalysisListQuery.getPageSize());
        listPages.put("pages", taskAnalysisListQuery.getPageNo());
        listPages.put("current", taskAnalysisListQuery.getPageNo());
        listPages.put("records", new ArrayList<>());
        listPages.put("brokenTop", new ArrayList<>());
        listPages.put("degradationTop", new ArrayList<>());
        listPages.put("statistic", new VTaskNumStatistic());
        //根据条件获取拨测任务
        /*long start1 = System.currentTimeMillis();
        List<Map<String, String>> tasks = taskAnalysisDao.getTaskIdAndLink2(taskAnalysisListQuery);
        logger.info("查询任务花费时间：{}", System.currentTimeMillis() - start1);
        if (CollectionUtils.isEmpty(tasks)) {
            return listPages;
        }
        Map<String, Map<String, String>> taskMap = getTaskMap(tasks);
        List<String> ids = Lists.newArrayList(taskMap.keySet());*/
        List<VTaskAnalysisInfo> pages = new PageList<>();
//        List<VTaskAnalysisInfo> pagesTemp = new PageList<>();
//        List<VTaskAnalysisInfo> runTimePages = Lists.newLinkedList();
        String fieldName = "";
        if (StringUtils.isNotEmpty(taskAnalysisListQuery.getSortName())) {
            if (BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_COUNT.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_COUNT.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_DEGRADATION_TIME.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_BROKEN_TIME.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_USEABLE_RATE.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_GOOD_RATE.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_DURATION.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_DURATION.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_COUNT.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_PACKET_LOSS_DEGRADATION_TIME.equals(taskAnalysisListQuery.getSortName()) ||
                    BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_DURATION.equals(taskAnalysisListQuery.getSortName())) {
                fieldName = taskAnalysisListQuery.getSortName();
                taskAnalysisListQuery.setSortName(null);
            }
        }
        //获取两天前的0点
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = sdf.parse(taskAnalysisListQuery.getStartTime()).getTime() / 1000;
        long endTime = sdf.parse(taskAnalysisListQuery.getEndTime()).getTime() / 1000;
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;
        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        // 异步执行
        //查询拨测任务信息
        CompletableFuture<List<Map<String, String>>> tasksFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Long startTimeQuery = null;
            Long endTimeQuery = null;
            try {
                 startTimeQuery = sdf.parse(taskAnalysisListQuery.getStartTime()).getTime() / 1000;
                 endTimeQuery = sdf.parse(taskAnalysisListQuery.getEndTime()).getTime() / 1000;
            } catch (ParseException e) {
                throw new RuntimeException(e);
            }
            List<Map<String, String>> tasks = taskAnalysisDao.getTaskIdAndLink2Temp(taskAnalysisListQuery,startTimeQuery,endTimeQuery);
            logger.info("拨测列表查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(tasks)) {
                return tasks;
            }
            return Collections.emptyList();
        });
        //查询拨测最新时间段质差数据
        long startAAA = System.currentTimeMillis();
        long finalStartTime = startTime;
        CompletableFuture<List<VTaskAnalysisInfo>> pagesTempFuture = CompletableFuture.supplyAsync(() -> {
            List<VTaskAnalysisInfo> pagesTemp = new LinkedList<>();
            if (queryNew) {
                long start = System.currentTimeMillis();
                List<VTaskAnalysisInfo> dbPagesTemp = new LinkedList<>();
                if (taskAnalysisListQuery.getType() == TypeEnum.TYPE1.code()) {//事件
                    dbPagesTemp = taskAnalysisClickMapper.getTaskAnalysisListTemp(null, finalStartTime, endTime, 0);
                } else {
                    dbPagesTemp = taskAnalysisClickMapper.getTaskAnalysisListTemp(null, finalStartTime, endTime, 1);
                }
                logger.info("查询拨测最新时间段质差数据=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(dbPagesTemp)) {
                    pagesTemp.addAll(dbPagesTemp);
                    return pagesTemp;
                }
            }
            return pagesTemp;
        });
        //查询新数据总运行时长数据
        CompletableFuture<List<VTaskAnalysisInfo>> runTimePagesFuture = CompletableFuture.supplyAsync(() -> {
            List<VTaskAnalysisInfo> runTimePages = new LinkedList<>();
            if (queryNew) {
                long start = System.currentTimeMillis();
                List<VTaskAnalysisInfo> dbRunTimePages = taskAnalysisClickMapper.getRunTimeTaskAnalysisListTemp(null, finalStartTime, endTime);
                logger.info("查询新数据总运行时长数据=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(dbRunTimePages)) {
                    runTimePages.addAll(dbRunTimePages);
                    return runTimePages;
                }
            }
            return runTimePages;
        });
        //查询旧数据的总运行时长
        long finalOldStartTime = oldStartTime;
        CompletableFuture<List<VTaskAnalysisInfo>> oldRunTimeTaskAnalysisListTempFuture = CompletableFuture.supplyAsync(() -> {
            List<VTaskAnalysisInfo> oldRunTimeTaskAnalysisListTemp = new LinkedList<>();
            if (queryOld) {
                long start = System.currentTimeMillis();
                //查询旧数据的总运行时长
                List<VTaskAnalysisInfo> dbOldRunTimeTaskAnalysisListTemp = taskAnalysisClickMapper.getOldRunTimeTaskAnalysisListTemp(null, finalOldStartTime, oldEndTime);
                logger.info("查询旧数据的总运行时长=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(dbOldRunTimeTaskAnalysisListTemp)) {
                    oldRunTimeTaskAnalysisListTemp.addAll(dbOldRunTimeTaskAnalysisListTemp);
                    return oldRunTimeTaskAnalysisListTemp;
                }
            }
            return oldRunTimeTaskAnalysisListTemp;
        });
        // 旧数据
        //组合数据,主要是把旧数据组合到最新数据中
        CompletableFuture<List<RunTimeDataPo>> runTimeListFuture = CompletableFuture.supplyAsync(() -> {
            List<RunTimeDataPo> runTimeList = new LinkedList<>();
            if (queryOld) {
                long start = System.currentTimeMillis();
                List<RunTimeDataPo> dbRunTimeList = runTimeDataDao.getRunTimeDataList(finalOldStartTime, oldEndTime, TypeEnum.TYPE0.code(), taskAnalysisListQuery.getGroupId());
                logger.info("拨测列表查询耗时=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(dbRunTimeList)) {
                    runTimeList.addAll(dbRunTimeList);
                    return runTimeList;
                }
            }
            return runTimeList;
        });

        //事件维度-处理事件实时数据
        /*CompletableFuture<List<VNodeQualityEventInfo>> eventDataRealRimeFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            if (TypeEnum.TYPE1.code() == taskAnalysisListQuery.getType()) {//事件
                Long startTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getStartTime());
                Long endTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getEndTime());
                long startL = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventOne = taskAnalysisDao.findNewAllEngineEventByIds(startTimeLong, endTimeLong);
                logger.info("处理事件实时数据：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                    allEngineEvent.addAll(allEngineEventOne);
                }
            }
            return allEngineEvent;
        });
        //事件维度-处理事件历史数据
        CompletableFuture<List<VNodeQualityEventInfo>> eventDataHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
            if (TypeEnum.TYPE1.code() == taskAnalysisListQuery.getType()) {//事件
                Long startTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getStartTime());
                Long endTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getEndTime());
                long startL = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventTwo = taskAnalysisDao.findHistoryAllEngineEventByIds(startTimeLong, endTimeLong);
                logger.info("处理事件历史数据：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                    allEngineEventTwo.forEach(vNodeQualityEventInfo -> {
                        if (Objects.nonNull(vNodeQualityEventInfo.getStartLongTs())) {
                            vNodeQualityEventInfo.setStartTs(DateUtil.secondToDate(vNodeQualityEventInfo.getStartLongTs()));
                        }
                        if (Objects.nonNull(vNodeQualityEventInfo.getLastActiveLongTs())) {
                            vNodeQualityEventInfo.setLastActiveTs(DateUtil.secondToDate(vNodeQualityEventInfo.getLastActiveLongTs()));
                        }
                    });
                    allEngineEvent.addAll(allEngineEventTwo);
                }
            }
            return allEngineEvent;
        });

        //故障维度-处理故障实时数据
        CompletableFuture<List<VNodeQualityEventInfo>> faultDataRealTimesFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> faultDataRealTimes = new LinkedList<>();
            if (TypeEnum.TYPE1.code() != taskAnalysisListQuery.getType()) {//故障
                Long startTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getStartTime());
                Long endTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getEndTime());
                //第一步根据时间查询产生的事件表engine_event
                long startL = System.currentTimeMillis();
                List<VNodeQualityEventInfo> dbFaultDataRealTimes = taskAnalysisDao.findFaultEngineEventData(startTimeLong, endTimeLong);
                logger.info("处理故障实时数据：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(dbFaultDataRealTimes)) {
                    faultDataRealTimes.addAll(dbFaultDataRealTimes);
                }
            }
            return faultDataRealTimes;
        });
        //故障维度-处理故障历史数据
        CompletableFuture<List<VNodeQualityEventInfo>> faultDataHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> faultDataHistory = new LinkedList<>();
            if (TypeEnum.TYPE1.code() != taskAnalysisListQuery.getType()) {//故障
                Long startTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getStartTime());
                Long endTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getEndTime());
                long startL = System.currentTimeMillis();
                List<VNodeQualityEventInfo> dbFaultDataHistory = taskAnalysisDao.findFaultHistoryEngineEventData(startTimeLong, endTimeLong);
                logger.info("处理故障历史数据：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(dbFaultDataHistory)) {
                    dbFaultDataHistory.forEach(vNodeQualityEventInfo -> {
                        if (Objects.nonNull(vNodeQualityEventInfo.getStartLongTs())) {
                            vNodeQualityEventInfo.setStartTs(DateUtil.secondToDate(vNodeQualityEventInfo.getStartLongTs()));
                        }
                        if (Objects.nonNull(vNodeQualityEventInfo.getLastActiveLongTs())) {
                            vNodeQualityEventInfo.setLastActiveTs(DateUtil.secondToDate(vNodeQualityEventInfo.getLastActiveLongTs()));
                        }
                    });
                    faultDataHistory.addAll(dbFaultDataHistory);
                }
            }
            return faultDataHistory;
        });*/
        /**
         * 查询抽取的事件/告警数据
         */
        CompletableFuture<List<ExtractDialQualityData>>  extractFuture = CompletableFuture.supplyAsync(() -> {
            List<ExtractDialQualityData> extractDialQualityDatas = new LinkedList<>();
            long start = System.currentTimeMillis();
            Long startTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getStartTime());
            Long endTimeLong = DateUtil.dateToStampTwo(taskAnalysisListQuery.getEndTime());
            if (TypeEnum.TYPE1.code() == taskAnalysisListQuery.getType()) {//事件
                extractDialQualityDatas = taskAnalysisDao.findEventExtractDialQualityData(startTimeLong, endTimeLong);
            } else {
                extractDialQualityDatas = taskAnalysisDao.findAlarmExtractDialQualityData(startTimeLong, endTimeLong);
            }
            logger.info("查询事件表所有事件/告警数据耗时=" + (System.currentTimeMillis() - start));
            return extractDialQualityDatas;
        });

        // 等待查询完成
        /*CompletableFuture.allOf(pagesTempFuture, runTimePagesFuture, oldRunTimeTaskAnalysisListTempFuture,
                runTimeListFuture, eventDataRealRimeFuture, eventDataHistoryFuture, faultDataRealTimesFuture,
                faultDataHistoryFuture).join();*/
        CompletableFuture.allOf(pagesTempFuture, runTimePagesFuture, oldRunTimeTaskAnalysisListTempFuture,
                runTimeListFuture, extractFuture).join();
        List<Map<String, String>> tasks;
        List<VTaskAnalysisInfo> pagesTemp;
        List<VTaskAnalysisInfo> runTimePages;
        List<VTaskAnalysisInfo> oldRunTimeTaskAnalysisListTemp;
        List<RunTimeDataPo> runTimeList;
        List<ExtractDialQualityData> extractDialQualityDatas;
        /*List<VNodeQualityEventInfo> eventDataRealRime;
        List<VNodeQualityEventInfo> eventDataHistory;
        List<VNodeQualityEventInfo> alarmDerivDataRealTimes;
        List<VNodeQualityEventInfo> faultDataHistorys;*/

        try {
            tasks = tasksFuture.get();
            pagesTemp = pagesTempFuture.get();
            runTimePages = runTimePagesFuture.get();
            oldRunTimeTaskAnalysisListTemp = oldRunTimeTaskAnalysisListTempFuture.get();
            runTimeList = runTimeListFuture.get();
            extractDialQualityDatas = extractFuture.get();
            /*eventDataRealRime = eventDataRealRimeFuture.get();
            eventDataHistory = eventDataHistoryFuture.get();
            alarmDerivDataRealTimes = faultDataRealTimesFuture.get();
            faultDataHistorys = faultDataHistoryFuture.get();*/
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        if (CollectionUtils.isEmpty(tasks)) {
            return listPages;
        }
        Map<String, Map<String, String>> taskMap = getTaskMap(tasks);
        List<String> ids = Lists.newArrayList(taskMap.keySet());
        Map<Integer, ExtractDialQualityData> nodeMap = getExtractDialQualityDataMap(extractDialQualityDatas);
        //处理所有事件数据
        /*List<VNodeQualityEventInfo> allEngineEvent = new LinkedList<>();
        if (TypeEnum.TYPE1.code() == taskAnalysisListQuery.getType()) {//事件
            if (!CollectionUtils.isEmpty(eventDataRealRime)) {
                allEngineEvent.addAll(eventDataRealRime);
            }
            if (!CollectionUtils.isEmpty(eventDataHistory)) {
                allEngineEvent.addAll(eventDataHistory);
            }
        } else if (TypeEnum.TYPE1.code() != taskAnalysisListQuery.getType()) {//故障
            if (!CollectionUtils.isEmpty(alarmDerivDataRealTimes)) {
                allEngineEvent.addAll(alarmDerivDataRealTimes);
            }
            if (!CollectionUtils.isEmpty(faultDataHistorys)) {
                allEngineEvent.addAll(faultDataHistorys);
            }
        }*/
        logger.info("异步查询数据耗时=" + (System.currentTimeMillis() - startAAA));
        long startEE = System.currentTimeMillis();
        /*if (CollectionUtils.isEmpty(tasks)) {
            return listPages;
        }
        Map<String, Map<String, String>> taskMap = getTaskMap(tasks);
        List<String> ids = Lists.newArrayList(taskMap.keySet());*/

        /*if (queryNew) {
            if (taskAnalysisListQuery.getType() == TypeEnum.TYPE1.code()) {//事件
                pagesTemp = taskAnalysisClickMapper.getTaskAnalysisListTemp(ids, startTime, endTime, 0);
            } else {
                pagesTemp = taskAnalysisClickMapper.getTaskAnalysisListTemp(ids, startTime, endTime, 1);
            }
            // 查询新数据总运行时长数据
            runTimePages = taskAnalysisClickMapper.getRunTimeTaskAnalysisListTemp(null, startTime, endTime);
        }*/
        if (CollectionUtils.isEmpty(pagesTemp)) {
            pagesTemp = new ArrayList<>();
        }

        if (CollectionUtils.isEmpty(runTimePages)) {
            runTimePages = new ArrayList<>();
        }
        // 复用同一个 Predicate
        Predicate<VTaskAnalysisInfo> taskIdInIds = trt -> trt != null && trt.getTaskId() != null && taskMap.containsKey(String.valueOf(trt.getTaskId()));
        // 应用过滤
        pagesTemp = pagesTemp.stream().filter(taskIdInIds).collect(Collectors.toList());
        runTimePages = runTimePages.stream().filter(taskIdInIds).collect(Collectors.toList());
//        pagesTemp = pagesTemp.stream().filter(trt -> null != trt.getTaskId() && ids.contains(String.valueOf(trt.getTaskId()))).collect(Collectors.toList());
//
//        runTimePages = runTimePages.stream().filter(trt -> null != trt.getTaskId() && ids.contains(String.valueOf(trt.getTaskId()))).collect(Collectors.toList());
        logger.info("组装3事件告警数据耗时=" + (System.currentTimeMillis() - startEE));
        startEE = System.currentTimeMillis();
        if (queryOld) {
            /*long startL = System.currentTimeMillis();
            //查询旧数据的总运行时长
            List<VTaskAnalysisInfo> oldRunTimeTaskAnalysisListTemp = taskAnalysisClickMapper.getOldRunTimeTaskAnalysisListTemp(null, oldStartTime, oldEndTime);
            logger.info("查询时间：{}", System.currentTimeMillis() - startL);*/

            if (!CollectionUtils.isEmpty(oldRunTimeTaskAnalysisListTemp)) {
                oldRunTimeTaskAnalysisListTemp = oldRunTimeTaskAnalysisListTemp.stream().filter(runTimeDataPo -> {
                    Integer taskId = runTimeDataPo.getTaskId();
                    return taskMap.containsKey(String.valueOf(taskId));
                }).collect(Collectors.toList());
            }
            List<VTaskAnalysisInfo> newRunTimeList = new ArrayList<>(runTimePages);
            Map<Integer, List<VTaskAnalysisInfo>> runTimeInfoMap = newRunTimeList.stream().collect(Collectors.groupingBy(VTaskAnalysisInfo::getTaskId));
            for (VTaskAnalysisInfo oidRunTimeData : oldRunTimeTaskAnalysisListTemp) {
                Integer taskId = oidRunTimeData.getTaskId();
                if (!runTimeInfoMap.containsKey(taskId)) {
                    VTaskAnalysisInfo newInfo = new VTaskAnalysisInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setRunTime(0L);
                    runTimeInfoMap.put(taskId, Collections.singletonList(newInfo));
                    runTimePages.add(newInfo);
                }
                VTaskAnalysisInfo info = runTimeInfoMap.get(taskId).get(0);
                info.setRunTime(info.getRunTime() + oidRunTimeData.getRunTime());
            }

            // 旧数据
            //组合数据,主要是把旧数据组合到最新数据中
            /*long start2 = System.currentTimeMillis();
            List<RunTimeDataPo> runTimeList = runTimeDataDao.getRunTimeDataList(oldStartTime, oldEndTime, TypeEnum.TYPE0.code(), taskAnalysisListQuery.getGroupId());
            logger.info("查询任务花费时间：{}", System.currentTimeMillis() - start2);*/
            // 过滤掉 不属于 条件的任务，没有放在 SQL 语句中去查， 防止查询数据库的时候，内存溢出了。
            if (!CollectionUtils.isEmpty(runTimeList)) {
                runTimeList = runTimeList.stream().filter(runTimeDataPo -> {
                    Integer taskId = runTimeDataPo.getDataId();
                    return taskMap.containsKey(String.valueOf(taskId));
                }).collect(Collectors.toList());
            }
            List<VTaskAnalysisInfo> newList = new ArrayList<>(pagesTemp);
            Map<Integer, List<VTaskAnalysisInfo>> infoMap = newList.stream().collect(Collectors.groupingBy(VTaskAnalysisInfo::getTaskId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    VTaskAnalysisInfo newInfo = new VTaskAnalysisInfo();
                    newInfo.setTaskId(taskId);
                    newInfo.setBrokenDuration(0L);
                    newInfo.setDegradationDuration(0L);
                    // 丢包劣化
                    newInfo.setPacketLossDegradationDuration(0L);
                    //总劣化时长
                    newInfo.setTotalDegradationDuration(0L);
                    infoMap.put(taskId, Collections.singletonList(newInfo));
                    pagesTemp.add(newInfo);
                }
                VTaskAnalysisInfo info = infoMap.get(taskId).get(0);
                if (TypeEnum.TYPE1.code() == taskAnalysisListQuery.getType()) {
                    info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                    info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDelayDuration().intValue());
                    info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationDuration()) {
                        info.setTotalDegradationDuration(0L);
                    }
                    info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getDegradationDuration());

                } else {
                    info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getAlarmBrokenDuration().intValue());
                    info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getAlarmDelayDuration().intValue());
                    info.setPacketLossDegradationDuration(info.getPacketLossDegradationDuration() + runTimeData.getAlarmPackLossDuration().intValue());
                    //计算总劣化时长
                    if (null == info.getTotalDegradationDuration()) {
                        info.setTotalDegradationDuration(0L);
                    }
                    info.setTotalDegradationDuration(info.getTotalDegradationDuration() + runTimeData.getAlarmDegradationDuration());
                }
            }
        }

        Map<String, Long> runTimeTaskMap = new HashMap<>(12);
        if (!CollectionUtils.isEmpty(runTimePages)) {
            runTimePages.forEach(info -> {
                runTimeTaskMap.put(String.valueOf(info.getTaskId()), info.getRunTime());
            });
        }

        //处理获取所有得事件和告警事件数据
        List<Integer> allIds = pagesTemp.stream().distinct().map(VTaskAnalysisInfo::getTaskId).collect(Collectors.toList());
        logger.info("组装2事件告警数据耗时=" + (System.currentTimeMillis() - startEE));
        startEE = System.currentTimeMillis();
        /*Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = handleAllEngineEventMapTemp(taskAnalysisListQuery.getType(), allIds, taskAnalysisListQuery.getStartTime(), taskAnalysisListQuery.getEndTime(), allEngineEvent);*/
        List<Integer> brokenNumTaskIds = new ArrayList<>(255);
        List<Integer> degradationNumTaskIds = new ArrayList<>(255);
        logger.info("组装事件告警数据耗时=" + (System.currentTimeMillis() - startEE));
        long startBB = System.currentTimeMillis();
        for (VTaskAnalysisInfo page : pagesTemp) {
            String analysisInfoTaskId = String.valueOf(page.getTaskId());
            Long runTimeLong = runTimeTaskMap.get(analysisInfoTaskId);
            if (null != runTimeLong) {
                double runTime = null != runTimeLong ? runTimeLong.doubleValue() : 0d;
                double brokenDuration = null != page.getBrokenDuration() ? page.getBrokenDuration().doubleValue() : 0d;
                double totalDegradationDuration = null != page.getTotalDegradationDuration() ? page.getTotalDegradationDuration().doubleValue() : 0d;
                double goodRateValue = ((runTime - brokenDuration - totalDegradationDuration) / runTime) * 100d;
                double useableRateValue = ((runTime - brokenDuration) / runTime) * 100d;
                //优良率
                BigDecimal goodRateBigDecimal = new BigDecimal(goodRateValue);
                double goodRate = goodRateBigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                //可用率
                BigDecimal useableRateBigDecimal = new BigDecimal(useableRateValue);
                double useableRate = useableRateBigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                page.setGoodRate(goodRate);
                page.setUseableRate(useableRate);
            }
            if (null != taskMap.get(analysisInfoTaskId)) {
                page.setGoodRate(RateUtils.processRate(page.getGoodRate()));
                page.setUseableRate(RateUtils.processRate(page.getUseableRate()));
                page.setTaskNum(taskMap.get(analysisInfoTaskId).getOrDefault("taskNum", ""));
                page.setSourceIp(taskMap.get(analysisInfoTaskId).getOrDefault("sourceIp", ""));
                page.setDestIp(taskMap.get(analysisInfoTaskId).getOrDefault("destIp", ""));
                page.setDestName(taskMap.get(analysisInfoTaskId).getOrDefault("destIpName", ""));
                page.setOrgName(taskMap.get(analysisInfoTaskId).getOrDefault("orgName", ""));
            }

            /*List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
            if (allEngineEventMap.size() > 0) {
                List<VNodeQualityEventInfo> taskNodeQualityEventInfos = allEngineEventMap.get(page.getTaskId());
                if (null != taskNodeQualityEventInfos && taskNodeQualityEventInfos.size() > 0) {
                    vNodeQualityEventInfos.addAll(taskNodeQualityEventInfos);
                }
            }
            //中断事件
            List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
            //时延劣化事件
            List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType()).collect(Collectors.toList());
            // 丢包劣化事件
            List<VNodeQualityEventInfo> packetLossDegradationEvens = vNodeQualityEventInfos.stream().filter(node -> 3 == node.getEventType()).collect(Collectors.toList());*/

            ExtractDialQualityData extractDialQualityData = nodeMap.getOrDefault(page.getTaskId(),null);
            page.setBrokenCount(0);
            // 时延劣化次数
            if (0 == page.getDegradationDuration()) {
                page.setDegradationCount(0);
            }
            // 丢包劣化次数
            if (0 == page.getPacketLossDegradationDuration()) {
                page.setPacketLossDegradationCount(0);
            }
            if(null != extractDialQualityData){
                //中断次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getBreakIds())) {
                    Long brokenCount = extractDialQualityData.getBreakIds().stream().distinct().count();
                    page.setBrokenCount(brokenCount.intValue());
                }
                // 时延劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getDegIds())) {
                    Long degCount = extractDialQualityData.getDegIds().stream().distinct().count();
                    page.setDegradationCount(degCount.intValue());
                }
                //丢包劣化次数
                if (!CollectionUtils.isEmpty(extractDialQualityData.getLoseIds())) {
                    Long loseCount = extractDialQualityData.getLoseIds().stream().distinct().count();
                    page.setPacketLossDegradationCount(loseCount.intValue());
                }

            }
            /*//中断次数
            page.setBrokenCount(brokenEvens.size());

            // 时延劣化次数
            if (0 == page.getDegradationDuration()) {
                page.setDegradationCount(0);
            } else {
                page.setDegradationCount(degradationEvens.size());
            }

            // 丢包劣化次数
            if (0 == page.getPacketLossDegradationDuration()) {
                page.setPacketLossDegradationCount(0);
            } else {
                page.setPacketLossDegradationCount(packetLossDegradationEvens.size());
            }*/

            boolean isBrokenDurationNotVal = false;
            if (null != page.getBrokenDuration()) {
                if(null == page.getBrokenCount()){
                    page.setBrokenCount(0);
                }
                page.setAvgBrokenTime(page.getBrokenCount() > 0 ? (page.getBrokenDuration() / page.getBrokenCount()) : 0);
                if (page.getBrokenDuration() > 0) {
                    brokenNumTaskIds.add(page.getTaskId());
                } else {
                    isBrokenDurationNotVal = true;
                }
            } else {
                isBrokenDurationNotVal = true;
            }
            boolean isDegradationDurationNotVal = false;
            if (null != page.getDegradationDuration()) {
                if(null == page.getDegradationCount()){
                    page.setDegradationCount(0);
                }
                page.setAvgDegradationTime(page.getDegradationCount() > 0 ? (page.getDegradationDuration() / page.getDegradationCount()) : 0);
                if (page.getDegradationDuration() > 0) {
                    degradationNumTaskIds.add(page.getTaskId());
                } else {
                    isDegradationDurationNotVal = true;
                }
            } else {
                isDegradationDurationNotVal = true;
            }
            boolean isPacketLossDegradationDurationNotVal = false;
            if (null != page.getPacketLossDegradationDuration()) {
                if(null == page.getPacketLossDegradationCount()){
                    page.setPacketLossDegradationCount(0);
                }
                page.setAvgPacketLossDegradationTime(page.getPacketLossDegradationCount() > 0 ? (page.getPacketLossDegradationDuration() / page.getPacketLossDegradationCount()) : 0);
                if (page.getPacketLossDegradationDuration() > 0) {
                    degradationNumTaskIds.add(page.getTaskId());
                } else {
                    isPacketLossDegradationDurationNotVal = true;
                }
            } else {
                isPacketLossDegradationDurationNotVal = true;
            }
            // 故障类型查询:1：中断 2：时延劣化 3：丢包劣化 ，4 时延丢包劣化
            Integer faultType = taskAnalysisListQuery.getFaultType();
            if (Objects.nonNull(faultType)) {
                boolean faultTypeResult = false;
                if (TypeEnum.TYPE1.code() == faultType) {
                    faultTypeResult = isBrokenDurationNotVal;
                } else if (TypeEnum.TYPE2.code() == faultType) {
                    faultTypeResult = isDegradationDurationNotVal;
                } else if (TypeEnum.TYPE3.code() == faultType) {
                    faultTypeResult = isPacketLossDegradationDurationNotVal;
                }
                // 等于空，就直接不返回
                if (faultTypeResult) {
                    continue;
                }
            }
            //当中断时长和劣化时长同时为0或者为空时过滤掉
            if (isBrokenDurationNotVal && isDegradationDurationNotVal && isPacketLossDegradationDurationNotVal) {
                continue;
            }
            //关键词过滤
            if (matchKeyWord(taskAnalysisListQuery.getKeyWord(), page)) {
                continue;
            }
            pages.add(page);
        }
        logger.info("查询循环获取组织数据耗时=" + (System.currentTimeMillis() - startBB));
        long startCC = System.currentTimeMillis();
        List<VTaskAnalysisInfo> resPagesList = sortVnodeQualityInfo(fieldName, taskAnalysisListQuery.getSort(), pages);
        logger.info("查询排序数据耗时=" + (System.currentTimeMillis() - startCC));
        long startDD = System.currentTimeMillis();
        handleTopAndStatistic(taskAnalysisListQuery, listPages, ids, brokenNumTaskIds, degradationNumTaskIds, pagesTemp);
        logger.info("查询统计数据耗时=" + (System.currentTimeMillis() - startDD));
        int totalSize = resPagesList.size();
        listPages.put("total", totalSize);
        List<VTaskAnalysisInfo> finalResList = totalSize == 0 ? Collections.EMPTY_LIST : resPagesList.stream().skip((taskAnalysisListQuery.getPageNo() - 1) * taskAnalysisListQuery.getPageSize()).limit(taskAnalysisListQuery.getPageSize()).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(finalResList)) {
            List<Integer> taskIds = finalResList.stream().map(VTaskAnalysisInfo::getTaskId).collect(Collectors.toList());
            long startl2 = System.currentTimeMillis();
            List<GroupTaskInfo> groupMapList = taskAnalysisDao.findGroupInfosByTaskIds(taskIds);
            for (VTaskAnalysisInfo vTaskAnalysisInfo : finalResList) {
                GroupTaskInfo groupInfos = groupMapList.stream().filter(it -> Objects.equals(vTaskAnalysisInfo.getTaskId(), it.getTaskId())).findFirst().orElse(null);
                if (Objects.nonNull(groupInfos)) {
                    vTaskAnalysisInfo.setGroupNames(groupInfos.getGroupName());
                } else {
                    vTaskAnalysisInfo.setGroupNames("--");
                }
            }
            logger.info("分组名称设置时间：{}", System.currentTimeMillis() - startl2);
        }
        listPages.put("records", finalResList);
        logger.info("查询时间：{}", System.currentTimeMillis() - countStartTime);
        return listPages;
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

    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMapTemp(Integer type, List<Integer> taskIds,
                                                                                  String startTime, String endTime,
                                                                                  List<VNodeQualityEventInfo> allEngineEvent) {
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(taskIds)) {
            /*if (TypeEnum.TYPE1.code() != type) {//故障
                //第二步根据事件类型查询告警故障表engine_alarm_derive, 分页查询
                List<Integer> eventIds = Lists.newArrayList(engineEventDataAllMap.keySet());
                long start = System.currentTimeMillis();
                queryAlarmTemp(eventIds, engineEventDataAllMap, allEngineEvent,alarmDerivDataRealTime,alarmDerivDataHistory,taskIds);
                logger.info("处理故障对应任务耗时=" + (System.currentTimeMillis() - start));
            }*/
            if (!CollectionUtils.isEmpty(allEngineEvent)) {
                for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                    int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                    try {
                        vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                    } catch (Exception e) {

                    }
                    vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                    if (null == allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId())) {
                        List<VNodeQualityEventInfo> list = new ArrayList<>();
                        list.add(vNodeQualityEventInfo);
                        allEngineEventMap.put(vNodeQualityEventInfo.getBizDataId(), list);
                    } else {
                        allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId()).add(vNodeQualityEventInfo);
                    }
                }

            }
        }
        return allEngineEventMap;
    }

    private Map<String, Map<String, String>> getTaskMap(List<Map<String, String>> tasks) {
        return new Supplier<Map<String, Map<String, String>>>() {

            @Override
            public Map<String, Map<String, String>> get() {

                Map<Integer, String> orgDataMap = new Supplier<Map<Integer, String>>() {
                    @Override
                    public Map<Integer, String> get() {
                        List<Org> orgList = orgQueryService.queryAllOrg();
                        if (!CollectionUtils.isEmpty(orgList)) {
                            return orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
                        }
                        return Collections.EMPTY_MAP;
                    }
                }.get();

                Map<Integer, String> destIpNameDataMap = new Supplier<Map<Integer, String>>() {

                    @Override
                    public Map<Integer, String> get() {
                        return queryDialConfigVoDestIpName(tasks.stream().map(map -> {
                            String id = map.getOrDefault("id", "0");
                            return Integer.valueOf(id);
                        }).collect(Collectors.toList()));
                    }
                }.get();

                Map<String, Map<String, String>> result = Maps.newHashMap();
                tasks.forEach(task -> {
                    Integer taskId = MapUtil.getInt(task, "id", 0);
                    Integer orgId = MapUtil.getInt(task, "orgId", 0);
                    task.put("destIpName", destIpNameDataMap.getOrDefault(taskId, ""));
                    task.put("orgName", orgDataMap.getOrDefault(orgId, ""));
                    result.put(String.valueOf(taskId), task);
                });
                return result;
            }
        }.get();
    }

    /**
     * 处理拨测任务目标ip名称
     *
     * @param taskIds
     */
    public Map<Integer, String> queryDialConfigVoDestIpName(List<Integer> taskIds) {
        DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
        query.setTaskIds(taskIds);
        List<NodeIpDeviceName> dataList = taskAnalysisRestTemplateAware.findTaskDestIpNameByTaskId(query);
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_MAP;
        }
        return dataList.stream().filter(t -> StringUtils.isNotBlank(t.getDeviceName())).collect(Collectors.toMap(NodeIpDeviceName::getTaskId, NodeIpDeviceName::getDeviceName));
    }

    /**
     * 模糊搜索
     *
     * @param keyWord
     * @param taskAnalysisInfo
     * @return
     */
    private boolean matchKeyWord(String keyWord, VTaskAnalysisInfo taskAnalysisInfo) {
        if (org.apache.commons.lang3.StringUtils.isNotBlank(keyWord)) {
            List<String> searchKeyWords = new ArrayList<>();
            if (org.apache.commons.lang3.StringUtils.isNotBlank(taskAnalysisInfo.getSourceIp())) {
                searchKeyWords.add(taskAnalysisInfo.getSourceIp());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(taskAnalysisInfo.getDestIp())) {
                searchKeyWords.add(taskAnalysisInfo.getDestIp());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(taskAnalysisInfo.getDestName())) {
                searchKeyWords.add(taskAnalysisInfo.getDestName());
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(taskAnalysisInfo.getTaskNum())) {
                searchKeyWords.add(taskAnalysisInfo.getTaskNum());
            }
            boolean isExist = false;
            for (String searchKeyWord : searchKeyWords) {
                if (searchKeyWord.contains(keyWord)) {
                    isExist = true;
                    break;
                }
            }
            if (isExist) {
                return false;
            } else {
                return true;
            }
        }
        return false;
    }

    /**
     * 处理top和环形统计数据
     *
     * @param taskAnalysisListQuery
     * @param listPages
     * @param ids
     * @param brokenNumTaskIds
     * @param degradationNumTaskIds
     * @param resPagesList
     */
    private void handleTopAndStatistic(TaskAnalysisListQuery taskAnalysisListQuery, Map<String, Object> listPages, List<String> ids, List<Integer> brokenNumTaskIds, List<Integer> degradationNumTaskIds, List<VTaskAnalysisInfo> resPagesList) {


        List<VTaskAnalysisInfo> analysisInfos = Lists.newArrayList(resPagesList);
        // 统计top5 的时候，需要把 时延劣化、丢包劣化 加起来
        analysisInfos.forEach(info -> {
            Long degradationDuration = Objects.nonNull(info.getDegradationDuration()) ? info.getDegradationDuration() : 0;
            Integer degradationCount = Objects.nonNull(info.getDegradationCount()) ? info.getDegradationCount() : 0;

            Long packetLossDegradationDuration = Objects.nonNull(info.getPacketLossDegradationDuration()) ? info.getPacketLossDegradationDuration() : 0;
            Integer packetLossDegradationCount = Objects.nonNull(info.getPacketLossDegradationCount()) ? info.getPacketLossDegradationCount() : 0;

            info.setTotalDegradationCount(degradationCount + packetLossDegradationCount);
            /*info.setTotalDegradationDuration(degradationDuration + packetLossDegradationDuration);*/

        });

        List<VTaskAnalysisInfo> brokenVTaskAnalysisInfoList = analysisInfos.stream()
                .filter(top -> null != top.getBrokenDuration() && top.getBrokenDuration() > 0)
                .sorted(Comparator.comparing(VTaskAnalysisInfo::getBrokenDuration,
                        Comparator.nullsFirst(Long::compareTo)).reversed().thenComparing(VTaskAnalysisInfo::getTaskId)
                ).limit(5).collect(Collectors.toList());
        List<VTaskAnalysisTop> brokenVTaskAnalysisTopList = new ArrayList<>();
        List<VTaskAnalysisTop> degradationVTaskAnalysisTopList = new ArrayList<>();
        for (VTaskAnalysisInfo brokenVTaskAnalysisInfo : brokenVTaskAnalysisInfoList) {
            VTaskAnalysisTop newVTaskAnalysisTop = new VTaskAnalysisTop();
            newVTaskAnalysisTop.setDestName(brokenVTaskAnalysisInfo.getDestName());
            newVTaskAnalysisTop.setDestIp(brokenVTaskAnalysisInfo.getDestIp());
            newVTaskAnalysisTop.setTaskId(brokenVTaskAnalysisInfo.getTaskId());
            newVTaskAnalysisTop.setSourceIp(brokenVTaskAnalysisInfo.getSourceIp());
            newVTaskAnalysisTop.setTimes(brokenVTaskAnalysisInfo.getBrokenCount());
            newVTaskAnalysisTop.setDuration(null != brokenVTaskAnalysisInfo.getBrokenDuration() ? brokenVTaskAnalysisInfo.getBrokenDuration().intValue() : 0);
            brokenVTaskAnalysisTopList.add(newVTaskAnalysisTop);
        }
        // 劣化
        List<VTaskAnalysisInfo> degradationVTaskAnalysisInfoList = analysisInfos.stream()
                .filter(top -> null != top.getTotalDegradationDuration() && top.getTotalDegradationDuration() > 0)
                .sorted(Comparator.comparing(VTaskAnalysisInfo::getTotalDegradationDuration,
                        Comparator.nullsFirst(Long::compareTo)).reversed()
                        .thenComparing(VTaskAnalysisInfo::getTaskId)).limit(5).collect(Collectors.toList());
        for (VTaskAnalysisInfo degradationVNodeQualityInfo : degradationVTaskAnalysisInfoList) {
            VTaskAnalysisTop newVVTaskAnalysisTop = new VTaskAnalysisTop();
            newVVTaskAnalysisTop.setDestName(degradationVNodeQualityInfo.getDestName());
            newVVTaskAnalysisTop.setDestIp(degradationVNodeQualityInfo.getDestIp());
            newVVTaskAnalysisTop.setSourceIp(degradationVNodeQualityInfo.getSourceIp());
            newVVTaskAnalysisTop.setTimes(degradationVNodeQualityInfo.getTotalDegradationCount());
            newVVTaskAnalysisTop.setTaskId(degradationVNodeQualityInfo.getTaskId());
            newVVTaskAnalysisTop.setDuration(null != degradationVNodeQualityInfo.getTotalDegradationDuration() ? degradationVNodeQualityInfo.getTotalDegradationDuration().intValue() : 0);
            degradationVTaskAnalysisTopList.add(newVVTaskAnalysisTop);
        }
        listPages.put("brokenTop", brokenVTaskAnalysisTopList);
        listPages.put("degradationTop", degradationVTaskAnalysisTopList);
        VNodeQualityStatistic vTaskNumStatistic = new VNodeQualityStatistic();
        TaskAnalysisQuery taskAnalysisQuery = new TaskAnalysisQuery();
        taskAnalysisQuery.setOrgs(taskAnalysisListQuery.getOrgIdList());
        taskAnalysisQuery.setGroupId(taskAnalysisListQuery.getGroupId());
        taskAnalysisQuery.setUserId(taskAnalysisListQuery.getUserId());
        Integer taskTotal = taskAnalysisDao.getTaskCount(taskAnalysisListQuery.getOrgIdList(), taskAnalysisQuery);
        vTaskNumStatistic.setTotalTaskNum(taskTotal);

        vTaskNumStatistic.setBrokenTaskNum(Sets.newHashSet(brokenNumTaskIds).size());
        vTaskNumStatistic.setDegradationTaskNum(Sets.newHashSet(degradationNumTaskIds).size());
        List<Integer> allErroeLinkIds = new ArrayList<>();
        if (null != brokenNumTaskIds && brokenNumTaskIds.size() > 0) {
            allErroeLinkIds.addAll(brokenNumTaskIds);
        }
        if (null != degradationNumTaskIds && degradationNumTaskIds.size() > 0) {
            allErroeLinkIds.addAll(degradationNumTaskIds);
        }
        Long errorNodeNum = allErroeLinkIds.stream().distinct().count();
        vTaskNumStatistic.setNormalTaskNum((ids.size() - errorNodeNum.intValue()) < 0 ? 0 : (ids.size() - errorNodeNum.intValue()));
        //计算百分比
        vTaskNumStatistic.setTotalTaskNum(ids.size());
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

    /**
     * 排序
     *
     * @param fieldName
     * @param orderBy
     * @param tasks
     * @return
     */
    private List<VTaskAnalysisInfo> sortVnodeQualityInfo(String fieldName, String orderBy, List<VTaskAnalysisInfo> tasks) {
        List<VTaskAnalysisInfo> resTasks = Lists.newLinkedList();
        if (org.apache.commons.lang3.StringUtils.isNotBlank(fieldName)) {
            switch (fieldName) {
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_COUNT:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getBrokenCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getBrokenCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_COUNT:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getDegradationCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getDegradationCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_DEGRADATION_TIME:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getAvgDegradationTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getAvgDegradationTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_BROKEN_TIME:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getAvgBrokenTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getAvgBrokenTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_USEABLE_RATE:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getUseableRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getUseableRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_GOOD_RATE:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getGoodRate, Comparator.nullsLast(Double::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getGoodRate, Comparator.nullsFirst(Double::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_DURATION:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getBrokenDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getBrokenDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;
                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_DURATION:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getDegradationDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getDegradationDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_COUNT:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getPacketLossDegradationCount, Comparator.nullsLast(Integer::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getPacketLossDegradationCount, Comparator.nullsFirst(Integer::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_AVG_PACKET_LOSS_DEGRADATION_TIME:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getAvgPacketLossDegradationTime, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getAvgPacketLossDegradationTime, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                    break;

                case BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_PACKET_LOSS_DEGRADATION_DURATION:
                    if (BaseConstant.SORT_ASC.equals(orderBy)) {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getPacketLossDegradationDuration, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        resTasks = tasks.stream().sorted(Comparator.comparing(VTaskAnalysisInfo::getPacketLossDegradationDuration, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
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


    private Map<Integer, List<VNodeQualityEventInfo>> handleAllEngineEventMap(Integer type, List<Integer> taskIds, String startTime, String endTime) {
        Map<Integer, List<VNodeQualityEventInfo>> allEngineEventMap = new HashMap<>(12);
        if (!CollectionUtils.isEmpty(taskIds)) {
            List<VNodeQualityEventInfo> allEngineEvent = new ArrayList<>(255);
            Long startTimeLong = DateUtil.dateToStampTwo(startTime);
            Long endTimeLong = DateUtil.dateToStampTwo(endTime);
            if (TypeEnum.TYPE1.code() == type) {//事件
                List<VNodeQualityEventInfo> allEngineEventOne = taskAnalysisDao.findNewAllEngineEventByIds(startTimeLong, endTimeLong);
                long startL = System.currentTimeMillis();
                List<VNodeQualityEventInfo> allEngineEventTwo = taskAnalysisDao.findHistoryAllEngineEventByIds(startTimeLong, endTimeLong);
                logger.info("查询时间：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(allEngineEventOne)) {
                    allEngineEvent.addAll(allEngineEventOne);
                }
                if (!CollectionUtils.isEmpty(allEngineEventTwo)) {
                    allEngineEventTwo.forEach(vNodeQualityEventInfo -> {
                        if (Objects.nonNull(vNodeQualityEventInfo.getStartLongTs())) {
                            vNodeQualityEventInfo.setStartTs(DateUtil.secondToDate(vNodeQualityEventInfo.getStartLongTs()));
                        }
                        if (Objects.nonNull(vNodeQualityEventInfo.getLastActiveLongTs())) {
                            vNodeQualityEventInfo.setLastActiveTs(DateUtil.secondToDate(vNodeQualityEventInfo.getLastActiveLongTs()));
                        }
                    });
                    allEngineEvent.addAll(allEngineEventTwo);
                }
            } else {
                //故障

                Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap = new HashMap<>(255);

                //第一步根据时间查询产生的事件表engine_event
                List<VNodeQualityEventInfo> allEngineEventData = taskAnalysisDao.findEngineEventData(startTimeLong, endTimeLong);
                long startL = System.currentTimeMillis();

                int size = taskIds.size();
                List<VNodeQualityEventInfo> allEngineEventDataHistory = Lists.newLinkedList();
                if (size <= FIGURE_1000) {
                    allEngineEventDataHistory = taskAnalysisDao.findHistoryEngineEventData(taskIds, startTimeLong, endTimeLong);
                } else {
                    allEngineEventDataHistory = taskAnalysisDao.findHistoryEngineEventData(null, startTimeLong, endTimeLong);
                }
                logger.info("查询时间：{}", System.currentTimeMillis() - startL);
                if (!CollectionUtils.isEmpty(allEngineEventData)) {
                    allEngineEventData.forEach(vNodeQualityEventInfo -> {
                        engineEventDataAllMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
                    });
                }
                if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
                    allEngineEventDataHistory.forEach(vNodeQualityEventInfo -> {
                        if (Objects.nonNull(vNodeQualityEventInfo.getStartLongTs())) {
                            vNodeQualityEventInfo.setStartTs(DateUtil.secondToDate(vNodeQualityEventInfo.getStartLongTs()));
                        }
                        if (Objects.nonNull(vNodeQualityEventInfo.getLastActiveLongTs())) {
                            vNodeQualityEventInfo.setLastActiveTs(DateUtil.secondToDate(vNodeQualityEventInfo.getLastActiveLongTs()));
                        }
                        engineEventDataAllMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
                    });
                }

                //第二步根据事件类型查询告警故障表engine_alarm_derive, 分页查询
                List<Integer> eventIds = Lists.newArrayList(engineEventDataAllMap.keySet());

                size = eventIds.size();
                if (size <= FIGURE_1000) {
                    queryAlarm(eventIds, engineEventDataAllMap, allEngineEvent);
                } else {
                    // 查询全部
                    queryAlarm(null, engineEventDataAllMap, allEngineEvent);
                }
            }

            if (!CollectionUtils.isEmpty(allEngineEvent)) {

                for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                    int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                    try {
                        vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                    } catch (Exception e) {

                    }
                    vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                    if (null == allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId())) {
                        List<VNodeQualityEventInfo> list = new ArrayList<>();
                        list.add(vNodeQualityEventInfo);
                        allEngineEventMap.put(vNodeQualityEventInfo.getBizDataId(), list);
                    } else {
                        allEngineEventMap.get(vNodeQualityEventInfo.getBizDataId()).add(vNodeQualityEventInfo);
                    }
                }

            }
        }
        return allEngineEventMap;
    }


    private void queryAlarm(List<Integer> eventIdList, Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap, List<VNodeQualityEventInfo> allEngineEvent) {

        List<VNodeQualityEventInfo> allEngineAlarmDeriveData = taskAnalysisDao.findEngineAlarmDeriveData(eventIdList);
        long startL2 = System.currentTimeMillis();
        List<VNodeQualityEventInfo> allEngineAlarmDeriveDataHistory = taskAnalysisDao.findHistoryEngineAlarmDeriveData(eventIdList);
        logger.info("查询时间：{}", System.currentTimeMillis() - startL2);

        if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
            VNodeQualityEventInfo newVNodeQualityEventInfo = null;
            for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineAlarmDeriveData) {
                newVNodeQualityEventInfo = engineEventDataAllMap.get(vNodeQualityEventInfo.getEventId());
                if (null != newVNodeQualityEventInfo) {
                    newVNodeQualityEventInfo.setId(vNodeQualityEventInfo.getId());
                    newVNodeQualityEventInfo.setBizDataId(vNodeQualityEventInfo.getBizDataId());
                    allEngineEvent.add(newVNodeQualityEventInfo);
                }
            }
        }
        if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
            VNodeQualityEventInfo newVNodeQualityEventInfo = null;
            for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineAlarmDeriveDataHistory) {
                newVNodeQualityEventInfo = engineEventDataAllMap.get(vNodeQualityEventInfo.getEventId());
                if (null != newVNodeQualityEventInfo) {
                    newVNodeQualityEventInfo.setId(vNodeQualityEventInfo.getId());
                    newVNodeQualityEventInfo.setBizDataId(vNodeQualityEventInfo.getBizDataId());
                    allEngineEvent.add(newVNodeQualityEventInfo);
                }
            }
        }
    }

    private void queryAlarmTemp(List<Integer> eventIdList, Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap, List<VNodeQualityEventInfo> allEngineEvent,
                                List<VNodeQualityEventInfo> alarmDerivDataRealTimes, List<VNodeQualityEventInfo> alarmDerivDataHistorys, List<Integer> taskIds) {
        /*List<VNodeQualityEventInfo> allEngineAlarmDeriveData = new ArrayList<>();
        List<VNodeQualityEventInfo> allEngineAlarmDeriveDataHistory = new ArrayList<>();*/
        List<VNodeQualityEventInfo> allAlarmDeriveAndHistoryData = new ArrayList<>();
        long start = System.currentTimeMillis();
        if (!CollectionUtils.isEmpty(eventIdList)) {
            // 将List转为Set，提高contains查询性能
            Set<Integer> taskIdSet = new HashSet<>(taskIds);
            if (!CollectionUtils.isEmpty(alarmDerivDataRealTimes)) {
                allAlarmDeriveAndHistoryData.addAll(alarmDerivDataRealTimes.parallelStream()
                        .filter(Objects::nonNull)
                        .filter(a -> taskIdSet.contains(a.getBizDataId()))
                        .collect(Collectors.toList()));
            }
            if (!CollectionUtils.isEmpty(alarmDerivDataHistorys)) {
                allAlarmDeriveAndHistoryData.addAll(alarmDerivDataHistorys.parallelStream()
                        .filter(Objects::nonNull)
                        .filter(a -> taskIdSet.contains(a.getBizDataId()))
                        .collect(Collectors.toList()));
            }
        }
        logger.info("处理故障对应任务过滤任务耗时=" + (System.currentTimeMillis() - start));
        long startA = System.currentTimeMillis();
        if (!CollectionUtils.isEmpty(allAlarmDeriveAndHistoryData)) {
            processEventData(allAlarmDeriveAndHistoryData, engineEventDataAllMap, allEngineEvent);
        }
        /*if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
            processEventData(allEngineAlarmDeriveData, engineEventDataAllMap, allEngineEvent);
        }
        if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
            processEventData(allEngineAlarmDeriveDataHistory, engineEventDataAllMap, allEngineEvent);
        }*/
        logger.info("处理故障对应任务过滤事件耗时=" + (System.currentTimeMillis() - startA));
    }

    // 公共处理方法
    private void processEventData(List<VNodeQualityEventInfo> sourceDataList, Map<Integer, VNodeQualityEventInfo> eventDataMap, List<VNodeQualityEventInfo> resultList) {
        // 使用并行流处理，注意要保证线程安全
        List<VNodeQualityEventInfo> tempResult = sourceDataList.parallelStream().filter(sourceEvent -> StringUtils.isNotBlank(sourceEvent.getEventIds()))
                .flatMap(sourceEvent -> {
                    List<Integer> eventIds = parseEventIds(sourceEvent.getEventIds());
                    return eventIds.stream().map(eventId -> {
                        VNodeQualityEventInfo targetEvent = eventDataMap.get(eventId);
                        if (targetEvent != null) {
                            VNodeQualityEventInfo newEvent = createNewEventInfo(targetEvent);
                            newEvent.setId(sourceEvent.getId());
                            newEvent.setBizDataId(sourceEvent.getBizDataId());
                            return newEvent;
                        }
                        return null;
                    }).filter(Objects::nonNull);
                }).collect(Collectors.toList());
        resultList.addAll(tempResult);
    }

    // 优化的eventIds解析方法
    private List<Integer> parseEventIds(String eventIdsStr) {
        if (StringUtils.isBlank(eventIdsStr)) {
            return Collections.emptyList();
        }
        List<Integer> result = new ArrayList<>();
        int start = 0;
        int end = 0;
        int length = eventIdsStr.length();
        while (end <= length) {
            if (end == length || eventIdsStr.charAt(end) == ',') {
                if (start < end) {
                    String numStr = eventIdsStr.substring(start, end).trim();
                    if (!numStr.isEmpty()) {
                        try {
                            result.add(Integer.parseInt(numStr));
                        } catch (NumberFormatException e) {
                            logger.warn("Invalid event ID format: {}", numStr);
                        }
                    }
                }
                start = end + 1;
            }
            end++;
        }
        return result;
    }

    /*private void processEventData(List<VNodeQualityEventInfo> sourceDataList,Map<Integer, VNodeQualityEventInfo> eventDataMap,List<VNodeQualityEventInfo> resultList) {
        for (VNodeQualityEventInfo sourceEvent : sourceDataList) {
            if (StringUtils.isBlank(sourceEvent.getEventIds())) {
                continue;
            }
            String[] eventIdStrs = sourceEvent.getEventIds().split(",");
            for (String eventIdStr : eventIdStrs) {
                String trimmedId = eventIdStr.trim();
                if (StringUtils.isBlank(trimmedId)) {
                    continue;
                }
                try {
                    Integer eventId = Integer.parseInt(trimmedId);
                    VNodeQualityEventInfo targetEvent = eventDataMap.get(eventId);

                    if (targetEvent != null) {
                        // 创建新对象避免引用问题
                        VNodeQualityEventInfo newEvent = createNewEventInfo(targetEvent);
                        newEvent.setId(sourceEvent.getId());
                        newEvent.setBizDataId(sourceEvent.getBizDataId());
                        resultList.add(newEvent);
                    }
                } catch (NumberFormatException e) {
                    logger.warn("Invalid event ID format: {}", trimmedId);
                }
            }
        }
    }*/

    // 创建新对象的方法
    private VNodeQualityEventInfo createNewEventInfo(VNodeQualityEventInfo original) {
        VNodeQualityEventInfo newEvent = new VNodeQualityEventInfo();
        // 复制所有必要属性
        BeanUtils.copyProperties(original, newEvent);
        return newEvent;
    }

    /**
     * 　* @description: 任务事件列表
     * 　* @param
     * 　* @return
     * 　* @author zoujian
     * 　* @date 2021/4/22 18:21
     */
    @Override
    public PageList<VTaskEventInfo> getTaskEventList(TaskEventListQuery taskEventListQuery) {
        PageList<VTaskEventInfo> pages = null;
        if (1 == taskEventListQuery.getType()) {
            pages = taskAnalysisHandleService.getTaskEventListTemp(taskEventListQuery, taskEventListQuery.getType());
        } else {
            pages = taskAnalysisHandleService.getTaskAlarmEventListTemp(taskEventListQuery, taskEventListQuery.getType());
        }
        // 这里的时长 durationOfTime 值，不能查询openGauss的时长，现在查询clickhouse。
        if (!CollectionUtils.isEmpty(pages)) {
            taskAnalysisHandleService.durationOfTimeHandle(taskEventListQuery, pages);
        }
        return pages;
    }

    @Override
    public void exportTaskEventList(TaskEventListQuery taskEventListQuery, HttpServletResponse response) throws IOException {
        TaskExcelExporter taskExcelExporter = new TaskExcelExporter(taskEventListQuery, response);
        taskExcelExporter.export();
    }

    public class TaskExcelExporter extends AbstractExcelExporter<TaskEventListQuery, PageList<VTaskEventInfo>> {

        TaskExcelExporter(TaskEventListQuery query, HttpServletResponse response) {
            super(query, response);
        }

        @Override
        public TaskEventListQuery prepareData(TaskEventListQuery entity) {
            entity.setPageNo(1);
            entity.setPageSize(10000);
            return entity;
        }

        @Override
        public PageList<VTaskEventInfo> queryData(TaskEventListQuery query) {
            return getTaskEventList(query);
        }

        @Override
        public List<? extends ExportEntity> afterData(PageList<VTaskEventInfo> entity) {
            TaskEventListQuery query = getQuery();
            Integer type = query.getType();
            List<ExportEntity> obj = new ArrayList<>();
            boolean isEmpty = false;
            if (type == 1) {
                if (!ObjectUtils.isEmpty(entity)) {
                    for (VTaskEventInfo record : entity) {
                        // 事件
                        TaskEventListExport taskEventExport = new TaskEventListExport();
                        taskEventExport.setStartTs(record.getStartTs());
                        taskEventExport.setDurationOfTime(record.getDurationOfTime());
                        taskEventExport.setLastActiveTs(record.getLastActiveTs());
                        taskEventExport.setEventType(record.getEventType());
                        taskEventExport.setTargeIp(record.getDestIp());
                        taskEventExport.setSuspectedFaultyNode(record.getPreFurthestIp() + "-" + record.getErrorIp());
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
                if (!ObjectUtils.isEmpty(entity)) {
                    for (VTaskEventInfo record : entity) {
                        // 故障
                        TaskFaultListExport taskFaultExport = new TaskFaultListExport();
                        taskFaultExport.setStartTs(record.getStartTs());
                        taskFaultExport.setDurationOfTime(record.getDurationOfTime());
                        taskFaultExport.setLastActiveTs(record.getLastActiveTs());
                        taskFaultExport.setEventType(record.getEventType());
                        taskFaultExport.setTargeIp(record.getDestIp());
                        taskFaultExport.setSuspectedFaultyNode(record.getPreFurthestIp() + "-" + record.getErrorIp());
                        taskFaultExport.setRecoveryType(record.getRecoveryType());
                        taskFaultExport.setStatus(record.getStatus());
                        taskFaultExport.setTaskType(ConfigTypeEnum.lable(record.getTaskType()));
                        obj.add(taskFaultExport);
                    }
                } else {
                    // 为空 放置一个空对象 防止excel导出异常
                    obj.add(new TaskFaultListExport());
                    isEmpty = true;
                }
            }
            if (!ObjectUtils.isEmpty(obj) && !isEmpty) {
                for (ExportEntity page1 : obj) {
                    if (page1 instanceof TaskFaultListExport) {
                        TaskFaultListExport page = (TaskFaultListExport) page1;
                        String status = page.getStatus();
                        if ("1".equals(status)) {
                            page.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                        } else if ("0".equals(status)) {
                            page.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                        } else {
                            page.setStatus("");
                        }
                        if (!ObjectUtils.isEmpty(page.getDurationOfTime())) {
                            page.setDurationTime(timeFormat(page.getDurationOfTime()));
                        }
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
                    } else if (page1 instanceof TaskEventListExport) {
                        TaskEventListExport page = (TaskEventListExport) page1;
                        String status = page.getStatus();
                        if ("1".equals(status)) {
                            page.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                        } else if ("0".equals(status)) {
                            page.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                        } else {
                            page.setStatus("");
                        }
                        if (!ObjectUtils.isEmpty(page.getDurationOfTime())) {
                            page.setDurationTime(timeFormat(page.getDurationOfTime()));
                        }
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
            if (entity.get(0) instanceof TaskEventListExport) {
                EasyExcel.write(response.getOutputStream(), TaskEventListExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage))
                        .sheet("Sheet 1")
                        .doWrite((Collection<?>) entity);
            } else if (entity.get(0) instanceof TaskFaultListExport) {
                EasyExcel.write(response.getOutputStream(), TaskFaultListExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite((Collection<?>) entity);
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

    @Override
    public List<VTaskRouteTopology> getRouteTopology(TaskAnalysisTopologyQuery taskAnalysisTopologyQuery, User user) {
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        long startB = System.currentTimeMillis();
        //处理是否是专线和专线运营商名称
        SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndOperatorNameMap(orgIds);
        logger.info("查询专线运营商数据耗时=" + (System.currentTimeMillis() - startB));
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>(12);
        Integer linkId = taskAnalysisTopologyQuery.getLinkId();
        Link link = this.taskAnalysisDao.getLinkById(linkId);
        if (link != null) {
            if (link.getUntrustNodes() != null) {
                String[] nodes = link.getUntrustNodes().split(",");
                for (String nodeIp : nodes) {
                    untrustNodes.put(nodeIp, true);
                }
            }
        }
        //获取拓扑图
        List<VTaskRouteTopology> linkGraphList = new LinkedList<>();
        long startBD = System.currentTimeMillis();
        LogEventRoute logEventRoute = taskAnalysisDao.getTopologyByTracertId(Integer.valueOf(taskAnalysisTopologyQuery.getLogTracertId()));
        logger.info("查询logEventRoute数据耗时=" + (System.currentTimeMillis() - startBD));
        if (null == logEventRoute) {
            return linkGraphList;
        }
        JSONArray jsonArray = JSON.parseArray(logEventRoute.getTraceData());
        //添加源ip
        //转换jsonArray
        List<TraceRouteData> traceList = jsonArray.stream().map(it -> JSONObject.toJavaObject((JSONObject) it, TraceRouteData.class)).collect(Collectors.toList());
        //查出节点别名
        List<String> ipAll = traceList.stream().map(TraceRouteData::getIp).collect(Collectors.toList());
        long startD = System.currentTimeMillis();
        if (StringUtils.isNotBlank(link.getDestIp())) {
            ipAll.add(link.getDestIp());
        }
        List<TopoNameIp> destNameIpList = getDeviceName(linkId, ipAll, orgIds);
        logger.info("查询目标ip名称数据耗时=" + (System.currentTimeMillis() - startD));
        // 查询虚拟节点
        TopoNameIp virtualNode = null;
        if (!CollectionUtils.isEmpty(ipAll)) {
            virtualNode = getVirtualNode(linkId, link.getDestIp(), orgIds);
        }
        long startC = System.currentTimeMillis();
        //处理设备类型
        Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(orgIds, ipAll, link.getDestIp());
        // 查询二层设的数据
        Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(linkId);
        logger.info("查询设备类型和二层设备数据耗时=" + (System.currentTimeMillis() - startC));
        String srcIp = link.getSourceIp();
        long startA = System.currentTimeMillis();
        String deviceName = getDeviceName(taskAnalysisTopologyQuery.getSourceIp(), destNameIpList);
        logger.info("查询设备名称数据耗时=" + (System.currentTimeMillis() - startA));
        linkGraphList.add(new VTaskRouteTopology(taskAnalysisTopologyQuery.getSourceIp(), "0.00", "0.00", 0, 0, 0, false, deviceName));// 添加源
        TraceRouteData traceRouteData = null;
        boolean isError = false;
        boolean isLastIpError = false;
        logger.info("查询详情数据耗时=" + (System.currentTimeMillis() - startB));
        long startBBB = System.currentTimeMillis();
        for (int i = 0, size = traceList.size(); i < size; i++) {

            traceRouteData = traceList.get(i);
            // 探针默认拼接在第一个位置
            if (size <= 2 && i == 0) {
                if (Objects.equals(srcIp, traceRouteData.getIp())) {
                    logger.info("一开始就中断了，核心程序那边拼接的采集器的IP，平台这边要去掉");
                    continue;
                }
            }
            VTaskRouteTopology linkGraph = null;
            linkGraph = new VTaskRouteTopology(null, String.format("%.2f", traceRouteData.getDelay()), String.format("%.2f", traceRouteData.getLose_rate() * 100), 0, 0, 0, untrustNodes.get(traceRouteData.getIp()) == null ? false : true, null);

            linkGraph.setIp1(traceRouteData.getIp());
            String devName = getDeviceName(traceRouteData.getIp(), destNameIpList);
            linkGraph.setDeviceName(devName);
            if (taskAnalysisTopologyQuery.getTaskType() != null && taskAnalysisTopologyQuery.getTaskType() == 3)
                linkGraph.setAvgLossValue(String.format("%.2f", traceRouteData.getLose_rate() * 100));
            SpecialDataMatchVo dataMatchVo =
                    specialDataMatchConfig.getDedicatedLineIdentification(i == 0 ? "" : traceList.get(i - 1).getIp(), traceRouteData.getIp());
            linkGraph.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
            linkGraph.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
            linkGraph.setSpecialId(dataMatchVo.toSpecialId());
            if (i > 0) {
                TraceRouteData prevTraceRouteData = traceList.get(i - 1);
                if (!CollectionUtils.isEmpty(linkDeviceTypeMap) && null != linkDeviceTypeMap.get(traceRouteData.getIp() + "_" + prevTraceRouteData.getIp())) {
                    linkGraph.setDeviceType(linkDeviceTypeMap.get(traceRouteData.getIp() + "_" + prevTraceRouteData.getIp()));
                    if (null != linkGraph.getDeviceType()) {
                        linkGraph.setTwoDeviceType(linkGraph.getDeviceType());
                    }
                }
            }

            // 设置虚线
            if (i == (size - 1)) {
                linkGraph.setDestType(link.getReachead());
            }
            //拓扑图中断颜色标记说明，路径（A-B-C-*/不可信-E）：
            //时延劣化type=4 或者 丢包劣化type=5 传给前端2
            //1、中断精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（前节点是*或者前节点是不可信）传给前端1
            //2、中断非精准定位（C-E中断）：-*/不可信-E标红色；type=3 &&（ttl!=1）传给前端3
            //3、中断非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7传给前端7
            if (traceRouteData.getType() == 3) {
                if (i > 0) {
                    TraceRouteData routeData = JSONObject.toJavaObject((JSONObject) jsonArray.get(i - 1), TraceRouteData.class);
                    if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
                        linkGraph.setIsBroken(3);
                        isError = true;
                    } else {
                        //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
                        linkGraph.setIsBroken(1);
                        isError = true;
                    }
                } else {
                    linkGraph.setIsBroken(1);
                    isError = true;
                }
            } else if (traceRouteData.getType() == 4 || traceRouteData.getType() == 5) {
                linkGraph.setIsBroken(2);
                isError = true;
            } else if (traceRouteData.getType() == 7) {
                linkGraph.setIsBroken(7);
                isError = true;
            } else if (traceRouteData.getType() == 12) {
                linkGraph.setSuspect(true);
            } else if (traceRouteData.getType() == 8) {
                // 中断 '*' 的标志
                linkGraph.setIsBroken(4);
                isError = true;
            } else if (traceRouteData.getType() == 9) {
                // 劣化的 '*' 的标志
                linkGraph.setIsBroken(2);
                isError = true;
            } else if (traceRouteData.getType() == 10) {
                // 中断是最后一个节点的情况
                linkGraph.setIsBroken(0);
                isLastIpError = true;
            }
            if (null == linkGraph.getDeviceType()) {
                if (null != deviceTypeMap.get(linkGraph.getIp1())) {
                    linkGraph.setDeviceType(deviceTypeMap.get(linkGraph.getIp1()));
                }
            }

            linkGraphList.add(linkGraph);
        }
        logger.info("查询节点时延丢包数据耗时=" + (System.currentTimeMillis() - startBBB));
        long startCCC = System.currentTimeMillis();
        if (traceRouteData != null && !link.getDestIp().equals(traceRouteData.getIp())) {// 如果最后一个点不是目的地，添加目的地节点
            VTaskRouteTopology linkGraph = getEventLinkGraphDelayOrLoss(taskAnalysisTopologyQuery, link.getDestIp(), link.getBizDataId(), link.getDataSource());
            logger.info("查询目标节点时延丢包数据耗时=" + (System.currentTimeMillis() - startCCC));
            if (linkGraph == null) {
                linkGraph = new VTaskRouteTopology(null, "", "", 0, 0, 0, false, null);
            }
            linkGraph.setIp1(link.getDestIp());
            long startDDD = System.currentTimeMillis();
//            String name = this.getDestDeviceName(linkId, link.getDestIp(), orgIds);
            String name = getDeviceName(taskAnalysisTopologyQuery.getDestIp(), destNameIpList);
            logger.info("查询目标节点设备名称数据耗时=" + (System.currentTimeMillis() - startDDD));
            linkGraph.setDeviceName(name);
            linkGraph.setIsBuquan(1);
            linkGraph.setDestType(link.getReachead());
            if (1 != link.getReachead() && !isError) {
                linkGraph.setIsBroken(7);
            } else if (1 == link.getReachead() && !isError && isLastIpError) {
                linkGraph.setIsBroken(1);
            }
            SpecialDataMatchVo dataMatchVo =
                    specialDataMatchConfig.getDedicatedLineIdentification(traceRouteData.getIp(), link.getDestIp());
            linkGraph.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
            linkGraph.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
            linkGraph.setSpecialId(dataMatchVo.toSpecialId());

            linkGraphList.add(linkGraph);// 添加目的节点
        }

        if (null != linkGraphList && linkGraphList.size() > 0) {
            for (int j = linkGraphList.size() - 1; j >= 0; j--) {
                if (("*").equals(linkGraphList.get(j).getIp1())) {
                    Integer isBroken = linkGraphList.get(j + 1).getIsBroken();
                    if (1 == isBroken) {
                        linkGraphList.get(j).setIsBroken(3);
                    } else {
                        linkGraphList.get(j).setIsBroken(isBroken);
                    }
                }
            }
        }
        logger.info("查询目标节点数据耗时=" + (System.currentTimeMillis() - startCCC));
        // 拼接上虚拟ip
        if (virtualNode != null) {
            // 拼接上虚拟
            // 目标节点,用于复制节点
            VTaskRouteTopology destIpTaskRouteTopology = linkGraphList.get(linkGraphList.size() - 1);
            VTaskRouteTopology taskRouteTopology = new VTaskRouteTopology();
            if (Objects.nonNull(destIpTaskRouteTopology)) {
                // 复制最后一个节点的数据
                BeanUtils.copyProperties(destIpTaskRouteTopology, taskRouteTopology);
                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                if (Objects.nonNull(destIpTaskRouteTopology.getIsBroken()) && destIpTaskRouteTopology.getIsBroken() == 1) {
                    destIpTaskRouteTopology.setIsBroken(3);
                    taskRouteTopology.setIsBroken(3);
                }
            }
            taskRouteTopology.setDeviceName(org.apache.commons.lang3.StringUtils.defaultIfBlank(virtualNode.getName(), ""));
            taskRouteTopology.setVirtualNode(StatusEnum.STATUS1.code());
            // 重置IP为 *
            taskRouteTopology.setIp1("*");
            taskRouteTopology.setIsSpecial(0);
            linkGraphList.add(linkGraphList.size() - 1, taskRouteTopology);
        }
        if (!CollectionUtils.isEmpty(linkGraphList)) {
            for (VTaskRouteTopology vTaskRouteTopology : linkGraphList) {
                vTaskRouteTopology.setShortIp1(vTaskRouteTopology.getIp1());
            }
            // 探针和第一个节点之间的专线匹配逻辑,判断下数据库长度，防止报错了。
            if (linkGraphList.size() >= FIGURE_2) {
                // 探针和第一个节点之间的专线匹配逻辑
                SpecialDataMatchVo dataMatchVo = specialDataMatchConfig.getDedicatedLineIdentification(linkGraphList.get(0).getIp1(), linkGraphList.get(1).getIp1());
                linkGraphList.get(1).setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                linkGraphList.get(1).setOperatorName(org.apache.commons.lang3.StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                linkGraphList.get(1).setSpecialId(dataMatchVo.toSpecialId());
            }

            VTaskRouteTopology vTaskRouteTopologyFirst = linkGraphList.get(0);
            if (null != vTaskRouteTopologyFirst) {
                vTaskRouteTopologyFirst.setIp1(link.getShowSourceIp());
            }
            VTaskRouteTopology vTaskRouteTopologyLast = linkGraphList.get(linkGraphList.size() - 1);
            if (null != vTaskRouteTopologyLast) {
                vTaskRouteTopologyLast.setIp1(link.getShowDestIp());
                vTaskRouteTopologyLast.setDeviceType(link.getDeviceType());
            }
        }
        if (null != link) {
            if (null != link.getReachead() && !CollectionUtils.isEmpty(linkGraphList)) {
                linkGraphList.get(linkGraphList.size() - 1).setReachead(link.getReachead());
            }
        }
        return linkGraphList;

    }

    /***
     *   查询匹配专线规则
     */
    @Override
    public PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules() {

        String pathDedicatedLineMatchRules = taskAnalysisDao.getPathDedicatedLineMatchRules();
        if (org.apache.commons.lang3.StringUtils.isBlank(pathDedicatedLineMatchRules)) {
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

    /**
     * 处理是否是专线和专线运营商名称
     *
     * @param orgIds
     * @return
     */
    private SpecialDataMatchConfig handleSpecialDataZIpAndOperatorNameMap(List<Integer> orgIds) {
        SpecialDataMatchConfig specialDataMatchConfig = new SpecialDataMatchConfig();

        Map<String, String> specialDataIpMap = new HashMap<>();
        PathDedicatedLineMatchRuleType type = queryPathDedicatedLineMatchRules();

        specialDataMatchConfig.setSpecialDataIpMap(specialDataIpMap);
        specialDataMatchConfig.setType(type);

        SpecialDataNameQuery specialDataNameQuery = new SpecialDataNameQuery();
        specialDataNameQuery.setOrgIds(orgIds);
        // 具体的查询方式参见：com.wdkj.plugs.specialdata.service.impl.SpecialDataOperatorAutoRefreshService
        List<EngineAlarmSpecialDataIpVo> specialDataList = taskAnalysisSpecialDataRestTemplateAware.findSpecialDataOperator(specialDataNameQuery);
//        List<SpecialData> specialDataList = trendService.getSpecialDataList(orgIds);

//        List<SpecialData> specialDataList = taskAnalysisDao.getSpecialData(orgIds);
        Map<String, String> operatorMap = new HashMap<>(10);
        operatorMap.put("0", "");
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                operatorMap.put(dataTable.getValue(), dataTable.getLable());
            }
        }
        String defaultOperator = operatorMap.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
        if (!CollectionUtils.isEmpty(specialDataList)) {

            specialDataList.forEach(specialData -> {

                String matchIp = specialData.getMatchIp(type);
                if (StringUtils.isNotBlank(matchIp)) {
                    String operatorName = "";
                    if (null != specialData.getOperator()) {
                        operatorName = operatorMap.getOrDefault(String.valueOf(specialData.getOperator()), defaultOperator);
                    }
                    specialDataIpMap.put(matchIp, operatorName);
                    specialDataMatchConfig.addSpecialDataIdMap(matchIp, operatorName, specialData.getId());
                }
            });
        }
        return specialDataMatchConfig;
    }

    /**
     * 处理获取设备类型
     *
     * @param orgIds
     * @return
     */
    private Map<String, Integer> handleDeviceTypeMap(List<Integer> orgIds, List<String> ipList, String destIp) {
        Map<String, Integer> deviceTypeMap = new HashMap<>();
        List<String> ipListAll = new ArrayList<>();
        if (!CollectionUtils.isEmpty(ipList)) {
            ipListAll.addAll(ipList);
        }
        if (StringUtils.isNotBlank(destIp)) {
            ipListAll.add(destIp);
        }
        List<Device> allDevice = taskAnalysisDao.finAllDeviceByOrgIds(orgIds, ipListAll);
        if (!CollectionUtils.isEmpty(allDevice)) {
//            deviceTypeMap = allDevice.stream().collect(Collectors.toMap(Device::getDeviceIp, Device::getDeviceType));
            for (Device device : allDevice) {
                deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
            }
            List<Integer> devIds = allDevice.stream().map(d -> d.getId()).collect(Collectors.toList());
            List<Device> snmpDevPortVos = taskAnalysisDao.finAllDeviceByDevIds(devIds, ipListAll);
            if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                for (Device device : snmpDevPortVos) {
                    if (null == deviceTypeMap.get(device.getDeviceIp())) {
                        deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                    }
                }
            }
        }
        return deviceTypeMap;
    }

    public String getDestDeviceName(Integer linkId, String ip, List<Integer> orgIds) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        query.setIp(ip);
        NodeIpDeviceName nodeIpDeviceName = taskAnalysisRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }

    /**
     * 路径拓扑图处理二层补全设备类型
     *
     * @param routeId
     * @return
     */
    private Map<String, Integer> handleLinkDeviceTypeMap(Integer routeId) {

        List<EngineLinkRouteResultPo> linkRoutePos = taskAnalysisDao.queryEngineLinkRouteResultDataByRouteId(routeId);
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return Collections.EMPTY_MAP;
        }

        Map<String, Integer> linkRouteIpMap = new LinkedHashMap<>();
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            linkRouteIpMap.putIfAbsent(linkRoutePo.getIp() + "_" + linkRoutePo.getCurrIp(), linkRoutePo.getDevId());
        }

        List<Device> devices = taskAnalysisDao.findDevicesByIds(linkRouteIpMap.values().stream().distinct().collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return Collections.EMPTY_MAP;
        }

        Map<String, Integer> linkDeviceTypeMap = new HashMap<>(12);

        Map<Integer, Integer> deviceDataCacheMap = new LinkedHashMap<>();
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });

        for (Map.Entry<String, Integer> entry : linkRouteIpMap.entrySet()) {
            Integer deviceType = deviceDataCacheMap.get(entry.getValue());
            if (Objects.nonNull(deviceType)) {
                linkDeviceTypeMap.put(entry.getKey(), deviceType);
            }
        }

        return linkDeviceTypeMap;
    }


    public VTaskRouteTopology getEventLinkGraphDelayOrLoss(TaskAnalysisTopologyQuery taskAnalysisTopologyQuery, String curIp, Integer bizDataId, Integer dataSource) {
        Map<String, Object> param = new HashMap<>(12);
        /*String tableName = DynamicTableContext.genTraceDataTableName(curIp, taskAnalysisTopologyQuery.getLinkId(), 3, false);*/
        String tableName = DynamicTableContext.genTraceDataTableName(bizDataId, taskAnalysisTopologyQuery.getLinkId(), dataSource);
        param.put("tableName", tableName);
        param.put("startTime", taskAnalysisTopologyQuery.getStartTime());
        param.put("endTime", taskAnalysisTopologyQuery.getEndTime());
        param.put("linkId", taskAnalysisTopologyQuery.getLinkId());
        param.put("curIp", curIp);
        param.put("createTs", taskAnalysisTopologyQuery.getCreateTs());
        return taskAnalysisClickMapper.getEventLinkGraphDelayOrLoss(param);
    }


    @Override
    public Map<String, Map<String, String>> getDevMap() {
        List<SnmpRepeat> snmpRepeatList = taskAnalysisDao.getSnmpReatInfo();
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

        List<Map<String, String>> dialconfigList = taskAnalysisDao.getDialConfig();
        for (Map<String, String> sysDialConfig : dialconfigList) {
            this.setDevMap(map, sysDialConfig);
        }

        return map;
    }

    private void setDevMap(Map<String, Map<String, String>> devMap, Map<String, String> devInfo) {
        Map<String, String> dev = devMap.get(devInfo.get("ip"));

        if (dev == null) {
            dev = new HashMap<>(12);
        }

        String dev_ip = dev.get("dev_ip");
        if (StringUtils.isEmpty(dev_ip)) {
            dev.put("dev_ip", StringUtils.isEmpty(devInfo.getOrDefault("dev_ip", "")) ? "" : devInfo.getOrDefault("dev_ip", ""));
        }
        if (StringUtils.isEmpty(dev.get(DEV))) {
            dev.put("dev", StringUtils.isEmpty(devInfo.getOrDefault("dev", "")) ? "" : devInfo.getOrDefault("dev", ""));
        }
        if (StringUtils.isEmpty(dev.get(NAME))) {
            dev.put("name", StringUtils.isEmpty(devInfo.getOrDefault("name", "")) ? "" : devInfo.getOrDefault("name", ""));
        }
        if (StringUtils.isEmpty(dev.get(FACTORY))) {
            dev.put("factory", StringUtils.isEmpty(devInfo.getOrDefault("factory", "")) ? "" : devInfo.getOrDefault("factory", ""));
        }
        if (StringUtils.isEmpty(dev.get(PORT))) {
            dev.put("port", StringUtils.isEmpty(devInfo.getOrDefault("port", "")) ? "" : devInfo.getOrDefault("port", ""));
        }
        devMap.put(devInfo.get("ip"), dev);

    }

    //获取节点名称集合
    @Override
    public Map<String, BizIpRPort> getNodesNameMap() {
        List<BizIpRPort> specialNodeNameList = taskAnalysisDao.getNodesName();
        Map<String, BizIpRPort> nodesNameMapNew = new HashMap<>(12);
        specialNodeNameList.forEach(nodeNameMap -> {
            if (nodeNameMap != null) {
                nodesNameMapNew.put(nodeNameMap.getIp(), nodeNameMap);
            }
        });
        return nodesNameMapNew;
    }

    private String getDeviceName(String ip, List<TopoNameIp> destNameList) {
        Optional<TopoNameIp> destOp = destNameList.stream().filter(it -> it.getIp().equals(ip)).findFirst();
        String destName = "";
        if (destOp.isPresent()) {
            destName = destOp.get().getName();
        }
        if (StringUtils.isNotEmpty(destName)) {
            return destName;
        }
        return "";
    }

    @Override
    public String getDeviceName(Integer linkId, String ip, List<Integer> orgIds) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        query.setIp(ip);
        NodeIpDeviceName nodeIpDeviceName = taskAnalysisRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }

    @Override
    public List<TopoNameIp> getDeviceName(Integer linkId, List<String> ipAll, List<Integer> orgIds) {
        // 查询设备名称
        BatchNodeIpDeviceNameQuery deviceNameQuery = new BatchNodeIpDeviceNameQuery();
        deviceNameQuery.setLinkId(linkId);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIpAll(ipAll);
        List<NodeIpDeviceName> nodeIpDeviceNames = taskAnalysisRestTemplateAware.postBatch(deviceNameQuery);
        if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
            return nodeIpDeviceNames.stream().map(nodeIpDeviceName -> {
                TopoNameIp topoNameIp = new TopoNameIp();
                topoNameIp.setIp(nodeIpDeviceName.getIp());
                topoNameIp.setName(nodeIpDeviceName.getDeviceName());
                return topoNameIp;
            }).collect(Collectors.toList());
        }
        return Collections.EMPTY_LIST;

    }


    @Override
    public TopoNameIp getVirtualNode(Integer linkId, String ip, List<Integer> orgIds) {
        // 查询设备名称
        VirtualHostNodeQuery deviceNameQuery = new VirtualHostNodeQuery();
        deviceNameQuery.setLinkId(linkId);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIps(Lists.newArrayList(ip));
        NodeIpDeviceName nodeIpDeviceNames = taskAnalysisRestTemplateAware.postVirtualNode(deviceNameQuery);
        if (Objects.nonNull(nodeIpDeviceNames)) {
            TopoNameIp topoNameIp = new TopoNameIp();
            topoNameIp.setIp(nodeIpDeviceNames.getIp());
            topoNameIp.setName(nodeIpDeviceNames.getDeviceName());
            return topoNameIp;
        }
        return null;

    }

}
