package com.wdkj.plugs.datacacherefresh.schedule;

import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.datacacherefresh.service.IDestIpNameServer;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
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
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Component
public class SpecialDataOperatorSchedule {

    private static Logger logger = LoggerFactory.getLogger(SpecialDataOperatorSchedule.class);
    @Resource
    private IDataCacheRefreshDao dataCacheRefreshDao;

    // 使用线程池处理并发刷新
    private final Lock lockExecute = new ReentrantLock();
    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;
    @Autowired
    private RedisUtil redisUtil;

    //专线运营商
    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeDestIpNameQuery() {
        if (lockExecute.tryLock()) {  // 尝试获取锁
            try {
                logger.info("---------start 任务目标ip名称开始 Job----------");
                long c = System.currentTimeMillis() / 1000;
                //获取所有专线数据得运营商信息
                List<SpecialDataOperatorCache> specialDataIpList = dataCacheRefreshDao.findSpecialDataOperatorByOrgIds(Collections.EMPTY_LIST);
                if (!CollectionUtils.isEmpty(specialDataIpList)) {
                    Map<Integer,List<SpecialDataOperatorCache>>  groupedMap = specialDataIpList.stream().filter(sp->null != sp.getOrgId()).collect(Collectors.groupingBy(SpecialDataOperatorCache::getOrgId));
                    groupedMap.entrySet().stream().forEach(entry -> {
                        String cacheKey = CacheKeyGenerator.generateFaultListKey(BaseConstant.SPECIAL_DATA_OPERATOR_CACHE_NAME, entry.getKey(), null);
                        redisUtil.saveRedisData(cacheKey, entry.getValue(), dataCacheRefreshExpirationTime); // 30分钟
                    });
                }
                long d = System.currentTimeMillis() / 1000;
                logger.info("---------end 任务目标ip名称 Job----------开始时间:" + DateUtil.secondToDate(c) + "结束时间:" + DateUtil.secondToDate(d) + "相差:" + (d - c) / 60 + "分钟");
            } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
                logger.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
                throw new RuntimeException(ex);
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("任务目标ip名称-报错" + e.getMessage());
            } finally {
                lockExecute.unlock();  // 释放锁
                logger.info("---------end 任务目标ip名称-结束任务 Job----------");
            }
        } else {
            logger.info("任务目标ip名称-上一个任务还未完成，跳过本次执行");
        }
    }
}
