package com.wdkj.plugs.snmptask.service.impl;

import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.core.event.type.UpdateDataEventType;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.snmptask.dao.ISnmpDevInfoDao;
import com.wdkj.plugs.snmptask.service.ISnmpDevInfoService;
import com.wdkj.plugs.utils.enu.YesAndNoEnum;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class SnmpDevInfoStatusUpdateEventServerImpl implements IAsyncEventHandle<SnmpDevInfoStatusUpdateEventServerImpl.SnmpDevInfoStatusUpdateEvent> {

    @Autowired
    private ISnmpDevInfoDao snmpDevInfoMapper;
    @Autowired
    private ISnmpDevInfoService snmpDevInfoService;
    /***
     *   注入编程式事务
     */
    @Autowired
    private TransactionTemplate transactionTemplate;

    @Autowired
    private EventHandleService eventHandleService;

    @Override
    public IAsyncEventType getType() {
        return UpdateDataEventType.create();
    }

    @Override
    public void handle(SnmpDevInfoStatusUpdateEvent event) {
        List<Integer> devIds = event.getDevIds();
        if (CollectionUtils.isEmpty(devIds)) {
            return;
        }

        Integer status = event.getStatus();
        List<Integer> sendKafkaMessageDevIds = new ArrayList<>();

        Boolean execute = transactionTemplate.execute(transactionStatus -> {
            for (Integer devId : devIds) {

                //同时修改中继信息状态 snmp_repeat
                snmpDevInfoMapper.updateRepeatStatus(status.equals(0) ? 1 : 2, devId);
                List<Integer> snmpRepeatDevIdAll = snmpDevInfoMapper.findSnmpRepeatDevIdsById(devId);
                if (!CollectionUtils.isEmpty(snmpRepeatDevIdAll)) {
                    //专线如果关联了中继则专线状态同时修改
                    snmpDevInfoMapper.updateSpecialTaskState(status.equals(0) ? 1 : 2, snmpRepeatDevIdAll);
                }

                snmpDevInfoMapper.updateDevStatus(status.equals(0) ? 1 : 2, devId);
                if (Objects.nonNull(status) && YesAndNoEnum.NO.code() == status) {
                    // 向雷巡发送设备kafka信息
                    sendKafkaMessageDevIds.add(devId);
                }
            }
            return true;
        });

        // 发送 kafka 消息不能放在事务里面
        if (execute) {
            sendKafkaMessage(sendKafkaMessageDevIds);
        }

    }

    @Override
    public void exceptionHandle(SnmpDevInfoStatusUpdateEvent event, Exception e) {
        // TODO 这里可以做重试机制
        throw new BusinessException(e.getMessage());
    }


    private void sendKafkaMessage(List<Integer> devIds) {
        if (!CollectionUtils.isEmpty(devIds)) {
            for (Integer devId : devIds) {
                snmpDevInfoService.sendKafkaMessage(devId);
            }

        }
    }


    public void updateStatus(List<Integer> ids, List<Integer> devIds, Integer status) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        SnmpDevInfoStatusUpdateEvent param = new SnmpDevInfoStatusUpdateEvent();
        param.setIds(ids);
        param.setDevIds(devIds);
        param.setStatus(status);
        eventHandleService.handle(param);
    }

    static class SnmpDevInfoStatusUpdateEvent extends BaseAsyncEvent {

        /***
         *   采集任务ID
         */
        private List<Integer> ids;
        /***
         *  采集任务关联的设备ID devIds
         */
        private List<Integer> devIds;
        private Integer status;

        public Integer getStatus() {
            return status;
        }

        public void setStatus(Integer status) {
            this.status = status;
        }

        public List<Integer> getDevIds() {
            return devIds;
        }

        public void setDevIds(List<Integer> devIds) {
            this.devIds = devIds;
        }

        @Override
        public IAsyncEventType eventType() {
            return UpdateDataEventType.create();
        }

        public List<Integer> getIds() {
            return ids;
        }

        public void setIds(List<Integer> ids) {
            this.ids = ids;
        }
    }

}
