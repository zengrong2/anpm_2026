package com.wdkj.plugs.datacacherefresh.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@ConfigurationProperties(prefix = "anpm.sync")
public class BusinessThreadProperty {

    private ExecutorPool executor = new ExecutorPool();
    private SchedulerPool scheduler = new SchedulerPool();


    public ExecutorPool getExecutor() {
        return executor;
    }

    public void setExecutor(ExecutorPool executor) {
        this.executor = executor;
    }

    public SchedulerPool getScheduler() {
        return scheduler;
    }

    public void setScheduler(SchedulerPool scheduler) {
        this.scheduler = scheduler;
    }

    public class SchedulerPool {

        /***
         * 线程池维护线程的最小数量
         */
        private Integer coreSize = 4;

        public Integer getCoreSize() {
            return coreSize;
        }

        public void setCoreSize(Integer coreSize) {
            this.coreSize = coreSize;
        }
    }

    public class ExecutorPool {
        /***
         * 线程池维护线程的最小数量
         */
        private Integer coreSize = 4;
        /***
         * 线程池维护线程的最大数量
         */
        private Integer maxSize = 10;
        /***
         * 活跃时间
         */
        private Integer keepAlive = 60;
        /**
         * 队列最大长度
         */
        private Integer queueCapacity = 1024;

        public Integer getCoreSize() {
            return coreSize;
        }

        public void setCoreSize(Integer coreSize) {
            this.coreSize = coreSize;
        }

        public Integer getMaxSize() {
            return maxSize;
        }

        public void setMaxSize(Integer maxSize) {
            this.maxSize = maxSize;
        }

        public Integer getKeepAlive() {
            return keepAlive;
        }

        public void setKeepAlive(Integer keepAlive) {
            this.keepAlive = keepAlive;
        }

        public Integer getQueueCapacity() {
            return queueCapacity;
        }

        public void setQueueCapacity(Integer queueCapacity) {
            this.queueCapacity = queueCapacity;
        }
    }
}
