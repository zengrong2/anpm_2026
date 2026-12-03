package com.wdkj.plugs.probetask.service.impl;

import com.wdkj.plugs.model.bo.SysDialConfigImportDataRecordQuery;
import com.wdkj.plugs.probetask.dao.SysDialConfigImportDataRecordMapper;
import com.wdkj.plugs.probetask.service.ISysDialConfigDestIpNameServer;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/9/19
 * 描述：
 */
@Component
public class UpdateTaskDestIpNameAutoRefreshService implements DisposableBean, ApplicationListener<ContextRefreshedEvent> {

    private static Logger logger = LoggerFactory.getLogger(UpdateTaskDestIpNameAutoRefreshService.class);

    private ScheduledThreadPoolExecutor poolExecutor = null;

    private List<ScheduledFuture<?>> scheduledFutures = new ArrayList<>(10);

    @Resource
    private ISysDialConfigDestIpNameServer sysDialConfigDestIpNameServer;
    @Resource
    private SysDialConfigImportDataRecordMapper sysDialConfigImportDataRecordMapper;
    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        this.poolExecutor = TreadPoolUtil.getInstance().getScheduledPoolExecutor();
        // 开发环境关闭，正式环境启动
        if (StringUtils.equalsIgnoreCase("pro", activeProfiles)) {
//            // 添加定时任务 1
//            ScheduledFuture<?> scheduledFuture = poolExecutor.scheduleWithFixedDelay(new UpdateTaskDestIpNameAutoRefreshRunnable(), 0, 60, TimeUnit.SECONDS);
//            scheduledFutures.add(scheduledFuture);
            // 添加定时任务 2（定时删除导入的数据记录）
            ScheduledFuture<?> scheduledFuture1 = poolExecutor.scheduleWithFixedDelay(new DeleteTaskImportDataRecordAutoRefreshRunnable(), 5, 30, TimeUnit.MINUTES);
            scheduledFutures.add(scheduledFuture1);
        }
    }

    @Override
    public void destroy() throws Exception {
        for (ScheduledFuture<?> scheduledFuture : scheduledFutures) {
            if (scheduledFuture != null) {
                // false表示不强制取消正在执行的任务
                scheduledFuture.cancel(false);
            }
        }
        TreadPoolUtil.getInstance().shutdown();
    }

    private class UpdateTaskDestIpNameAutoRefreshRunnable implements Runnable {

        @Override
        public void run() {
            long start = System.currentTimeMillis();
            // 开发环境关闭，正式环境启动
            sysDialConfigDestIpNameServer.updateTaskDestIpName();
            long end = System.currentTimeMillis();
            logger.info("加载拨测任务的目标名称,共花费 time : {} s", (end - start) / 1000);
        }
    }

    /***
     *  删除导入的数据记录
     */
    private class DeleteTaskImportDataRecordAutoRefreshRunnable implements Runnable {

        @Override
        public void run() {
            try {
                // 删除10 分钟之前的数据
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime dateTime = now.minusMinutes(30);
                SysDialConfigImportDataRecordQuery recordQuery = new SysDialConfigImportDataRecordQuery();
                recordQuery.setExpiredTimeLessThanEq(dateTime);
                sysDialConfigImportDataRecordMapper.deleteBySelective(recordQuery);
            } catch (Exception e) {
                logger.error("删除拨测任务导入数据失败，error=>", e);
            }
        }
    }
}
