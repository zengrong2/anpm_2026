package com.wdkj.plugs.datacacherefresh.schedule;

import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.model.vo.VLinkRouteVo;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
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
public class PhysTopologyCacheSchedule {
    private static Logger logger = LoggerFactory.getLogger(PhysTopologyCacheSchedule.class);
    @Resource
    private IDataCacheRefreshDao dataCacheRefreshDao;
    // 使用线程池处理并发刷新
    private final Lock lockExecute = new ReentrantLock();
    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;
    @Autowired
    private RedisUtil redisUtil;
    //物理拓扑获取端口带宽
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executePhysTopologyQueryMap() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 物理拓扑获取端口带宽 开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //获取所有端口带宽信息
                List<VLinkRouteVo> allPorts = dataCacheRefreshDao.getAllPorts();
                if (!CollectionUtils.isEmpty(allPorts)) {
                    String cacheKey = CacheKeyGenerator.generateFaultListKey("getPhysTopologyResult", "getAllPorts", null);
                    Map<String, String> portMap = allPorts.stream().collect(Collectors.toMap(
                                    VLinkRouteVo::getDevPortId,vo -> Optional.ofNullable(vo.getBandwidth()).orElse("0"),
                                    (oldValue, newValue) -> oldValue));
                    redisUtil.saveRedisData(cacheKey, portMap, dataCacheRefreshExpirationTime); // 30分钟
                    /*CacheUtil.put(cacheKey, portMap, dataCacheRefreshExpirationTime); // 设置30分钟过期时间*/
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 物理拓扑获取端口带宽 Job----------开始时间:"+ DateUtil.secondToDate(c)+"结束时间:"+ DateUtil.secondToDate(d)+"相差:"+(d-c)/60+"分钟");
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("物理拓扑获取端口带宽-报错"+e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 物理拓扑获取端口带宽-结束任务 Job----------");
            }
        } else {
            logger.info("物理拓扑获取端口带宽-上一个任务还未完成，跳过本次执行");
        }
    }
}
