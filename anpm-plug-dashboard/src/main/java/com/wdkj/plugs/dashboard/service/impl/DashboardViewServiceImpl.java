package com.wdkj.plugs.dashboard.service.impl;


import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.dashboard.dao.IDashboardViewDao;
import com.wdkj.plugs.dashboard.service.IDashboardComponentService;
import com.wdkj.plugs.dashboard.service.IDashboardIndicatorService;
import com.wdkj.plugs.dashboard.service.IDashboardViewService;
import com.wdkj.plugs.model.bo.DashboardViewQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.enu.dashboard.DashboardTypeEnum;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_8;

@Service
public class DashboardViewServiceImpl implements IDashboardViewService {

    @Resource
    private IDashboardViewDao dashboardViewDao;

    @Resource
    private IDashboardComponentService dashboardComponentService;

    @Resource
    private IDashboardIndicatorService dashboardIndicatorService;

    @Resource
    private IDashboardViewService dashboardViewService;

    @Override
    public List<DashboardView> list(DashboardViewQuery query, User user) {
        //根据需求仪表盘数据权限特殊处理只能查询当前组织的数据，如果当前用户是部门，那么必须查询部门所在组织的数据
        List<Integer> orgIds = new LinkedList<>();
        if (user.getOrg().getOrgType() == TypeEnum.TYPE2.code()) {
            //部门
            orgIds.add(user.getOrg().getParentId());
        } else {
            orgIds.add(user.getOrgId());
        }
        query.setOrgIds(orgIds);
        List<DashboardView> dashboardViews = dashboardViewDao.list(query, null);
        List<DashboardView> resDashboardViews = new ArrayList<>();
        if(null != query.getFilterViewId()){
            dashboardViews.forEach(item->{
                if(!item.getId().equals(query.getFilterViewId())){
                    resDashboardViews.add(item);
                }
            });
        }else{
            resDashboardViews.addAll(dashboardViews);
        }
        return resDashboardViews;
    }

    @Override
    public boolean isHasName(String name, Integer id, Integer orgId) {
        List<DashboardView> list = null;
        if (id == null) {
            //新增时查询
            list = dashboardViewDao.getListByName(name, null, orgId);
        } else {
            //修改时查询
            list = dashboardViewDao.getListByName(name, id, orgId);
        }
        if (list.size() > 0) {
            return true;
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int save(DashboardView dashboardView, List<Integer> orgIds) {
        Integer sortNum = dashboardViewDao.getMaxSortNum();
        dashboardView.setCode(System.currentTimeMillis() + "");
        dashboardView.setStatus(StatusEnum.STATUS0.code());
        dashboardView.setCreateTime(new Date());
        dashboardView.setSortNum(sortNum == null ? 1 : sortNum + 1);
        int result = dashboardViewDao.insert(dashboardView);

        // 保存模板数据
        dashboardViewService.saveDashboardComponentByTemplate(dashboardView, orgIds);
        // 保存URL视图数据
        dashboardViewService.saveDashboardComponentByUrlView(dashboardView);

        return result;
    }

    @Override
    public void saveDashboardComponentByUrlView(DashboardView dashboardView) {
        // 等于 URL 视图时，才添加
        if (dashboardView.getType() != StatusEnum.STATUS2.code()) {
            return;
        }
        DashboardComponent component = new DashboardComponent();
        component.setCode(String.valueOf(System.currentTimeMillis()));
        component.setViewId(dashboardView.getId());
        component.setCreateTime(new Date());
        component.setOrgId(dashboardView.getOrgId());
        component.setCrossCol("1");
        component.setCrossRow("1");
        component.setTypeCode(DashboardTypeEnum.URL_LINK.getCode());
        component.setIntervalTime(60);
        component.setUrl(dashboardView.getUrl());
        // 不显示边框
        component.setNoShowFrame(1);
        // 不显示名称
        component.setNoShowName(1);

        dashboardComponentService.save(component);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void saveDashboardComponentByTemplate(DashboardView dashboardView, List<Integer> orgIds) {
        // 查询模板数据
        if (Objects.nonNull(dashboardView.getTemplateId())) {
            // 复制查询模板文件数据
            List<DashboardComponent> templateComponentList = dashboardComponentService.findComponentByViewId(dashboardView.getTemplateId());
            if (!CollectionUtils.isEmpty(templateComponentList)) {

                templateComponentList.stream().forEach(dashboardComponent -> {
                    DashboardComponent component = new DashboardComponent();
                    BeanUtils.copyProperties(dashboardComponent, component);
                    component.setCode(String.valueOf(System.currentTimeMillis()));
                    component.setViewId(dashboardView.getId());
                    component.setCreateTime(new Date());
                    component.setOrgId(dashboardView.getOrgId());

                    // 设置物理拓扑的名称
                    dashboardComponentService.getDashboardAggregationTopologyList2(Lists.newArrayList(component), orgIds);

                    // 设置聚合图形
                    List<DashboardAggregation> graphicList = dashboardComponent.getGraphicList();
                    if (!CollectionUtils.isEmpty(graphicList)) {
                        List<DashboardAggregation> dashboardAggregationList = graphicList.stream().map(dashboardAggregation -> {
                            DashboardAggregation aggregation = new DashboardAggregation();
                            BeanUtils.copyProperties(dashboardAggregation, aggregation);
                            return aggregation;
                        }).collect(Collectors.toList());

                        // 设置控件指标的数据
                        dashboardComponentService.replaceTemplateDashboardAggregation2(dashboardAggregationList, orgIds);
                        component.setGraphicList(dashboardAggregationList);
                        // 设置名称
                        component.setName(dashboardAggregationList.get(0).getName());
                    }

                    // 实时监控
                    List<DashboardMonitorObj> monitorObjList = dashboardComponent.getMonitorObjList();
                    if (!CollectionUtils.isEmpty(monitorObjList)) {
                        List<DashboardMonitorObj> dashboardMonitorObjList = monitorObjList.stream().map(dashboardAggregation -> {
                            DashboardMonitorObj aggregation = new DashboardMonitorObj();
                            BeanUtils.copyProperties(dashboardAggregation, aggregation);
                            return aggregation;
                        }).collect(Collectors.toList());

                        component.setMonitorObjList(dashboardMonitorObjList);
                    }

                    // 实时告警查询
                    List<DashboardComponentRealAlarmConfig> componentRealAlarmConfigs = dashboardComponent.getComponentRealAlarmConfigs();
                    if (!CollectionUtils.isEmpty(componentRealAlarmConfigs)) {
                        List<DashboardComponentRealAlarmConfig> realAlarmConfigs = componentRealAlarmConfigs.stream().map(realAlarmConfig -> {
                            DashboardComponentRealAlarmConfig config = new DashboardComponentRealAlarmConfig();
                            BeanUtils.copyProperties(realAlarmConfig, config);
                            return config;
                        }).collect(Collectors.toList());

                        component.setComponentRealAlarmConfigs(realAlarmConfigs);
                    }

                    // 任务分组查询
                    List<DashboardComponentTaskGroup> componentTaskGroups = dashboardComponent.getDashboardComponentTaskGroups();
                    if (!CollectionUtils.isEmpty(componentTaskGroups)) {
                        List<DashboardComponentTaskGroup> taskGroups = componentTaskGroups.stream().map(taskGroup -> {
                            DashboardComponentTaskGroup config = new DashboardComponentTaskGroup();
                            BeanUtils.copyProperties(taskGroup, config);
                            return config;
                        }).collect(Collectors.toList());

                        component.setDashboardComponentTaskGroups(taskGroups);
                    }

                    // 保存数据
                    dashboardComponentService.save(component);
                });
            }
        }
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(DashboardView dashboardView) {
        dashboardViewDao.updateByPrimaryKeySelective(dashboardView);

        // 修改 URL 视图的URL 地址
        List<DashboardComponent> components = dashboardComponentService.findComponentByViewId(dashboardView.getId());
        if (CollectionUtils.isEmpty(components)) {
            return;
        }
        // 不相等才更新
        List<DashboardComponent> componentList = components.stream().filter(component -> {
            return DashboardTypeEnum.URL_LINK.getCode().equals(component.getTypeCode()) &&
                    !Objects.equals(dashboardView.getUrl(), component.getUrl());
        }).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(componentList)) {
            return;
        }
        for (DashboardComponent component : componentList) {
            DashboardComponent updateComponent = new DashboardComponent();
            updateComponent.setNoShowFrame(null);
            updateComponent.setNoShowName(null);
            updateComponent.setAlarmStatisticsType(null);
            updateComponent.setUrl(dashboardView.getUrl());
            updateComponent.setId(component.getId());
            dashboardComponentService.update(updateComponent);
        }
    }

    @Override
    public DashboardView getById(Integer id) {
        return dashboardViewDao.selectByPrimaryKey(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(String ids) {
        dashboardViewDao.deleteByIds(ids);
        List<Integer> idList = ListUtils.StringToList(ids);
        for (Integer id : idList) {
            dashboardViewDao.deleteCommentByViewId(id);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void sort(DashboardView bean, Integer sortType, User user) {
        List<Integer> orgIds = new LinkedList<>();
        if (user.getOrg().getOrgType() == TypeEnum.TYPE2.code()) {
            //部门
            orgIds.add(user.getOrg().getParentId());
        } else {
            orgIds.add(user.getOrgId());
        }
        DashboardView sortBean = null;
        if (Objects.equals(sortType, BaseConstant.FIGURE_1)) {
            //上移
            sortBean = dashboardViewDao.getAscBean(bean.getSortNum(), orgIds);
        } else {
            //下移
            sortBean = dashboardViewDao.getDescBean(bean.getSortNum(), orgIds);
        }
        if (sortBean != null) {
            dashboardViewDao.updateSortNumById(bean.getId(), sortBean.getSortNum());
            dashboardViewDao.updateSortNumById(sortBean.getId(), bean.getSortNum());
        }
    }

    @Override
    public boolean addFlag(Integer orgId, User user) {
        DashboardViewQuery query = new DashboardViewQuery();
        List<Integer> orgIds = new LinkedList<>();
        orgIds.add(orgId);
        query.setOrgIds(orgIds);
        //查询不包括预置视图
        query.setType(TypeEnum.TYPE1.code());
        List<DashboardView> list = list(query, user);
        //当前组织不能超过8个
        if (list.size() >= FIGURE_8) {
            return false;
        }
        return true;
    }

    @Override
    public List<DashboardView> findTemplateList() {
        return dashboardViewDao.findTemplateList();
    }
}
