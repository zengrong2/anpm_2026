package com.wdkj.plugs.datacacherefresh.schedule;

import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.dao.click.IDataCacheRefreshClickDao;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Component
public class PathTopoCacheSchedule {
    private static Logger logger = LoggerFactory.getLogger(PathTopoCacheSchedule.class);
    @Resource
    private IDataCacheRefreshDao dataCacheRefreshDao;
    @Resource
    private IDataCacheRefreshClickDao dataCacheRefreshClickDao;
    // 使用线程池处理并发刷新
    private final Lock deviceTypLockExecute = new ReentrantLock();
    private final Lock delayloseLockExecute = new ReentrantLock();
    private final Lock snmpFlowSpeedLockExecute = new ReentrantLock();
    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;

    @Autowired
    private RedisUtil redisUtil;

    @Value("${delayPacketLossFlowQueryMinute:5}")
    private Integer delayPacketLossFlowQueryMinute;

    //路径拓扑获取设备类型deviceTypeMap
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeHandleDeviceTypeMap() {
        if (deviceTypLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 路径拓扑获取设备类型deviceTypeMap开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                Map<Integer, Map<String, Integer>> orgIdAndDeviceTypeMap = new HashMap<>();
                //通过key是组织机构id进行分组,value是设备类型信息,方便查询
                getOrgIdAndDeviceTypeMap(orgIdAndDeviceTypeMap);
                if(!CollectionUtils.isEmpty(orgIdAndDeviceTypeMap)){
                    for (Map.Entry<Integer, Map<String, Integer>> entry : orgIdAndDeviceTypeMap.entrySet()) {
                        Integer keyOrgId = entry.getKey();
                        Map<String, Integer> valueMap = entry.getValue();
                        String cacheKey = CacheKeyGenerator.generateFaultListKey("deviceTypeMapQuery", keyOrgId, null);
                        redisUtil.saveRedisData(cacheKey, valueMap, dataCacheRefreshExpirationTime); // 30分钟
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 路径拓扑获取设备类型deviceTypeMap Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("路径拓扑获取设备类型deviceTypeMap-报错"+e.getMessage());
            } finally {
                deviceTypLockExecute.unlock();  // 释放锁
                logger.info("---------end 路径拓扑获取设备类型deviceTypeMap-结束任务 Job----------");
            }
        } else {
            logger.info("路径拓扑获取设备类型deviceTypeMap-上一个任务还未完成，跳过本次执行");
        }
    }

    //获取时间范围内-路径拓扑-路径节点对-最新data_v4_时延丢包数据
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeRouteParaLatestDelayloseMap() {
        if (delayloseLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 路径拓扑获取路径节点对-最新data_v4_时延丢包数据开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                String traceTablePrefix = DynamicTableContext.traceTablePrefix;
                Integer traceTableCount = DynamicTableContext.traceTableCount;
                if(StringUtils.isNotBlank(traceTablePrefix) && null != traceTableCount){
                    // 查询路径拓扑加载时延流量周期配置 分钟数
                    Integer delayLossFlowMinute = getPathTopoDelayLossFlowMinute();
                    Long startTimeLong = null;
                    Long endTimeLong = null;
                    if (null != delayLossFlowMinute) {
                        Date now = new Date();
                        String endTime = DateUtil.getTimeStr(now);
                        String startTime = DateUtil.currDataAddReduceHMSNum(now, 2, -delayLossFlowMinute);
                        startTimeLong = DateUtil.dateToStampTwo(startTime);
                        endTimeLong = DateUtil.dateToStampTwo(endTime);
                    }
                    List<String> tableNames = new ArrayList<>();
                    for (int tableIndex = 0; tableIndex < traceTableCount; tableIndex++) {
                        tableNames.add(traceTablePrefix+tableIndex);
                    }
                    //获取查询结果
                    List<RouteParaQuery> linkDataAllList = new LinkedList<>();
                    // 将 tableNames 按每10个分组
                    int tableNamesBatchSize = 10;
                    for (int i = 0; i < tableNames.size(); i += tableNamesBatchSize) {
                        List<String> queryTableNames = tableNames.subList(i, Math.min(i + tableNamesBatchSize, tableNames.size()));
                        List<RouteParaQuery> batchResult = dataCacheRefreshClickDao.getLinkDataListBatch(queryTableNames, startTimeLong, endTimeLong);
                        if (!CollectionUtils.isEmpty(batchResult)) {
                            linkDataAllList.addAll(batchResult);
                        }
                    }
                    if(!CollectionUtils.isEmpty(linkDataAllList)){
                        Map<Integer,List<RouteParaQuery>> linkDataAllMap = linkDataAllList.stream().filter(route->null != route.getRouteId()).collect(Collectors.groupingBy(RouteParaQuery::getRouteId));
                        String cacheKey = CacheKeyGenerator.generateFaultListKey("routeParaLatestDelayLose", null, null);
                        redisUtil.saveRedisData(cacheKey, linkDataAllMap, dataCacheRefreshExpirationTime); // 30分钟
                        /*CacheUtil.put(cacheKey, deviceTypeMap, dataCacheRefreshExpirationTime); // 设置30分钟过期时间*/
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 路径拓扑获取路径节点对-最新data_v4_时延丢包数据 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("路径拓扑获取路径节点对-最新data_v4_时延丢包数据-报错"+e.getMessage());
            } finally {
                delayloseLockExecute.unlock();  // 释放锁
                logger.info("---------end 路径拓扑获取路径节点对-最新data_v4_时延丢包数据-结束任务 Job----------");
            }
        } else {
            logger.info("路径拓扑获取路径节点对-最新data_v4_时延丢包数据-上一个任务还未完成，跳过本次执行");
        }
    }


    //获取时间范围内-路径拓扑--最新snmp_flow_流速数据
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeRouteLatestSnmpFlowSpeedMap() {
        if (snmpFlowSpeedLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 路径拓扑获取路径节点对-最新data_v4_时延丢包数据开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                String snmpFlowTablePrefix = DynamicTableContext.snmpFlowTablePrefix;
                Integer snmpFlowTableCount = DynamicTableContext.snmpFlowTableCount;
                if(StringUtils.isNotBlank(snmpFlowTablePrefix) && null != snmpFlowTableCount){
                    // 查询路径拓扑加载时延流量周期配置 分钟数
                    Integer delayLossFlowMinute = getPathTopoDelayLossFlowMinute();
                    Long startTimeLong = null;
                    Long endTimeLong = null;
                    if (null != delayLossFlowMinute) {
                        Date now = new Date();
                        String endTime = DateUtil.getTimeStr(now);
                        String startTime = DateUtil.currDataAddReduceHMSNum(now, 2, -delayLossFlowMinute);
                        startTimeLong = DateUtil.dateToStampTwo(startTime);
                        endTimeLong = DateUtil.dateToStampTwo(endTime);
                    }
                    List<String> tableNames = new ArrayList<>();
                    for (int tableIndex = 0; tableIndex < snmpFlowTableCount; tableIndex++) {
                        tableNames.add(snmpFlowTablePrefix+tableIndex);
                    }
                    //获取查询结果
                    List<RouteFlowPara> linkDataAllList = new LinkedList<>();
                    // 将 tableNames 按每10个分组
                    int tableNamesBatchSize = 5;
                    for (int i = 0; i < tableNames.size(); i += tableNamesBatchSize) {
                        List<String> queryTableNames = tableNames.subList(i, Math.min(i + tableNamesBatchSize, tableNames.size()));
                        List<RouteFlowPara> batchResult = dataCacheRefreshClickDao.getSnmpFlowsByTables(queryTableNames, startTimeLong, endTimeLong);
                        if (!CollectionUtils.isEmpty(batchResult)) {
                            linkDataAllList.addAll(batchResult);
                        }
                    }
                    if(!CollectionUtils.isEmpty(linkDataAllList)){
                        Map<Integer,List<RouteFlowPara>> linkDataAllMap = linkDataAllList.stream().filter(route->null != route.getOrgId()).collect(Collectors.groupingBy(RouteFlowPara::getOrgId));
                        String cacheKey = CacheKeyGenerator.generateFaultListKey("routeLatestSnmpFlowSpeed", null, null);
                        redisUtil.saveRedisData(cacheKey, linkDataAllMap, dataCacheRefreshExpirationTime); // 30分钟
                        /*CacheUtil.put(cacheKey, deviceTypeMap, dataCacheRefreshExpirationTime); // 设置30分钟过期时间*/
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 路径拓扑获取路径节点对-最新data_v4_时延丢包数据 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("路径拓扑获取路径节点对-最新data_v4_时延丢包数据-报错"+e.getMessage());
            } finally {
                snmpFlowSpeedLockExecute.unlock();  // 释放锁
                logger.info("---------end 路径拓扑获取路径节点对-最新data_v4_时延丢包数据-结束任务 Job----------");
            }
        } else {
            logger.info("路径拓扑获取路径节点对-最新data_v4_时延丢包数据-上一个任务还未完成，跳过本次执行");
        }
    }

    /***
     *  感觉这里的 查询时长 没有意义， 因为 抽取是抽取的最近的 3 分钟的数据存库。数据库表里面只会有最近的三分钟的数据。这里的查询时间没有多大的意义。
     *  为了兼容之前的代码的写法，估这里还是按照时间查询，还是按照之前的查询时间。
     */
    private Integer getPathTopoDelayLossFlowMinute() {
        String value = dataCacheRefreshDao.getPathTopoDelayLossFlowMinute();
        if (StringUtils.isBlank(value)) {
            // 默认值为 3 分钟
            return delayPacketLossFlowQueryMinute;
        }
        return Integer.valueOf(value);
    }
    /**
     * 通过key是组织机构id进行分组,value是设备类型信息,方便查询
     * @param orgIdAndDeviceTypeMap
     */
    private void getOrgIdAndDeviceTypeMap(Map<Integer, Map<String, Integer>> orgIdAndDeviceTypeMap) {
        List<Device> allDevice = dataCacheRefreshDao.finAllDeviceByOrgIds(null);
        if (!CollectionUtils.isEmpty(allDevice)) {
            for (Device device : allDevice) {
                Integer orgId = device.getOrgId();
                String compositeKey = device.getDeviceIp();
                Integer deviceType = device.getDeviceType();
                orgIdAndDeviceTypeMap.putIfAbsent(orgId, new HashMap<>());
                Map<String, Integer> innerMap = orgIdAndDeviceTypeMap.get(orgId);
                if (!innerMap.containsKey(compositeKey)) {
                    innerMap.put(compositeKey, deviceType);
                }
            }
            List<Device> snmpDevPortVos = dataCacheRefreshDao.finAllDeviceByDevIds(null);
            if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                for (Device device : snmpDevPortVos) {
                    Integer orgId = device.getOrgId();
                    String compositeKey = device.getDeviceIp();
                    Integer deviceType = device.getDeviceType();
                    orgIdAndDeviceTypeMap.putIfAbsent(orgId, new HashMap<>());
                    Map<String, Integer> innerMap = orgIdAndDeviceTypeMap.get(orgId);
                    if (!innerMap.containsKey(compositeKey)) {
                        innerMap.put(compositeKey, deviceType);
                    }
                }
            }
        }
    }
}
