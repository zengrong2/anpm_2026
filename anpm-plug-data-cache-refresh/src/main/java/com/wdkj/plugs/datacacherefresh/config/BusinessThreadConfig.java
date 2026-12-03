package com.wdkj.plugs.datacacherefresh.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.util.concurrent.ThreadPoolExecutor;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/4/17
 * 描述：
 */
@Configuration
@EnableScheduling
@EnableAsync(proxyTargetClass = true)
@EnableConfigurationProperties(BusinessThreadProperty.class)
public class BusinessThreadConfig {

    private static Logger logger = LoggerFactory.getLogger(BusinessThreadConfig.class);

    @Autowired
    private BusinessThreadProperty businessThreadProperty;

    /***
     *   异步注解 @Async 执行的线程池
     */
    @Bean(name = "plugTaskExecutor", destroyMethod = "shutdown")
    public ThreadPoolTaskExecutor taskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        // 核心线程数
        executor.setCorePoolSize(businessThreadProperty.getExecutor().getCoreSize());
        // 最大线程数
        executor.setMaxPoolSize(businessThreadProperty.getExecutor().getMaxSize());
        // 队列容量
        executor.setQueueCapacity(businessThreadProperty.getExecutor().getQueueCapacity());
        //
        executor.setKeepAliveSeconds(businessThreadProperty.getExecutor().getKeepAlive());
        executor.setThreadNamePrefix("plugServer-async-thead-");
        // rejection-policy：当pool已经达到max size的时候，如何处理新任务
        // CALLER_RUNS：不在新线程中执行任务，而是有调用者所在的线程来执行
        executor.setRejectedExecutionHandler(new EventExecutorRejectHandle());

        // 设置线程池关闭时等待任务完成的最长时间
        executor.setAwaitTerminationSeconds(300);
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.initialize();
        return executor;
    }

    private static class EventExecutorRejectHandle extends ThreadPoolExecutor.CallerRunsPolicy {
        @Override
        public void rejectedExecution(Runnable r, ThreadPoolExecutor e) {
            logger.error("event executor reject");
            super.rejectedExecution(r, e);
        }
    }


    @Autowired
    @Qualifier("plugTaskExecutor")
    private ThreadPoolTaskExecutor taskExecutor;

    // 每分钟执行一次
    @Scheduled(fixedRate = 60000)
    public void monitor() {
        if (logger.isWarnEnabled()) {
            ThreadPoolExecutor executor = taskExecutor.getThreadPoolExecutor();
            logger.warn("plugTaskExecutor监控信息：");
            logger.warn("核心线程数：{}", executor.getCorePoolSize());
            logger.warn("活跃线程数：{}", executor.getActiveCount());
            logger.warn("最大线程数：{}", executor.getMaximumPoolSize());
            logger.warn("队列大小：{}", executor.getQueue().size());
            logger.warn("已完成任务数：{}", executor.getCompletedTaskCount());
            // 如果队列大小超过阈值，可以发出告警
            if (executor.getQueue().size() > 1000) {
                logger.warn("线程池队列任务堆积超过1000，当前为：{}", executor.getQueue().size());
            }
        }
    }
}
