package com.wdkj.plugs.devicediscover.service.impl;


import com.wdkj.plugs.devicediscover.service.IDeviceMangerOperatorMessageService;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.utils.enu.OperatorTypeEnumEnum;
import org.springframework.stereotype.Service;

@Service
public class DeviceMangerOperatorMessageServiceImpl implements IDeviceMangerOperatorMessageService {

    private static final String TASK_UPDATE_QUEUE = "cacheUpdateTopic";

    @Override
    public OperatorMessage saveInsertMessage(Integer dataId, Integer dataSource) {
        return saveMessage(dataId,dataSource, OperatorTypeEnumEnum.INSERT);
    }

    @Override
    public OperatorMessage saveUpdateMessage(Integer dataId, Integer dataSource) {
        return saveMessage(dataId,dataSource,OperatorTypeEnumEnum.UPDATE);
    }

    @Override
    public OperatorMessage saveDeleteMessage(Integer dataId, Integer dataSource) {
        return saveMessage(dataId,dataSource,OperatorTypeEnumEnum.DELETE);
    }

    @Override
    public OperatorMessage saveMessage(Integer dataId, Integer dataSource, OperatorTypeEnumEnum operatorType) {
        OperatorMessage message = new OperatorMessage();
        message.setType(operatorType.getValue());
        message.setInfo("");
        message.setSendType(1);
        message.setSendQueueName(TASK_UPDATE_QUEUE);
        message.setSendCount(0);
        message.setStatus(0);
        message.setConfirmFlag(0);
        message.setTaskId(dataId);
        message.setOperatorTime(System.currentTimeMillis()/1000);
        message.setTaskType(dataSource);
        return message;
    }
}
