package com.wdkj.plugs.dashboard.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.dashboard.dao.IDashboardComponentDao;
import com.wdkj.plugs.dashboard.dao.IDashboardMonitorMapper;
import com.wdkj.plugs.dashboard.dao.click.IDashboardTargetMapper;
import com.wdkj.plugs.dashboard.service.IDashboardEngineAlarmService;
import com.wdkj.plugs.dashboard.service.IDashboardMonitorService;
import com.wdkj.plugs.model.bo.DashboardMonitorQuery;
import com.wdkj.plugs.model.po.DashboardComponent;
import com.wdkj.plugs.model.po.DashboardMonitorObj;
import com.wdkj.plugs.model.po.MonitorTaskDelayAndLoseInfo;
import com.wdkj.plugs.model.po.MonitorTaskLinkPO;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.num.NumberUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/5
 * 描述：
 */
@Service
public class DashboardMonitorServiceImpl implements IDashboardMonitorService {

    @Resource
    private IDashboardComponentDao dashboardComponentDao;
    @Resource
    private IDashboardTargetMapper dashboardTargetMapper;
    @Resource
    private IDashboardMonitorMapper dashboardMonitorMapper;
    @Resource
    private IDashboardEngineAlarmService dashboardEngineAlarmService;

    @Override
    public PageList<MonitorObjVo> queryMonitorObjList(User user, DashboardMonitorQuery query) {
        List<Integer> taskIds = Lists.newLinkedList();
        Integer commentId = query.getCommentId();
        // 1.专线;2. 中继;3.拨测
        Integer objType = query.getObjType();
        String objList = query.getObjList();

        if (StringUtils.isNotBlank(objList)) {
            List<Integer> taskAllList = ListUtils.StringToList(objList);
            if (CollectionUtils.isEmpty(taskAllList)) {
                return new PageList<MonitorObjVo>(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
            }
            taskIds = Lists.newArrayList(taskAllList);
        } else {
            if (Objects.nonNull(commentId)) {
                DashboardComponent dashboardComponent = dashboardComponentDao.selectByPrimaryKey(commentId);
                if (Objects.isNull(dashboardComponent)) {
                    return new PageList<MonitorObjVo>(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
                }
                objType = dashboardComponent.getObjType();
                taskIds = dashboardMonitorMapper.getObjIdsByCommentId(dashboardComponent.getId());
            }
        }
        if (Objects.isNull(objType) || CollectionUtils.isEmpty(taskIds)) {
            return new PageList<MonitorObjVo>(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }

        PageList<MonitorObjVo> pageList = dashboardEngineAlarmService.queryTaskAlarm(taskIds, objType, query.getPageNo(), query.getPageSize());
        if (CollectionUtils.isEmpty(pageList)) {
            return new PageList<MonitorObjVo>(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        // 最新的活跃路径
        Map<Integer, Integer> linkMap = getObjLinkIds(taskIds, objType);
        for (MonitorObjVo obj : pageList) {
            obj.setName(obj.toName());
            String ip = obj.getIp();
            if (objType == BaseConstant.FIGURE_1) {
                ip = obj.getSpecialIp();
            }
            if (StringUtils.isBlank(ip)) {
                obj.setLoseRate(BaseConstant.BARRE);
                obj.setDelay(BaseConstant.BARRE);
                continue;
            }
            Integer linkId = linkMap.get(obj.getId());
            if (Objects.isNull(linkId)) {
                obj.setLoseRate(BaseConstant.BARRE);
                obj.setDelay(BaseConstant.BARRE);
                continue;
            }
            String tableName = DynamicTableContext.genTraceDataTableName(obj.getId(), linkId, obj.getDataSource());
            String curIp = null;
            if (objType == BaseConstant.FIGURE_3) {
                curIp = obj.getIp();
            }
            // curIp 查询用简写来实现
            MonitorTaskDelayAndLoseInfo delayAndLosePointInfo = dashboardTargetMapper.getDelayAndLoseRateByLinkId(tableName, Lists.newArrayList(linkId), IpVerify.getShortIPv6(curIp));
            String loseRate = BaseConstant.BARRE, delay = BaseConstant.BARRE;
            if (Objects.nonNull(delayAndLosePointInfo)) {
                if (Objects.nonNull(delayAndLosePointInfo.getLoseRate())) {
                    BigDecimal loseRateBig = NumberUtils.toScaledBigDecimal(delayAndLosePointInfo.getLoseRate(), 2, RoundingMode.HALF_DOWN);
                    loseRate = loseRateBig.toPlainString();
                }
                if (Objects.nonNull(delayAndLosePointInfo.getDelay())) {
                    BigDecimal delayBig = NumberUtils.toScaledBigDecimal(delayAndLosePointInfo.getDelay(), 2, RoundingMode.HALF_DOWN);
                    delay = delayBig.toPlainString();
                }
            }
            obj.setLoseRate(loseRate);
            obj.setDelay(delay);
        }
        return pageList;
    }

    /**
     * 根据对象id获取路径id，封装成map
     *
     * @param taskIds
     * @param objType
     * @return
     */
    public Map<Integer, Integer> getObjLinkIds(List<Integer> taskIds, Integer objType) {
        List<MonitorTaskLinkPO> objLinkList = dashboardMonitorMapper.getTaskLinkId(taskIds, objType);
        if (CollectionUtils.isEmpty(objLinkList)) {
            return Collections.EMPTY_MAP;
        }
        Map<Integer, Integer> map = Maps.newLinkedHashMap();
        objLinkList.forEach(monitorObjVo -> {
            map.put(monitorObjVo.getTaskId(), monitorObjVo.getLinkId());
        });
        return map;
    }

    @Override
    public List<DashboardMonitorObj> getMonitorObjListByComponentId(List<Integer> componentIds) {

        List<DashboardMonitorObj> monitorObjAll = dashboardMonitorMapper.getDashboardMonitorByComponentId(componentIds);
        if (CollectionUtils.isEmpty(monitorObjAll)) {
            return Collections.EMPTY_LIST;
        }
        // 批量查询，防止
        Map<Integer, List<DashboardMonitorObj>> dashboardAggregationTskDataMap =
                monitorObjAll.stream()
                        .filter(monitorObj -> Objects.nonNull(monitorObj.getObjType()) && Objects.nonNull(monitorObj.getObjectId()))
                        .collect(Collectors.groupingBy(DashboardMonitorObj::getObjType));

        for (Map.Entry<Integer, List<DashboardMonitorObj>> entry : dashboardAggregationTskDataMap.entrySet()) {

            List<DashboardMonitorObj> values = entry.getValue();
            List<Integer> taskIds = values.stream().map(DashboardMonitorObj::getObjectId).collect(Collectors.toList());
            List<MonitorTaskLinkPO> taskNameAll = dashboardMonitorMapper.getTaskName(taskIds, entry.getKey());
            if (CollectionUtils.isEmpty(taskNameAll)) {
                return Collections.EMPTY_LIST;
            }
            Map<Integer, MonitorTaskLinkPO> monitorTaskDataCacheMap = taskNameAll.stream().collect(Collectors.toMap(MonitorTaskLinkPO::getTaskId, t -> t));
            for (DashboardMonitorObj monitorObj : values) {
                MonitorTaskLinkPO monitorTaskLinkPO = monitorTaskDataCacheMap.getOrDefault(monitorObj.getObjectId(), null);
                String name = BaseConstant.BARRE;
                if (Objects.nonNull(monitorTaskLinkPO)) {
                    name = monitorTaskLinkPO.toName();
                }
                monitorObj.setName(name);

            }
        }
        return monitorObjAll;
    }
}
