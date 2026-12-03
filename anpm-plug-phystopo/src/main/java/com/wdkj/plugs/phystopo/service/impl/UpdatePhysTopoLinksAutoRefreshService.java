package com.wdkj.plugs.phystopo.service.impl;

import com.wdkj.plugs.model.vo.topo.PhySetting;
import com.wdkj.plugs.phystopo.dao.mysql.IPhysTopoLinksDao;
import com.wdkj.plugs.phystopo.service.IPhysTopoLinksService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/9/19
 * 描述：
 */
@Component
public class UpdatePhysTopoLinksAutoRefreshService implements DisposableBean, ApplicationListener<ContextRefreshedEvent> {

    private static Logger logger = LoggerFactory.getLogger(UpdatePhysTopoLinksAutoRefreshService.class);

    private volatile ScheduledThreadPoolExecutor poolExecutor = null;

    @Autowired
    private IPhysTopoLinksService physTopoLinksService;
    @Autowired
    private IPhysTopoLinksDao physTopoLinksDao;

    private final AtomicBoolean execState = new AtomicBoolean(false);

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        // 开发环境关闭，正式环境启动
        if (StringUtils.equalsIgnoreCase("pro", activeProfiles)) {
            this.poolExecutor = TreadPoolUtil.getInstance().getScheduledPoolExecutor();
            // 添加定时任务 1
            poolExecutor.scheduleWithFixedDelay(new UpdatePhysTopoLinksAutoRefreshRunnable(), 0, 60, TimeUnit.SECONDS);
        }
    }

    @Override
    public void destroy() throws Exception {
        TreadPoolUtil.getInstance().shutdown();
    }

    private class UpdatePhysTopoLinksAutoRefreshRunnable implements Runnable {

        @Override
        public void run() {
            try {
                // 使用 CAS 确保只有一个实例执行
                if (!execState.compareAndSet(false, true)) {
                    logger.warn("当前任务自动同步线路任务正在执行中，请等待...");
                    return;
                }
                long start = System.currentTimeMillis();
                List<Integer> deviceOrgIds = physTopoLinksDao.queryDeviceOrg();
                if (CollectionUtils.isEmpty(deviceOrgIds)) {
                    logger.warn("当前任务自动同步线路任务正在执行中，查询设备为空，退出循环匹配...");
                    return;
                }
                Integer phySettingState = -1;
                PhySetting phySetting = physTopoLinksDao.getSetting(BaseConstant.FIGURE_1);
                if (phySetting == null) {
                    phySetting = physTopoLinksDao.getSetting(BaseConstant.FIGURE_999);
                }
                if (Objects.nonNull(phySetting)) {
                    phySettingState = phySetting.getSetting();
                }
                if (phySettingState == 0) {
                    // setting 0：自动同步 1：手动同步 默认自动同步
                    logger.warn("---------自动同步中");
                    physTopoLinksService.updateLinks(null, deviceOrgIds, null);
                } else {
                    // 手动同步中 只有手动点击同步操作才行
                    logger.warn("---------手动同步中");
                    physTopoLinksService.updateManualLinks(null, deviceOrgIds, null);
                }
                long end = System.currentTimeMillis();
                logger.info("加载拨测任务的目标名称,共花费 time : {} s", (end - start) / 1000);
                execState.set(false);
            } catch (Exception e) {
                logger.warn("自动同步物理拓扑线路出错：error = >", e);
                execState.set(false);
            } finally {
                execState.set(false);
            }
        }
    }
}
