package com.wdkj.plugs.datacacherefresh.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadPoolExecutor;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/12/12
 * 描述：
 */
@Configuration
public class ScheduleConfiguration implements SchedulingConfigurer {

    @Autowired
    private BusinessThreadProperty businessThreadProperty;

    private final Logger logger = LoggerFactory.getLogger(ScheduleConfiguration.class);

    @Override
    public void configureTasks(ScheduledTaskRegistrar scheduledTaskRegistrar) {
        logger.info("初始化线程池...");
        scheduledTaskRegistrar.setScheduler(setTaskExecutors());
    }

    /***
     *   任务调度器线程
     */
    @Bean(destroyMethod = "shutdown", name = "threadPoolTaskScheduler")
    public ThreadPoolTaskScheduler setTaskExecutors() {
        ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();
        // 1. 根据业务需求设置线程数（建议公式）
        // 计算方式：预估的并发任务数 + 缓冲
//        int cpuCores = Runtime.getRuntime().availableProcessors();
        // 基础线程数
//        int poolSize = Math.max(4, cpuCores+1);
        // 在测试服务器上验证了，最大活跃的线程数为：6 ,因此在这里配置成8 ，不能配置了过大。
        int poolSize = businessThreadProperty.getScheduler().getCoreSize();
        scheduler.setPoolSize(poolSize);
        scheduler.setThreadNamePrefix("plugServer-task-scheduler-");
        // 生产环境等待更长
        // 表示在关闭时等待任务完成的最大时间为300秒。这个时间需要根据任务的最大执行时间来设定。如果任务执行时间超过300秒，那么线程池可能被强制关闭，导致任务中断
        scheduler.setAwaitTerminationSeconds(300);
        // 表示在关闭时等待正在执行的任务完成。这可以确保任务不会在中间被中断
        scheduler.setWaitForTasksToCompleteOnShutdown(true);
        // 表示取消的任务会被移除。这有助于避免内存泄漏
        scheduler.setRemoveOnCancelPolicy(true);

        // 4. 【重要】错误处理器
        scheduler.setErrorHandler(t -> {
            logger.error("Scheduled task execution error", t);
        });

        // 5. 【重要】拒绝策略（当线程池满时）
        // 当线程池和队列都满了之后，新提交的任务会被拒绝。默认的拒绝策略是AbortPolicy
        scheduler.setRejectedExecutionHandler(new ThreadPoolExecutor.CallerRunsPolicy());

        scheduler.initialize();
        logger.info("配置了多线程调度器，线程数: {}", poolSize);
        return scheduler;
    }

    @Autowired
    @Qualifier("threadPoolTaskScheduler")
    private ThreadPoolTaskScheduler taskScheduler;

    // 每分钟执行一次
    @Scheduled(fixedRate = 60000)
    public void monitor() {
        if (logger.isWarnEnabled()) {
            ScheduledThreadPoolExecutor executor = taskScheduler.getScheduledThreadPoolExecutor();
            logger.warn("ThreadPoolTaskScheduler监控信息：");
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
