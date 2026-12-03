package com.wdkj.plugs.snmptask.service.impl;

import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.DeleteDataEventType;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.snmptask.dao.ISnmpDevInfoDao;
import com.wdkj.plugs.snmptask.service.ISnmpDevInfoService;
import com.wdkj.plugs.snmptask.service.ISnmpTaskService;
import com.wdkj.plugs.utils.enu.OperatorTypeEnumEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.util.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class SnmpDevInfoDeleteEventServerImpl implements IAsyncEventHandle<SnmpDevInfoDeleteEventServerImpl.SnmpDevInfoDeleteEvent> {

    @Autowired
    private ISnmpDevInfoDao snmpDevInfoMapper;
    @Autowired
    private ISnmpTaskService snmpTaskService;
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
        return DeleteDataEventType.create();
    }

    @Override
    public void handle(SnmpDevInfoDeleteEvent event) {
        List<Integer> ids = event.getIds();
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        List<SnmpDevInfo> snmpDevInfos = snmpDevInfoMapper.findSnmpDevInfoByIds(ids);
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        Boolean execute = transactionTemplate.execute(transactionStatus -> {

            for (SnmpDevInfo entity : snmpDevInfos) {
                Integer id = entity.getId();
                Integer devId = entity.getDevId();
                // 设备对应的中继ID
                List<Integer> snmpRepeatIds = snmpDevInfoMapper.findsnmpRepeatIdsByDevId(devId);
                if (!CollectionUtils.isEmpty(snmpRepeatIds)) {
                    // 存在中继信息，不能直接删除
                    SnmpDevInfo snmpDevInfo = new SnmpDevInfo();
                    snmpDevInfo.setId(id);
                    snmpDevInfo.setUpdateTime(new Date());
                    snmpDevInfo.setDelFlag(1);
                    snmpDevInfo.setStatus(2);
                    // 修改采集任务
                    snmpDevInfoMapper.updateValueNotNullById(snmpDevInfo);
                    // 修改设备对应的中继信息
                    snmpDevInfoMapper.updateSnmpReaeptDelByDevId(devId);
                    List<OperatorMessage> operatorMessages = new ArrayList<OperatorMessage>(snmpRepeatIds.size());
                    for (Integer diaId : snmpRepeatIds) {
                        operatorMessages.add(saveDeleteMessage(diaId, 1));
                    }
                    snmpDevInfoMapper.batchInsertOperatorMessage(operatorMessages);
                    // 删除中继的流量数据
                    snmpDevInfoMapper.deleteSnmpFlowData(snmpRepeatIds);
                } else {
                    snmpDevInfoMapper.deleteByPrimaryKey(id);
                }


                // 删除 snmp_task 信息
                snmpTaskService.updateStatusByDevId(id, StatusEnum.STATUS1.code());
                //删除专线匹配任务
                snmpDevInfoMapper.updateSpecialSnmpTask(id);
                // 修改 device_discovery_data 设备发现的错误信息
                snmpDevInfoMapper.updateTaskCode(entity.getTaskCode(), "snmpTask.TCTHBD");


                if (Objects.nonNull(devId)) {
                    // 更新设备的错误信息
                    snmpDevInfoMapper.updateDeviceRepeatedErrorStatusByIds(Collections.singletonList(devId));
                    // 修改设备的状态
                    snmpDevInfoMapper.updateDevStatus(0, devId);
                    //余越需要
                    //删除采集任务调用这个，id就是device表id,dataSource默认0，type采集任务的类型
                    List<OperatorMessage> operatorMessages = new ArrayList();
                    OperatorMessage operatorMessage = saveCollectorTaskDeleteMessage(devId, 7, null);
                    operatorMessages.add(operatorMessage);
                    snmpDevInfoMapper.batchInsertOperatorMessage(operatorMessages);
                    //删除与分组的关联关系
                    snmpDevInfoMapper.deleteGroupRelByTaskId(devId);

                }

                //
                //删除消息配置任务信息
                List<Map<String, String>> taskIdsList = snmpDevInfoMapper.getMsgConfigCon(String.valueOf(id));
                if (taskIdsList != null && taskIdsList.size() > 0) {
                    for (Map<String, String> map : taskIdsList) {
                        String taskIds = map.get("snmpTaskIds");
                        List<String> idsList = new ArrayList<>(Arrays.asList(taskIds.split(",")));
                        idsList.remove(String.valueOf(id));
                        int id1 = Integer.parseInt(String.valueOf(map.get("id")));
                        snmpDevInfoMapper.updateMsgConById(id1, StringUtils.join(idsList, ","));
                    }
                }
            }
            return true;
        });
        if (Boolean.TRUE.equals(execute)) {
            snmpDevInfoMapper.batchUpdateCleanTaskExcute(ids, new Date());
        }
    }

    @Override
    public void exceptionHandle(SnmpDevInfoDeleteEvent event, Exception e) {
        // TODO 这里可以做重试机制
        throw new BusinessException(e.getMessage());
    }


    private OperatorMessage saveDeleteMessage(Integer dataId, Integer dataSource) {
        return snmpDevInfoService.saveMessage(dataId, dataSource, OperatorTypeEnumEnum.DELETE, null);
    }

    private OperatorMessage saveCollectorTaskDeleteMessage(Integer dataId, Integer dataSource, Integer type) {
        return snmpDevInfoService.saveMessage(dataId, dataSource, OperatorTypeEnumEnum.TASK_DELETE, type == null ? "" : type.toString());
    }

    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        SnmpDevInfoDeleteEvent param = new SnmpDevInfoDeleteEvent();
        param.setIds(ids);
        eventHandleService.handle(param);
    }

    static class SnmpDevInfoDeleteEvent extends BaseAsyncEvent {

        private List<Integer> ids;

        @Override
        public IAsyncEventType eventType() {
            return DeleteDataEventType.create();
        }

        public List<Integer> getIds() {
            return ids;
        }

        public void setIds(List<Integer> ids) {
            this.ids = ids;
        }
    }

}
