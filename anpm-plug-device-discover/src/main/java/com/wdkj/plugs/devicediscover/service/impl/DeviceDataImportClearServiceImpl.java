package com.wdkj.plugs.devicediscover.service.impl;

import com.wdkj.plugs.devicediscover.dao.DeviceInfoImportDataRecordMapper;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;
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

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/9/19
 * 描述：
 */
@Component
public class DeviceDataImportClearServiceImpl implements DisposableBean, ApplicationListener<ContextRefreshedEvent> {

    private static Logger logger = LoggerFactory.getLogger(DeviceDataImportClearServiceImpl.class);

    @Autowired
    private DeviceInfoImportDataRecordMapper deviceInfoImportDataRecordMapper;

    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        // 开发环境关闭，正式环境启动
        if (StringUtils.equalsIgnoreCase("pro", activeProfiles)) {
            TreadPoolUtil.getInstance().getScheduledPoolExecutor()
                    .scheduleWithFixedDelay(new DeleteImportDataRecordAutoRefreshRunnable(), 0, 30, TimeUnit.MINUTES);
        }
    }

    @Override
    public void destroy() throws Exception {
        TreadPoolUtil.getInstance().shutdown();
    }

    /***
     *  删除导入的数据记录
     */
    private class DeleteImportDataRecordAutoRefreshRunnable implements Runnable {

        @Override
        public void run() {
            try {
                // 删除30 分钟之前的数据
                LocalDateTime now = LocalDateTime.now();
                LocalDateTime dateTime = now.minusMinutes(30);
                SnmpRepeatImportDataRecordPO recordQuery = new SnmpRepeatImportDataRecordPO();
                recordQuery.setExpiredTimeLessThanEq(dateTime);
                deviceInfoImportDataRecordMapper.deleteBySelective(recordQuery);
            } catch (Exception e) {
                logger.error("删除专线任务导入数据失败，error=>", e);
            }
        }
    }
}
