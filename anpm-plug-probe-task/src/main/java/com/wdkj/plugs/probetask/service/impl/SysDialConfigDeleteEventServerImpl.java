package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.DeleteDataEventType;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.model.po.SysDialConfigTaskNumPo;
import com.wdkj.plugs.probetask.dao.OperatorMessageMapper;
import com.wdkj.plugs.probetask.dao.SysDialConfigMapper;
import com.wdkj.plugs.probetask.service.ISysDialConfigEditOrgRecordService;
import com.wdkj.plugs.probetask.service.OperatorMessageService;
import com.wdkj.plugs.utils.date.DateUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedList;
import java.util.List;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_1000;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class SysDialConfigDeleteEventServerImpl implements IAsyncEventHandle<SysDialConfigDeleteEventServerImpl.SysDialConfigDeleteEvent> {

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigDeleteEventServerImpl.class);
    @Autowired
    private SysDialConfigMapper sysDialConfigMapper;
    @Autowired
    private OperatorMessageService operatorMessageService;
    @Autowired
    private OperatorMessageMapper operatorMessageMapper;
    @Autowired
    private ISysDialConfigEditOrgRecordService sysDialConfigEditOrgRecordService;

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
    public void handle(SysDialConfigDeleteEvent event) {
        List<Integer> diaIdsList = event.getIds();
        if (CollectionUtils.isEmpty(diaIdsList)) {
            return;
        }

        Boolean execute = transactionTemplate.execute(transactionStatus -> {
            // 分批查询
            List<SysDialConfigTaskNumPo> sysDialConfigs = getTask(diaIdsList);
            if (CollectionUtils.isEmpty(sysDialConfigs)) {
                logger.error("删除的拨测任务为空");
                return true;
            }
            int size = sysDialConfigs.size();
//            List<SysDialConfig> batchUpdatePaisheng = new ArrayList<>(size);
            List<Integer> batchUpdateIds = new ArrayList<>(size);
            List<String> batchTaskNum = new ArrayList<>(size);

            for (SysDialConfigTaskNumPo sysDialConfig : sysDialConfigs) {
                batchUpdateIds.add(sysDialConfig.getId());
                //修改发现数据的检测任务关联
                if (StringUtils.isNotBlank(sysDialConfig.getTaskNum())) {
                    batchTaskNum.add(sysDialConfig.getTaskNum());
                }
            }

//            if (!CollectionUtils.isEmpty(batchUpdatePaisheng)) {
//                //更新子任务
//                sysDialConfigMapper.batchUpdatePaisheng(batchUpdatePaisheng, nowTimeStamp);
//            }
            if (!CollectionUtils.isEmpty(batchTaskNum)) {
                //修改发现数据的检测任务关联
                sysDialConfigMapper.batchUpdateNetDataDiscoverByTaskNum(batchTaskNum);
            }

            if (!CollectionUtils.isEmpty(batchUpdateIds)) {

                String nowTime = DateUtil.formatTime(new Date());
                Long nowTimeStamp = DateUtil.dateToStampTwo(nowTime);

                sysDialConfigMapper.batchDeleteUpdatePaishengAndUpdateTs(batchUpdateIds, new Date(), nowTimeStamp);
                //delete tasktime
                sysDialConfigMapper.batchDeleteDialTaskTime(batchUpdateIds);
                //删除分组关系
                sysDialConfigMapper.batchDeleteGoupRelById(batchUpdateIds);
                //删除专线匹配任务
                sysDialConfigMapper.batchUpdateSpecialProbeTask(batchUpdateIds);
//                 删除任务关联目标名称表
//                sysDialConfigDestIpNameDao.deleteByTaskId(batchUpdateIds);
                // 删除修改机构记录表
                sysDialConfigEditOrgRecordService.deleteByTaskIds(batchUpdateIds);
                // 删除 拨测的质差分析抽取的数据
                sysDialConfigMapper.clearExtractDialQualityData(batchUpdateIds);

                //处理删除端对端拓扑数据
                sysDialConfigMapper.batchUpdatePeertopeerTopologyByTaskIds(batchUpdateIds);
                //删除物理拓扑线路信息
                sysDialConfigMapper.batchDeleteDialTask(batchUpdateIds);
                //删除仪表盘-监测目标任务
                sysDialConfigMapper.batchDeleteDashboardComponentCoordinateByTaskIds(batchUpdateIds);
                sysDialConfigMapper.batchDeleteDashboardMonitorTargetSpreadTaskByTaskIds(batchUpdateIds);
                // 删除mysql链路质差相关任务的链路关联表
                /*sysDialConfigMapper.deleteNodeRouteData(diaIdsList);
                // 删除clickhouse链路质差相关任务
                sysDialConfigClickMapper.deleteTaskDataCount(diaIdsList);*/
                List<OperatorMessage> operatorMessages = new LinkedList<>();
                for (Integer diaId : batchUpdateIds) {
                    operatorMessages.add(operatorMessageService.saveDeleteMessage(diaId, 0));
                }
                operatorMessageMapper.batchInsertOperatorMessage(operatorMessages);
            }
            return true;
        });
        if (Boolean.TRUE.equals(execute)) {
            sysDialConfigMapper.batchUpdateCleanTaskExcute(diaIdsList, new Date());
        }

    }


    private List<SysDialConfigTaskNumPo> getTask(List<Integer> diaIdsList) {
        // 分批查询
        List<List<Integer>> taskIdAll = Lists.partition(diaIdsList, FIGURE_1000);
        List<SysDialConfigTaskNumPo> sysDialConfigs = new LinkedList<>();
        taskIdAll.forEach(idAll -> {
            List<SysDialConfigTaskNumPo> sysDialConfigTemp = sysDialConfigMapper.findSysDialConfigTaskNumByIds(idAll);
            if (!CollectionUtils.isEmpty(sysDialConfigTemp)) {
                sysDialConfigs.addAll(sysDialConfigTemp);
            }
        });
        return sysDialConfigs;
    }

    @Override
    public void exceptionHandle(SysDialConfigDeleteEvent event, Exception e) {
        // TODO 这里可以做重试机制
        if (event.execNumber < 3) {
            try {
                Thread.sleep(200);
            } catch (Exception exception) {
            }
            event.setExecNumber(event.getExecNumber() + 1);
            this.handle(event);
        } else {
            logger.error("删除拨测任务失败：任务Id：{}", event.getIds());
        }
    }

    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        SysDialConfigDeleteEvent param = new SysDialConfigDeleteEvent();
        param.setIds(ids);
        eventHandleService.handle(param);
    }

    static class SysDialConfigDeleteEvent extends BaseAsyncEvent {

        private List<Integer> ids;
        private Integer execNumber;

        @Override
        public IAsyncEventType eventType() {
            return DeleteDataEventType.create();
        }

        public Integer getExecNumber() {
            return execNumber;
        }

        public void setExecNumber(Integer execNumber) {
            this.execNumber = execNumber;
        }

        public List<Integer> getIds() {
            return ids;
        }

        public void setIds(List<Integer> ids) {
            this.ids = ids;
        }
    }

}
