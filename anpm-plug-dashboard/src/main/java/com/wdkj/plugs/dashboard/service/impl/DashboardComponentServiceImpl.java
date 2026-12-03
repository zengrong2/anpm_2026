package com.wdkj.plugs.dashboard.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.dashboard.dao.IDashboardAggregationDao;
import com.wdkj.plugs.dashboard.dao.IDashboardComponentDao;
import com.wdkj.plugs.dashboard.dao.IDashboardMonitorMapper;
import com.wdkj.plugs.dashboard.dao.IDashboardViewDao;
import com.wdkj.plugs.dashboard.service.IDashboardAggregationService;
import com.wdkj.plugs.dashboard.service.IDashboardComponentService;
import com.wdkj.plugs.dashboard.service.IDashboardMonitorService;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.dashboard.DashboardAggregationIndicatorVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.enu.dashboard.DashboardTypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;
import java.text.DecimalFormat;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_30;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_300;

@Service
public class DashboardComponentServiceImpl implements IDashboardComponentService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private IDashboardComponentDao dashboardComponentDao;
    @Autowired
    private IDashboardAggregationDao dashboardAggregationDao;
    @Resource
    private IDashboardMonitorService dashboardMonitorService;

    @Resource
    private IDashboardMonitorMapper dashboardMonitorMapper;

    @Resource
    private IDashboardAggregationService dashboardAggregationService;

    @Resource
    private InternationalizationControlService internationalizationControlService;
    @Resource
    private IDashboardViewDao dashboardViewDao;
    @Resource
    private DashboardMonitorTargetSpreadTaskService dashboardMonitorTargetSpreadTaskService;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DASHBOARD_COMPONENT)
    public List<VDashboardComponent> list(Integer viewId, List<Integer> orgIds) {

        DashboardView view = dashboardViewDao.selectByPrimaryKey(viewId);
        if (Objects.isNull(view)) {
            return Collections.EMPTY_LIST;
        }
        List<VDashboardComponent> list = dashboardComponentDao.getListByViewId(viewId);
        if (CollectionUtils.isEmpty(list)) {
            return Collections.EMPTY_LIST;
        }
        replaceAggregationIndicator(view, list, orgIds);
        return list;
    }

    // 替换指标的名称，防止动态参数出现问题
    private void replaceAggregationIndicator(DashboardView view, List<VDashboardComponent> componentList, List<Integer> orgIds) {
        if (CollectionUtils.isEmpty(componentList)) {
            return;
        }
        // 1.直接查询视图下面的 所有的控件数据,主要替换动态模板的显示
        getDashboardAggregationList(view, componentList, orgIds);

        // 2.查询构件下的监控对象列表
        getDashboardMonitorObjList(componentList);

        //3. 查询拓扑结构图的数据
        getDashboardAggregationTopologyList(componentList, orgIds);
        //4. 查询监测目标任务分布图
        getMonitorTargetSpreadTasksList(componentList);
        //5. 查询路径拓扑，当有多个路径拓扑时把拓扑名称查询处理
        getVDashboardComponentTopoInfos(componentList);
        //6. 查询当前拨测/中继/专线任务统计分析图
        getDashboardComponentTaskGroupVo(componentList);
        //7. 查询实时告警配置
        getDashboardComponentRealAlarmConfig(componentList);
    }

    /**
     * 查询实时告警配置
     *
     * @param componentList
     */
    private void getDashboardComponentRealAlarmConfig(List<VDashboardComponent> componentList) {
        List<Integer> componentIds = componentList.stream().filter(component -> DashboardTypeEnum.REAL_TIME_ALARM.getCode().equals(component.getTypeCode())).map(VDashboardComponent::getId).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(componentIds)) {
            Map<Integer, List<DashboardComponentRealAlarmConfig>> componentRealAlarmConfigMap = new HashMap<>();
            componentIds.forEach(componentId -> {
                List<DashboardComponentRealAlarmConfig> dashboardComponentRealAlarmConfigs = dashboardComponentDao.findComponentRealAlarmConfigByComponentId(componentId);
                componentRealAlarmConfigMap.put(componentId, dashboardComponentRealAlarmConfigs);
            });
            componentList.forEach(item -> {
                item.setComponentRealAlarmConfigs(componentRealAlarmConfigMap.getOrDefault(item.getId(), new ArrayList<>()));
            });
        }
    }

    /**
     * 查询当前拨测/中继/专线任务统计分析图
     *
     * @param componentList
     */
    private void getDashboardComponentTaskGroupVo(List<VDashboardComponent> componentList) {
//        String[] dashboardTypes = {DashboardTypeEnum.ROUTE_STATISTIC.getCode(), DashboardTypeEnum.SPECIAL_STATISTIC.getCode(), DashboardTypeEnum.SNMP_STATISTIC.getCode()};
        String[] dashboardTypes = {DashboardTypeEnum.ROUTE_STATISTIC.getCode()};
        List<Integer> componentIds = componentList.stream().filter(component -> Arrays.stream(dashboardTypes).anyMatch(type -> type.equals(component.getTypeCode()))).map(VDashboardComponent::getId).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(componentIds)) {
            Map<Integer, List<DashboardComponentTaskGroupVo>> omponentTaskGroupVoMap = new HashMap<>();
            componentIds.forEach(componentId -> {
                List<DashboardComponentTaskGroupVo> dashboardComponentTaskGroupVos = dashboardComponentDao.findComponentTaskGroupVoByComponentId(componentId);
                omponentTaskGroupVoMap.put(componentId, dashboardComponentTaskGroupVos);
            });
            componentList.forEach(item -> {
                item.setDashboardComponentTaskGroups(omponentTaskGroupVoMap.getOrDefault(item.getId(), new ArrayList<>()));
            });
        }

    }

    /**
     * 查询路径拓扑，当有多个路径拓扑时把拓扑名称查询处理
     *
     * @param componentList
     */
    private void getVDashboardComponentTopoInfos(List<VDashboardComponent> componentList) {
        // 1. 过滤并提取符合条件的 topoId
        List<String> topoIdsArray = componentList.stream().filter(component -> DashboardTypeEnum.ROUTE_TOPO.getCode().equals(component.getTypeCode()))
                .map(VDashboardComponent::getTopoId).filter(StringUtils::isNotBlank).collect(Collectors.toList());
        if (CollectionUtils.isEmpty(topoIdsArray)) {
            return;
        }
        // 2. 将 topoId 拆解并去重
        List<String> topoIdsAll = topoIdsArray.stream().flatMap(topoIdStr -> Arrays.stream(topoIdStr.split(","))).distinct().collect(Collectors.toList());
        // 3. 查询拓扑信息并构建映射 Map
        List<VDashboardComponentTopoInfo> dbTopoInfos = dashboardComponentDao.findPathTopoNameByIds(topoIdsAll);
        Map<String, String> dbTopoInfosMap = dbTopoInfos.stream().collect(Collectors.toMap(VDashboardComponentTopoInfo::getId, VDashboardComponentTopoInfo::getName));
        // 4. 遍历 componentList 并设置拓扑信息
        componentList.forEach(component -> {
            if (DashboardTypeEnum.ROUTE_TOPO.getCode().equals(component.getTypeCode())) {
                if (StringUtils.isNotBlank(component.getTopoId())) {
                    List<VDashboardComponentTopoInfo> topoInfos = Arrays.stream(component.getTopoId().split(",")).map(topoId -> new VDashboardComponentTopoInfo(topoId, dbTopoInfosMap.get(topoId))).collect(Collectors.toList());
                    component.setTopoInfos(CollectionUtils.isEmpty(topoInfos) ? Lists.newArrayList() : topoInfos);
                } else {
                    component.setTopoInfos(Lists.newArrayList());
                }
            }
        });
    }

    /**
     * 查询监测目标任务分布图
     *
     * @param componentList
     */
    private void getMonitorTargetSpreadTasksList(List<VDashboardComponent> componentList) {
        List<VDashboardComponent> vDashboardComponents = componentList.stream().filter(component -> StringUtils.isNotBlank(component.getTypeCode()) && ("monitor_target_spread_map").equals(component.getTypeCode())).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(vDashboardComponents)) {
            List<Integer> componentIds = vDashboardComponents.stream().map(dmt -> dmt.getId()).collect(Collectors.toList());
            List<MonitorTargetSpreadTaskInfo> dashboardMonitorTargetSpreadTasks = dashboardComponentDao.findMonitorTargetSpreadTaskInfoByComponentIds(componentIds);
            if (!CollectionUtils.isEmpty(dashboardMonitorTargetSpreadTasks)) {
                Map<Integer, List<MonitorTargetSpreadTaskInfo>> groupedTasks = dashboardMonitorTargetSpreadTasks.stream().collect(Collectors.groupingBy(MonitorTargetSpreadTaskInfo::getDashboardComponentId));
                for (VDashboardComponent vDashboardComponent : vDashboardComponents) {
                    vDashboardComponent.setMonitorTargetSpreadTaskInfos(groupedTasks.get(vDashboardComponent.getId()));
                }
            }
        }
    }

    private void getDashboardAggregationTopologyList(List<VDashboardComponent> componentList, List<Integer> orgIds) {
        // 1、设置路径拓扑的动态参数
        replaceTemplateDashboardComponentTopologyValue(componentList, orgIds, DashboardTypeEnum.ROUTE_TOPO);

        // 2、设置物理拓扑的动态参数
        replaceTemplateDashboardComponentTopologyValue(componentList, orgIds, DashboardTypeEnum.PHYSICS_TOPO);

    }


    /***
     *  替换拓扑图的参数信息
     */
    private void replaceTemplateDashboardComponentTopologyValue(List<VDashboardComponent> componentList, List<Integer> orgIds, DashboardTypeEnum typeEnum) {

        // 判断是否有对应的任务数据
        List<VDashboardComponent> components = componentList.stream().filter(component ->
                StringUtils.isNotBlank(component.getTemplateDynamicIndicator()) &&
                        Objects.isNull(component.getTopoId()) &&
                        typeEnum.getCode().equals(component.getTypeCode())
        ).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(components)) {
            return;
        }

        List<DashboardAggregationIndicatorVo> dashboardTopologyTask = null;

        if (DashboardTypeEnum.ROUTE_TOPO.equals(typeEnum)) {
            dashboardTopologyTask = dashboardAggregationDao.findDashboardAggregationPathTopologyTask(orgIds);
        } else if (DashboardTypeEnum.PHYSICS_TOPO.equals(typeEnum)) {
            dashboardTopologyTask = dashboardAggregationDao.findDashboardAggregationPhysicTopologyTask(orgIds);
        }

        if (CollectionUtils.isEmpty(dashboardTopologyTask)) {
            // 设置默认的名称
            replaceTemplateDashboardComponentWithDefaultValue(components);
            return;
        }
        List<VDashboardComponent> updateList = new ArrayList<>();
        int totalSize = dashboardTopologyTask.size();
        for (VDashboardComponent dashboardComponent : components) {
            int index = dashboardComponent.toTemplateDynamicIndicatorIndex();
            DashboardAggregationIndicatorVo indicatorVo = null;
            // 不能超过任务的总数
            if (index >= 0 && index <= totalSize) {
                indicatorVo = dashboardTopologyTask.get(index - 1);
                updateList.add(dashboardComponent);
            } else {
                // 获取最后一个元素任务
                //  indicatorVo = dashboardTopologyTask.get(totalSize - 1);
            }

            if (Objects.isNull(indicatorVo)) {
                dashboardComponent.setName("");
                dashboardComponent.setTopoId(BaseConstant.STRING_INVALID);
            } else {
                dashboardComponent.setName(indicatorVo.getName());
                dashboardComponent.setTopoId(String.valueOf(indicatorVo.getId()));
            }
        }

        //第一次加载完成, 修改 指标的 object_id 属性
        if (!CollectionUtils.isEmpty(updateList)) {
            for (VDashboardComponent dashboardComponent : updateList) {
                DashboardComponent update = new DashboardComponent();
                update.setNoShowFrame(null);
                update.setNoShowName(null);
                update.setAlarmStatisticsType(null);
                update.setId(dashboardComponent.getId());
                update.setTopoId(dashboardComponent.getTopoId());
                dashboardComponentDao.updateByPrimaryKeySelective(update);
            }
        }
    }


    private void replaceTemplateDashboardComponentWithDefaultValue(List<VDashboardComponent> componentList) {
        if (!CollectionUtils.isEmpty(componentList)) {
            componentList.forEach(component -> {
                component.setName(BaseConstant.BARRE);
                component.setTopoId(BaseConstant.STRING_INVALID);
            });
        }
    }

    private void getDashboardMonitorObjList(List<VDashboardComponent> componentList) {
        List<Integer> componentIds = componentList.stream()
                .filter(component -> DashboardTypeEnum.REAL_TIME_MONITOR.getCode().equals(component.getTypeCode()))
                .map(VDashboardComponent::getId).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(componentIds)) {
            return;
        }
        Map<Integer, List<DashboardMonitorObj>> result = new HashMap<>(componentIds.size());
        List<DashboardMonitorObj> dashboardMonitorObjs = dashboardMonitorService.getMonitorObjListByComponentId(componentIds);
        if (!CollectionUtils.isEmpty(dashboardMonitorObjs)) {
            // 根据 componentId 分组显示
            Map<Integer, List<DashboardMonitorObj>> objMap = dashboardMonitorObjs.stream().collect(
                    Collectors.groupingBy(DashboardMonitorObj::getComponentId));

            if (!CollectionUtils.isEmpty(objMap)) {
                result.putAll(objMap);
            }
        }

        for (VDashboardComponent dashboardComponent : componentList) {
            dashboardComponent.setMonitorObjList(result.getOrDefault(dashboardComponent.getId(), Lists.newArrayList()));
        }
    }

    private void getDashboardAggregationList(DashboardView view, List<VDashboardComponent> componentList, List<Integer> orgIds) {

        // 1.直接查询视图下面的 所有的控件数据
        List<Integer> componentIds = componentList.stream().map(VDashboardComponent::getId).collect(Collectors.toList());
        List<VDashboardAggregation> dashboardAggregations = dashboardAggregationDao.findListByViewId(componentIds);
        if (CollectionUtils.isEmpty(dashboardAggregations)) {
            return;
        }

        // 1、普通的视图数据（是必须包含有属性 object_type、object_id）
        // 任务关联集合
        // key 为 对象类型(1.专线;2. 中继;3.拨测;)
        // value 为 任务的ID集合
        getDashboardAggregationName(dashboardAggregations, orgIds);


        // 2.替换模板生成的视图控件
        replaceTemplateDashboardAggregation(dashboardAggregations, orgIds);

        // 3. 重新赋值
        Map<Integer, List<VDashboardAggregation>> dashboardAggregationDataMap =
                dashboardAggregations.stream().collect(Collectors.groupingBy(VDashboardAggregation::getComponentId));

        // 是否替换名称，只有内置模板的图需要替换名称
//        boolean isConversionName = Objects.nonNull(view.getTemplateId());
        // 统一赋值
        for (VDashboardComponent dashboardComponent : componentList) {
            List<VDashboardAggregation> dashboardAggregationsList = dashboardAggregationDataMap.getOrDefault(dashboardComponent.getId(), Lists.newArrayList());
//            if (!CollectionUtils.isEmpty(dashboardAggregationsList)) {
//                dashboardComponent.setName(dashboardAggregationsList.get(0).getName());
//                dashboardComponent.setShortName(dashboardAggregationsList.get(0).getShortName());
//            }
            dashboardComponent.setGraphicList(dashboardAggregationsList);
        }

    }

    private void replaceTemplateDashboardAggregation(List<VDashboardAggregation> dashboardAggregations, List<Integer> orgIds) {
        // 查询控件的显示名称
        // 任务关联集合
        // key 为 对象类型(1.专线;2. 中继;3.拨测;)
        // value 为 任务的ID集合
        // 因为模板数据 就是 ObjectId 等于 null 但是 ObjectType 不等于空
        Map<String, List<VDashboardAggregation>> dashboardAggregationDataMap =
                dashboardAggregations.stream().filter(vDashboardAggregation ->

                        StringUtils.isBlank(vDashboardAggregation.getObjectId()) &&
                                StringUtils.isNotBlank(vDashboardAggregation.getObjectType()) &&
                                StringUtils.isNotBlank(vDashboardAggregation.getTemplateDynamicIndicator()))

                        .collect(Collectors.groupingBy(VDashboardAggregation::getObjectType));

        if (CollectionUtils.isEmpty(dashboardAggregationDataMap)) {
            return;
        }

        List<VDashboardAggregation> updateList = new ArrayList<>(50);
        // 查询任务进行复制操作
        for (Map.Entry<String, List<VDashboardAggregation>> entry : dashboardAggregationDataMap.entrySet()) {
            List<VDashboardAggregation> aggregations = entry.getValue();
            Integer objType = Integer.valueOf(entry.getKey());
            List<DashboardAggregationIndicatorVo> dashboardAggregationTask =
                    dashboardAggregationDao.findDashboardAggregationTask(objType, Collections.EMPTY_LIST, orgIds, TypeEnum.TYPE1.code());
            if (CollectionUtils.isEmpty(dashboardAggregationTask)) {
                // 设置默认的名称
                replaceTemplateDashboardAggregationWithDefaultValue(aggregations);
                continue;
            }


            int totalSize = dashboardAggregationTask.size();
            aggregations.forEach(vDashboardAggregation -> {
                // 获取索引
                int index = vDashboardAggregation.toTemplateDynamicIndicatorIndex();
                DashboardAggregationIndicatorVo indicatorVo = null;
                // 不能超过任务的总数
                if (index >= 0 && index <= totalSize) {
                    indicatorVo = dashboardAggregationTask.get(index - 1);
                    updateList.add(vDashboardAggregation);
                } else {
                    // 去最后一个元素任务
//                    indicatorVo = dashboardAggregationTask.get(totalSize - 1);
                }
                replaceTemplateDashboardAggregation(vDashboardAggregation, indicatorVo, objType);
            });
        }
        //第一次加载完成, 修改 指标的 object_id 属性
        if (!CollectionUtils.isEmpty(updateList)) {
            for (VDashboardAggregation vDashboardAggregation : updateList) {
                DashboardAggregation update = new DashboardAggregation();
                update.setId(vDashboardAggregation.getId());
                update.setObjectId(Integer.valueOf(vDashboardAggregation.getObjectId()));
                dashboardAggregationDao.updateByPrimaryKeySelective(update);
            }
        }

    }

    private void replaceTemplateDashboardAggregation(VDashboardAggregation vDashboardAggregation,
                                                     DashboardAggregationIndicatorVo indicatorVo,
                                                     Integer objType) {
        if (Objects.isNull(indicatorVo)) {
            vDashboardAggregation.setName("");
            vDashboardAggregation.setShortName("");
            vDashboardAggregation.setObjectId(BaseConstant.STRING_INVALID);
            vDashboardAggregation.setAip("");
            vDashboardAggregation.setZip("");
        } else {
            String name = BaseConstant.BARRE;
            String shortName = BaseConstant.BARRE;
            if (BaseConstant.FIGURE_3 == objType) {
                // 拨测
                name = indicatorVo.toTemplateDynamicIndicatorName(false);
                shortName = indicatorVo.toTemplateDynamicIndicatorName(true);
            } else if (BaseConstant.FIGURE_2 == objType) {
                // 中继
                name = indicatorVo.toSnmpRepeatTemplateDynamicIndicatorName(false);
                shortName = indicatorVo.toSnmpRepeatTemplateDynamicIndicatorName(true);
            } else if (BaseConstant.FIGURE_1 == objType) {
                // 专线
                name = indicatorVo.toSpecialDataTemplateDynamicIndicatorName(false);
                shortName = indicatorVo.toSpecialDataTemplateDynamicIndicatorName(true);
                shortName = name;
            }
            // 设置属性
            vDashboardAggregation.setName(name);
            vDashboardAggregation.setShortName(shortName);
            vDashboardAggregation.setObjectId(String.valueOf(indicatorVo.getId()));
            vDashboardAggregation.setAip(indicatorVo.getPrevIp());
            vDashboardAggregation.setZip(indicatorVo.getCurIp());
        }

    }

    private void replaceTemplateDashboardAggregation2(DashboardAggregation dashboardAggregation,
                                                      DashboardAggregationIndicatorVo indicatorVo,
                                                      Integer objType) {
        if (Objects.isNull(indicatorVo)) {
            dashboardAggregation.setName("");
            dashboardAggregation.setObjectId(BaseConstant.FIGURE_INVALID);
            dashboardAggregation.setAip("");
            dashboardAggregation.setZip("");
        } else {
            String name = BaseConstant.BARRE;
            if (BaseConstant.FIGURE_3 == objType) {
                // 拨测
                name = indicatorVo.toTemplateDynamicIndicatorName(false);
            } else if (BaseConstant.FIGURE_2 == objType) {
                // 中继
                name = indicatorVo.toSnmpRepeatTemplateDynamicIndicatorName(false);
            } else if (BaseConstant.FIGURE_1 == objType) {
                // 专线
                name = indicatorVo.toSpecialDataTemplateDynamicIndicatorName(false);
            }
            // 设置属性
            dashboardAggregation.setName(name);
            dashboardAggregation.setObjectId(indicatorVo.getId());
            dashboardAggregation.setAip(indicatorVo.getPrevIp());
            dashboardAggregation.setZip(indicatorVo.getCurIp());
        }

    }


    private void replaceTemplateDashboardAggregationWithDefaultValue(Collection<VDashboardAggregation> aggregations) {
        if (!CollectionUtils.isEmpty(aggregations)) {
            aggregations.forEach(vDashboardAggregation -> {
                vDashboardAggregation.setName(getDashboardTemplateAggregationName(BaseConstant.BARRE, BaseConstant.BARRE, BaseConstant.BARRE));
            });
        }
    }

    private String getDashboardTemplateAggregationName(Object... obj) {
        if (obj == null || obj.length == 0) {
            return BaseConstant.BARRE;
        }
        List<String> names = new ArrayList<>(obj.length);
        for (Object str : obj) {
            names.add(str.toString());
        }
        return StringUtils.join(names, BaseConstant.BARRE);
    }


    /***
     * 判断是否是 1.专线;2. 中继;3.拨测; 任务;4.设备
     */
    private boolean getDashboardAggregationObjectType(String ObjectType) {
        return BaseConstant.STRING_1.equals(ObjectType) || BaseConstant.STRING_2.equals(ObjectType) || BaseConstant.STRING_3.equals(ObjectType) || BaseConstant.STRING_4.equals(ObjectType);
    }

    /***
     * 得到控件指标关联的任务名称配置
     */
    private void getDashboardAggregationName(List<VDashboardAggregation> dashboardAggregations, List<Integer> orgIds) {
        // 查询控件的显示名称
        // 任务关联集合
        // key 为 对象类型(1.专线;2. 中继;3.拨测;4.设备)
        // value 为 任务的ID集合
        Map<String, List<VDashboardAggregation>> dashboardAggregationTaskDataMap =
                dashboardAggregations.stream().filter(vDashboardAggregation ->
                        StringUtils.isNotBlank(vDashboardAggregation.getObjectId()) &&
                                StringUtils.isNotBlank(vDashboardAggregation.getObjectType()) &&
                                getDashboardAggregationObjectType(vDashboardAggregation.getObjectType()))
                        .collect(
                                Collectors.groupingBy(VDashboardAggregation::getObjectType));

        if (CollectionUtils.isEmpty(dashboardAggregationTaskDataMap)) {
            return;
        }
        // 查询任务的数据，拼接名称的显示
        for (Map.Entry<String, List<VDashboardAggregation>> entry : dashboardAggregationTaskDataMap.entrySet()) {
            Integer objType = Integer.valueOf(entry.getKey());
            List<VDashboardAggregation> valueList = entry.getValue();
            Set<Integer> taskIds = valueList.stream().map(t -> Integer.valueOf(t.getObjectId())).collect(Collectors.toSet());
            List<DashboardAggregationIndicatorVo> dashboardAggregationTask = null;
            if (TypeEnum.TYPE4.code() == objType) {
                // 设备信息
                dashboardAggregationTask = dashboardAggregationDao.queryDeviceData(orgIds, Lists.newArrayList(taskIds));
            } else {
                dashboardAggregationTask = dashboardAggregationDao.findDashboardAggregationTask(objType, Lists.newArrayList(taskIds), orgIds, TypeEnum.TYPE0.code());
            }
            if (CollectionUtils.isEmpty(dashboardAggregationTask)) {
                for (VDashboardAggregation vDashboardAggregation : valueList) {
                    vDashboardAggregation.setName(BaseConstant.BARRE);
                    vDashboardAggregation.setShortName(BaseConstant.BARRE);
                }
                continue;
            }
            for (VDashboardAggregation vDashboardAggregation : valueList) {


                boolean existsTemplateDynamicIndicator =
                        StringUtils.isNotBlank(vDashboardAggregation.getTemplateDynamicIndicator());

                String[] names = dashboardAggregationTask.stream().filter(indicatorVo -> {
                    return Objects.equals(Integer.valueOf(vDashboardAggregation.getObjectId()), indicatorVo.getId());
                }).map(indicatorVo -> {
                    String name = BaseConstant.BARRE;
                    String shortName = BaseConstant.BARRE;
                    if (BaseConstant.FIGURE_3 == objType) {
                        // 拨测
                        shortName = existsTemplateDynamicIndicator ? indicatorVo.toTemplateDynamicIndicatorName(true) : indicatorVo.toDialConfigName(true);
                        name = existsTemplateDynamicIndicator ? indicatorVo.toTemplateDynamicIndicatorName(false) : indicatorVo.toDialConfigName(false);
                    } else if (BaseConstant.FIGURE_2 == objType) {
                        // 中继
                        shortName = existsTemplateDynamicIndicator ? indicatorVo.toSnmpRepeatTemplateDynamicIndicatorName(true) : indicatorVo.toSnmpRepeatName(true);
                        name = existsTemplateDynamicIndicator ? indicatorVo.toSnmpRepeatTemplateDynamicIndicatorName(false) : indicatorVo.toSnmpRepeatName(false);
                    } else if (BaseConstant.FIGURE_1 == objType) {
                        // 专线
                        shortName = existsTemplateDynamicIndicator ? indicatorVo.toSpecialDataTemplateDynamicIndicatorName(true) : indicatorVo.toSpecialDataName(true);
                        name = existsTemplateDynamicIndicator ? indicatorVo.toSpecialDataTemplateDynamicIndicatorName(false) : indicatorVo.toSpecialDataName(false);
                    } else if (BaseConstant.FIGURE_4 == objType) {
                        // 设备
                        shortName = existsTemplateDynamicIndicator ? indicatorVo.toDeviceLabelName(true) : indicatorVo.toDeviceLabelName(true);
                        name = existsTemplateDynamicIndicator ? indicatorVo.toDeviceLabelName(false) : indicatorVo.toDeviceLabelName(false);
                    }
                    return new String[]{shortName, name};
                }).findFirst().orElse(new String[]{BaseConstant.BARRE, BaseConstant.BARRE});

                vDashboardAggregation.setName(names[1]);
                vDashboardAggregation.setShortName(names[0]);
            }
        }
    }


    public boolean isHasName(List<DashboardComponent> dashboardComponentArr) {
        List<VDashboardComponent> list = null;
        for (DashboardComponent dashboardComponent : dashboardComponentArr) {
            if (null != dashboardComponent.getDashboardComponentId()) {
                dashboardComponent.setId(dashboardComponent.getDashboardComponentId());
            }
            if (dashboardComponent.getId() == null) //新增时查询
            {
                list = dashboardComponentDao.getListByName(dashboardComponent.getName(), null, dashboardComponent.getViewId());
            } else {//修改时查询
                list = dashboardComponentDao.getListByName(dashboardComponent.getName(), dashboardComponent.getId(), dashboardComponent.getViewId());
            }
            if (list.size() > 0) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void replaceTemplateDashboardAggregation2(List<DashboardAggregation> dashboardAggregationList, List<Integer> orgIds) {
        // 查询控件的显示名称
        // 任务关联集合
        // key 为 对象类型(1.专线;2. 中继;3.拨测;)
        // value 为 任务的ID集合
        // 因为模板数据 就是 ObjectId 等于 null 但是 ObjectType 不等于空
        Map<String, List<DashboardAggregation>> dashboardAggregationDataMap =
                dashboardAggregationList.stream().filter(vDashboardAggregation ->

                        Objects.isNull(vDashboardAggregation.getObjectId()) &&
                                StringUtils.isNotBlank(vDashboardAggregation.getObjectType()) &&
                                StringUtils.isNotBlank(vDashboardAggregation.getTemplateDynamicIndicator()))

                        .collect(Collectors.groupingBy(DashboardAggregation::getObjectType));

        if (CollectionUtils.isEmpty(dashboardAggregationDataMap)) {
            return;
        }

        // 查询任务进行复制操作
        for (Map.Entry<String, List<DashboardAggregation>> entry : dashboardAggregationDataMap.entrySet()) {
            List<DashboardAggregation> aggregations = entry.getValue();
            Integer objType = Integer.valueOf(entry.getKey());
            List<DashboardAggregationIndicatorVo> dashboardAggregationTask =
                    dashboardAggregationDao.findDashboardAggregationTask(objType, Collections.EMPTY_LIST, orgIds, TypeEnum.TYPE1.code());
            if (CollectionUtils.isEmpty(dashboardAggregationTask)) {
                // 设置全部为空
                aggregations.stream().forEach(dashboardAggregation -> {
                    replaceTemplateDashboardAggregation2(dashboardAggregation, null, objType);
                });
                continue;
            }


            int totalSize = dashboardAggregationTask.size();
            aggregations.forEach(vDashboardAggregation -> {
                // 获取索引
                int index = vDashboardAggregation.toTemplateDynamicIndicatorIndex();
                DashboardAggregationIndicatorVo indicatorVo = null;
                // 不能超过任务的总数
                if (index >= 0 && index <= totalSize) {
                    indicatorVo = dashboardAggregationTask.get(index - 1);
                } else {
                    // 去最后一个元素任务
//                    indicatorVo = dashboardAggregationTask.get(totalSize - 1);
                }
                replaceTemplateDashboardAggregation2(vDashboardAggregation, indicatorVo, objType);
            });
        }
    }

    @Override
    public void getDashboardAggregationTopologyList2(List<DashboardComponent> componentList, List<Integer> orgIds) {
        // 1、设置路径拓扑的动态参数
        replaceTemplateDashboardComponentTopologyValue2(componentList, orgIds, DashboardTypeEnum.ROUTE_TOPO);

        // 2、设置物理拓扑的动态参数
        replaceTemplateDashboardComponentTopologyValue2(componentList, orgIds, DashboardTypeEnum.PHYSICS_TOPO);
    }


    /***
     *  替换拓扑图的参数信息
     */
    private void replaceTemplateDashboardComponentTopologyValue2(List<DashboardComponent> componentList, List<Integer> orgIds, DashboardTypeEnum typeEnum) {

        // 判断是否有对应的任务数据
        List<DashboardComponent> components = componentList.stream().filter(component ->
                StringUtils.isNotBlank(component.getTemplateDynamicIndicator()) &&
                        Objects.isNull(component.getTopoId()) &&
                        typeEnum.getCode().equals(component.getTypeCode())
        ).collect(Collectors.toList());

        if (CollectionUtils.isEmpty(components)) {
            return;
        }

        List<DashboardAggregationIndicatorVo> dashboardTopologyTask = null;

        if (DashboardTypeEnum.ROUTE_TOPO.equals(typeEnum)) {
            dashboardTopologyTask = dashboardAggregationDao.findDashboardAggregationPathTopologyTask(orgIds);
        } else if (DashboardTypeEnum.PHYSICS_TOPO.equals(typeEnum)) {
            dashboardTopologyTask = dashboardAggregationDao.findDashboardAggregationPhysicTopologyTask(orgIds);
        }

        if (CollectionUtils.isEmpty(dashboardTopologyTask)) {
            // 设置默认的名称
            componentList.forEach(component -> {
                component.setName(BaseConstant.BARRE);
                component.setTopoId(BaseConstant.STRING_INVALID);
            });
            return;
        }
        int totalSize = dashboardTopologyTask.size();
        for (DashboardComponent dashboardComponent : components) {
            int index = dashboardComponent.toTemplateDynamicIndicatorIndex();
            DashboardAggregationIndicatorVo indicatorVo = null;
            // 不能超过任务的总数
            if (index >= 0 && index <= totalSize) {
                indicatorVo = dashboardTopologyTask.get(index - 1);
            } else {
                // 获取最后一个元素任务
                //  indicatorVo = dashboardTopologyTask.get(totalSize - 1);
            }

            if (Objects.isNull(indicatorVo)) {
                dashboardComponent.setName("");
                dashboardComponent.setTopoId(BaseConstant.STRING_INVALID);
            } else {
                dashboardComponent.setName(indicatorVo.getName());
                dashboardComponent.setTopoId(String.valueOf(indicatorVo.getId()));
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result<?> save(User user, List<DashboardComponent> componentArr, Integer viewId) {
        if (handleVerificationDashboardComponents(componentArr)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("dashboardComponent.maxSelectTargets"));
        }
        //如果存在指标信息的话，先删除指标信息
        dashboardAggregationDao.deleteByViewId(viewId);
        List<Integer> dashboardComponentIds = new ArrayList<>();
        //处理只有监测目标任务分布图和DashboardComponentId不删除
        if (!CollectionUtils.isEmpty(componentArr)) {
            dashboardComponentIds = componentArr.stream().filter(com -> StringUtils.isNotBlank(com.getTypeCode()) && ("monitor_target_spread_map").equals(com.getTypeCode()) && null != com.getDashboardComponentId()).map(com -> com.getDashboardComponentId()).collect(Collectors.toList());
        }
        if (!CollectionUtils.isEmpty(dashboardComponentIds)) {
            //获取视图id,先删除视图下面的构件，再保存
            dashboardComponentDao.deleteByViewIdAndNotComponentIds(viewId, dashboardComponentIds);
        } else {
            //获取视图id,先删除视图下面的构件，再保存
            dashboardComponentDao.deleteByViewId(viewId);
        }
        //删除构件关联的监控对象数据
        dashboardComponentDao.deleteMonitorObjByViewId(viewId);
        if (componentArr.size() > FIGURE_30) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.AGGREGATION_MAXSIZE.lable());
        }
        //验证名称是否重复
        if (!componentArr.isEmpty()) {
            boolean isHasName = isHasName(componentArr);
            if (isHasName) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NAME_REPEAT.lable());
            }
        }

        DashboardComponent dashboardError = componentArr.stream().filter(dashboardComponent -> {
            if (!CollectionUtils.isEmpty(dashboardComponent.getMonitorObjList())) {
                return dashboardComponent.getMonitorObjList().size() > FIGURE_300;
            }
            return false;
        }).findAny().orElse(null);

        if (Objects.nonNull(dashboardError)) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.REALTIME_MONITORING_AGGREGATION_MAXSIZE.lable());
        }

        for (DashboardComponent bean : componentArr) {
            bean.setOrgId(user.getOrgId());
            bean.setCode(System.currentTimeMillis() + "");
            if (null != bean.getDashboardComponentId()) {
                bean.setId(bean.getDashboardComponentId());
                dashboardComponentDao.updateByPrimaryKeySelective(bean);
            } else {
                bean.setCreateTime(new Date());
                dashboardComponentDao.insert(bean);
            }

            if (!CollectionUtils.isEmpty(bean.getMonitorObjList())) {
                Integer objType = null;
                for (DashboardMonitorObj obj : bean.getMonitorObjList()) {
                    objType = obj.getObjType();
                    obj.setComponentId(bean.getId());
                    obj.setViewId(viewId);
                    dashboardComponentDao.saveMonitorObj(obj);
                }
                if (Objects.nonNull(objType)) {
                    DashboardComponent updateComponent = new DashboardComponent();
                    updateComponent.setId(bean.getId());
                    updateComponent.setObjType(objType);
                    updateComponent.setNoShowName(null);
                    updateComponent.setNoShowFrame(null);
                    updateComponent.setAlarmStatisticsType(null);
                    dashboardComponentDao.updateByPrimaryKeySelective(updateComponent);
                }
            }

            if (!CollectionUtils.isEmpty(bean.getGraphicList())) {


                // 聚合图形才判断
                String typeCode = bean.getTypeCode();

                Set<String> dataCache = new LinkedHashSet<>();

                List<DashboardAggregation> list = bean.getGraphicList();

                for (DashboardAggregation aggregation : list) {
                    //聚合图形
                    if ("aggre_gation".equals(typeCode)) {
                        String key = aggregation.getObjectType() + "_" + aggregation.getObjectId() + "_" + aggregation.getIndicatorType();
                        if (!dataCache.contains(key)) {
                            dataCache.add(key);
                        } else {
                            throw new RuntimeException(localeMessage.getMessage("dashboard.TSIDE"));
                        }
                    }
                    aggregation.setId(UUID.randomUUID().toString().replace("-", ""));
                    aggregation.setComponentId(bean.getId());
                    aggregation.setCode(System.currentTimeMillis() + "");
                    aggregation.setCreateTime(new Date());
                    dashboardAggregationDao.insert(aggregation);
                }
            }
            /**
             * 仪表盘-任务统计分析图
             * 当前拨测任务统计分析图/当前专线统计分析图/当前中继统计分析图/
             */
//            String[] dashboardTypes = {DashboardTypeEnum.ROUTE_STATISTIC.getCode(), DashboardTypeEnum.SPECIAL_STATISTIC.getCode(), DashboardTypeEnum.SNMP_STATISTIC.getCode()};
            String[] dashboardTypes = {DashboardTypeEnum.ROUTE_STATISTIC.getCode()};
            boolean matchesDashboardType = Arrays.stream(dashboardTypes).anyMatch(type -> type.equals(bean.getTypeCode()));
            if (matchesDashboardType) {
                List<DashboardComponentTaskGroup> dashboardComponentTaskGroups = bean.getDashboardComponentTaskGroups();
                dashboardComponentDao.deleteComponentTaskGroupByComponentId(bean.getId());
                if (!CollectionUtils.isEmpty(dashboardComponentTaskGroups)) {
                    dashboardComponentTaskGroups.forEach(item -> {
                        item.setDashboardComponentId(bean.getId());
                        item.setCreateTime(new Date());
                    });
                    dashboardComponentDao.batchInsertComponentTaskGroup(dashboardComponentTaskGroups);
                }
            }
            /**
             * 仪表盘-实时告警
             */
            if ((DashboardTypeEnum.REAL_TIME_ALARM.getCode()).equals(bean.getTypeCode())) {
                List<DashboardComponentRealAlarmConfig> dashboardComponentRealAlarmConfigs = bean.getComponentRealAlarmConfigs();
                dashboardComponentDao.deleteComponentRealAlarmConfigByComponentId(bean.getId());
                if (!CollectionUtils.isEmpty(dashboardComponentRealAlarmConfigs)) {
                    dashboardComponentRealAlarmConfigs.forEach(item -> {
                        item.setDashboardComponentId(bean.getId());
                    });
                    dashboardComponentDao.batchInsertComponentRealAlarmConfig(dashboardComponentRealAlarmConfigs);
                }
            }
            //监测目任务分布图构件
            if (("monitor_target_spread_map").equals(bean.getTypeCode())) {
                if (!CollectionUtils.isEmpty(bean.getTaskIds())) {
                    List<Integer> taskIds = dashboardComponentDao.findSysDialConfigIdsByIds(bean.getTaskIds());
                    //查询之前得仪表盘监测目标分布图任务表数据
                    List<Integer> beforeDashboardMonitorTargetSpreadTasks = dashboardComponentDao.findMonitorTargetSpreadTaskIdByComponentId(bean.getId());
                    //删除仪表盘监测目标分布图任务表，并生成仪表盘监测目标分布图任务表
                    dashboardComponentDao.deleteDashboardMonitorTargetSpreadTaskByDashboardComponentId(bean.getId());
                    List<DashboardMonitorTargetSpreadTask> dashboardMonitorTargetSpreadTasks = new ArrayList<>();
                    List<Integer> allNeedDeleteCoordinateTaskIds = new ArrayList<>();
                    for (Integer taskId : taskIds) {
                        if (!beforeDashboardMonitorTargetSpreadTasks.contains(taskId)) {
                            allNeedDeleteCoordinateTaskIds.add(taskId);
                        }
                        DashboardMonitorTargetSpreadTask dashboardMonitorTargetSpreadTask = new DashboardMonitorTargetSpreadTask(bean.getId(), taskId, new Date());
                        dashboardMonitorTargetSpreadTasks.add(dashboardMonitorTargetSpreadTask);
                    }
                    //获取之前构件对应得坐标表的任务
                    List<Integer> beforeCoordinateTaskIds = dashboardComponentDao.findByDashboardComponentIdAndUserId(bean.getId(), user.getId());
                    if (!CollectionUtils.isEmpty(beforeCoordinateTaskIds)) {
                        List<Integer> deleteCoordinateTaskIds = new ArrayList<>();
                        for (Integer taskId : allNeedDeleteCoordinateTaskIds) {
                            if (beforeCoordinateTaskIds.contains(taskId)) {
                                deleteCoordinateTaskIds.add(taskId);
                            }
                        }
                        if (!CollectionUtils.isEmpty(deleteCoordinateTaskIds)) {
                            dashboardComponentDao.deleteCoordinateByComponentIdAndUserIdAndTaskIds(bean.getId(), user.getId(), deleteCoordinateTaskIds);
                        }
                    }
                    // 将 specialIds 按每10个分组
                    int specialIdsBatchSize = 200;
                    for (int i = 0; i < dashboardMonitorTargetSpreadTasks.size(); i += specialIdsBatchSize) {
                        List<DashboardMonitorTargetSpreadTask> batchDashboardMonitorTargetSpreadTask = dashboardMonitorTargetSpreadTasks.subList(i, Math.min(i + specialIdsBatchSize, dashboardMonitorTargetSpreadTasks.size()));
                        dashboardComponentDao.batchInsertDashboardMonitorTargetSpreadTasks(batchDashboardMonitorTargetSpreadTask);
                    }
                    /*dashboardComponentDao.batchInsertDashboardMonitorTargetSpreadTasks(dashboardMonitorTargetSpreadTasks);*/
                }
            }
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    private boolean handleVerificationDashboardComponents(List<DashboardComponent> componentArr) {
        if (!CollectionUtils.isEmpty(componentArr)) {
            List<DashboardComponent> verificationDashboardComponents = componentArr.stream().filter(com -> StringUtils.isNotBlank(com.getTypeCode()) && ("monitor_target_spread_map").equals(com.getTypeCode())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(verificationDashboardComponents)) {
                for (DashboardComponent verificationDashboardComponent : verificationDashboardComponents) {
                    if (!CollectionUtils.isEmpty(verificationDashboardComponent.getTaskIds()) && verificationDashboardComponent.getTaskIds().size() > 2000) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void save(DashboardComponent dashboardComponent) {
        dashboardComponent.setCode(System.currentTimeMillis() + "");
        dashboardComponent.setCreateTime(new Date());
        dashboardComponentDao.insert(dashboardComponent);
        //聚合图形
        if (!CollectionUtils.isEmpty(dashboardComponent.getGraphicList())) {
            List<DashboardAggregation> list = dashboardComponent.getGraphicList();
            for (DashboardAggregation aggregation : list) {
                aggregation.setId(UUID.randomUUID().toString().replaceAll("-", ""));
                aggregation.setComponentId(dashboardComponent.getId());
                aggregation.setCode(System.currentTimeMillis() + "");
                aggregation.setCreateTime(new Date());
                dashboardAggregationDao.insert(aggregation);
            }
        }
        // 实时监控数据
        if (!CollectionUtils.isEmpty(dashboardComponent.getMonitorObjList())) {
            List<DashboardMonitorObj> monitorObjList = dashboardComponent.getMonitorObjList();
            for (DashboardMonitorObj obj : monitorObjList) {
                obj.setComponentId(dashboardComponent.getId());
                obj.setObjType(dashboardComponent.getObjType());
                obj.setViewId(dashboardComponent.getViewId());
                dashboardComponentDao.saveMonitorObj(obj);
            }
        }

        // 实时告警数据
        if (!CollectionUtils.isEmpty(dashboardComponent.getComponentRealAlarmConfigs())) {
            List<DashboardComponentRealAlarmConfig> componentRealAlarmConfigs = dashboardComponent.getComponentRealAlarmConfigs();
            // 设置控件ID
            for (DashboardComponentRealAlarmConfig obj : componentRealAlarmConfigs) {
                obj.setDashboardComponentId(dashboardComponent.getId());
            }
            dashboardComponentDao.batchInsertComponentRealAlarmConfig(componentRealAlarmConfigs);
        }

        // 设置任务分组数据
        if (!CollectionUtils.isEmpty(dashboardComponent.getDashboardComponentTaskGroups())) {
            List<DashboardComponentTaskGroup> componentTaskGroups = dashboardComponent.getDashboardComponentTaskGroups();
            // 设置控件ID
            for (DashboardComponentTaskGroup obj : componentTaskGroups) {
                obj.setDashboardComponentId(dashboardComponent.getId());
                obj.setCreateTime(new Date());
            }
            dashboardComponentDao.batchInsertComponentTaskGroup(componentTaskGroups);
        }
    }

    @Override
    public DashboardComponent getById(Integer id) {
        return dashboardComponentDao.selectByPrimaryKey(id);
    }

    @Override
    public List<DashboardComponent> findComponentByViewId(Integer viewId) {
        List<DashboardComponent> components = dashboardComponentDao.findComponentByViewId(viewId);
        if (CollectionUtils.isEmpty(components)) {
            return Collections.EMPTY_LIST;
        }
        List<Integer> componentIds = components.stream().map(DashboardComponent::getId).collect(Collectors.toList());
        // 聚合构建
        List<DashboardAggregation> dashboardAggregations = dashboardAggregationService.findAggregationByComponentIds(componentIds);
        Map<Integer, List<DashboardAggregation>> dashboardAggregationDataMap = Maps.newHashMap();
        if (!CollectionUtils.isEmpty(dashboardAggregations)) {
            dashboardAggregationDataMap = dashboardAggregations.stream().collect(Collectors.groupingBy(DashboardAggregation::getComponentId));
        }
        // 任务监控查询
        List<DashboardMonitorObj> monitorObjList = dashboardMonitorService.getMonitorObjListByComponentId(componentIds);
        Map<Integer, List<DashboardMonitorObj>> dashboardMonitorObjDataMap = Maps.newHashMap();
        if (!CollectionUtils.isEmpty(dashboardAggregations)) {
            dashboardMonitorObjDataMap = monitorObjList.stream().collect(Collectors.groupingBy(DashboardMonitorObj::getComponentId));
        }

        // 实时告警查询
        List<DashboardComponentRealAlarmConfig> realAlarmConfigs = dashboardComponentDao.getDashboardComponentRealAlarmConfigListByComponentId(componentIds);
        Map<Integer, List<DashboardComponentRealAlarmConfig>> realAlarmConfigDataMap = Maps.newHashMap();
        if (!CollectionUtils.isEmpty(realAlarmConfigs)) {
            realAlarmConfigDataMap = realAlarmConfigs.stream().collect(Collectors.groupingBy(DashboardComponentRealAlarmConfig::getDashboardComponentId));
        }

        // 当前拨测任务统计分析图
        List<DashboardComponentTaskGroup> componentTaskGroups = dashboardComponentDao.getDashboardComponentTaskGroupListByComponentId(componentIds);
        Map<Integer, List<DashboardComponentTaskGroup>> componentTaskGroupsDataMap = Maps.newHashMap();
        if (!CollectionUtils.isEmpty(componentTaskGroups)) {
            componentTaskGroupsDataMap = componentTaskGroups.stream().collect(Collectors.groupingBy(DashboardComponentTaskGroup::getDashboardComponentId));
        }

        for (DashboardComponent component : components) {
            component.setGraphicList(dashboardAggregationDataMap.getOrDefault(component.getId(), Lists.newArrayList()));
            component.setMonitorObjList(dashboardMonitorObjDataMap.getOrDefault(component.getId(), Lists.newArrayList()));
            component.setComponentRealAlarmConfigs(realAlarmConfigDataMap.getOrDefault(component.getId(), Lists.newArrayList()));
            component.setDashboardComponentTaskGroups(componentTaskGroupsDataMap.getOrDefault(component.getId(), Lists.newArrayList()));
        }
        return components;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result<?> update(List<DashboardComponent> dashboardComponentArr) {

        for (DashboardComponent bean : dashboardComponentArr) {
            if (bean.getId() == null) {
                return new Result<>(MessageEnum.FAIL, "pamarm id not null");
            }
            bean = dashboardComponentDao.selectByPrimaryKey(bean.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
            }
        }
        //验证名称是否重复
        boolean isHasName = isHasName(dashboardComponentArr);
        if (isHasName) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NAME_REPEAT.lable());
        }

        for (DashboardComponent bean : dashboardComponentArr) {
            dashboardComponentDao.updateByPrimaryKeySelective(bean);
            //如果存在指标信息的话，先删除指标信息
            dashboardAggregationDao.deleteByViewId(bean.getId());
            //删除构件关联的监控对象数据
            dashboardComponentDao.deleteMonitorObjByComentId(bean.getId());
            //聚合图形
            if (!CollectionUtils.isEmpty(bean.getGraphicList())) {
                List<DashboardAggregation> list = bean.getGraphicList();
                for (DashboardAggregation aggregation : list) {
                    aggregation.setComponentId(bean.getId());
                    aggregation.setCode(System.currentTimeMillis() + "");
                    aggregation.setCreateTime(new Date());
                    dashboardAggregationDao.insert(aggregation);
                }
            }

            if (!CollectionUtils.isEmpty(bean.getMonitorObjList())) {
                Integer objType = null;
                for (DashboardMonitorObj obj : bean.getMonitorObjList()) {
                    objType = obj.getObjType();
                    obj.setComponentId(bean.getId());
                    dashboardComponentDao.saveMonitorObj(obj);
                }

                if (Objects.nonNull(objType)) {
                    DashboardComponent updateComponent = new DashboardComponent();
                    updateComponent.setNoShowFrame(null);
                    updateComponent.setNoShowName(null);
                    updateComponent.setAlarmStatisticsType(null);
                    updateComponent.setId(bean.getId());
                    updateComponent.setObjType(objType);
                    dashboardComponentDao.updateByPrimaryKeySelective(updateComponent);
                }
            }
        }

        return new Result<>(MessageEnum.SUCCESS);
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(DashboardComponent dashboardComponent) {
        dashboardComponentDao.updateByPrimaryKeySelective(dashboardComponent);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(Integer id) {
        dashboardComponentDao.deleteByPrimaryKey(id);
    }

    @Override
    public List<Map<String, String>> typeList() {
        List<Map<String, String>> resTypeList = dashboardComponentDao.typeList();
        List<Map<String, String>> newResTypeList = new ArrayList<>();
        InternationalizationControl internationalizationControl = internationalizationControlService.selectByPrimaryKey("overview_today_special_line");
        if (null != internationalizationControl) {
            for (Map<String, String> resType : resTypeList) {
                if ("timely_map".equals(resType.get("code"))) {
                    continue;
                }
                newResTypeList.add(resType);
            }
        } else {
            newResTypeList.addAll(resTypeList);
        }
        return newResTypeList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String ids, User user) {
        dashboardComponentDao.deleteByIds(ids);
        List<Integer> dashboardComponentIds = ListUtils.StringToList(ids);
        if (CollectionUtils.isEmpty(dashboardComponentIds)) {
            return;
        }
        for (Integer dashboardComponentId : dashboardComponentIds) {
            //如果存在指标信息的话，先删除指标信息
            dashboardAggregationDao.deleteByViewId(dashboardComponentId);
            //删除构件关联的监控对象数据
            dashboardComponentDao.deleteMonitorObjByComentId(dashboardComponentId);
            //删除仪表盘监测目标分布图任务表
            dashboardComponentDao.deleteDashboardMonitorTargetSpreadTaskByComentId(dashboardComponentId);
            //删除仪表盘监测目标分布图构件坐标表
            dashboardComponentDao.deleteDashboardComponentCoordinateByComentId(dashboardComponentId, user.getId());
        }
    }

    @Override
    public List<Map<String, String>> provinceList() {
        return dashboardComponentDao.provinceList();
    }


    @Override
    @Async("plugTaskExecutor")
    public void saveDashboardComponentCoordinates(List<DashboardComponentCoordinate> dashboardComponentCoordinates, Integer userId) {

        // 编程式事务
        transactionTemplate.execute(status -> {
            List<DashboardComponentCoordinate> updateCoos = new ArrayList<>();
            Integer dashboardComponentId = dashboardComponentCoordinates.get(0).getDashboardComponentId();
            //获取整体的缩放比例 查询taskId=0的整体构件的系数
            DashboardComponentCoordinate dbPathTopologyCoordinate = dashboardComponentDao.getDashboardComponentCoordinateByComponentIdAndUserId(dashboardComponentId, userId);
            //整个构件图的缩放比例
            DashboardComponentCoordinate componentWholeCoordinate = new DashboardComponentCoordinate();
            BeanUtils.copyProperties(dashboardComponentCoordinates.get(0), componentWholeCoordinate);
            if (Objects.isNull(dbPathTopologyCoordinate)) {
                componentWholeCoordinate.setCreateTime(new Date());
                componentWholeCoordinate.setTaskId("0");
                dashboardComponentDao.insertDashboardComponentCoordinate(componentWholeCoordinate);
            } else {
                componentWholeCoordinate.setTaskId("0");
                componentWholeCoordinate.setId(dbPathTopologyCoordinate.getId());
                updateCoos.add(componentWholeCoordinate);
                dashboardComponentDao.batchUpdateDashboardComponentCoordinateById(updateCoos);
            }
            List<DashboardComponentCoordinate> updateTaskCoos = new ArrayList<>();
            // 节点坐标
            //todo 这里前端只能一个节点一个节点传过来，以后再优化
            for (DashboardComponentCoordinate dashboardComponentCoordinate : dashboardComponentCoordinates) {
                if (ObjectUtils.isEmpty(dashboardComponentCoordinate.getDashboardComponentId())) {
                    continue;
                }
                if (ObjectUtils.isEmpty(dashboardComponentCoordinate.getTaskId())) {
                    continue;
                }
                if (ObjectUtils.isEmpty(dashboardComponentCoordinate.getNodeX()) || ObjectUtils.isEmpty(dashboardComponentCoordinate.getNodeY())) {
                    continue;
                }
                Integer taskId = StringUtils.isNotBlank(dashboardComponentCoordinate.getTaskId()) ? Integer.parseInt(dashboardComponentCoordinate.getTaskId()) : 0;
                DashboardComponentCoordinate nodeCoordinate = dashboardComponentDao.queryDashboardComponentCoordinates(userId, dashboardComponentCoordinate.getDashboardComponentId(), taskId);
                if (Objects.isNull(nodeCoordinate)) {
                    dashboardComponentDao.insertDashboardComponentCoordinate(dashboardComponentCoordinate);
                } else {
                    dashboardComponentCoordinate.setId(nodeCoordinate.getId());
                    updateTaskCoos.add(dashboardComponentCoordinate);
                }
            }
            if (!CollectionUtils.isEmpty(updateTaskCoos)) {
                dashboardComponentDao.batchUpdateDashboardComponentCoordinateById(updateTaskCoos);
            }

            return true;
        });


    }

    /**
     * 获取坐标
     *
     * @param orgIds
     * @param creatorId
     * @param dashboardComponentId
     * @param flag
     * @param user
     * @param width
     * @param height
     * @return
     */
    @Override
    public DashboardMonitorTargetSpreadTaskResult getDashboardComponentCoordinates(List<Integer> orgIds, Integer dashboardComponentId, Boolean flag, User user, Double width, Double height) {
        double iconWidth = 64;
        double iconHeight = 64;
        double startCoordinatesWidth = 32;
        double startCoordinatesHeight = 64;
        DashboardMonitorTargetSpreadTaskResult dashboardMonitorTargetSpreadTaskResult = new DashboardMonitorTargetSpreadTaskResult();
        VDashboardComponent vDashboardComponent = dashboardComponentDao.getVDashboardComponentById(dashboardComponentId);
        if (null != vDashboardComponent) {
            dashboardMonitorTargetSpreadTaskResult.setBackgroundImage(vDashboardComponent.getBackgroundImage());
            dashboardMonitorTargetSpreadTaskResult.setIconScalingRatio(vDashboardComponent.getIconScalingRatio());
            if (StringUtils.isNotBlank(dashboardMonitorTargetSpreadTaskResult.getIconScalingRatio())) {
                Integer iconScalingRatio = Integer.parseInt(dashboardMonitorTargetSpreadTaskResult.getIconScalingRatio());
                DecimalFormat decimalFormat = new DecimalFormat("#.##");
                double scaledRatio = Double.parseDouble(decimalFormat.format(iconScalingRatio / 100.0));
                iconWidth = Double.parseDouble(decimalFormat.format(iconWidth * scaledRatio));
                iconHeight = Double.parseDouble(decimalFormat.format(iconHeight * scaledRatio));
                startCoordinatesWidth = Double.parseDouble(decimalFormat.format(startCoordinatesWidth * scaledRatio));
                startCoordinatesHeight = Double.parseDouble(decimalFormat.format(startCoordinatesHeight * scaledRatio));
            }
            List<DashboardMonitorTargetSpreadTask> dashboardMonitorTargetSpreadTasks = dashboardComponentDao.findMonitorTargetSpreadTaskByComponentIdAndUserId(dashboardComponentId);
            if (!CollectionUtils.isEmpty(dashboardMonitorTargetSpreadTasks)) {
                List<VNodesVo> vNodesVos = new ArrayList<>();
                List<Integer> taskIds = dashboardMonitorTargetSpreadTasks.stream().map(task -> task.getTaskId()).collect(Collectors.toList());
//                List<VSysDialConfigVo> tasks = dashboardComponentDao.findTaskByTaskIds(taskIds);
                List<VSysDialConfigVo> tasks = this.findTaskByTaskIds(taskIds);
                List<DashboardComponentCoordinate> coordinates = dashboardComponentDao.findDashboardComponentCoordinateByComponentIdAndUserId(dashboardComponentId, user.getId());
                DashboardComponentCoordinate pathTopologyCoordinate = dashboardComponentDao.getDashboardComponentCoordinateByComponentIdAndUserId(dashboardComponentId, user.getId());
                for (VSysDialConfigVo sysDialConfig : tasks) {
                    //赋值运行状态
                    if (Objects.isNull(sysDialConfig.getRunState())) {
                        if (sysDialConfig.getStartState() != 1) {
                            sysDialConfig.setRunState(StatusEnum.STATUS4.code());
                        } else {
                            sysDialConfig.setRunState(StatusEnum.STATUS1.code());
                        }
                    }
                    VNodesVo vNodesVo = new VNodesVo();
                    vNodesVo.setName(sysDialConfig.getDestIpName());
                    vNodesVo.setValue(sysDialConfig.getDestIp());
                    vNodesVo.setInconDeviceType(sysDialConfig.getDestType());
                    vNodesVo.setId(String.valueOf(sysDialConfig.getId()));
                    vNodesVo.setSuspect(false);
                    vNodesVo.getLevel().add(1);
                    vNodesVo.setState(sysDialConfig.getRunState());
                    vNodesVo.setLocation(sysDialConfig.getLocation());
                    vNodesVo.setExistCoordinate(false);
                    vNodesVo.setProbeIp(sysDialConfig.getSourceIp());
                    vNodesVo.setDestIp(sysDialConfig.getDestIp());
                    vNodesVos.add(vNodesVo);
                }
                if (!CollectionUtils.isEmpty(coordinates)) {
                    // 查询已经存在 坐标点位置
                    Map<String, DashboardComponentCoordinate> map = coordinates.stream().collect(Collectors.toMap(
                            coordinate -> coordinate.getTaskId() + "_" + coordinate.getDashboardComponentId(),
                            Function.identity(), (existingValue, newValue) -> existingValue
                    ));
                    // 存在历史坐标，覆盖坐标
                    vNodesVos.forEach(v -> {
                        String nodeId = v.getId();
                        DashboardComponentCoordinate coordinate = map.get(nodeId + "_" + dashboardComponentId);
                        if (coordinate != null) {
                            v.setLocX(coordinate.getNodeX());
                            v.setLocY(coordinate.getNodeY());
                            v.setExistCoordinate(true);
                        }
                    });
                }
                //处理没有坐标的目标节点坐标
                final double[] currentX = {startCoordinatesWidth};
                height = height - startCoordinatesHeight;
                final double[] currentY = {height};
                double finalIconWidth = iconWidth;
                double finalIconHeight = iconHeight;
                double finalStartCoordinatesWidth = startCoordinatesWidth;
                vNodesVos.forEach(v -> {
                    if (!v.getExistCoordinate()) {
                        v.setLocX(currentX[0]);
                        v.setLocY(currentY[0]);
                        currentX[0] += finalIconWidth;
                        if (currentX[0] >= width) {
                            currentX[0] = finalStartCoordinatesWidth;
                            currentY[0] -= finalIconHeight;
                        }
                    }
                });
                dashboardMonitorTargetSpreadTaskResult.setNodeList(vNodesVos);
                if (null != pathTopologyCoordinate) {
                    dashboardMonitorTargetSpreadTaskResult.setDashboardComponentCoordinate(pathTopologyCoordinate);
                }
            }
        }
        return dashboardMonitorTargetSpreadTaskResult;
    }


    @Override
    public DashboardMonitorTargetSpreadTaskResult showDashboardComponentCoordinates(List<Integer> orgIds, MonitorTargetSpreadTaskQuery monitorTargetSpreadTaskQuery, User user) {
        double iconWidth = 64;
        double iconHeight = 64;
        double startCoordinatesWidth = 32;
        double startCoordinatesHeight = 64;
        double height = monitorTargetSpreadTaskQuery.getHeight();
        double width = monitorTargetSpreadTaskQuery.getWidth();
        DashboardMonitorTargetSpreadTaskResult dashboardMonitorTargetSpreadTaskResult = new DashboardMonitorTargetSpreadTaskResult();
        if (null != monitorTargetSpreadTaskQuery.getBackgroundImageId()) {
            BackgroundImageVo backgroundImageVo = dashboardComponentDao.getBackgroundImageVoById(monitorTargetSpreadTaskQuery.getBackgroundImageId());
            if (null != backgroundImageVo) {
                dashboardMonitorTargetSpreadTaskResult.setBackgroundImage(backgroundImageVo.getImage());
            }
        }
        dashboardMonitorTargetSpreadTaskResult.setIconScalingRatio(monitorTargetSpreadTaskQuery.getIconScalingRatio());
        if (StringUtils.isNotBlank(dashboardMonitorTargetSpreadTaskResult.getIconScalingRatio())) {
            Integer iconScalingRatio = Integer.parseInt(dashboardMonitorTargetSpreadTaskResult.getIconScalingRatio());
            DecimalFormat decimalFormat = new DecimalFormat("#.##");
            double scaledRatio = Double.parseDouble(decimalFormat.format(iconScalingRatio / 100.0));
            iconWidth = Double.parseDouble(decimalFormat.format(iconWidth * scaledRatio));
            iconHeight = Double.parseDouble(decimalFormat.format(iconHeight * scaledRatio));
            startCoordinatesWidth = Double.parseDouble(decimalFormat.format(startCoordinatesWidth * scaledRatio));
            startCoordinatesHeight = Double.parseDouble(decimalFormat.format(startCoordinatesHeight * scaledRatio));
        }
        if (!CollectionUtils.isEmpty(monitorTargetSpreadTaskQuery.getTaskIds())) {
            List<VNodesVo> vNodesVos = new ArrayList<>();
//            List<VSysDialConfigVo> tasks = dashboardComponentDao.findTaskByTaskIds(monitorTargetSpreadTaskQuery.getTaskIds());
            List<VSysDialConfigVo> tasks = this.findTaskByTaskIds(monitorTargetSpreadTaskQuery.getTaskIds());
            for (VSysDialConfigVo sysDialConfig : tasks) {
                //赋值运行状态
                if (Objects.isNull(sysDialConfig.getRunState())) {
                    if (sysDialConfig.getStartState() != 1) {
                        sysDialConfig.setRunState(StatusEnum.STATUS4.code());
                    } else {
                        sysDialConfig.setRunState(StatusEnum.STATUS1.code());
                    }
                }
                VNodesVo vNodesVo = new VNodesVo();
                vNodesVo.setName(sysDialConfig.getDestIpName());
                vNodesVo.setValue(sysDialConfig.getDestIp());
                vNodesVo.setInconDeviceType(sysDialConfig.getDestType());
                vNodesVo.setId(String.valueOf(sysDialConfig.getId()));
                vNodesVo.setSuspect(false);
                vNodesVo.getLevel().add(1);
                vNodesVo.setState(sysDialConfig.getRunState());
                vNodesVo.setLocation(sysDialConfig.getLocation());
                vNodesVo.setExistCoordinate(false);
                vNodesVo.setProbeIp(sysDialConfig.getSourceIp());
                vNodesVo.setDestIp(sysDialConfig.getDestIp());
                vNodesVos.add(vNodesVo);
            }
            if (null != monitorTargetSpreadTaskQuery.getDashboardComponentId()) {
                List<DashboardComponentCoordinate> coordinates = dashboardComponentDao.findDashboardComponentCoordinateByComponentIdAndUserId(monitorTargetSpreadTaskQuery.getDashboardComponentId(), user.getId());
                DashboardComponentCoordinate pathTopologyCoordinate = dashboardComponentDao.getDashboardComponentCoordinateByComponentIdAndUserId(monitorTargetSpreadTaskQuery.getDashboardComponentId(), user.getId());
                if (!CollectionUtils.isEmpty(coordinates)) {
                    // 查询已经存在 坐标点位置
                    Map<String, DashboardComponentCoordinate> map = coordinates.stream().collect(Collectors.toMap(
                            coordinate -> coordinate.getTaskId() + "_" + coordinate.getDashboardComponentId(),
                            Function.identity(), (existingValue, newValue) -> existingValue
                    ));
                    // 存在历史坐标，覆盖坐标
                    vNodesVos.forEach(v -> {
                        String nodeId = v.getId();
                        DashboardComponentCoordinate coordinate = map.get(nodeId + "_" + monitorTargetSpreadTaskQuery.getDashboardComponentId());
                        if (coordinate != null) {
                            v.setLocX(coordinate.getNodeX());
                            v.setLocY(coordinate.getNodeY());
                            v.setExistCoordinate(true);
                        }
                    });
                }
                if (null != pathTopologyCoordinate) {
                    dashboardMonitorTargetSpreadTaskResult.setDashboardComponentCoordinate(pathTopologyCoordinate);
                }
            }
            //处理没有坐标的目标节点坐标
            final double[] currentX = {startCoordinatesWidth};
            height = height - startCoordinatesHeight;
            final double[] currentY = {height};
            double finalStartCoordinatesWidth = startCoordinatesWidth;
            double finalIconHeight = iconHeight;
            double finalIconWidth = iconWidth;
            vNodesVos.forEach(v -> {
                if (!v.getExistCoordinate()) {
                    v.setLocX(currentX[0]);
                    v.setLocY(currentY[0]);
                    currentX[0] += finalIconWidth;
                    if (currentX[0] >= width) {
                        currentX[0] = finalStartCoordinatesWidth;
                        currentY[0] -= finalIconHeight;
                    }
                }
            });
            dashboardMonitorTargetSpreadTaskResult.setNodeList(vNodesVos);
        }
        return dashboardMonitorTargetSpreadTaskResult;
    }

    public List<VSysDialConfigVo> findTaskByTaskIds(List<Integer> taskIds) {
        List<VSysDialConfigVo> result = new ArrayList<>();
        int batchSize = 500;
        int totalSize = taskIds.size();
        int iterations = (int) Math.ceil((double) totalSize / batchSize);
        Map<Integer, String> configVoDestIpName = queryDialConfigVoDestIpName(taskIds);
        for (int i = 0; i < iterations; i++) {
            int startIndex = i * batchSize;
            int endIndex = Math.min(startIndex + batchSize, totalSize);
            List<Integer> queryTaskIds = taskIds.subList(startIndex, endIndex);
            // 执行查询并将结果添加到结果列表
            List<VSysDialConfigVo> batchResult = dashboardComponentDao.findTaskByTaskIds(queryTaskIds);
            batchResult.forEach(sysDialConfigVo -> {
                sysDialConfigVo.setDestIpName(configVoDestIpName.getOrDefault(sysDialConfigVo.getId() , ""));
            });
            result.addAll(batchResult);
        }
        return result;
    }

    public Map<Integer, String> queryDialConfigVoDestIpName(List<Integer> taskIds) {
        DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
        query.setTaskIds(taskIds);
        List<NodeIpDeviceName> dataList = dashboardMonitorTargetSpreadTaskService.findTaskDestIpNameByTaskId(query);
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_MAP;
        }
        return dataList.stream().filter(node -> StringUtils.isNotBlank(node.getDeviceName())).collect(Collectors.toMap(NodeIpDeviceName::getTaskId, NodeIpDeviceName::getDeviceName));
    }


}
