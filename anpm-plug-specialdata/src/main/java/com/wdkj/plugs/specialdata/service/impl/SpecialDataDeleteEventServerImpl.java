package com.wdkj.plugs.specialdata.service.impl;

import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.DeleteDataEventType;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.specialdata.dao.ISpecialDataDao;
import com.wdkj.plugs.specialdata.dao.ISpecialOperatorMessageMapper;
import com.wdkj.plugs.specialdata.service.ISpecialOperatorMessageService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class SpecialDataDeleteEventServerImpl implements IAsyncEventHandle<SpecialDataDeleteEventServerImpl.SpecialDataDeleteEvent> {

    @Autowired
    private ISpecialDataDao specialDataMapper;
    @Autowired
    private ISpecialOperatorMessageService operatorMessageService;

    @Autowired
    private ISpecialOperatorMessageMapper operatorMessageMapper;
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
    public void handle(SpecialDataDeleteEvent event) {
        List<Integer> ids = event.getIds();
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        Boolean execute = transactionTemplate.execute(transactionStatus -> {
            specialDataMapper.deleteMatchFlow(ids);
            //改状态为删除中
            specialDataMapper.updateState(ids);
            specialDataMapper.deleteSpecialGroup(ids);
            //更新关联设备主备关系
            List<Integer> equipmentRelatIds = specialDataMapper.findEquipmentRelatIds(ids);
            if (!CollectionUtils.isEmpty(equipmentRelatIds)) {
                equipmentRelatIds.addAll(ids);
                specialDataMapper.updateEquipmentRelat(equipmentRelatIds);
            }
            // 删除 专线的质差分析抽取的数据
            specialDataMapper.clearExtractSpecialQualityData(ids);

            List<OperatorMessage> operatorMessages = new ArrayList(ids.size());
            for (Integer specialId : ids) {
                OperatorMessage operatorMessage = operatorMessageService.saveDeleteMessage(specialId, 5);
                operatorMessages.add(operatorMessage);
            }
            operatorMessageMapper.batchInsertOperatorMessage(operatorMessages);
            return true;
        });
        if (Boolean.TRUE.equals(execute)) {
            specialDataMapper.batchUpdateCleanTaskExcute(ids, new Date());
        }
        //删除专线抽取数据
//      specialDataMapper.deleteBySpecialId(id);
    }

    @Override
    public void exceptionHandle(SpecialDataDeleteEvent event, Exception e) {
        // TODO 这里可以做重试机制
        throw new BusinessException(e.getMessage());
    }

    public void delete(List<Integer> ids) {

        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        SpecialDataDeleteEvent param = new SpecialDataDeleteEvent();
        param.setIds(ids);
        eventHandleService.handle(param);
    }

    static class SpecialDataDeleteEvent extends BaseAsyncEvent {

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
