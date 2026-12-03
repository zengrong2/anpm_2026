package com.wdkj.plugs.rpmanger.service.impl;

import cn.hutool.core.collection.ListUtil;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.DeleteDataEventType;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.rpmanger.dao.mysql.IRpMangerDao;
import com.wdkj.plugs.rpmanger.dao.mysql.IRpMangerOperatorMessageMapper;
import com.wdkj.plugs.rpmanger.service.IRpMangerOperatorMessageService;
import com.wdkj.plugs.rpmanger.service.ISnmpRepeatMatchFlowService;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.util.Date;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class SnmpRepeatDeleteEventServerImpl implements IAsyncEventHandle<SnmpRepeatDeleteEventServerImpl.SnmpRepeatDeleteEvent> {

    @Autowired
    private IRpMangerDao rpMangerDao;
    @Autowired
    private IRpMangerOperatorMessageService operatorMessageService;
    @Autowired
    private IRpMangerOperatorMessageMapper operatorMessageMapper;
    @Autowired
    private ISnmpRepeatMatchFlowService snmpRepeatMatchFlowService;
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
    public void handle(SnmpRepeatDeleteEvent event) {
        List<Integer> ids = event.getIds();
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        Boolean execute = transactionTemplate.execute(transactionStatus -> {

            List<Integer> snmpIds = Lists.newArrayList(ids);
            for (Integer id : snmpIds) {
                //删除消息配置任务信息
                List<Map<String, String>> taskIdsList = rpMangerDao.getMsgConfigCon(String.valueOf(id));
                if (taskIdsList != null && taskIdsList.size() > 0) {
                    for (Map<String, String> map : taskIdsList) {
                        String taskIds = map.get("snmpTaskIds");
                        if (StringUtils.isNotBlank(taskIds)) {
                            List<String> idsList = ListUtil.toList(taskIds.split(","));
                            snmpIds.remove(id);
                            String idStr = String.valueOf(map.get("id"));
                            if (StringUtils.isNotBlank(idStr)) {
                                if (CollectionUtils.isEmpty(idsList)) {
                                    rpMangerDao.deleteMsgConById(Integer.parseInt(idStr));
                                } else {
                                    rpMangerDao.updateMsgConById(Integer.parseInt(idStr), StringUtils.join(idsList, ","));
                                }
                            }
                        }
                    }
                }
            }


            List<Integer> idList = Lists.newArrayList(ids);
            if (!CollectionUtils.isEmpty(idList)) {
                // 更新专线
                rpMangerDao.updateSpecialBysnmpIds(idList);
                // 删除物理拓扑图线路信息
                List<Integer> routeIds = rpMangerDao.queryRouteIdBySnmpIds(idList);
                if (!CollectionUtils.isEmpty(routeIds)) {
                    // 删除
                    rpMangerDao.deletePhyLinkData(routeIds);
                }
                // 删除流量信息
                snmpRepeatMatchFlowService.deleteMatchFlow(idList);
                // 删除 专线的质差分析抽取的数据
                rpMangerDao.clearExtractSnmpQualityData(idList);
            }
            List<OperatorMessage> operatorMessages = new LinkedList<>();
            for (Integer diaId : idList) {
                OperatorMessage operatorMessage = operatorMessageService.saveDeleteMessage(diaId, 1);
                operatorMessages.add(operatorMessage);
            }
            operatorMessageMapper.batchInsertOperatorMessage(operatorMessages);
            return true;
        });
        if (Boolean.TRUE.equals(execute)) {
            rpMangerDao.batchUpdateCleanTaskExcute(ids, new Date());
        }
    }

    @Override
    public void exceptionHandle(SnmpRepeatDeleteEvent event, Exception e) {
        // 这里可以做重试机制
        throw new BusinessException(e.getMessage());
    }

    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        SnmpRepeatDeleteEvent param = new SnmpRepeatDeleteEvent();
        param.setIds(ids);
        eventHandleService.handle(param);
    }

    static class SnmpRepeatDeleteEvent extends BaseAsyncEvent {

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
