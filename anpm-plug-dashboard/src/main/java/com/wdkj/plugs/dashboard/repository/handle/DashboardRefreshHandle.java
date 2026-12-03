package com.wdkj.plugs.dashboard.repository.handle;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.event.LanguageConfigAutoRefreshService;
import com.wdkj.plugs.dashboard.dao.IDashboardComponentDao;
import com.wdkj.plugs.dashboard.dao.IDashboardViewDao;
import com.wdkj.plugs.model.po.DashboardComponent;
import com.wdkj.plugs.model.po.DashboardComponentRealAlarmConfig;
import com.wdkj.plugs.model.po.DashboardComponentTaskGroup;
import com.wdkj.plugs.model.po.SysParamPO;
import com.wdkj.plugs.model.vo.VDashboardComponent;
import com.wdkj.plugs.utils.List.ListUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationListener;
import org.springframework.context.event.ContextRefreshedEvent;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/3/13
 * 描述：
 */
@Component
public class DashboardRefreshHandle implements DisposableBean, ApplicationListener<ContextRefreshedEvent> {

    private static Logger logger = LoggerFactory.getLogger(LanguageConfigAutoRefreshService.class);

    private String key = "dashboardRefreshState";
    private String dashboardRefreshStateValue = "1";

    @Resource
    private IDashboardViewDao dashboardViewDao;
    @Resource
    private IDashboardComponentDao dashboardComponentDao;
    @Value("${spring.profiles.active:}")
    private String activeProfiles;

    @Override
    public void destroy() throws Exception {

    }

    @Override
    public void onApplicationEvent(ContextRefreshedEvent event) {
        long start = System.currentTimeMillis();

        if (StringUtils.equalsIgnoreCase("pro", activeProfiles)) {
            refreshDashboardData();
        }

        long end = System.currentTimeMillis();
        logger.info("处理仪表盘数据,共花费 time : {}", (end - start) / 1000);
    }

    public void refreshDashboardData() {
        try {
            SysParamPO sysParam = dashboardViewDao.queryRefreshState(key);
            if (Objects.nonNull(sysParam)) {
                return;
            }
            refreshData();
            // 刷新
            SysParamPO sysParamPO = new SysParamPO();
            sysParamPO.setKey(key);
            sysParamPO.setName(key);
            sysParamPO.setValue(dashboardRefreshStateValue);
            dashboardViewDao.saveDashboardRefreshState(sysParamPO);
        } catch (Exception e) {
            logger.error("报错=> ", e);
        }
    }

    private void refreshData() {
        // 有有的构建
        List<VDashboardComponent> list = dashboardComponentDao.getListAll();
        if (CollectionUtils.isEmpty(list)) {
            return;
        }
        // 刷新 当前拨测任务统计分析图
        List<DashboardComponentGroup> routeStatisticComponents = list.stream().filter(component -> {
            return StringUtils.equals("route_statistic", component.getTypeCode());
        }).map(t -> {
            return new DashboardComponentGroup(t.getId(), t.getGroupId());
        }).collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(routeStatisticComponents)) {


            List<Integer> routeStatisticComponentIds = routeStatisticComponents.stream().map(DashboardComponentGroup::getId).collect(Collectors.toList());
            List<DashboardComponentTaskGroup> dashboardComponentTaskGroups = dashboardComponentDao.getDashboardComponentTaskGroupListByComponentId(routeStatisticComponentIds);
            if (CollectionUtils.isEmpty(dashboardComponentTaskGroups)) {
                dashboardComponentTaskGroups = Lists.newArrayList();
            }
            List<DashboardComponentTaskGroup> componentTaskGroups = new ArrayList<>(routeStatisticComponents.size());

            for (DashboardComponentGroup routeStatisticComponent : routeStatisticComponents) {

                DashboardComponentTaskGroup dashboardComponentTaskGroup = dashboardComponentTaskGroups.stream().filter(taskGroup -> {
                    return Objects.equals(taskGroup.getDashboardComponentId(), routeStatisticComponent.getId());
                }).findFirst().orElse(null);

                // 已经存在就不创建了
                if (Objects.nonNull(dashboardComponentTaskGroup)) {
                    continue;
                }

                String groupIdStr = routeStatisticComponent.getGroupIds();
                if (StringUtils.isNotBlank(groupIdStr)) {
                    List<Integer> groupIds = ListUtils.StringToList(groupIdStr);
                    for (Integer groupId : groupIds) {
                        componentTaskGroups.add(newDashboardComponentTaskGroup(routeStatisticComponent.getId(), groupId));
                    }
                } else {
                    componentTaskGroups.add(newDashboardComponentTaskGroup(routeStatisticComponent.getId(), null));
                }

            }

            //  修改 当前拨测任务统计分析图 模板数据 默认呈现方式为：环状图
            DashboardComponent updateComponent = new DashboardComponent();
            updateComponent.setTaskPresentationType(0);
            updateComponent.setNoShowFrame(null);
            updateComponent.setNoShowName(null);
            updateComponent.setAlarmStatisticsType(null);
            dashboardComponentDao.updateByPrimarySelective(updateComponent, routeStatisticComponentIds);
            // 添加 当前拨测任务统计分析图 分组数据
            if (!CollectionUtils.isEmpty(componentTaskGroups)) {
                dashboardComponentDao.batchInsertComponentTaskGroup(componentTaskGroups);
            }
        }

        // 实时告警
        List<DashboardComponentRealAlarmConfigObj> realAlarmConfigs = list.stream().filter(component -> {
            return StringUtils.equals("real_time_alarm", component.getTypeCode());
        }).map(t -> {
            return new DashboardComponentRealAlarmConfigObj(t.getId(), t.getAlarmListNum());
        }).collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(realAlarmConfigs)) {

            List<Integer> realAlarmConfigComponentIds = realAlarmConfigs.stream().map(DashboardComponentRealAlarmConfigObj::getId).collect(Collectors.toList());
            List<DashboardComponentRealAlarmConfig> realAlarmConfigList = dashboardComponentDao.getDashboardComponentRealAlarmConfigListByComponentId(realAlarmConfigComponentIds);
            if (CollectionUtils.isEmpty(realAlarmConfigList)) {
                realAlarmConfigList = Lists.newArrayList();
            }

            List<DashboardComponentRealAlarmConfig> componentRealAlarmConfigs = new ArrayList<>(realAlarmConfigs.size());
            for (DashboardComponentRealAlarmConfigObj realAlarmConfig : realAlarmConfigs) {


                DashboardComponentRealAlarmConfig alarmConfig = realAlarmConfigList.stream().filter(config -> {
                    return Objects.equals(config.getDashboardComponentId(), realAlarmConfig.getId());
                }).findFirst().orElse(null);

                // 已经存在就不创建了
                if (Objects.nonNull(alarmConfig)) {
                    continue;
                }

                // type =1 横向滚动消息栏
                componentRealAlarmConfigs.add(newDashboardComponentRealAlarmConfig(realAlarmConfig.getId(), realAlarmConfig.getAlarmListNum(), 1));
                // type =0 告警列表
                componentRealAlarmConfigs.add(newDashboardComponentRealAlarmConfig(realAlarmConfig.getId(), realAlarmConfig.getAlarmListNum(), 0));
            }
            dashboardComponentDao.batchInsertComponentRealAlarmConfig(componentRealAlarmConfigs);
        }

    }

    private DashboardComponentRealAlarmConfig newDashboardComponentRealAlarmConfig(Integer dashboardComponentId, Integer alarmListNum, Integer type) {
        DashboardComponentRealAlarmConfig realAlarmConfig = new DashboardComponentRealAlarmConfig();
        realAlarmConfig.setDashboardComponentId(dashboardComponentId);
        realAlarmConfig.setShowType(0);
        realAlarmConfig.setType(type);
        realAlarmConfig.setMaintainLevelOne(0);
        realAlarmConfig.setMaintainLevelTwo(0);
        realAlarmConfig.setMaintainLevelThree(0);
        realAlarmConfig.setAlarmTypeBroken(0);
        realAlarmConfig.setAlarmTypeDelay(0);
        realAlarmConfig.setAlarmTypePackLoss(0);
        realAlarmConfig.setAlarmRecoverStatus(0);
        realAlarmConfig.setAlarmNoRecoverStatus(0);
        realAlarmConfig.setShowRecentlyAlarmNum(alarmListNum);

        realAlarmConfig.setAlarmTypeGetherOffline(0);
        realAlarmConfig.setAlarmTypeSpecialCongestion(0);
        realAlarmConfig.setAlarmTypePortCongestion(0);
        realAlarmConfig.setAlarmTypePortMonitoring(0);

        return realAlarmConfig;
    }

    private DashboardComponentTaskGroup newDashboardComponentTaskGroup(Integer dashboardComponentId, Integer groupId) {
        DashboardComponentTaskGroup dashboardComponentTaskGroup = new DashboardComponentTaskGroup();
        dashboardComponentTaskGroup.setCreateTime(new Date());
        dashboardComponentTaskGroup.setDashboardComponentId(dashboardComponentId);
        dashboardComponentTaskGroup.setGroupId(groupId);
        return dashboardComponentTaskGroup;
    }

    private class DashboardComponentRealAlarmConfigObj {
        private final Integer id;
        private final Integer alarmListNum;

        public DashboardComponentRealAlarmConfigObj(Integer id, Integer alarmListNum) {
            this.id = id;
            this.alarmListNum = alarmListNum;
        }

        public Integer getId() {
            return id;
        }

        public Integer getAlarmListNum() {
            return alarmListNum;
        }
    }

    private class DashboardComponentGroup {
        private final Integer id;
        private final String groupIds;

        public DashboardComponentGroup(Integer id, String groupIds) {
            this.id = id;
            this.groupIds = groupIds;
        }

        public Integer getId() {
            return id;
        }

        public String getGroupIds() {
            return groupIds;
        }
    }
}
