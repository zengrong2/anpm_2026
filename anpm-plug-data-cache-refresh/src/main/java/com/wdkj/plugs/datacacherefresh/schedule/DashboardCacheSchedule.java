package com.wdkj.plugs.datacacherefresh.schedule;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.dashboard.service.IDashboardEngineAlarmService;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.model.bo.ComponentRealAlarmQuery;
import com.wdkj.plugs.model.po.DashboardComponent;
import com.wdkj.plugs.model.po.ProbeTaskRGroup;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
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
public class DashboardCacheSchedule {
    private static Logger logger = LoggerFactory.getLogger(DashboardCacheSchedule.class);
    @Resource
    private IDashboardEngineAlarmService dashboardEngineAlarmService;

    @Resource
    private IDataCacheRefreshDao dataCacheRefreshDao;

    // 使用线程池处理并发刷新
    private final ExecutorService refreshExecutor = TreadPoolUtil.getInstance().getExecutor();
    private final Lock lockExecute = new ReentrantLock();
    private final Lock lockTwoExecute = new ReentrantLock();
    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;
    @Autowired
    private RedisUtil redisUtil;
    //仪表盘-实时告警
    /*//间隔三十秒
    @Scheduled(cron = "0/30 * * * * ?")*/
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeApiGetFaultListByQuery() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 仪表盘实时告警开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //1查询实施告警构件
                List<DashboardComponent> dashboardComponents = dataCacheRefreshDao.findDashboardComponentByTypeCode("real_time_alarm");
                if(CollectionUtils.isEmpty(dashboardComponents)){
                    return;
                }
                //2系统在线用户
                String cacheKey = CacheKeyGenerator.generateFaultListKey("getonlineUsers", null, null);
                Object redisData = redisUtil.getCompressed(cacheKey);
                if(null != redisData) {
                    List<User> onlineUsers = ObjectConvertToVarietyUtil.toList(redisData, User.class);
                    if(!CollectionUtils.isEmpty(onlineUsers)){
                        // 使用CompletableFuture进行并发处理
                        List<CompletableFuture<Void>> futures = new ArrayList<>();
                        for (DashboardComponent dashboardComponent : dashboardComponents) {
                            for (User user : onlineUsers) {
                                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                                    refreshCacheForUserAndComponent(dashboardComponent.getId(), user);
                                }, refreshExecutor);
                                futures.add(future);
                            }
                        }
                        // 等待所有任务完成
                        CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    }
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 仪表盘实时告警 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("仪表盘实时告警-报错"+e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 仪表盘实时告警-结束任务 Job----------");
            }
        } else {
            logger.info("仪表盘实时告警-上一个任务还未完成，跳过本次执行");
        }
    }

    /**
     * 为指定用户和组件刷新缓存
     * @param dashboardComponentId
     * @param user
     */
    private void refreshCacheForUserAndComponent(Integer dashboardComponentId, User user) {
        try {
            ComponentRealAlarmQuery query = new ComponentRealAlarmQuery();
            query.setComponentId(dashboardComponentId);
            List<Integer> orgIds = getQueryOrgIds(user);
            dashboardEngineAlarmService.getFaultListByQueryTemp(query, orgIds,true);
            logger.debug("Refreshed cache for user: {}, component: {}", user.getId(), dashboardComponentId);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            logger.error("Failed to refresh cache for user: {}, component: {}", user.getId(), dashboardComponentId, e);
        }
    }

    /**
     * 获取查询组织机构id
     * @param user
     * @return
     */
    private List<Integer> getQueryOrgIds(User user) {
        List<Integer> orgIds = null;
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getWeekArray();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                orgIds = Lists.newArrayList(user.getOrgId());
            }
        }
        return orgIds;
    }


    //仪表盘-监测目标分布图-选择展示目标-拨测任务列表中分组信息
    //间隔1分钟
    @Scheduled(cron = "0 */2 * * * ?")
    @Async("plugTaskExecutor")
    public void executeGroupInfos() {
        if (lockTwoExecute.tryLock()) {  // 尝试获取锁
            try {
                //获取拨测任务分组信息
                List<ProbeTaskRGroup> probeTaskRGroups = dataCacheRefreshDao.findGroupInfos();
                if(!CollectionUtils.isEmpty(probeTaskRGroups)){
                    Map<Integer, String> probeTaskRGroupsMap = probeTaskRGroups.stream().collect(Collectors.groupingBy(ProbeTaskRGroup::getTaskId,Collectors.mapping(ProbeTaskRGroup::getGroupName,Collectors.joining(","))));
                    String cacheKey = CacheKeyGenerator.generateFaultListKey("dashboardTaskList", "groupInfos", null);
                    redisUtil.saveRedisData(cacheKey, probeTaskRGroupsMap, dataCacheRefreshExpirationTime); // 30分钟
                }
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("仪表盘-监测目标分布图-报错"+e.getMessage());
            } finally {
                lockTwoExecute.unlock();  // 释放锁
                logger.info("---------end 仪表盘-监测目标分布图-结束任务 Job----------");
            }
        } else {
            logger.info("仪表盘-监测目标分布图-上一个任务还未完成，跳过本次执行");
        }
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
