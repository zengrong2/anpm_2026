package com.wdkj.plugs.datacacherefresh.schedule;

import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.service.IDataCacheRefreshService;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.date.DateUtil;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

@Component
public class VirtualHostNodeSchedule {
    private static Logger logger = LoggerFactory.getLogger(VirtualHostNodeSchedule.class);

    // 使用线程池处理并发刷新
    private final Lock lockExecute = new ReentrantLock();
    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;

    @Resource
    private IDataCacheRefreshService dataCacheRefreshTempService;

    @Autowired
    private RedisUtil redisUtil;

    //链路虚拟节点查询
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeVirtualHostNodeQuery() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 链路虚拟节点查询开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //获取所有虚拟节点设备信息
                Map<String, NodeIpDeviceName> nodeIpDeviceNameMap = dataCacheRefreshTempService.batchQueryVirtualHostNode();
                if (CollectionUtils.isEmpty(nodeIpDeviceNameMap)) {
                    nodeIpDeviceNameMap = Collections.EMPTY_MAP;
                }
                String cacheKey = CacheKeyGenerator.generateFaultListKey("batchQueryVirtualHostNode", null, null);
                redisUtil.saveRedisData(cacheKey, nodeIpDeviceNameMap, dataCacheRefreshExpirationTime); // 30分钟
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 链路虚拟节点查询 Job----------开始时间:" + DateUtil.secondToDate(c) + "结束时间:" + DateUtil.secondToDate(d) + "相差:" + (d - c) / 60 + "分钟");
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("链路虚拟节点查询-报错" + e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 链路虚拟节点查询-结束任务 Job----------");
            }
        } else {
            logger.info("链路虚拟节点查询-上一个任务还未完成，跳过本次执行");
        }
    }
}
