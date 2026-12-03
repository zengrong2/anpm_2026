package com.wdkj.plugs.devicediscover.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.DeleteDataEventType;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.devicediscover.dao.DeviceDao;
import com.wdkj.plugs.devicediscover.dao.DeviceDiscoveryDataDao;
import com.wdkj.plugs.devicediscover.dao.click.DeviceDetailClickDao;
import com.wdkj.plugs.devicediscover.service.DeviceService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import org.apache.poi.ss.formula.functions.T;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class DeviceDeleteEventServerImpl implements IAsyncEventHandle<DeviceDeleteEventServerImpl.DeviceDeleteEvent> {


    private static Logger logger = LoggerFactory.getLogger(DeviceDeleteEventServerImpl.class);

    @Autowired
    private DeviceDao deviceDao;
    @Autowired
    private DeviceDiscoveryDataDao deviceDiscoveryDataDao;
    @Autowired
    private DeviceDetailClickDao deviceDetailClickDao;
    @Autowired
    private DeviceService deviceService;

    @Autowired
    private EventHandleService eventHandleService;
    /***
     *   注入编程式事务
     */
    @Autowired
    private TransactionTemplate transactionTemplate;

    @Override
    public IAsyncEventType getType() {
        return DeleteDataEventType.create();
    }

    @Override
    public void handle(DeviceDeleteEvent event) {
        Integer[] ids = event.getIds();
        if (ids == null || ids.length == 0) {
            return;
        }
        Boolean execute = transactionTemplate.execute(transactionStatus -> {
            //删除设备时，清空发现数据的设备id
            deviceDiscoveryDataDao.updateDevId(ids);

            // 删除 设备匹配上的 专线流量数据。
            deviceDao.deleteSpecialMatchFlowByDevId(ids);

            // 删除物理拓扑管理配置的设备子图问题。
            deviceDao.deletePhysicTopoTaskByDevId(ids);

            //删除线路表、端口表、mac表、arp表、端口关系表
//            deleteAssociationData(ids,null);
            // 删除设备产生的告警信息数据
            // 删除端口告警
            deviceService.deletePostChangeAlarmData(ids);
            // 删除其他告警信息
            deviceService.deleteAlarmDataOther(ids);
            return true;
        });
        if (Boolean.TRUE.equals(execute)) {
            deviceDao.batchUpdateCleanTaskExcute(Lists.newArrayList(ids), new Date());
            // 发送kafka消息
            deviceService.sendKafkaMessage(ids);
        }

        //删除sflow数据 , 这个没有事务
        Map<String, Set<Integer>> tableNameMap = new HashMap<>();
        for (Integer devId : ids) {
            String tableName = DynamicTableContext.genSflowDataTableName(devId);
            tableNameMap.putIfAbsent(tableName, Sets.newHashSet());
            tableNameMap.get(tableName).add(devId);
        }

        for (Map.Entry<String, Set<Integer>> entry : tableNameMap.entrySet()) {
            deviceDetailClickDao.deleteSflowDataByDevId(entry.getKey(), Lists.newArrayList(entry.getValue()));
        }
        List<List<Integer>> lists = Lists.partition(Lists.newArrayList(ids), BaseConstant.FIGURE_1000);
        for (List<Integer> devIds : lists) {
            deviceDetailClickDao.deleteSflowDataApplyDay(devIds);
            deviceDetailClickDao.deleteSflowDataApplyHour(devIds);
            deviceDetailClickDao.deleteSflowDataIpDay(devIds);
            deviceDetailClickDao.deleteSflowDataIpHour(devIds);
        }
    }

    @Override
    public void exceptionHandle(DeviceDeleteEvent event, Exception e) {
        // TODO 这里可以做重试机制
        if (event.execNumber < 3) {
            try {
                Thread.sleep(200);
            } catch (Exception exception) {
            }
            event.setExecNumber(event.getExecNumber() + 1);
            eventHandleService.handle(event);
        } else {
            logger.error("删除设备信息失败：设备Id：{}", event.getIds());
        }
    }

    public void delete(Integer[] ids) {
        if (ids == null || ids.length == 0) {
            return;
        }
        DeviceDeleteEvent param = new DeviceDeleteEvent();
        param.setIds(ids);
        eventHandleService.handle(param);
    }

    static class DeviceDeleteEvent extends BaseAsyncEvent {

        private Integer[] ids;
        private Integer execNumber = 0;

        @Override
        public IAsyncEventType eventType() {
            return DeleteDataEventType.create();
        }

        public Integer[] getIds() {
            return ids;
        }

        public void setIds(Integer[] ids) {
            this.ids = ids;
        }

        public Integer getExecNumber() {
            return execNumber;
        }

        public void setExecNumber(Integer execNumber) {
            this.execNumber = execNumber;
        }
    }

}
