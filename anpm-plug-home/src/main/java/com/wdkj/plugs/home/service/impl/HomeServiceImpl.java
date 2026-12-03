package com.wdkj.plugs.home.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.home.dao.click.IHomeClickDao;
import com.wdkj.plugs.home.dao.click.IHomeClickOptimizationDao;
import com.wdkj.plugs.home.dao.click.IHomeClickRelayDao;
import com.wdkj.plugs.home.dao.mysql.IHomeDao;
import com.wdkj.plugs.home.dao.mysql.IHomeOptimizationDao;
import com.wdkj.plugs.home.dao.mysql.IHomeRelayDao;
import com.wdkj.plugs.home.handle.HomeServiceHandle;
import com.wdkj.plugs.home.service.IHomeService;
import com.wdkj.plugs.model.bo.FrameComponentQuery;
import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.bo.TaskFaultIndicatorsQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import com.wdkj.plugs.model.po.device.DeviceGroupPO;
import com.wdkj.plugs.model.vo.ComponentTaskGroupEnsureData;
import com.wdkj.plugs.model.vo.DashboardComponentTaskGroupVo;
import com.wdkj.plugs.model.vo.DashboardFrameComponentDetail;
import com.wdkj.plugs.model.vo.VNodeDegraInfo;
import com.wdkj.plugs.model.vo.dashboard.DashboardEngineAlarmVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;

@Service("homeService")
public class HomeServiceImpl implements IHomeService {
    private static Logger logger = LoggerFactory.getLogger(HomeServiceImpl.class);
    @Autowired
    private LocaleMessage localeMessage;
    @Autowired
    private IHomeDao homeDao;
    @Autowired
    private IHomeClickDao homeClickDao;
    @Autowired
    private IHomeOptimizationDao homeOptimizationDao;
    @Autowired
    private IHomeClickOptimizationDao homeClickOptimizationDao;
    @Autowired
    private IHomeRelayDao homeRelayDao;
    @Autowired
    private IHomeClickRelayDao homeClickRelayDao;
    @Resource
    private HomeServiceHandle homeServiceHandle;

    @Autowired
    private RedisUtil redisUtil;
    // 专线ip
    private static List<String> specialIpList = new ArrayList<>();
    // 中继ip
    private static List<String> relayIpList = new ArrayList<>();
    // ip、client对应关系
    private static Map<String, Map<String, String>> ipClientMap = new HashMap<>(12);

    // ip查询日期（天）
    private static int QUERYDAY = 0;

    final Integer brokenType = 1;//中断
    final Integer degradationType = 2;//劣化

    //数据缓存过期时间过期时间 半个小时=60000*30
    @Value("${dataCacheRefreshExpirationTime: 1800000}")
    private Integer dataCacheRefreshExpirationTime;

    @Override
    public Map<String, Map<String, Long>> getLinkPercent(HomeQuery homeQuery) throws Exception {
        Map<String, Map<String, Long>> result = new HashMap<>(12);
        // 处理查询时间,最近30天
        Map<String, Long> map = new HashMap<>(12);
        final Integer brokenType = 1;
        final Integer degradationType = 2;
        int routeAuthority = 1;
        if (routeAuthority > 0) {
            //查询总数
            List<Integer> tasksAll = homeDao.getTaskNumberAll(homeQuery);
            map.put("linkNum", tasksAll == null ? 0L : tasksAll.size());
            //当前任务数
            List<Integer> tasks = homeDao.getTaskNumber(homeQuery);
            if (tasks == null || tasks.size() == 0) {
                map.put("interrupt", 0L);
                map.put("degradation", 0L);
                map.put("normal", 0L);
                result.put("route", map);
                return result;
            }
            //中断任务数
            Integer brokenNum = homeClickDao.getBrokenOrDegradTaskNum(homeQuery, tasks, brokenType);
            map.put("interrupt", brokenNum == null ? 0L : brokenNum);
            //劣化任务数量
            Integer degradationNum = homeClickDao.getBrokenOrDegradTaskNum(homeQuery, tasks, degradationType);
            map.put("degradation", degradationNum == null ? 0L : degradationNum);

            Integer errorTaskNum = homeClickDao.getBrokenOrDegradTaskNum(homeQuery, tasks, null);
            map.put("normal", (tasks.size() - errorTaskNum) < 0 ? 0L : (tasks.size() - errorTaskNum));
            result.put("route", map);
        }
        return result;
    }

    @Override
    public Map<String, Map<String, Long>> getSpecialPercent(HomeQuery homeQuery) throws Exception {
        Map<String, Map<String, Long>> result = new HashMap<>(12);
        // 获取专线总数
        Map<String, Long> map = new HashMap<>(12);
        String snmpDayTableName = "d_data"; //DynamicTableContext.genTraceDataTableName("0.0.0.0", 0, 0);
        homeQuery.setTraceDayTableName(snmpDayTableName);
        Integer totalNum = homeOptimizationDao.getSpecNumber(homeQuery);
        map.put("linkNum", totalNum == null ? 0L : totalNum);
        if (totalNum == null) {
            map.put("interrupt", 0L);
            map.put("degradation", 0L);
            map.put("normal", 0L);
            result.put("special", map);
            return result;
        }
        //按条件查询专线id
        List<Integer> specialIds = homeOptimizationDao.getSpecialId(homeQuery);
        Integer brokenNum = 0, degradationNum = 0, errorTaskNum = 0;
        if (specialIds.size() > 0) {
            brokenNum = homeClickOptimizationDao.getFaultBrokenSpecNum(specialIds, homeQuery);
            degradationNum = homeClickOptimizationDao.getFaultDegradationSpecNum(specialIds, homeQuery);
            errorTaskNum = homeClickOptimizationDao.getFaultErrorSpecNum(specialIds, homeQuery);
        }
        map.put("interrupt", brokenNum == null ? 0L : brokenNum);
        map.put("degradation", degradationNum == null ? 0L : degradationNum);
        int num = specialIds == null ? 0 : specialIds.size();
        map.put("normal", (num - errorTaskNum) < 0 ? 0L : (num - errorTaskNum));
        result.put("special", map);
        return result;
    }

    @Override
    public Map<String, Map<String, Long>> getRelayPercent(HomeQuery homeQuery) throws Exception {
        Map<String, Map<String, Long>> result = new HashMap<>(12);
        // 处理查询时间,最近30天
        Map<String, Long> map = new HashMap<>(12);
        int relayAuthority = 1; //homeDao.getAuthorityByFnId(roleId, 5);
        final Integer brokenType = 1;
        final Integer degradationType = 2;//统计图
        if (relayAuthority > 0) {
            //所有任务数
            List<Integer> snmps = homeRelayDao.getSnmpNumber(homeQuery);
            map.put("linkNum", snmps == null ? 0L : snmps.size());
            //当前时间任务数，用于计算当前正常任务
            Integer snmpsBydate = homeRelayDao.getSnmpNumberByDate(homeQuery);
            if (snmps == null || snmps.size() == 0) {
                map.put("interrupt", 0L);
                map.put("degradation", 0L);
                map.put("normal", 0L);
                result.put("relay", map);
                return result;
            }
            //中断任务数量
            Integer brokenNum = homeClickRelayDao.getBrokenOrDegradTaskNum(homeQuery, snmps, brokenType);
            map.put("interrupt", brokenNum == null ? 0L : brokenNum);
            //劣化任务数量
            Integer degradationNum = homeClickRelayDao.getBrokenOrDegradTaskNum(homeQuery, snmps, degradationType);
            map.put("degradation", degradationNum == null ? 0L : degradationNum);
            //非正常任务数量
            Integer errorTaskNum = homeClickRelayDao.getBrokenOrDegradTaskNum(homeQuery, snmps, null);
            int normal = snmpsBydate - errorTaskNum;
            map.put("normal", normal < 0 ? 0L : normal);
            result.put("relay", map);
        }
        return result;
    }


    @Override
    public List<Map<String, Object>> getLinkFaultTrend(HomeQuery param,Boolean saveCache) throws Exception {
        List<Map<String, Object>> resultList = new LinkedList();
        Map<String, Object> resultMap = new HashMap<>(12);
        // 设置当前日期为结束日期
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
        String dateTime = format.format(date);
        param.setEndTime(dateTime);

        // 获取前30天日期
        String startTime = DateUtil.getAddOfSubDate(dateTime, 3, -30);
        // 获取开始和结束的日期集合
        List<String> dateList = DateUtil.getDateList(startTime, dateTime);
        // 当前日期减去30天作为开始日期
        param.setStartTime(startTime);
        // get function authority
        List<Map<String, Object>> result = new LinkedList<>();

        ComponentGroup componentGroup = getTaskIdByComponentGroupIds(param);
        param.setTaskIds(componentGroup.getTaskIds());
        param.setGroupIds(componentGroup.getGroupIds());
        // 默认查询 每日新增告警数
        Integer alarmStatisticsType = componentGroup.getAlarmStatisticsType();

        List<Map<String, Object>> linkListAll = Lists.newArrayList();
        String cacheKey = CacheKeyGenerator.generateFaultListKey("getLinkFaultTrend", param, alarmStatisticsType);
        Object redisData = redisUtil.getCompressed(cacheKey);
        if (alarmStatisticsType == StatusEnum.STATUS1.code()) {
            //查询所有告警数据
            // 每日新增告警数
            if(!saveCache && null != redisData){
                linkListAll = ObjectConvertToVarietyUtil.convertListToMap(redisData);
            }else{
                try {
                    List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnCountAll(param);
                    redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                    logger.info("异步缓存数据成功，key: {}", cacheKey);
                } catch (Exception e) {
                    logger.error("异步缓存数据失败，key: {}", cacheKey, e);
                }
            }
            /*linkListAll = homeServiceHandle.getLinkWarnCountAll(param);*/

        } else if (alarmStatisticsType == StatusEnum.STATUS2.code()) {
            if(!saveCache && null != redisData){
                linkListAll = ObjectConvertToVarietyUtil.convertListToMap(redisData);
            }else{
                try {
                    List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);
                    redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                    logger.info("异步缓存数据成功，key: {}", cacheKey);
                } catch (Exception e) {
                    logger.error("异步缓存数据失败，key: {}", cacheKey, e);
                }
            }
            // 每日发生告警对象数
            /*linkListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);*/
        }
        // 查询中断警告
        param.setFaultType(1);
//        List<Map<String, Object>> specialInterruptSnmpList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> specialInterruptSnmpList = linkListAll.stream().filter(sp -> null != sp.get("alarmType") && 1 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, dateList, specialInterruptSnmpList);

        // 查询时延劣化警告
        param.setFaultType(2);
//        List<Map<String, Object>> specialDegrSnmpList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> specialDegrSnmpList = linkListAll.stream().filter(sp -> null != sp.get("alarmType") && 2 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, specialDegrSnmpList, "degrCount");
        // 查询丢包劣化警告

        param.setFaultType(3);
//        List<Map<String, Object>> specialLossDegrSnmpList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> specialLossDegrSnmpList = linkListAll.stream().filter(sp -> null != sp.get("alarmType") && 3 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, specialLossDegrSnmpList, "lossDegrCount");

        resultMap.put("id", 1);
        resultMap.put("title", localeMessage.getMessage("home.dialTest"));
        resultMap.put("data", result);
        resultList.add(resultMap);

        return resultList;
    }

    private void handleAsyncCacheLinkWarnCount(HomeQuery param, String cacheKey) {
        // 异步缓存（不影响主流程）
        CompletableFuture.runAsync(() -> {
            try {
                List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnCountAll(param);
                redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                logger.info("异步缓存数据成功，key: {}", cacheKey);
            } catch (Exception e) {
                logger.error("异步缓存数据失败，key: {}", cacheKey, e);
            }
        });
    }

    private void handleAsyncCacheLinkWarnTaskCount(HomeQuery param, String cacheKey) {
        // 异步缓存（不影响主流程）
        CompletableFuture.runAsync(() -> {
            try {
                List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);
                redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                logger.info("异步缓存数据成功，key: {}", cacheKey);
            } catch (Exception e) {
                logger.error("异步缓存数据失败，key: {}", cacheKey, e);
            }
        });
    }

    @Override
    public List<Map<String, Object>> getSpecialFaultTrend(HomeQuery param,Boolean saveCache) throws Exception {
        List<Map<String, Object>> resultList = new LinkedList<>();
        Map<String, Object> resultMap = new HashMap<>(12);
        // 设置当前日期为结束日期
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
        String dateTime = format.format(date);
        param.setEndTime(dateTime);

        // 获取前30天日期
        String startTime = DateUtil.getAddOfSubDate(dateTime, 3, -30);
        // 获取开始和结束的日期集合
        List<String> dateList = DateUtil.getDateList(startTime, dateTime);
        // 当前日期减去30天作为开始日期
        param.setStartTime(startTime);
        // get function authority
        List<Map<String, Object>> result = new LinkedList<>();

        ComponentGroup componentGroup = getSpecialTaskIdByComponentGroupIds(param);
        param.setTaskIds(componentGroup.getTaskIds());
        param.setGroupIds(componentGroup.getGroupIds());
        // 默认查询 每日新增告警数
        Integer alarmStatisticsType = componentGroup.getAlarmStatisticsType();

        String cacheKey = CacheKeyGenerator.generateFaultListKey("getSpecialFaultTrend", param, alarmStatisticsType);
        Object redisData = redisUtil.getCompressed(cacheKey);
        List<Map<String, Object>> specialListAll = Lists.newArrayList();
        if (alarmStatisticsType == StatusEnum.STATUS1.code()) {
            //查询所有告警数据
            // 每日新增告警数
            if(!saveCache && null != redisData){
                specialListAll = ObjectConvertToVarietyUtil.convertListToMap(redisData);
            }else{
                try {
                    List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnCountAll(param);
                    redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                    logger.info("异步缓存数据成功，key: {}", cacheKey);
                } catch (Exception e) {
                    logger.error("异步缓存数据失败，key: {}", cacheKey, e);
                }
            }
            /*specialListAll = homeServiceHandle.getLinkWarnCountAll(param);*/

        } else if (alarmStatisticsType == StatusEnum.STATUS2.code()) {
            if(!saveCache && null != redisData){
                specialListAll = ObjectConvertToVarietyUtil.convertListToMap(redisData);
            }else{
                try {
                    List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);
                    redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                    logger.info("异步缓存数据成功，key: {}", cacheKey);
                } catch (Exception e) {
                    logger.error("异步缓存数据失败，key: {}", cacheKey, e);
                }
            }
            // 每日发生告警对象数
            /*specialListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);*/
        }
        //查询所有告警数据
//        List<Map<String, Object>> specialListAll = homeDao.getLinkWarnCountAll(param);
        // 查询中断警告
        param.setFaultType(1);
//        List<Map<String, Object>> specialInterruptSnmpList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> specialInterruptSnmpList = specialListAll.stream().filter(sp -> null != sp.get("alarmType") && 1 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, dateList, specialInterruptSnmpList);
        // 查询时延劣化警告

        param.setFaultType(2);
//        List<Map<String, Object>> specialDegrSnmpList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> specialDegrSnmpList = specialListAll.stream().filter(sp -> null != sp.get("alarmType") && 2 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, specialDegrSnmpList, "degrCount");
        // 查询丢包劣化警告

        param.setFaultType(3);
//        List<Map<String, Object>> specialLossDegrSnmpList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> specialLossDegrSnmpList = specialListAll.stream().filter(sp -> null != sp.get("alarmType") && 3 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, specialLossDegrSnmpList, "lossDegrCount");

        // 劣化
//        param.setFaultType(4);
//        List<Map<String, Object>> speciallossDegrTotalSnmpList = homeDao.getLinkWarnCount(param);
//        getTrendResult(result, speciallossDegrTotalSnmpList, "lossDegrTotalCount");

        resultMap = new HashMap<>(12);
        resultMap.put("id", 2);
        resultMap.put("title", localeMessage.getMessage("alarmList.dedicatedLine"));
        resultMap.put("data", result);
        resultList.add(resultMap);

        return resultList;
    }

    @Override
    public List<Map<String, Object>> getRelayFaultTrend(HomeQuery param,Boolean saveCache) throws Exception {
        List<Map<String, Object>> resultList = new LinkedList<>();
        Map<String, Object> resultMap = new HashMap<>(12);
        // 设置当前日期为结束日期
        Date date = new Date();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd");
        String dateTime = format.format(date);
        param.setEndTime(dateTime);

        // 获取前30天日期
        String startTime = DateUtil.getAddOfSubDate(dateTime, 3, -30);
        // 获取开始和结束的日期集合
        List<String> dateList = DateUtil.getDateList(startTime, dateTime);
        // 当前日期减去30天作为开始日期
        param.setStartTime(startTime);
        // 查询中断警告
        List<Map<String, Object>> result = new LinkedList<>();

        ComponentGroup componentGroup = getSnmpTaskIdByComponentGroupIds(param);
        param.setTaskIds(componentGroup.getTaskIds());
        param.setGroupIds(componentGroup.getGroupIds());
        // 默认查询 每日新增告警数
        Integer alarmStatisticsType = componentGroup.getAlarmStatisticsType();
        String cacheKey = CacheKeyGenerator.generateFaultListKey("getRelayFaultTrend", param, alarmStatisticsType);
        Object redisData = redisUtil.getCompressed(cacheKey);
        List<Map<String, Object>> relayListAll = Lists.newArrayList();
        if (alarmStatisticsType == StatusEnum.STATUS1.code()) {
            //查询所有告警数据
            // 每日新增告警数
            if(!saveCache && null != redisData){
                relayListAll = ObjectConvertToVarietyUtil.convertListToMap(redisData);
            }else{
                try {
                    List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnCountAll(param);
                    redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                    logger.info("异步缓存数据成功，key: {}", cacheKey);
                } catch (Exception e) {
                    logger.error("异步缓存数据失败，key: {}", cacheKey, e);
                }
            }
            /*relayListAll = homeServiceHandle.getLinkWarnCountAll(param);*/
        } else if (alarmStatisticsType == StatusEnum.STATUS2.code()) {
            // 每日发生告警对象数
            if(!saveCache && null != redisData){
                relayListAll = ObjectConvertToVarietyUtil.convertListToMap(redisData);
            }else{
                try {
                    List<Map<String, Object>> cacheListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);
                    redisUtil.saveRedisData(cacheKey, cacheListAll, dataCacheRefreshExpirationTime);
                    logger.info("异步缓存数据成功，key: {}", cacheKey);
                } catch (Exception e) {
                    logger.error("异步缓存数据失败，key: {}", cacheKey, e);
                }
            }
            /*relayListAll = homeServiceHandle.getLinkWarnTaskCountAll(param);*/
        }

        //查询所有告警数据
//        List<Map<String, Object>> relayListAll = homeDao.getLinkWarnCountAll(param);
        param.setFaultType(1);
//        List<Map<String, Object>> relayInterruptList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> relayInterruptList = relayListAll.stream().filter(sp -> null != sp.get("alarmType") && 1 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, dateList, relayInterruptList);
        // 查询时延劣化警告
        param.setFaultType(2);
//        List<Map<String, Object>> relayDegrList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> relayDegrList = relayListAll.stream().filter(sp -> null != sp.get("alarmType") && 2 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, relayDegrList, "degrCount");
        // 查询丢包劣化警告
        param.setFaultType(3);
//        List<Map<String, Object>> relayLossDegrList = homeDao.getLinkWarnCount(param);
        List<Map<String, Object>> relayLossDegrList = relayListAll.stream().filter(sp -> null != sp.get("alarmType") && 3 == Integer.parseInt(String.valueOf(sp.get("alarmType")))).collect(Collectors.toList());
        getTrendResult(result, relayLossDegrList, "lossDegrCount");

        // 劣化
//        param.setFaultType(4);
//        List<Map<String, Object>> relayLossDegrTotalList = homeDao.getLinkWarnCount(param);
//        getTrendResult(result, relayLossDegrTotalList, "lossDegrTotalCount");

        resultMap = new HashMap<>(12);
        resultMap.put("id", 3);
        resultMap.put("title", localeMessage.getMessage("home.relay"));
        resultMap.put("data", result);
        resultList.add(resultMap);

        return resultList;
    }

    /**
     * 封装中断告警数
     *
     * @param dateList
     * @param interruptList
     * @Return void
     * @date 2020/2/10
     */
    private void getTrendResult(List<Map<String, Object>> result, List<String> dateList,
                                List<Map<String, Object>> interruptList) {
        boolean flag = false;
        if (interruptList == null) {
            interruptList = new ArrayList<>();
        }
        for (String date : dateList) {
            Map<String, Object> map = new HashMap<>(12);
            map.put("date", date);

            for (Map<String, Object> iMap : interruptList) {
                if (date.equals(String.valueOf(iMap.get("date")))) {
                    Integer faultCountTemp = null != map.get("interruptCount") ? Integer.parseInt(String.valueOf(map.get("interruptCount"))) : null;
                    Integer faultCountReal = null != iMap.get("faultCount") ? Integer.parseInt(String.valueOf(iMap.get("faultCount"))) : 0;
                    if (null != faultCountTemp) {
                        faultCountReal = faultCountTemp + Integer.parseInt(String.valueOf(iMap.get("faultCount")));
                    }
//                    map.put("interruptCount", iMap.get("faultCount"));
                    map.put("interruptCount", faultCountReal);
                    flag = true;
//                    break;
                }
            }
            if (!flag) {
                map.put("interruptCount", null);
            }
            flag = false;
            result.add(map);
        }
    }

    /**
     * 封装时延劣化与丢包劣化告警数
     *
     * @param result
     * @param queryResult
     * @param field
     * @Return java.util.List<java.util.Map < java.lang.String, java.lang.Object>>
     * @date 2020/2/10
     */
    private void getTrendResult(List<Map<String, Object>> result, List<Map<String, Object>> queryResult, String field) {
        boolean flag = false;
        if (queryResult == null) {
            queryResult = new ArrayList<>();
        }
        for (Map<String, Object> map : result) {
            String date = String.valueOf(map.get("date"));
            for (Map<String, Object> qMap : queryResult) {
                if (date.equals(String.valueOf(qMap.get("date")))) {
                    Integer faultCountTemp = null != map.get(field) ? Integer.parseInt(String.valueOf(map.get(field))) : null;
                    Integer faultCountReal = null != qMap.get("faultCount") ? Integer.parseInt(String.valueOf(qMap.get("faultCount"))) : 0;
                    if (null != faultCountTemp) {
                        faultCountReal = faultCountTemp + Integer.parseInt(String.valueOf(qMap.get("faultCount")));
                    }
//                    map.put(field, qMap.get("faultCount"));
                    map.put(field, faultCountReal);
                    flag = true;
//                    break;
                }
            }
            if (!flag) {
                map.put(field, null);
            }
            flag = false;
        }
    }

    /**
     * @description: 获取节点质差信息 @param @return @author zoujian @date 2020/8/26 19:26
     */
    @Override
    public List<VNodeDegraInfo> getNodeDegradationInfo(HomeQuery homeQuery) throws Exception {
        List<VNodeDegraInfo> resultList = new ArrayList<>();
        DateTimeFormatter dtf = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        Map<String, VNodeDegraInfo> nodeDegradationInfoMap = new HashMap<>(12);
        List<String> specialIpList = getSpecialIpList();
        List<String> relayIpList = getRelayIpList();
        //Map<String, Map<String, String>> ipClientMap = getIpClientMap();
        //Map<String, String> nodesNameMap = nodesService.getNodesNameMap();
        // get function authority
        int routeAuthority = 1;
        int relayAuthority = 1;
        //查暂停的任务链路id
        String linkIds = homeDao.getPauseLinkId();
        homeQuery.setLinkIds(linkIds);
        // 获取节点中断信息
        List<VNodeDegraInfo> brokenList = homeDao.getNodesBrokenInfo(homeQuery);
        if (routeAuthority == 0) {
            brokenList = brokenList.stream().filter(nodeInfo -> specialIpList.contains(nodeInfo.getNodeIp())
                    || relayIpList.contains(nodeInfo.getNodeIp())).collect(Collectors.toList());
        }
        if (relayAuthority == 0) {
            brokenList = brokenList.stream().filter(nodeInfo -> !relayIpList.contains(nodeInfo.getNodeIp()))
                    .collect(Collectors.toList());
        }
        brokenList.forEach(nodeDegradationInfo ->
        {
            String ip = nodeDegradationInfo.getNodeIp();
            if (specialIpList.contains(ip)) {
                nodeDegradationInfo.setNodeType(localeMessage.getMessage("alarmList.dedicatedLine"));
            } else if (relayIpList.contains(ip)) {
                nodeDegradationInfo.setNodeType(localeMessage.getMessage("home.relay"));
            } else {
                nodeDegradationInfo.setNodeType("--");
            }

            nodeDegradationInfoMap.put(nodeDegradationInfo.getNodeIp(), nodeDegradationInfo);
        });
        // 获取节点劣化信息
        List<VNodeDegraInfo> degradationInfoList = homeDao.getNodesDegradationInfo(homeQuery);
        if (routeAuthority == 0) {
            degradationInfoList = degradationInfoList.stream()
                    .filter(nodeInfo -> specialIpList.contains(nodeInfo.getNodeIp())
                            || relayIpList.contains(nodeInfo.getNodeIp()))
                    .collect(Collectors.toList());
        }
        if (relayAuthority == 0) {
            degradationInfoList = degradationInfoList.stream()
                    .filter(nodeInfo -> !relayIpList.contains(nodeInfo.getNodeIp())).collect(Collectors.toList());
        }
        degradationInfoList.forEach(nodeDegradationInfo ->
        {
            String ip = nodeDegradationInfo.getNodeIp();
            if (nodeDegradationInfoMap.containsKey(ip)) {
                VNodeDegraInfo oldNodeDegradation = nodeDegradationInfoMap.get(ip);
                oldNodeDegradation.setDegradationTimes(oldNodeDegradation.getDegradationTimes() + 1);
                if (StringUtils.isEmpty(oldNodeDegradation.getEndTime())) {
                    oldNodeDegradation.setDegradationDuration(nodeDegradationInfo.getDegradationDuration());
                    oldNodeDegradation.setEndTime(nodeDegradationInfo.getEndTime());
                } else {
                    LocalDateTime endTimeLdt = LocalDateTime.parse(oldNodeDegradation.getEndTime(), dtf);
                    LocalDateTime nextEndTimeLdt = LocalDateTime.parse(nodeDegradationInfo.getEndTime(), dtf);
                    LocalDateTime nextStartTimeLdt = LocalDateTime.parse(nodeDegradationInfo.getStartTime(), dtf);
                    if (nextStartTimeLdt.isBefore(endTimeLdt)) {
                        if (nextEndTimeLdt.isAfter(endTimeLdt)) {
                            Duration intersectDuration = Duration.between(endTimeLdt, nextEndTimeLdt);
                            oldNodeDegradation.setDegradationDuration(
                                    oldNodeDegradation.getDegradationDuration() + intersectDuration.getSeconds());
                            oldNodeDegradation.setEndTime(nodeDegradationInfo.getEndTime());
                            nodeDegradationInfoMap.put(ip, oldNodeDegradation);
                        }
                    } else {
                        oldNodeDegradation.setDegradationDuration(oldNodeDegradation.getDegradationDuration()
                                + nodeDegradationInfo.getDegradationDuration());
                        // move to next node
                        oldNodeDegradation.setEndTime(nodeDegradationInfo.getEndTime());
                        nodeDegradationInfoMap.put(ip, oldNodeDegradation);
                    }
                }
            } else {
                if (specialIpList.contains(ip)) {
                    nodeDegradationInfo.setNodeType(localeMessage.getMessage("alarmList.dedicatedLine"));
                } else if (relayIpList.contains(ip)) {
                    nodeDegradationInfo.setNodeType(localeMessage.getMessage("home.relay"));
                } else {
                    nodeDegradationInfo.setNodeType("--");
                }

                nodeDegradationInfoMap.put(nodeDegradationInfo.getNodeIp(), nodeDegradationInfo);
            }
        });
        nodeDegradationInfoMap.forEach((key, value) ->
        {
            resultList.add(value);
        });

        return resultList;
    }

    // 获取专线ip

    public List<String> getSpecialIpList() {
        initIpList();
        return specialIpList;
    }
    // 获取中继ip

    public List<String> getRelayIpList() {
        initIpList();
        return relayIpList;
    }
    // 初始化ip集合

    public void initIpList() {
        Calendar calendar = Calendar.getInstance();
        int day = calendar.get(Calendar.DAY_OF_MONTH);
        synchronized (this) {
            if (QUERYDAY != day) {
                specialIpList = new ArrayList<>();
                specialIpList = homeOptimizationDao.getSpecialAZIp();
                relayIpList = new ArrayList<>();
                relayIpList = homeRelayDao.getRelaySrcAndDestIp();
                ipClientMap = new HashMap<>(12);
                List<Map<String, String>> ipClientIdList = homeDao.getNodeIpClientId();
                ipClientIdList.forEach(data ->
                {
                    try {
                        Map<String, String> client = new HashMap<>(12);
                        client.put("clientId", String.valueOf(null != data.get("clientId") ? data.get("clientId") : ""));
                        client.put("clientName", data.get("clientName"));
                        ipClientMap.put(data.get("ip"), client);
                    } catch (Exception e) {
                        // TODO Auto-generated catch block
                        e.printStackTrace();
                    }
                });
                QUERYDAY = day;
            }
        }

    }

    /**
     * 拨测任务统计分析图
     */
    /*@Override
    public Map<String, Object> getProbeTaskPercent(HomeQuery homeQuery) {
        Map<String, Object> map = new HashMap<>(12);
        Integer errorTaskNum = 0;//不正常数量
        Integer brokenNum = 0;//实时中断任务数
        Integer degradationNum = 0;//实时劣化任务数量
        Integer unTaskNum = 0;//未知状态数量
        Object brokenRate = "0.00";//中断占用率
        Object degradationRate = "0.00";//劣化占用率
        Object unStatusRate = "0.00";//未知状态占用率
        homeQuery.setStartTime(homeQuery.getStartTime() + " 00:00:00");
        homeQuery.setEndTime(homeQuery.getEndTime() + " 23:59:59");
        ComponentGroup componentGroup = getTaskIdByComponentGroupIds(homeQuery);
        homeQuery.setGroupIds(componentGroup.getGroupIds());
        homeQuery.setTaskIds(componentGroup.getTaskIds());
        List<TaskStatisticsNumOptimize> tasksAll = null;
        if (CollectionUtils.isEmpty(componentGroup.getTaskIds())) {
            // 查询所有
            tasksAll = homeDao.getTaskStatisticsNumOptimize(homeQuery);//查询总数
        } else {
            // 查询分组,就直接查询分组就行了，不查询任务id了
            tasksAll = homeDao.getTaskStatisticsNumOptimizeByGroupId(homeQuery);//查询总数
        }
        if (tasksAll != null && tasksAll.size() > 0) {
            homeQuery.setFaultType(-1);
            List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeDao.getAlarmStatisticsNumOptimize(homeQuery);
            if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)) {
                Long errorTaskNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//非正常任务数量
                errorTaskNum = errorTaskNumTemp.intValue();
                Long brokenNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && 1 == as.getAlarmType()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时中断任务数量
                brokenNum = brokenNumTemp.intValue();
                Long degradationNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && (2 == as.getAlarmType() || 3 == as.getAlarmType())).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时劣化任务数量
                degradationNum = degradationNumTemp.intValue();
            }
            Long unTaskNumTemp = tasksAll.stream().filter(tk -> 0 == tk.getStartState()).count();
            unTaskNum = unTaskNumTemp.intValue();
            brokenRate = NumberUtils.keepPrecisionString(brokenNum.doubleValue() / tasksAll.size() * 100, 2);
            degradationRate = NumberUtils.keepPrecisionString(degradationNum.doubleValue() / tasksAll.size() * 100, 2);
            unStatusRate = NumberUtils.keepPrecisionString(unTaskNum.doubleValue() / tasksAll.size() * 100, 2);
        }
        map.put("taskTotalNum", tasksAll == null ? 0 : tasksAll.size());
        map.put("brokenNum", brokenNum);
        map.put("degradationNum", degradationNum);
        map.put("normalNum", Math.max((tasksAll.size() - errorTaskNum - unTaskNum), 0));
        map.put("unTaskNum", unTaskNum);
        map.put("brokenRate", brokenRate);
        map.put("degradationRate", degradationRate);
        map.put("unStatusRate", unStatusRate);
        return map;
    }*/
    @Override
    public List<ComponentTaskGroupEnsureData> getProbeTaskPercent(HomeQuery homeQuery,Boolean saveCache) {
        List<ComponentTaskGroupEnsureData> componentTaskGroupEnsureDatas = new ArrayList<>();
        homeQuery.setStartTime(homeQuery.getStartTime() + " 00:00:00");
        homeQuery.setEndTime(homeQuery.getEndTime() + " 23:59:59");
        Integer taskPresentationType = 0;
        List<DashboardComponentTaskGroupVo> dashboardComponentTaskGroups = new ArrayList<>();
        if (null != homeQuery.getComponentId()) {
            DashboardComponent dashboardComponent = homeDao.getDashboardComponentById(homeQuery.getComponentId());
            if (null == dashboardComponent) {
                return componentTaskGroupEnsureDatas;
            }
            taskPresentationType = dashboardComponent.getTaskPresentationType();
            dashboardComponentTaskGroups = homeDao.findDashboardComponentTaskGroupByComponentId(homeQuery.getComponentId());
        } else {
            if (CollectionUtils.isEmpty(homeQuery.getDashboardComponentTaskGroups())) {
                return componentTaskGroupEnsureDatas;
            }
            taskPresentationType = homeQuery.getTaskPresentationType();
            dashboardComponentTaskGroups = homeQuery.getDashboardComponentTaskGroups();
        }
        if (!CollectionUtils.isEmpty(dashboardComponentTaskGroups)) {
            List<Integer> groupIds = dashboardComponentTaskGroups.stream().filter(tg -> null != tg.getGroupId()).map(tg -> tg.getGroupId()).collect(Collectors.toList());
            Map<Integer, String> groupMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(groupIds)) {
                List<Group> groups = homeDao.findGroupByGroupIds(groupIds);
                groupMap = groups.stream().collect(Collectors.toMap(Group::getId, Group::getName));
            }
            for (DashboardComponentTaskGroupVo dashboardComponentTaskGroup : dashboardComponentTaskGroups) {
                Integer errorTaskNum = 0;//不正常数量
                Integer brokenNum = 0;//实时中断任务数
                Integer degradationNum = 0;//实时劣化任务数量
                Integer unTaskNum = 0;//未知状态数量
                Object brokenRate = "0.00";//中断占用率
                Object degradationRate = "0.00";//劣化占用率
                Object unStatusRate = "0.00";//未知状态占用率
                Object normalStatusRate = "0.00";//正常状态占用率
                /*Integer monitorDestNum = 0;//监测目标数*/
                Integer networkLinkNum = 0;//网络链路数
                homeQuery.setGroupIds(dashboardComponentTaskGroup.getGroupId() != null ? Collections.singletonList(dashboardComponentTaskGroup.getGroupId()) : Collections.emptyList());

                String cacheKey = CacheKeyGenerator.generateFaultListKey("getProbeTaskPercent", homeQuery, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(!saveCache && null != redisData){
                    ComponentTaskGroupEnsureData ensureData = ObjectConvertToVarietyUtil.convertTo(redisData,ComponentTaskGroupEnsureData.class);
                    componentTaskGroupEnsureDatas.add(ensureData);
                }else{
                    List<TaskStatisticsNumOptimize> tasksAll = homeDao.getTaskStatisticsNumOptimizeByGroupId(homeQuery);//查询总数
                    if (tasksAll != null && tasksAll.size() > 0) {
                        homeQuery.setFaultType(-1);
                        List<Integer> taskIds = tasksAll.stream().map(task -> task.getId()).collect(Collectors.toList());
                        homeQuery.setTaskIds(taskIds);
                        List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeServiceHandle.getAlarmStatisticsNumOptimize(homeQuery);
                        if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)) {
                            Long errorTaskNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//非正常任务数量
                            errorTaskNum = errorTaskNumTemp.intValue();
                            Long brokenNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && 1 == as.getAlarmType()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时中断任务数量
                            brokenNum = brokenNumTemp.intValue();
                            Long degradationNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && (2 == as.getAlarmType() || 3 == as.getAlarmType())).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时劣化任务数量
                            degradationNum = degradationNumTemp.intValue();
                        }
                        Long unTaskNumTemp = tasksAll.stream().filter(tk -> 0 == tk.getStartState()).count();
                        unTaskNum = unTaskNumTemp.intValue();
                        if (0 == taskPresentationType) {
                            if (tasksAll.size() > 0) {
                                brokenRate = NumberUtils.keepPrecisionString(brokenNum.doubleValue() / tasksAll.size() * 100, 2);
                                degradationRate = NumberUtils.keepPrecisionString(degradationNum.doubleValue() / tasksAll.size() * 100, 2);
                                unStatusRate = NumberUtils.keepPrecisionString(unTaskNum.doubleValue() / tasksAll.size() * 100, 2);
                                normalStatusRate = NumberUtils.keepPrecisionString((Math.max((tasksAll.size() - errorTaskNum - unTaskNum), 0)) / tasksAll.size() * 100, 2);
                            }
                        } else if (1 == taskPresentationType) {
                            /*List<EngineRoute> engineRouteAll = homeDao.findEngineRouteByTaskIds(taskIds);*/
                            List<EngineRoute> engineRouteAll = findEngineRouteByTaskIds(taskIds);
                            //统计监测目标数
                        /*Long monitorDestNumLong = tasksAll.stream().filter(route -> StringUtils.isNotBlank(route.getDestIp())).map(route -> route.getDestIp()).distinct().count();
                        monitorDestNum = monitorDestNumLong.intValue();*/
                            if (!CollectionUtils.isEmpty(engineRouteAll)) {
                                //统计网络链路数量
                                List<Integer> engineRouteIds = engineRouteAll.stream().map(route -> route.getId()).collect(Collectors.toList());
                                /*networkLinkNum = homeDao.getNetworkNodeNumByRouteIds(engineRouteIds);*/
                                networkLinkNum = getNetworkNodeNumByRouteIds(engineRouteIds);
                            }
                        }
                    }
                    Integer taskTotalNum = tasksAll == null ? 0 : tasksAll.size();
                    Integer normalNum = Math.max((tasksAll.size() - errorTaskNum - unTaskNum), 0);
                    //任务呈现类型:0默认环状图，1概览图，2雷达图，3心跳图
                    if (0 == taskPresentationType) {
                        ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(), "--"), taskTotalNum, brokenNum, brokenRate.toString(), degradationNum, degradationRate.toString(), normalNum, normalStatusRate.toString(), unTaskNum, unStatusRate.toString(), dashboardComponentTaskGroup.getGroupId(), dashboardComponentTaskGroup.getDashboardViewId());
                        redisUtil.saveRedisData(cacheKey, componentTaskGroupEnsureData, dataCacheRefreshExpirationTime);
                        componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                    } else if (1 == taskPresentationType) {
                        ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(), "--"), taskTotalNum, taskTotalNum, networkLinkNum, brokenNum, degradationNum, normalNum, unTaskNum, dashboardComponentTaskGroup.getDashboardViewId(), dashboardComponentTaskGroup.getGroupId());
                        redisUtil.saveRedisData(cacheKey, componentTaskGroupEnsureData, dataCacheRefreshExpirationTime);
                        componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                    } else if (2 == taskPresentationType) {
                        ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(), "--"), taskTotalNum, brokenNum, degradationNum, normalNum, unTaskNum, dashboardComponentTaskGroup.getGroupId(), dashboardComponentTaskGroup.getDashboardViewId());
                        redisUtil.saveRedisData(cacheKey, componentTaskGroupEnsureData, dataCacheRefreshExpirationTime);
                        componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                    } else if (3 == taskPresentationType) {
                        int typeColor = unTaskNum > 0 ? 3 : (degradationNum > 0 ? 2 : (brokenNum > 0 ? 1 : 0));
                        ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(), "--"), taskTotalNum, brokenNum, degradationNum, normalNum, unTaskNum, typeColor, dashboardComponentTaskGroup.getGroupId(), dashboardComponentTaskGroup.getDashboardViewId());
                        redisUtil.saveRedisData(cacheKey, componentTaskGroupEnsureData, dataCacheRefreshExpirationTime);
                        componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                    }
                }
            }
        }
        return componentTaskGroupEnsureDatas;
    }

    public List<EngineRoute> findEngineRouteByTaskIds(List<Integer> taskIds) {
        if (taskIds.isEmpty()){
            return new ArrayList<>();
        }
        // 每批处理的ID数量
        int BATCH_SIZE = 300;
        // 将routeIds分成多个批次
        List<List<Integer>> batches = new ArrayList<>();
        for (int i = 0; i < taskIds.size(); i += BATCH_SIZE) {
            batches.add(taskIds.subList(i, Math.min(i + BATCH_SIZE, taskIds.size())));
        }

        // 使用并行流处理每个批次
        List<EngineRoute> allEngineRoutes = batches.parallelStream()
                .map(batch -> homeDao.findEngineRouteByTaskIds(batch))
                .filter(engineRoutes -> !CollectionUtils.isEmpty(engineRoutes))
                .flatMap(Collection::stream)
                .collect(Collectors.toList());

        // 计算不重复的链路ID数量
        if (!CollectionUtils.isEmpty(allEngineRoutes)) {
            return allEngineRoutes;
        }
        return new ArrayList<>();
    }

    public Integer getNetworkNodeNumByRouteIds(List<Integer> routeIds) {
        if (routeIds.isEmpty()){
            return 0;
        }
        // 每批处理的ID数量
        int BATCH_SIZE = 300;
        // 将routeIds分成多个批次
        List<List<Integer>> batches = new ArrayList<>();
        for (int i = 0; i < routeIds.size(); i += BATCH_SIZE) {
            batches.add(routeIds.subList(i, Math.min(i + BATCH_SIZE, routeIds.size())));
        }

        // 使用并行流处理每个批次
        List<Integer> allLinkIds = batches.parallelStream()
                .map(batch -> homeDao.findNetworkNodeNumByRouteIds(batch))
                .filter(linkIds -> !CollectionUtils.isEmpty(linkIds))
                .flatMap(Collection::stream)
                .collect(Collectors.toList());

        // 计算不重复的链路ID数量
        if (!CollectionUtils.isEmpty(allLinkIds)) {
            return (int) allLinkIds.stream().distinct().count();
        }
        return 0;
    }

    private ComponentGroup getTaskIdByComponentGroupIds(HomeQuery query) {
//        Integer componentId = query.getComponentId();
//        if (Objects.isNull(componentId)) {
//            return new ComponentGroup(Collections.EMPTY_LIST, Collections.EMPTY_LIST);
//        }
//        DashboardComponent component = homeDao.getDashboardComponentById(componentId);
        DashboardComponent component = new DashboardComponent();
        // 替换前端传过来值
        component.setGroupIds(query.getGroupIdsStr());
        // 设置统计类型
        if (Objects.nonNull(query.getStatisticsType())) {
            component.setAlarmStatisticsType(query.getStatisticsType());
        }
        if (Objects.nonNull(component) && StringUtils.isNotBlank(component.getGroupIds())) {
            List<Integer> groupIds = ListUtils.StringToList(component.getGroupIds());
            List<Integer> dialConfigIds = homeDao.getDialConfigDataByGroupId(groupIds);
            if (CollectionUtils.isEmpty(dialConfigIds)) {
                dialConfigIds = Lists.newArrayList(BaseConstant.FIGURE_INVALID);
            }
            ComponentGroup componentGroup = new ComponentGroup(dialConfigIds, groupIds);
            componentGroup.setAlarmStatisticsType(component.getAlarmStatisticsType());
            return componentGroup;
        }
        ComponentGroup componentGroup = new ComponentGroup(Collections.EMPTY_LIST, Collections.EMPTY_LIST);
        componentGroup.setAlarmStatisticsType(component.getAlarmStatisticsType());
        return componentGroup;
    }

    class ComponentGroup {
        private final List<Integer> taskIds;
        private final List<Integer> groupIds;
        private Integer alarmStatisticsType;


        public ComponentGroup(List<Integer> taskIds, List<Integer> groupIds) {
            this.taskIds = taskIds;
            this.groupIds = groupIds;
        }

        public List<Integer> getTaskIds() {
            return taskIds;
        }

        public List<Integer> getGroupIds() {
            return groupIds;
        }

        public Integer getAlarmStatisticsType() {
            return Objects.nonNull(alarmStatisticsType) ? alarmStatisticsType : StatusEnum.STATUS1.code();
        }

        public void setAlarmStatisticsType(Integer alarmStatisticsType) {
            this.alarmStatisticsType = alarmStatisticsType;
        }
    }

    /**
     * 中继统计分析图
     */
    @Override
    public Map<String, Object> getSnmpPercent(HomeQuery homeQuery,Boolean saveCache) {
        Map<String, Object> map = new HashMap<>(12);
        Integer errorTaskNum = 0;//不正常数量
        Integer brokenNum = 0;//实时中断任务数
        Integer degradationNum = 0;//实时劣化任务数量
        Integer unTaskNum = 0;//未知状态数量
        Object brokenRate = "0.00";//中断占用率
        Object degradationRate = "0.00";//劣化占用率
        Object unStatusRate = "0.00";//未知状态占用率
        homeQuery.setStartTime(homeQuery.getStartTime() + " 00:00:00");
        homeQuery.setEndTime(homeQuery.getEndTime() + " 23:59:59");
        ComponentGroup componentGroup = getSnmpTaskIdByComponentGroupIds(homeQuery);
        homeQuery.setTaskIds(componentGroup.getTaskIds());
        String cacheKey = CacheKeyGenerator.generateFaultListKey("getSnmpPercent", homeQuery, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        if(!saveCache && null != redisData){
            Map<String, Object> ensureData = ObjectConvertToVarietyUtil.toMap(redisData,Object.class);
            return ensureData;
        }else{
            List<TaskStatisticsNumOptimize> snmps = homeRelayDao.getTaskStatisticsNumOptimize(homeQuery);//查询总数
            if (snmps != null && snmps.size() > 0) {
                List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeServiceHandle.getAlarmStatisticsNumOptimizeByRelay(homeQuery);
                if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)) {
                    Long errorTaskNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//非正常任务数量
                    errorTaskNum = errorTaskNumTemp.intValue();
                    Long brokenNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && 1 == as.getAlarmType()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时中断任务数量
                    brokenNum = brokenNumTemp.intValue();
                    Long degradationNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && (2 == as.getAlarmType() || 3 == as.getAlarmType())).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时劣化任务数量
                    degradationNum = degradationNumTemp.intValue();
                }
                Long unTaskNumTemp = snmps.stream().filter(tk -> 2 == tk.getStartState()).count();//未知状态数量
                unTaskNum = unTaskNumTemp.intValue();
                brokenRate = NumberUtils.keepPrecisionString(brokenNum.doubleValue() / snmps.size() * 100, 2);
                degradationRate = NumberUtils.keepPrecisionString(degradationNum.doubleValue() / snmps.size() * 100, 2);
                unStatusRate = NumberUtils.keepPrecisionString(unTaskNum.doubleValue() / snmps.size() * 100, 2);
            }
            map.put("snmpTotalNum", snmps == null ? 0 : snmps.size());
            map.put("normalNum", snmps.size() - errorTaskNum - unTaskNum < 0 ? 0 : snmps.size() - errorTaskNum - unTaskNum);
            map.put("brokenNum", brokenNum == null ? 0 : brokenNum);
            map.put("degradationNum", degradationNum == null ? 0 : degradationNum);
            map.put("unTaskNum", unTaskNum == null ? 0 : unTaskNum);
            map.put("brokenRate", brokenRate);
            map.put("degradationRate", degradationRate);
            map.put("unStatusRate", unStatusRate);
            return map;
        }
    }

    /*@Override
    public List<ComponentTaskGroupEnsureData> getSnmpPercent(HomeQuery homeQuery) {
        List<ComponentTaskGroupEnsureData> componentTaskGroupEnsureDatas = new ArrayList<>();
        homeQuery.setStartTime(homeQuery.getStartTime() + " 00:00:00");
        homeQuery.setEndTime(homeQuery.getEndTime() + " 23:59:59");
        Integer taskPresentationType = 0;
        List<DashboardComponentTaskGroupVo> dashboardComponentTaskGroups = new ArrayList<>();
        if(null != homeQuery.getComponentId()){
            DashboardComponent dashboardComponent = homeDao.getDashboardComponentById(homeQuery.getComponentId());
            if(null == dashboardComponent){
                return componentTaskGroupEnsureDatas;
            }
            taskPresentationType = dashboardComponent.getTaskPresentationType();
            dashboardComponentTaskGroups = homeDao.findDashboardComponentTaskGroupByComponentId(homeQuery.getComponentId());
        }else{
            if(StringUtils.isBlank(homeQuery.getGroupIdsStr())){
                return componentTaskGroupEnsureDatas;
            }
            taskPresentationType = homeQuery.getTaskPresentationType();
            List<String> groupIds = Arrays.asList(homeQuery.getGroupIdsStr().split(",")).stream().filter(groupId->StringUtils.isNotBlank(groupId)).distinct().collect(Collectors.toList());
            for (String groupId:groupIds) {
                DashboardComponentTaskGroupVo dashboardComponentTaskGroupVo = new DashboardComponentTaskGroupVo();
                dashboardComponentTaskGroupVo.setGroupId(Integer.parseInt(groupId));
                dashboardComponentTaskGroups.add(dashboardComponentTaskGroupVo);
            }
        }
//        List<DashboardComponentTaskGroupVo> dashboardComponentTaskGroups = homeDao.findDashboardComponentTaskGroupByComponentId(homeQuery.getComponentId());
        if(!CollectionUtils.isEmpty(dashboardComponentTaskGroups)) {
            List<Integer> groupIds = dashboardComponentTaskGroups.stream().map(tg -> tg.getGroupId()).collect(Collectors.toList());
            List<Group> groups = homeDao.findGroupByGroupIds(groupIds);
            Map<Integer, String> groupMap = groups.stream().collect(Collectors.toMap(Group::getId, Group::getName));
            for (DashboardComponentTaskGroupVo dashboardComponentTaskGroup : dashboardComponentTaskGroups) {
                Integer errorTaskNum = 0;//不正常数量
                Integer brokenNum = 0;//实时中断任务数
                Integer degradationNum = 0;//实时劣化任务数量
                Integer unTaskNum = 0;//未知状态数量
                Object brokenRate = "0.00";//中断占用率
                Object degradationRate = "0.00";//劣化占用率
                Object unStatusRate = "0.00";//未知状态占用率
                Object normalStatusRate = "0.00";//正常状态占用率
                Integer monitorDestNum = 0;//监测目标数
                Integer networkLinkNum = 0;//网络链路数
                homeQuery.setGroupIds(dashboardComponentTaskGroup.getGroupId() != null ? Collections.singletonList(dashboardComponentTaskGroup.getGroupId()) : Collections.emptyList());
                ComponentGroup componentGroup = getSnmpTaskIdByComponentGroupIds(homeQuery);
                homeQuery.setTaskIds(componentGroup.getTaskIds());
                List<TaskStatisticsNumOptimize> snmps = homeRelayDao.getTaskStatisticsNumOptimize(homeQuery);//查询总数
                if (snmps != null && snmps.size() > 0) {
                    List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeRelayDao.getAlarmStatisticsNumOptimize(homeQuery);
                    if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)) {
                        Long errorTaskNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//非正常任务数量
                        errorTaskNum = errorTaskNumTemp.intValue();
                        Long brokenNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && 1 == as.getAlarmType()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时中断任务数量
                        brokenNum = brokenNumTemp.intValue();
                        Long degradationNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && (2 == as.getAlarmType() || 3 == as.getAlarmType())).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时劣化任务数量
                        degradationNum = degradationNumTemp.intValue();
                    }
                    Long unTaskNumTemp = snmps.stream().filter(tk -> 2 == tk.getStartState()).count();//未知状态数量
                    unTaskNum = unTaskNumTemp.intValue();
                    if(0 == taskPresentationType){
                        brokenRate = NumberUtils.keepPrecisionString(brokenNum.doubleValue() / snmps.size() * 100, 2);
                        degradationRate = NumberUtils.keepPrecisionString(degradationNum.doubleValue() / snmps.size() * 100, 2);
                        unStatusRate = NumberUtils.keepPrecisionString(unTaskNum.doubleValue() / snmps.size() * 100, 2);
                        normalStatusRate = NumberUtils.keepPrecisionString((Math.max((snmps.size() - errorTaskNum - unTaskNum), 0)) / snmps.size() * 100, 2);
                    }else if(1 == taskPresentationType) {
                        List<Integer> snmpIds = snmps.stream().map(task->task.getId()).collect(Collectors.toList());
                        List<EngineRoute> engineRouteAll = homeDao.findEngineRouteBySnmpIds(snmpIds);
                        //统计监测目标数
                        Long monitorDestNumLong = engineRouteAll.stream().map(route->route.getDestIp()).distinct().count();
                        monitorDestNum = monitorDestNumLong.intValue();
                        //统计网络链路数量
                        List<Integer> engineRouteIds = engineRouteAll.stream().map(route->route.getId()).collect(Collectors.toList());
                        networkLinkNum = homeDao.getNetworkNodeNumByRouteIds(engineRouteIds);
                    }
                }
                Integer taskTotalNum = snmps == null ? 0 : snmps.size();
                Integer normalNum = Math.max((snmps.size() - errorTaskNum - unTaskNum), 0);
                //任务呈现类型:0默认环状图，1概览图，2雷达图，3心跳图
                if(0 == taskPresentationType){
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""),taskTotalNum, brokenNum,brokenRate.toString(), degradationNum, degradationRate.toString(), normalNum, normalStatusRate.toString(), unTaskNum, unStatusRate.toString());
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }else if(1 == taskPresentationType){
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""),taskTotalNum,monitorDestNum, networkLinkNum, brokenNum, degradationNum, normalNum, unTaskNum, dashboardComponentTaskGroup.getDashboardViewId());
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }else if(2 == taskPresentationType){
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""), taskTotalNum, brokenNum, degradationNum, normalNum, unTaskNum);
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }else if(3 == taskPresentationType){
                    int typeColor = unTaskNum > 0 ? 3 : (degradationNum > 0 ? 2 : (brokenNum > 0 ? 1 : 0));
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""), taskTotalNum, brokenNum, degradationNum, normalNum, unTaskNum, typeColor);
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }
            }
        }
        return componentTaskGroupEnsureDatas;
    }*/

    private ComponentGroup getSnmpTaskIdByComponentGroupIds(HomeQuery query) {
        //        Integer componentId = query.getComponentId();
//        if (Objects.isNull(componentId)) {
//            return new ComponentGroup(Collections.EMPTY_LIST, Collections.EMPTY_LIST);
//        }
//        DashboardComponent component = homeDao.getDashboardComponentById(componentId);
        DashboardComponent component = new DashboardComponent();
        // 替换前端传过来值
        component.setGroupIds(query.getGroupIdsStr());
        // 设置统计类型
        if (Objects.nonNull(query.getStatisticsType())) {
            component.setAlarmStatisticsType(query.getStatisticsType());
        }
        // 设置统计类型
        if (Objects.nonNull(query.getStatisticsType())) {
            component.setAlarmStatisticsType(query.getStatisticsType());
        }
        if (Objects.nonNull(component) && StringUtils.isNotBlank(component.getGroupIds())) {
            List<Integer> queryGroupIds = ListUtils.StringToList(component.getGroupIds());
            List<DeviceGroupPO> devList = homeDao.getDevIdsByGroupId();
            List<Integer> taskIds = Lists.newArrayList();
            if (!CollectionUtils.isEmpty(devList)) {
                List<Integer> devIds = new ArrayList<>();
                devList.forEach(deviceGroupPO -> {
                    Integer groupIds = ListUtils.StringToList(deviceGroupPO.getGroupIds()).stream().filter(groupId -> {
                        return queryGroupIds.contains(groupId);
                    }).findFirst().orElse(null);
                    if (groupIds != null) {
                        devIds.add(deviceGroupPO.getDevId());
                    }
                });
                // 防止为空，查询所有的数据记录
                if (CollectionUtils.isEmpty(devIds)) {
                    taskIds.add(BaseConstant.FIGURE_INVALID);
                } else {
                    List<Integer> snmpIdList = homeDao.getSnmpDataByDeviceId(devIds);
                    if (CollectionUtils.isEmpty(snmpIdList)) {
                        taskIds.add(BaseConstant.FIGURE_INVALID);
                    } else {
                        taskIds.addAll(snmpIdList);
                    }
                }
            } else {
                taskIds.add(BaseConstant.FIGURE_INVALID);
            }
            ComponentGroup componentGroup = new ComponentGroup(taskIds, queryGroupIds);
            componentGroup.setAlarmStatisticsType(component.getAlarmStatisticsType());
            return componentGroup;
        }
        ComponentGroup componentGroup = new ComponentGroup(Collections.EMPTY_LIST, Collections.EMPTY_LIST);
        componentGroup.setAlarmStatisticsType(component.getAlarmStatisticsType());
        return componentGroup;
    }

    /**
     * 专线统计分析图
     */
    @Override
    public Map<String, Object> getSpecialRealTimePercent(HomeQuery homeQuery,Boolean saveCache) {
        Map<String, Object> map = new HashMap<>(12);
        Integer errorTaskNum = 0;//不正常数量
        Integer brokenNum = 0;//实时中断任务数
        Integer degradationNum = 0;//实时劣化任务数量
        Integer unTaskNum = 0;//未知状态数量
        Object brokenRate = "0.00";//中断占用率
        Object degradationRate = "0.00";//劣化占用率
        Object unStatusRate = "0.00";//未知状态占用率
        homeQuery.setStartTime(homeQuery.getStartTime() + " 00:00:00");
        homeQuery.setEndTime(homeQuery.getEndTime() + " 23:59:59");
        ComponentGroup componentGroup = getSpecialTaskIdByComponentGroupIds(homeQuery);
        homeQuery.setTaskIds(componentGroup.getTaskIds());
        //设置缓存和读取缓存数据
        String cacheKey = CacheKeyGenerator.generateFaultListKey("getSpecialRealTimePercent", homeQuery, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        if(!saveCache && null != redisData){
            Map<String, Object> ensureData = ObjectConvertToVarietyUtil.toMap(redisData,Object.class);
            return ensureData;
        }else{
            List<TaskStatisticsNumOptimize> specials = homeOptimizationDao.getTaskStatisticsNumOptimize(homeQuery);//所有专线数
            if (specials != null && specials.size() > 0) {
                List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeServiceHandle.getAlarmStatisticsNumOptimizeBySpecial(homeQuery);
                if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)) {
                    Long errorTaskNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//非正常任务数量
                    errorTaskNum = errorTaskNumTemp.intValue();
                    Long brokenNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && 1 == as.getAlarmType()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时中断任务数量
                    brokenNum = brokenNumTemp.intValue();
                    Long degradationNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && (2 == as.getAlarmType() || 3 == as.getAlarmType())).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时劣化任务数量
                    degradationNum = degradationNumTemp.intValue();
                }
                Long unTaskNumTemp = specials.stream().filter(tk -> (null == tk.getStartState() || 0 == tk.getStartState() || 2 == tk.getStartState())).count();//未知状态数量
                unTaskNum = unTaskNumTemp.intValue();
                brokenRate = NumberUtils.keepPrecisionString(brokenNum.doubleValue() / specials.size() * 100, 2);
                degradationRate = NumberUtils.keepPrecisionString(degradationNum.doubleValue() / specials.size() * 100, 2);
                unStatusRate = NumberUtils.keepPrecisionString(unTaskNum.doubleValue() / specials.size() * 100, 2);
            }
            map.put("specialTotalNum", specials == null ? 0L : specials.size());
            map.put("normalNum", specials.size() - errorTaskNum - unTaskNum < 0 ? 0 : specials.size() - errorTaskNum - unTaskNum);
            map.put("brokenNum", brokenNum == null ? 0 : brokenNum);
            map.put("degradationNum", degradationNum == null ? 0 : degradationNum);
            map.put("unTaskNum", unTaskNum == null ? 0 : unTaskNum);
            map.put("brokenRate", brokenRate);
            map.put("degradationRate", degradationRate);
            map.put("unStatusRate", unStatusRate);
            redisUtil.saveRedisData(cacheKey, map, dataCacheRefreshExpirationTime);
            return map;
        }
    }
    /*@Override
    public List<ComponentTaskGroupEnsureData> getSpecialRealTimePercent(HomeQuery homeQuery) {
        List<ComponentTaskGroupEnsureData> componentTaskGroupEnsureDatas = new ArrayList<>();
        homeQuery.setStartTime(homeQuery.getStartTime() + " 00:00:00");
        homeQuery.setEndTime(homeQuery.getEndTime() + " 23:59:59");
        Integer taskPresentationType = 0;
        List<DashboardComponentTaskGroupVo> dashboardComponentTaskGroups = new ArrayList<>();
        if(null != homeQuery.getComponentId()){
            DashboardComponent dashboardComponent = homeDao.getDashboardComponentById(homeQuery.getComponentId());
            if(null == dashboardComponent){
                return componentTaskGroupEnsureDatas;
            }
            taskPresentationType = dashboardComponent.getTaskPresentationType();
            dashboardComponentTaskGroups = homeDao.findDashboardComponentTaskGroupByComponentId(homeQuery.getComponentId());
        }else{
            if(StringUtils.isBlank(homeQuery.getGroupIdsStr())){
                return componentTaskGroupEnsureDatas;
            }
            taskPresentationType = homeQuery.getTaskPresentationType();
            List<String> groupIds = Arrays.asList(homeQuery.getGroupIdsStr().split(",")).stream().filter(groupId->StringUtils.isNotBlank(groupId)).distinct().collect(Collectors.toList());
            for (String groupId:groupIds) {
                DashboardComponentTaskGroupVo dashboardComponentTaskGroupVo = new DashboardComponentTaskGroupVo();
                dashboardComponentTaskGroupVo.setGroupId(Integer.parseInt(groupId));
                dashboardComponentTaskGroups.add(dashboardComponentTaskGroupVo);
            }
        }
        if(!CollectionUtils.isEmpty(dashboardComponentTaskGroups)) {
            List<Integer> groupIds = dashboardComponentTaskGroups.stream().map(tg -> tg.getGroupId()).collect(Collectors.toList());
            List<Group> groups = homeDao.findGroupByGroupIds(groupIds);
            Map<Integer, String> groupMap = groups.stream().collect(Collectors.toMap(Group::getId, Group::getName));
            for (DashboardComponentTaskGroupVo dashboardComponentTaskGroup : dashboardComponentTaskGroups) {
                Integer errorTaskNum = 0;//不正常数量
                Integer brokenNum = 0;//实时中断任务数
                Integer degradationNum = 0;//实时劣化任务数量
                Integer unTaskNum = 0;//未知状态数量
                Object brokenRate = "0.00";//中断占用率
                Object degradationRate = "0.00";//劣化占用率
                Object unStatusRate = "0.00";//未知状态占用率
                Object normalStatusRate = "0.00";//正常状态占用率
                Integer monitorDestNum = 0;//监测目标数
                Integer networkLinkNum = 0;//网络链路数
                homeQuery.setGroupIds(dashboardComponentTaskGroup.getGroupId() != null ? Collections.singletonList(dashboardComponentTaskGroup.getGroupId()) : Collections.emptyList());
                List<TaskStatisticsNumOptimize> specials = homeOptimizationDao.getTaskStatisticsNumOptimize(homeQuery);//所有专线数
                if (specials != null && specials.size() > 0) {
                    List<Integer> specialsIds = specials.stream().map(task->task.getId()).collect(Collectors.toList());
                    homeQuery.setTaskIds(specialsIds);
                    List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeOptimizationDao.getAlarmStatisticsNumOptimize(homeQuery);
                    if (!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)) {
                        Long errorTaskNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//非正常任务数量
                        errorTaskNum = errorTaskNumTemp.intValue();
                        Long brokenNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && 1 == as.getAlarmType()).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时中断任务数量
                        brokenNum = brokenNumTemp.intValue();
                        Long degradationNumTemp = alarmStatisticsNumOptimizes.stream().filter(as -> null != as.getId() && (2 == as.getAlarmType() || 3 == as.getAlarmType())).map(AlarmStatisticsNumOptimize::getId).distinct().count();//实时劣化任务数量
                        degradationNum = degradationNumTemp.intValue();
                    }
                    Long unTaskNumTemp = specials.stream().filter(tk -> (null == tk.getStartState() || 0 == tk.getStartState() || 2 == tk.getStartState())).count();//未知状态数量
                    unTaskNum = unTaskNumTemp.intValue();
                    if(0 == taskPresentationType){
                        brokenRate = NumberUtils.keepPrecisionString(brokenNum.doubleValue() / specials.size() * 100, 2);
                        degradationRate = NumberUtils.keepPrecisionString(degradationNum.doubleValue() / specials.size() * 100, 2);
                        unStatusRate = NumberUtils.keepPrecisionString(unTaskNum.doubleValue() / specials.size() * 100, 2);
                        normalStatusRate = NumberUtils.keepPrecisionString((Math.max((specials.size() - errorTaskNum - unTaskNum), 0)) / specials.size() * 100, 2);
                    }else if(1 == taskPresentationType){
                        List<EngineRoute> engineRouteAll = homeDao.findEngineRouteBySpecialsIds(specialsIds);
                        //统计监测目标数
                        Long monitorDestNumLong = engineRouteAll.stream().map(route->route.getDestIp()).distinct().count();
                        monitorDestNum = monitorDestNumLong.intValue();
                        //统计网络链路数量
                        List<Integer> engineRouteIds = engineRouteAll.stream().map(route->route.getId()).collect(Collectors.toList());
                        networkLinkNum = homeDao.getNetworkNodeNumByRouteIds(engineRouteIds);

                    }
                }
                Integer taskTotalNum = specials == null ? 0 : specials.size();
                Integer normalNum = Math.max((specials.size() - errorTaskNum - unTaskNum), 0);
                //任务呈现类型:0默认环状图，1概览图，2雷达图，3心跳图
                if(0 == taskPresentationType){
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""),taskTotalNum, brokenNum,brokenRate.toString(), degradationNum, degradationRate.toString(), normalNum, normalStatusRate.toString(), unTaskNum, unStatusRate.toString());
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }else if(1 == taskPresentationType){
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""),taskTotalNum,monitorDestNum, networkLinkNum, brokenNum, degradationNum, normalNum, unTaskNum, dashboardComponentTaskGroup.getDashboardViewId());
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }else if(2 == taskPresentationType){
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(),""), taskTotalNum, brokenNum, degradationNum, normalNum, unTaskNum);
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }else if(3 == taskPresentationType) {
                    int typeColor = unTaskNum > 0 ? 3 : (degradationNum > 0 ? 2 : (brokenNum > 0 ? 1 : 0));
                    ComponentTaskGroupEnsureData componentTaskGroupEnsureData = new ComponentTaskGroupEnsureData(groupMap.getOrDefault(dashboardComponentTaskGroup.getGroupId(), ""), taskTotalNum, brokenNum, degradationNum, normalNum, unTaskNum, typeColor);
                    componentTaskGroupEnsureDatas.add(componentTaskGroupEnsureData);
                }
            }
        }
        return componentTaskGroupEnsureDatas;
    }*/

    private ComponentGroup getSpecialTaskIdByComponentGroupIds(HomeQuery query) {
        //        Integer componentId = query.getComponentId();
//        if (Objects.isNull(componentId)) {
//            return new ComponentGroup(Collections.EMPTY_LIST, Collections.EMPTY_LIST);
//        }
//        DashboardComponent component = homeDao.getDashboardComponentById(componentId);
        DashboardComponent component = new DashboardComponent();
        // 替换前端传过来值
        component.setGroupIds(query.getGroupIdsStr());
        // 设置统计类型
        if (Objects.nonNull(query.getStatisticsType())) {
            component.setAlarmStatisticsType(query.getStatisticsType());
        }
        // 设置统计类型
        if (Objects.nonNull(query.getStatisticsType())) {
            component.setAlarmStatisticsType(query.getStatisticsType());
        }
        if (Objects.nonNull(component) && StringUtils.isNotBlank(component.getGroupIds())) {
            List<Integer> groupIds = ListUtils.StringToList(component.getGroupIds());
            List<Integer> specIds = homeDao.getSpecialDataByGroupId(groupIds);
            List<Integer> taskIds = new ArrayList<>();
            if (CollectionUtils.isEmpty(specIds)) {
                taskIds.add(BaseConstant.FIGURE_INVALID);
            } else {
                taskIds.addAll(specIds);
            }
            ComponentGroup componentGroup = new ComponentGroup(taskIds, groupIds);
            componentGroup.setAlarmStatisticsType(component.getAlarmStatisticsType());
            return componentGroup;
        }
        ComponentGroup componentGroup = new ComponentGroup(Collections.EMPTY_LIST, Collections.EMPTY_LIST);
        componentGroup.setAlarmStatisticsType(component.getAlarmStatisticsType());
        return componentGroup;
    }


    @Override
    public Result<?> checkaFrameComponentParam(DashboardFrameComponent dashboardFrameComponent) {
        if (null == dashboardFrameComponent.getType()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
        }
        if (StringUtils.isBlank(dashboardFrameComponent.getName())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
        }
        if (null == dashboardFrameComponent.getIntervalTime()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
        }
        if (null == dashboardFrameComponent.getAffectsRouteNum()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
        }
        ResultCk result = CheckUtil.checkStringLength(dashboardFrameComponent.getName(), 50);
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.PolicyName").concat(result.getMsg()));
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void addDashboardFrameComponent(DashboardFrameComponent dashboardFrameComponent) {
        dashboardFrameComponent.setCreateTime(new Date());
        homeDao.addDashboardFrameComponent(dashboardFrameComponent);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDashboardFrameComponent(DashboardFrameComponent dashboardFrameComponent) {
        homeDao.updateDashboardFrameComponent(dashboardFrameComponent);
    }

    @Override
    public DashboardFrameComponent getDashboardFrameComponent(Integer type) {
        return homeDao.getDashboardFrameComponentByType(type);
    }

    @Override
    public List<DashboardFrameComponentDetail> getDashboardFrameComponentDetails(List<Integer> orgIds,Integer cachedMaxAlarmId) {
        List<DashboardFrameComponentDetail> dashboardFrameComponentDetails = new ArrayList<>();
        DashboardFrameComponent dashboardFrameComponent = homeDao.getDashboardFrameComponentByType(0);
        if (null == dashboardFrameComponent) {
            return dashboardFrameComponentDetails;
        }
        Integer intervalTime = dashboardFrameComponent.getIntervalTime();
        LocalDateTime now = LocalDateTime.now();
        // 格式化时间为数据库支持的格式
        DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        /*String endTime = now.format(formatter);*/
        Long endTimeLong = null;
        // 根据刷新间隔时间获取开始时间
        LocalDateTime sevenDaysAgo = now.minusMinutes(intervalTime);
        String startTime = sevenDaysAgo.format(formatter);
        Long startTimeLong = DateUtil.dateToStampTwo(startTime);
        startTimeLong = startTimeLong-BaseConstant.FIGURE_3;//向前推3秒钟减少误差
        FrameComponentQuery frameComponentQuery = handleFrameComponentQuery(dashboardFrameComponent, endTimeLong, startTimeLong);
        frameComponentQuery.setOrgIds(orgIds);
        List<PathTopoData> pathTopoDatas = homeDao.selectDialTaskIdByGroupId(frameComponentQuery.getGroupIds(), frameComponentQuery.getMaintainLevels(),frameComponentQuery.getOrgIds());
        List<Integer> taskIds = pathTopoDatas.stream().map(data->data.getTaskId()).collect(Collectors.toList());
        Integer showRecentlyAlarmNum = frameComponentQuery.getShowRecentlyAlarmNum();
        List<EngineAlarmExtPO> taskListAll = new ArrayList<>();
        if (!CollectionUtils.isEmpty(taskIds)) {
            taskListAll = handleEngineAlarmExtPOData(frameComponentQuery, taskIds, showRecentlyAlarmNum, taskListAll,cachedMaxAlarmId);
        }
        if (!CollectionUtils.isEmpty(taskListAll)) {
            taskListAll.forEach(item -> {
                String bizDataIds = StringUtils.isNotBlank(item.getBizDataId()) ? item.getBizDataId() : "";
                DashboardFrameComponentDetail dashboardFrameComponentDetail = new DashboardFrameComponentDetail(DateUtil.secondToDate(item.getAlarmStartTime()), item.getAlarmType(), item.getLinkNum(), item.getErrorIps(), item.getAlarmDesc(), bizDataIds,item.getAlarmId(),item.getStatus());
                dashboardFrameComponentDetails.add(dashboardFrameComponentDetail);
            });
        }
        return dashboardFrameComponentDetails;
    }

    /**
     * 根据过滤条件获取弹框数据
     * @param frameComponentQuery
     * @param taskIds
     * @param showRecentlyAlarmNum
     * @param taskListAll
     * @return
     */
    private List<EngineAlarmExtPO> handleEngineAlarmExtPOData(FrameComponentQuery frameComponentQuery, List<Integer> taskIds, Integer showRecentlyAlarmNum, List<EngineAlarmExtPO> taskListAll,Integer cachedMaxAlarmId) {
        frameComponentQuery.setTaskIds(taskIds);
        frameComponentQuery.setDataSource(0);
        //通过过滤条件查询所有得告警数据-2025-08-18经张高力确认，使用告警触发时间即入库时间，不使用告警alarm_start_time并去掉弹框选择告警状态，只需要未恢复
        List<EngineAlarmExtPO> allTaskList = homeServiceHandle.findEngineAlarmExtPOByQuery(frameComponentQuery);
        if(!CollectionUtils.isEmpty(allTaskList)){
            List<EngineAlarmExtPO> taskList = new ArrayList<>();
            Map<Integer,EngineAlarmExtPO> topoInfosDbMap = new HashMap<>();
            //通过告警获取路径数和任务id
            List<Integer> alarmIds = allTaskList.stream().map(alarm->alarm.getId()).collect(Collectors.toList());
            List<EngineAlarmExtPO> routeIdAndTaskIds = new ArrayList<>();
            if(!CollectionUtils.isEmpty(alarmIds)){
                List<EngineAlarmExtPO> dbRouteIdAndTaskIds = homeServiceHandle.findRouteIdAndTaskIdByAlarmIds(null);
                dbRouteIdAndTaskIds.forEach(item->{
                    if(alarmIds.contains(item.getId())){
                        routeIdAndTaskIds.add(item);
                    }
                });
            }
            if(!CollectionUtils.isEmpty(routeIdAndTaskIds)){
                topoInfosDbMap = routeIdAndTaskIds.stream().collect(Collectors.toMap(EngineAlarmExtPO::getId,EngineAlarmExtPO->EngineAlarmExtPO));
            }
            //过滤路径条数
            Map<Integer, EngineAlarmExtPO> finalTopoInfosDbMap1 = topoInfosDbMap;
            allTaskList.forEach(item -> {
                EngineAlarmExtPO routeIdAndTaskId = finalTopoInfosDbMap1.get(item.getId());
                if (null != routeIdAndTaskId) {
                    if (StringUtils.isNotBlank(routeIdAndTaskId.getLinkIds())) {
                        Long routeIdCount = Arrays.asList(routeIdAndTaskId.getLinkIds().split(",")).stream().filter(routeId -> StringUtils.isNotBlank(routeId)).distinct().count();
                        item.setLinkNum(routeIdCount.intValue());
                        if(item.getLinkNum()>=frameComponentQuery.getAffectsRouteNum()){
                            if(StringUtils.isNotBlank(routeIdAndTaskId.getBizDataId())){
                                String bizDataId = Arrays.asList(routeIdAndTaskId.getBizDataId().split(",")).stream().filter(biz->StringUtils.isNotBlank(biz)).distinct().collect(Collectors.joining(","));
                                item.setBizDataId(bizDataId);
                            }
                            if(StringUtils.isNotBlank(routeIdAndTaskId.getEventIds())){
                                List<String> alarmTypes = Arrays.asList(routeIdAndTaskId.getEventIds().split(",")).stream().filter(alarmType->StringUtils.isNotBlank(alarmType)).distinct().collect(Collectors.toList());
                                if(!CollectionUtils.isEmpty(alarmTypes)){
                                    if(alarmTypes.contains(2) && alarmTypes.contains(3)){
                                        item.setAlarmType(4);
                                    }
                                }
                            }
                            item.setAlarmId(routeIdAndTaskId.getId());
                            taskList.add(item);
                        }
                    }
                }
            });
            if (taskList.size() >= showRecentlyAlarmNum) {
                taskListAll = taskList.stream().filter(alarm->null != alarm.getAlarmId() && alarm.getAlarmId()>cachedMaxAlarmId).limit(showRecentlyAlarmNum).collect(Collectors.toList());
            } else {
                taskListAll.addAll(taskList);
            }
        }
        return taskListAll;
    }

    /**
     * 处理查询条件
     *
     * @param dashboardFrameComponent
     * @param endTimeLong
     * @param startTimeLong
     * @return
     */
    private FrameComponentQuery handleFrameComponentQuery(DashboardFrameComponent dashboardFrameComponent, Long endTimeLong, Long startTimeLong) {
        FrameComponentQuery frameComponentQuery = new FrameComponentQuery();
        //开始时间和结束时间
        frameComponentQuery.setStartTime(startTimeLong);
        frameComponentQuery.setEndTime(endTimeLong);
        //影响路径数
        frameComponentQuery.setAffectsRouteNum(dashboardFrameComponent.getAffectsRouteNum());
        //显示路径数默认
        frameComponentQuery.setShowRecentlyAlarmNum(dashboardFrameComponent.getShowRecentlyAlarmNum());
        //分组处理
        if (StringUtils.isNotBlank(dashboardFrameComponent.getGroupId())) {
            frameComponentQuery.setGroupIds(ListUtils.StringToList(dashboardFrameComponent.getGroupId()));
        }
        List<Integer> maintainLevels = new ArrayList<>();//运维等级集合
        List<Integer> alarmTypes = new ArrayList<>();//告警类型集合
        List<Integer> alarmStatus = new ArrayList<>();//告警状态集合
        if (0 == dashboardFrameComponent.getMaintainLevelOne()) {
            maintainLevels.add(1);
        }
        if (0 == dashboardFrameComponent.getMaintainLevelTwo()) {
            maintainLevels.add(2);
        }
        if (0 == dashboardFrameComponent.getMaintainLevelThree()) {
            maintainLevels.add(3);
        }
        if (0 == dashboardFrameComponent.getAlarmTypeBroken()) {
            alarmTypes.add(1);
        }
        if (0 == dashboardFrameComponent.getAlarmTypeDelay()) {
            alarmTypes.add(2);
        }
        if (0 == dashboardFrameComponent.getAlarmTypePackLoss()) {
            alarmTypes.add(3);
        }
        if (0 == dashboardFrameComponent.getAlarmRecoverStatus()) {
            alarmStatus.add(0);
        }
        if (0 == dashboardFrameComponent.getAlarmNoRecoverStatus()) {
            alarmStatus.add(1);
        }
        if(CollectionUtils.isEmpty(maintainLevels)){
            maintainLevels.add(BaseConstant.FIGURE_INVALID);
        }
        if(CollectionUtils.isEmpty(alarmStatus)){
            alarmStatus.add(BaseConstant.FIGURE_INVALID);
        }
        if(CollectionUtils.isEmpty(alarmTypes)){
            alarmTypes.add(BaseConstant.FIGURE_INVALID);
        }
        frameComponentQuery.setMaintainLevels(maintainLevels);
        frameComponentQuery.setAlarmStatus(alarmStatus);
        frameComponentQuery.setAlarmTypes(alarmTypes);
        return frameComponentQuery;
    }

    @Override
    public Map<String, Object> findTaskFaultIndicatorsPage(TaskFaultIndicatorsQuery query) {
        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", query.getPageSize());
        listPages.put("pages", query.getPageNo());
        listPages.put("current", query.getPageNo());
        listPages.put("records", new ArrayList<>());
        List<PathTopoData> finalResList = new ArrayList<>();
        List<PathTopoData> allTask = new ArrayList<>();
        //任务查询
        if (null != query.getTaskId()) {
            //处理查询条件参数何对应的任务数据
            List<PathTopoData> pathTopoDatas = handleTaskFaultIndicatorsQueryParams(query);
            //处理查询告警数据
            handleTaskAlarmFilterPathTopoData(query, finalResList, pathTopoDatas);
            // 获取列表数据总数量
            listPages.put("total", finalResList.size());
            finalResList = finalResList.size() == 0 ? Collections.emptyList() : finalResList.stream().skip((query.getPageNo() - 1) * query.getPageSize()).limit(query.getPageSize()).collect(Collectors.toList());
            listPages.put("records", finalResList);
            return listPages;
        }else{
            //查询任务统计分析图对应类型的的所有任务数据
            allTask = handlePathTopoDataAllTask(query);
        }
        //处理告警状态
        handleAlarmTypes(query);
        //处理任务统计分析图对应类型的数据
        finalResList = handleStatisticalAnalysisPathTopoData(query, finalResList, allTask);
        // 获取列表数据总数量
        listPages.put("total", finalResList.size());
        finalResList = finalResList.size() == 0 ? Collections.emptyList() : finalResList.stream().skip((query.getPageNo() - 1) * query.getPageSize()).limit(query.getPageSize()).collect(Collectors.toList());
        listPages.put("records", finalResList);
        return listPages;
    }

    /**
     * 查询任务统计分析图对应类型的的所有任务数据
     * @param query
     * @return
     */
    private List<PathTopoData> handlePathTopoDataAllTask(TaskFaultIndicatorsQuery query) {
        List<PathTopoData> allTask;
        if (Objects.nonNull(query.getGroupId())) {
            allTask = homeDao.selectDialTaskIdByGroupId(Lists.newArrayList(query.getGroupId()), null,query.getOrgIds());
            if (!CollectionUtils.isEmpty(allTask)) {
                List<Integer> taskIds = allTask.stream().map(task->task.getTaskId()).collect(Collectors.toList());
                query.setTaskIds(taskIds);
            }else{
                query.setTaskIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            }
        }else{
            allTask = homeDao.selectDialTaskIdByGroupId(null, null,query.getOrgIds());
        }
        return allTask;
    }

    /**
     * 处理任务统计分析图对应类型的数据
     * @param query
     * @param finalResList
     * @param allTask
     * @return
     */
    private List<PathTopoData> handleStatisticalAnalysisPathTopoData(TaskFaultIndicatorsQuery query, List<PathTopoData> finalResList, List<PathTopoData> allTask) {
        //查询所有的任务
        List<PathTopoData> pathTopoDatasHaveRoute = homeDao.findTaskFaultIndicators(query);
        Map<Integer,PathTopoData> pathTopoDatasMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(pathTopoDatasHaveRoute)){
            pathTopoDatasMap = pathTopoDatasHaveRoute.stream().collect(Collectors.toMap(PathTopoData::getTaskId, config -> config));
        }
        List<PathTopoData> pathTopoDatas = new ArrayList();
        Map<Integer, PathTopoData> finalPathTopoDatasMap = pathTopoDatasMap;
        List<PathTopoData> finalPathTopoDatas = pathTopoDatas;
        allTask.forEach(item->{
            if(null != finalPathTopoDatasMap.get(item.getTaskId())){
                finalPathTopoDatas.add(finalPathTopoDatasMap.get(item.getTaskId()));
            }else{
                finalPathTopoDatas.add(item);
            }
        });
        if (BaseConstant.FIGURE_3 == query.getAlarmType()) {//暂停
            //过滤所有暂停的任务
            finalResList = pathTopoDatas.stream().filter(data -> 0 == data.getStartState()).collect(Collectors.toList());
            finalResList.forEach(item->{
                item.setAlarmType(BaseConstant.FIGURE_4);
            });
        } else {
            //处理发生故障的数据
            pathTopoDatas = pathTopoDatas.stream().filter(data -> 0 != data.getStartState()).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(pathTopoDatas)) {
                List<Integer> taskIds = pathTopoDatas.stream().map(data -> data.getTaskId()).collect(Collectors.toList());
                query.setTaskIds(taskIds);
                List<Integer> recoveryedStatus = new ArrayList<>();
                recoveryedStatus.add(1);
                query.setRecoveryedStatus(recoveryedStatus);
                handleAlarmFilterPathTopoData(query, finalResList, pathTopoDatas);
            }
        }
        return finalResList;
    }

    /**
     * 处理查询条件参数
     * @param query
     * @return
     */
    private List<PathTopoData> handleTaskFaultIndicatorsQueryParams(TaskFaultIndicatorsQuery query) {
        List<Integer> taskIds = Arrays.asList(query.getTaskId().split(",")).stream().filter(taskId -> StringUtils.isNotBlank(taskId)).map(taskId -> Integer.parseInt(taskId)).collect(Collectors.toList());
        if(CollectionUtils.isEmpty(query.getTaskIds())){
            query.setTaskIds(taskIds);
        }else{
            query.getTaskIds().addAll(taskIds);
        }
        List<PathTopoData> pathTopoDatas = homeDao.findTaskFaultIndicators(query);
        if(BaseConstant.FIGURE_1 == query.getAlarmType()){
            List<Integer> alarmTypes = new ArrayList<>();
            alarmTypes.add(BaseConstant.FIGURE_1);
            query.setAlarmTypes(alarmTypes);
        }else if(BaseConstant.FIGURE_2 == query.getAlarmType()){
            List<Integer> alarmTypes = new ArrayList<>();
            alarmTypes.add(BaseConstant.FIGURE_2);
            query.setAlarmTypes(alarmTypes);
            query.setAlarmType(BaseConstant.FIGURE_2);
        }else if(BaseConstant.FIGURE_3 == query.getAlarmType()){
            List<Integer> alarmTypes = new ArrayList<>();
            alarmTypes.add(BaseConstant.FIGURE_3);
            query.setAlarmTypes(alarmTypes);
            query.setAlarmType(BaseConstant.FIGURE_2);
        }else if(BaseConstant.FIGURE_4 == query.getAlarmType()){
            List<Integer> alarmTypes = new ArrayList<>();
            alarmTypes.add(BaseConstant.FIGURE_3);
            alarmTypes.add(BaseConstant.FIGURE_2);
            query.setAlarmTypes(alarmTypes);
            query.setAlarmType(BaseConstant.FIGURE_2);
        }
        List<Integer> recoveryedStatus = new ArrayList<>();
        recoveryedStatus.add(0);
        recoveryedStatus.add(1);
        query.setRecoveryedStatus(recoveryedStatus);
        return pathTopoDatas;
    }

    /**
     * 处理仪表盘-弹框构件通过任务id查询获取告警信息列表
     * @param query
     * @param finalResList
     * @param pathTopoDatas
     */
    private void handleTaskAlarmFilterPathTopoData(TaskFaultIndicatorsQuery query, List<PathTopoData> finalResList, List<PathTopoData> pathTopoDatas) {
        List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeServiceHandle.findAlarmStatisticsNumOptimizePage(query);
        Map<Integer,List<Integer>> faultTaskMap = new HashMap<>();
        Map<Integer,List<Integer>> eventIdsMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)){
            for (AlarmStatisticsNumOptimize alarmStatisticsNumOptimize:alarmStatisticsNumOptimizes) {
                if(!CollectionUtils.isEmpty(faultTaskMap.get(alarmStatisticsNumOptimize.getId()))){
                    List<Integer> alarmTypes = faultTaskMap.get(alarmStatisticsNumOptimize.getId());
                    if(!alarmTypes.contains(alarmStatisticsNumOptimize.getAlarmType())){
                        faultTaskMap.get(alarmStatisticsNumOptimize.getId()).add(alarmStatisticsNumOptimize.getAlarmType());
                    }
                }else{
                    List<Integer> alarmTypes = new ArrayList<>();
                    alarmTypes.add(alarmStatisticsNumOptimize.getAlarmType());
                    faultTaskMap.put(alarmStatisticsNumOptimize.getId(),alarmTypes);
                }
            }
            for (AlarmStatisticsNumOptimize alarmStatisticsNumOptimize:alarmStatisticsNumOptimizes) {
                if(!CollectionUtils.isEmpty(eventIdsMap.get(alarmStatisticsNumOptimize.getId()))){
                    List<Integer> eventIds = eventIdsMap.get(alarmStatisticsNumOptimize.getId());
                    if(!eventIds.contains(alarmStatisticsNumOptimize.getEventId())){
                        eventIdsMap.get(alarmStatisticsNumOptimize.getId()).add(alarmStatisticsNumOptimize.getEventId());
                    }
                }else{
                    List<Integer> eventIds = new ArrayList<>();
                    eventIds.add(alarmStatisticsNumOptimize.getEventId());
                    eventIdsMap.put(alarmStatisticsNumOptimize.getId(),eventIds);
                }
            }
        }
        //根据状态过滤数据
        filterPathTopoData(query, finalResList, pathTopoDatas, faultTaskMap);
        for (PathTopoData pathTopoData:pathTopoDatas) {
            pathTopoData.setAlarmId(query.getAlarmId());
            if(null != eventIdsMap.get(pathTopoData.getTaskId())){
                pathTopoData.setEventIds(eventIdsMap.get(pathTopoData.getTaskId()).stream().map(eventId->String.valueOf(eventId)).distinct().collect(Collectors.joining(",")));
            }
        }
    }
    /**
     * 处理仪表盘-当前拨测任务统计分析查询列表
     * @param query
     * @param finalResList
     * @param pathTopoDatas
     */
    private void handleAlarmFilterPathTopoData(TaskFaultIndicatorsQuery query, List<PathTopoData> finalResList, List<PathTopoData> pathTopoDatas) {
        List<AlarmStatisticsNumOptimize> alarmStatisticsNumOptimizes = homeServiceHandle.findAlarmStatisticsNumOptimizePage(query);
        Map<Integer,List<Integer>> faultTaskMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(alarmStatisticsNumOptimizes)){
            for (AlarmStatisticsNumOptimize alarmStatisticsNumOptimize:alarmStatisticsNumOptimizes) {
                if(!CollectionUtils.isEmpty(faultTaskMap.get(alarmStatisticsNumOptimize.getId()))){
                    List<Integer> alarmTypes = faultTaskMap.get(alarmStatisticsNumOptimize.getId());
                    if(!alarmTypes.contains(alarmStatisticsNumOptimize.getAlarmType())){
                        faultTaskMap.get(alarmStatisticsNumOptimize.getId()).add(alarmStatisticsNumOptimize.getAlarmType());
                    }
                }else{
                    List<Integer> alarmTypes = new ArrayList<>();
                    alarmTypes.add(alarmStatisticsNumOptimize.getAlarmType());
                    faultTaskMap.put(alarmStatisticsNumOptimize.getId(),alarmTypes);
                }
            }
        }
        //根据状态过滤数据
        filterPathTopoData(query, finalResList, pathTopoDatas, faultTaskMap);
    }

    /**
     * 根据状态过滤数据
     * @param query
     * @param finalResList
     * @param pathTopoDatas
     * @param faultTaskIds
     */
    private void filterPathTopoData(TaskFaultIndicatorsQuery query, List<PathTopoData> finalResList, List<PathTopoData> pathTopoDatas, Map<Integer,List<Integer>> faultTaskMap) {
        if (!CollectionUtils.isEmpty(faultTaskMap)) {
            if (BaseConstant.FIGURE_1 == query.getAlarmType() || BaseConstant.FIGURE_2 == query.getAlarmType()) {//中断或劣化
                for (PathTopoData pathTopoData : pathTopoDatas) {
                    if(null != faultTaskMap.get(pathTopoData.getTaskId())){
                        List<Integer> alarmTypes = faultTaskMap.get(pathTopoData.getTaskId());
                        if(!CollectionUtils.isEmpty(alarmTypes)){
                            if(alarmTypes.size()==1){
                                if(alarmTypes.contains(BaseConstant.FIGURE_3)){
                                    pathTopoData.setAlarmType(BaseConstant.FIGURE_3);//丢包劣化
                                }else if(alarmTypes.contains(BaseConstant.FIGURE_1)){
                                    pathTopoData.setAlarmType(BaseConstant.FIGURE_1);//中断
                                }else if(alarmTypes.contains(BaseConstant.FIGURE_2)){
                                    pathTopoData.setAlarmType(BaseConstant.FIGURE_2);//时延劣化
                                }
                            }else {
                                if(alarmTypes.contains(BaseConstant.FIGURE_3) && alarmTypes.contains(BaseConstant.FIGURE_2)){
                                    pathTopoData.setAlarmType(BaseConstant.FIGURE_5);//丢包和时延劣化
                                }
                            }
                        }
                        finalResList.add(pathTopoData);
                    }
                }
            } else if (BaseConstant.FIGURE_0 == query.getAlarmType()) {//正常
                for (PathTopoData pathTopoData : pathTopoDatas) {
                    if(null == faultTaskMap.get(pathTopoData.getTaskId())){
                        pathTopoData.setAlarmType(BaseConstant.FIGURE_0);
                        finalResList.add(pathTopoData);
                    }
                }
            }
        }else{
            if (BaseConstant.FIGURE_0 == query.getAlarmType()) {//正常
                pathTopoDatas.forEach(item->{
                    item.setAlarmType(BaseConstant.FIGURE_0);
                });
                finalResList.addAll(pathTopoDatas);
            }
        }
    }

    /**
     *
     * @param query
     */
    private void handleAlarmTypes(TaskFaultIndicatorsQuery query) {
        List<Integer> alarmTypes = new ArrayList<>();
        if (BaseConstant.FIGURE_1 == query.getAlarmType()) {//1中断
            alarmTypes.add(1);
        } else if (BaseConstant.FIGURE_2 == query.getAlarmType()) {//2劣化
            alarmTypes.add(2);
            alarmTypes.add(3);
        } else if (BaseConstant.FIGURE_0 == query.getAlarmType()) {//0正常
            alarmTypes.add(1);
            alarmTypes.add(2);
            alarmTypes.add(3);
        }
        query.setAlarmTypes(alarmTypes);
    }
}
