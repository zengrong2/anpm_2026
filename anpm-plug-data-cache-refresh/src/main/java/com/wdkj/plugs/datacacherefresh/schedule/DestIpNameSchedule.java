package com.wdkj.plugs.datacacherefresh.schedule;

import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDestIpNameDao;
import com.wdkj.plugs.datacacherefresh.service.IDestIpNameServer;
import com.wdkj.plugs.datacacherefresh.service.impl.TrendRestTemplateTaskTempApi;
import com.wdkj.plugs.model.bo.SysDialConfigImportDataRecordQuery;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.po.SysDialConfigDestIpNamePo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.date.DateUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.stream.Collectors;

@Component
public class DestIpNameSchedule{

    private static Logger logger = LoggerFactory.getLogger(DestIpNameSchedule.class);
    @Resource
    private IDataCacheRefreshDao dataCacheRefreshDao;

    @Resource
    private IDestIpNameServer destIpNameServer;
    // 使用线程池处理并发刷新
    private final Lock lockExecute = new ReentrantLock();
    private final Lock deleteLockExecute = new ReentrantLock();

    //任务目标ip名称
    //间隔1分钟
    @Scheduled(cron = "0 */2 * * * ?")
    @Async("plugTaskExecutor")
    public void executeDestIpNameQuery() {
            if (lockExecute.tryLock()) {  // 尝试获取锁
                try {
                    logger.info("---------start 任务目标ip名称开始 Job----------");
                    long c = System.currentTimeMillis() / 1000;
                    destIpNameServer.updateTaskDestIpName();
                    long d = System.currentTimeMillis() / 1000;
                    logger.info("---------end 任务目标ip名称 Job----------开始时间:" + DateUtil.secondToDate(c) + "结束时间:" + DateUtil.secondToDate(d) + "相差:" + (d - c) / 60 + "分钟");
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

    //间隔1分钟
    @Scheduled(cron = "0 */1 * * * ?")
    @Async("plugTaskExecutor")
    public void executeDeleteTaskImportDataRecord() {
            if (deleteLockExecute.tryLock()) {  // 尝试获取锁
                try {
                    logger.info("---------start 删除拨测任务导入数据记录表开始 Job----------");
                    long c = System.currentTimeMillis() / 1000;
                    // 删除10 分钟之前的数据
                    LocalDateTime now = LocalDateTime.now();
                    LocalDateTime dateTime = now.minusMinutes(10);
                    SysDialConfigImportDataRecordQuery recordQuery = new SysDialConfigImportDataRecordQuery();
                    recordQuery.setExpiredTimeLessThanEq(dateTime);
                    dataCacheRefreshDao.deleteBySelective(recordQuery);
                    long d = System.currentTimeMillis() / 1000;
                    logger.info("---------end 删除拨测任务导入数据记录表 Job----------开始时间:" + DateUtil.secondToDate(c) + "结束时间:" + DateUtil.secondToDate(d) + "相差:" + (d - c) / 60 + "分钟");
                } catch (Exception e) {
                    e.printStackTrace();
                    logger.error("删除拨测任务导入数据记录表-报错" + e.getMessage());
                } finally {
                    deleteLockExecute.unlock();  // 释放锁
                    logger.info("---------end 删除拨测任务导入数据记录表-结束任务 Job----------");
                }
            } else {
                logger.info("删除拨测任务导入数据记录表-上一个任务还未完成，跳过本次执行");
            }
    }
}
