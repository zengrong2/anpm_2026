package com.wdkj.plugs.datacacherefresh.schedule;

import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.home.service.IHomeService;
import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.po.DashboardComponent;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import com.wdkj.plugs.utils.security.Sm2Utils;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.PreDestroy;
import jakarta.annotation.Resource;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Component
public class HomeCacheSchedule {
    private static Logger logger = LoggerFactory.getLogger(HomeCacheSchedule.class);
    @Resource
    private IHomeService homeService;

    @Resource
    private IDataCacheRefreshDao dataCacheRefreshDao;

    // 使用线程池处理并发刷新
    private final ExecutorService refreshExecutor = TreadPoolUtil.getInstance().getExecutor();
    private final Lock lockExecute = new ReentrantLock();

    private final Lock onlineUsersLockExecute = new ReentrantLock();
    /**
     * 最近30天任务走势
     */
    private final Lock thirtyDayDialTaskLockExecute = new ReentrantLock();

    private final Lock thirtyDaySpecialTaskLockExecute = new ReentrantLock();

    private final Lock thirtyDayRelayTaskLockExecute = new ReentrantLock();

    //根据前端的密文进行sm2解密
    String privateKey1="7e667c234cd50ea243989090d15d8ac4c4fa312d8087a3efb0e9157096feb18b";
    String publicKey1="047fc238aaaf1ef1e0e334ca4244e3d9fc41f40dcd515aa1dd23f2365999d835caa810481aba795b99462c630a3ed8567d960a4fb735041b2bda1ff3c361273519";

    @Autowired
    private ISecretKeyService secretKeyService;

    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;
    @Autowired
    private RedisUtil redisUtil;

    //获取系统在线用户
    //间隔30秒
    @Scheduled(cron = "0/30 * * * * ?")
    @Async("plugTaskExecutor")
    public void executeHandleOnlineUsers() {
        if (onlineUsersLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 获取系统在线用户开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1系统在线用户
                List<User> onlineUsers = dataCacheRefreshDao.findOnlineStatusUser();
                if(CollectionUtils.isEmpty(onlineUsers)){
                    return;
                }
                //获取组织机构map
                Map<Integer, Org> orgMap = getOrgMap();
                //获取角色map
                Map<Integer, List<Role>> roleMap = getRoleMap();
                onlineUsers.forEach(user->{
                    //获取用户角色权限
                    List<Role> userRoles = roleMap.get(user.getId());
                    if(!CollectionUtils.isEmpty(userRoles)){
                        user.setRoles(userRoles);
                    }
                    //获取用户组织机构及其下级组织机构
                    Org org = orgMap.getOrDefault(user.getOrgId(),null);
                    if(null != org){
                        Integer roleRange = user.getRoleRange();
                        List<Org> children = null;
                        if (Role.AUTH_PERM_ORG == roleRange) {
                            children = dataCacheRefreshDao.queryOrgByTreeNumber(org.getTreeNumber() + "%", null, org.getId(), "depart", null);
                            children.add(org);
                        } else {
                            children = dataCacheRefreshDao.queryOrgByTreeNumber(org.getTreeNumber() + "%", null, null, null, null);
                        }
                        //使用WeekArray字段暂时代替保存orgIds,减少对象嵌套层级并且不改动之前对象字段
                        if(!CollectionUtils.isEmpty(children)){
                            user.setWeekArray(children.stream().distinct().map(Org::getId).collect(Collectors.toList()));
                        }else{
                            user.setWeekArray(new ArrayList<>());
                        }
                        /*org.setChildren(children);
                        user.setOrg(org);*/
                    }
                    //解密用户名
                    String userName = Sm2Utils.decryptKey(user.getUserName(), privateKey1, publicKey1);
                    user.setUserName(userName);
                });
                //2存入缓存
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                redisUtil.saveRedisData(cacheKey, onlineUsers, dataCacheRefreshExpirationTime);
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 获取系统在线用户 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("获取系统在线用户-报错"+e.getMessage());
            } finally {
                onlineUsersLockExecute.unlock();  // 释放锁
                logger.info("---------end 获取系统在线用户-结束任务 Job----------");
            }
        } else {
            logger.info("获取系统在线用户-上一个任务还未完成，跳过本次执行");
        }
    }
    //仪表盘-当前拨测任务统计分析图
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeApiGetProbeTaskPercent() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 当前拨测任务统计分析图开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询拨测任务统计分析图构件
                List<DashboardComponent> dashboardComponentIds = dataCacheRefreshDao.findDashboardComponentByTypeCode("route_statistic");
                if(CollectionUtils.isEmpty(dashboardComponentIds)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData){
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData,User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponentIds) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndDialTaskComponent(dashboardComponent.getId(), user);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 当前拨测任务统计分析图 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("当前拨测任务统计分析图-报错"+e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 当前拨测任务统计分析图-结束任务 Job----------");
            }
        } else {
            logger.info("当前拨测任务统计分析图-上一个任务还未完成，跳过本次执行");
        }
    }


    //仪表盘-当前专线任务统计分析图
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeApiGetSPecialRealTimePercent() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 当前专线任务统计分析图开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询专线任务统计分析图构件
                List<DashboardComponent> dashboardComponentIds = dataCacheRefreshDao.findDashboardComponentByTypeCode("special_statistic");
                if(CollectionUtils.isEmpty(dashboardComponentIds)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData){
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData,User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponentIds) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndSpecialTaskComponent(dashboardComponent.getId(), user);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 当前专线任务统计分析图 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("当前专线任务统计分析图-报错"+e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 当前专线任务统计分析图-结束任务 Job----------");
            }
        } else {
            logger.info("当前专线任务统计分析图-上一个任务还未完成，跳过本次执行");
        }
    }

    //仪表盘-当前中继任务统计分析图
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeApiGetSnmpRealTimePercent() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 当前中继任务统计分析图开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询中继任务统计分析图构件
                List<DashboardComponent> dashboardComponentIds = dataCacheRefreshDao.findDashboardComponentByTypeCode("special_statistic");
                if(CollectionUtils.isEmpty(dashboardComponentIds)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData){
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData,User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponentIds) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndSnmpTaskComponent(dashboardComponent.getId(), user);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 当前中继任务统计分析图 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("当前中继任务统计分析图-报错"+e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 当前中继任务统计分析图-结束任务 Job----------");
            }
        } else {
            logger.info("当前中继任务统计分析图-上一个任务还未完成，跳过本次执行");
        }
    }
    /**
     * 仪表盘-当前拨测任务统计分析图
     * 为指定用户和组件刷新缓存
     */
    private void refreshCacheForUserAndDialTaskComponent(Integer dashboardComponentId, User user) {
        try {
            HomeQuery homeQuery = getHomeQuery(dashboardComponentId, user);
            homeService.getProbeTaskPercent(homeQuery,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }

    /**
     * 仪表盘-当前专线任务统计分析图
     * 为指定用户和组件刷新缓存
     */
    private void refreshCacheForUserAndSpecialTaskComponent(Integer dashboardComponentId, User user) {
        try {
            HomeQuery homeQuery = getHomeQuery(dashboardComponentId, user);
            homeService.getSpecialRealTimePercent(homeQuery,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }

    /**
     * 仪表盘-当前中继任务统计分析图
     * 为指定用户和组件刷新缓存
     */
    private void refreshCacheForUserAndSnmpTaskComponent(Integer dashboardComponentId, User user) {
        try {
            HomeQuery homeQuery = getHomeQuery(dashboardComponentId, user);
            homeService.getSnmpPercent(homeQuery,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }



    //仪表盘-最近30天拨测任务走势
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeThirtyDayDialTaskTrend() {
        if (thirtyDayDialTaskLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 最近30天任务走势 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询拨测任务统计分析图构件
                List<DashboardComponent> dashboardComponentIds = dataCacheRefreshDao.findDashboardComponentByTypeCode("route_alarm_trend");
                if(CollectionUtils.isEmpty(dashboardComponentIds)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData){
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData,User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        List<Integer> sources = new LinkedList<>();
                        sources.add(0);
                        sources.add(4);
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponentIds) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndThirtyDayDialTask(dashboardComponent.getId(), user,sources,dashboardComponent);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 最近30天任务走势 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("最近30天任务走势-报错"+e.getMessage());
            } finally {
                thirtyDayDialTaskLockExecute.unlock();  // 释放锁
                logger.info("---------end 最近30天任务走势-结束任务 Job----------");
            }
        } else {
            logger.info("最近30天任务走势-上一个任务还未完成，跳过本次执行");
        }
    }

    //仪表盘-最近30天专线任务走势
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeThirtyDaySpecialTaskTrend() {
        if (thirtyDaySpecialTaskLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 最近30天专线任务走势 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询拨测任务统计分析图构件
                List<DashboardComponent> dashboardComponentIds = dataCacheRefreshDao.findDashboardComponentByTypeCode("special_alarm_trend");
                if(CollectionUtils.isEmpty(dashboardComponentIds)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData){
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData,User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        List<Integer> sources = new LinkedList<>();
                        sources.add(5);
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponentIds) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndThirtyDaySpecialTask(dashboardComponent.getId(), user,sources,dashboardComponent);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 最近30天专线任务走势 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("最近30天专线任务走势-报错"+e.getMessage());
            } finally {
                thirtyDaySpecialTaskLockExecute.unlock();  // 释放锁
                logger.info("---------end 最近30天专线任务走势-结束任务 Job----------");
            }
        } else {
            logger.info("最近30天专线任务走势-上一个任务还未完成，跳过本次执行");
        }
    }

    //仪表盘-最近30天中继任务走势
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeThirtyDayRelayTaskTrend() {
        if (thirtyDayRelayTaskLockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 最近30天中继任务走势 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询拨测任务统计分析图构件
                List<DashboardComponent> dashboardComponentIds = dataCacheRefreshDao.findDashboardComponentByTypeCode("snmp_alarm_trend");
                if(CollectionUtils.isEmpty(dashboardComponentIds)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData){
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData,User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        List<Integer> sources = new LinkedList<>();
                        sources.add(1);
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponentIds) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndThirtyDayRelayTask(dashboardComponent.getId(), user,sources,dashboardComponent);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 最近30天中继任务走势 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("最近30天中继任务走势-报错"+e.getMessage());
            } finally {
                thirtyDayRelayTaskLockExecute.unlock();  // 释放锁
                logger.info("---------end 最近30天中继任务走势-结束任务 Job----------");
            }
        } else {
            logger.info("最近30天中继任务走势-上一个任务还未完成，跳过本次执行");
        }
    }

    /**
     *  最近30天拨测任务走势
     * 为指定用户和组件刷新缓存
     */
    private void refreshCacheForUserAndThirtyDayDialTask(Integer dashboardComponentId, User user,List<Integer> sources,DashboardComponent dashboardComponent) {
        try {
            HomeQuery homeQuery = getHomeQuery(dashboardComponentId, user);
            homeQuery.setStartTime("");
            homeQuery.setEndTime("");
            homeQuery.setDataSources(sources);
            homeQuery.setStatisticsType(dashboardComponent.getAlarmStatisticsType());
            if(StringUtils.isNotBlank(dashboardComponent.getGroupIds())){
                List<String> groupIdStrs = Arrays.stream(dashboardComponent.getGroupIds().split(",")).map(String::trim).filter(groupId->StringUtils.isNotBlank(groupId)).collect(Collectors.toList());
                if(!CollectionUtils.isEmpty(groupIdStrs)){
                    homeQuery.setGroupIds(groupIdStrs.stream().map(Integer::parseInt).collect(Collectors.toList()));
                }
            }else{
                homeQuery.setGroupIdsStr("");
            }
            homeService.getLinkFaultTrend(homeQuery,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }

    /**
     * 最近30天专线任务走势
     * 为指定用户和组件刷新缓存
     */
    private void refreshCacheForUserAndThirtyDaySpecialTask(Integer dashboardComponentId, User user,List<Integer> sources,DashboardComponent dashboardComponent) {
        try {
            HomeQuery homeQuery = getHomeQuery(dashboardComponentId, user);
            homeQuery.setStartTime("");
            homeQuery.setEndTime("");
            homeQuery.setDataSources(sources);
            homeQuery.setStatisticsType(dashboardComponent.getAlarmStatisticsType());
            if(StringUtils.isNotBlank(dashboardComponent.getGroupIds())){
                List<String> groupIdStrs = Arrays.stream(dashboardComponent.getGroupIds().split(",")).map(String::trim).filter(groupId->StringUtils.isNotBlank(groupId)).collect(Collectors.toList());
                if(!CollectionUtils.isEmpty(groupIdStrs)){
                    homeQuery.setGroupIds(groupIdStrs.stream().map(Integer::parseInt).collect(Collectors.toList()));
                }
            }else{
                homeQuery.setGroupIdsStr("");
            }
            homeService.getSpecialFaultTrend(homeQuery,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }

    /**
     * 最近30天中继任务走势
     * 为指定用户和组件刷新缓存
     */
    private void refreshCacheForUserAndThirtyDayRelayTask(Integer dashboardComponentId, User user,List<Integer> sources,DashboardComponent dashboardComponent) {
        try {
            HomeQuery homeQuery = getHomeQuery(dashboardComponentId, user);
            homeQuery.setStartTime("");
            homeQuery.setEndTime("");
            homeQuery.setDataSources(sources);
            homeQuery.setStatisticsType(dashboardComponent.getAlarmStatisticsType());
            if(StringUtils.isNotBlank(dashboardComponent.getGroupIds())){
                List<String> groupIdStrs = Arrays.stream(dashboardComponent.getGroupIds().split(",")).map(String::trim).filter(groupId->StringUtils.isNotBlank(groupId)).collect(Collectors.toList());
                if(!CollectionUtils.isEmpty(groupIdStrs)){
                    homeQuery.setGroupIds(groupIdStrs.stream().map(Integer::parseInt).collect(Collectors.toList()));
                }
            }else{
                homeQuery.setGroupIdsStr("");
            }
            homeService.getRelayFaultTrend(homeQuery,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }

    /**
     * 获取查询条件对象
     * @param dashboardComponentId
     * @param user
     * @return
     */
    private HomeQuery getHomeQuery(Integer dashboardComponentId, User user) throws ServiceException {
        HomeQuery homeQuery = new HomeQuery();
        homeQuery.setComponentId(dashboardComponentId);
        homeQuery.setStartTime(DateUtil.formatDay(new Date()));
        homeQuery.setEndTime(DateUtil.formatDay(new Date()));
        //获得组织id集合
        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getWeekArray();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                creatorId = user.getId();
            }
        }
        homeQuery.setOrgIds(orgIds);
        homeQuery.setCreatorId(creatorId);
        return homeQuery;
    }

    /**
     * 获取角色map
     * @return
     */
    private Map<Integer, List<Role>> getRoleMap() {
        List<Role> roles = dataCacheRefreshDao.findRoleList();
        Map<Integer,List<Role>> roleMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(roles)){
            roleMap = roles.stream().filter(role->null != role.getCreatorId()).collect(Collectors.groupingBy(Role::getCreatorId));
        }
        return roleMap;
    }

    /**
     * 获取组织机构map
     * @return
     */
    private Map<Integer, Org> getOrgMap() {
        Map<Integer,Org> orgMap = new HashMap<>();
        List<Org> orgAll = dataCacheRefreshDao.findAllOrg();
        if(!CollectionUtils.isEmpty(orgAll)){
            orgMap = orgAll.stream().collect(Collectors.toMap(Org::getId, org -> org));
        }
        return orgMap;
    }
    /**
     * 应用关闭时清理线程池
     */
    @PreDestroy
    public void destroy() {
        if (refreshExecutor != null && !refreshExecutor.isShutdown()) {
            refreshExecutor.shutdown();
            try {
                if (!refreshExecutor.awaitTermination(30, TimeUnit.SECONDS)) {
                    refreshExecutor.shutdownNow();
                }
            } catch (InterruptedException e) {
                refreshExecutor.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
    }
}
