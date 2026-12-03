package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.dao.SysDialConfigMapper;
import com.wdkj.plugs.probetask.service.ISysDialConfigImportExcelAddGroupService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.sysparam.SysDataTableParam;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/13
 * 描述：
 */
@Service
public class SysDialConfigImportExcelAddGroupServiceImpl implements ISysDialConfigImportExcelAddGroupService {

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigImportExcelAddGroupServiceImpl.class);


    @Resource
    private SysDialConfigExtendMapper sysDialConfigExtendMapper;

    @Resource
    private ISysDialConfigImportExcelAddGroupService sysDialConfigImportExcelAddGroupService;

    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Resource
    private ILanguageConfigService languageConfigService;

    @Resource
    private SysDialConfigMapper sysDialConfigMapper;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveGroupAndNetDeviceType(List<SysDialConfig> saveList, User user) {

        if (CollectionUtils.isEmpty(saveList)) {
            return;
        }

        final Set<String> destTypeNameAll = new HashSet<>();
        // 每一个分组只能对应任务的机构信息
        final Map<Integer, List<String>> groupNameAll = new HashMap<>(saveList.size());
        saveList.forEach(sysDialConfig -> {
            if (StringUtils.isNotBlank(sysDialConfig.getAddDestTypeName())) {
                destTypeNameAll.add(sysDialConfig.getAddDestTypeName());
            }
            if (!CollectionUtils.isEmpty(sysDialConfig.getGroupNames())) {
                groupNameAll.putIfAbsent(sysDialConfig.getOrgId(), new ArrayList<>());
                groupNameAll.get(sysDialConfig.getOrgId()).addAll(sysDialConfig.getGroupNames());
            }
        });

        if (CollectionUtils.isEmpty(destTypeNameAll) && CollectionUtils.isEmpty(groupNameAll)) {
            return;
        }

        final Map<String, String> destTypeNameMap = new HashMap<>(destTypeNameAll.size());
        // 插入目标类型
        List<SysDataTable> sysDataTables = sysDialConfigImportExcelAddGroupService.saveNetDeviceType(destTypeNameAll);
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            destTypeNameMap.putAll(sysDataTables.stream().collect(Collectors.toMap(SysDataTable::getLable, SysDataTable::getValue)));
        }
        final Map<String, Integer> groupNameMap = new HashMap<>(groupNameAll.size());
        // 插入分组
        // 分机构信息插入
        for (Map.Entry<Integer, List<String>> entry : groupNameAll.entrySet()) {
            List<Group> saveGroupAll = sysDialConfigImportExcelAddGroupService.saveGroup(Sets.newHashSet(entry.getValue()), user.getId(), entry.getKey());
            if (!CollectionUtils.isEmpty(saveGroupAll)) {
                groupNameMap.putAll(saveGroupAll.stream().collect(Collectors.toMap(Group::getName, Group::getId)));
            }
        }
        // 循环设置
        for (SysDialConfig config : saveList) {

            String addDestTypeName = config.getAddDestTypeName();
            if (StringUtils.isNotBlank(addDestTypeName)) {
                String destTypeNameDefault = destTypeNameMap.getOrDefault(addDestTypeName, null);
                if (StringUtils.isNotBlank(destTypeNameDefault)) {
                    config.setDestType(toDestTypeInt(destTypeNameDefault));
                    config.setDestTypeName(addDestTypeName);
                }

            }

            final List<Integer> groupIds = new ArrayList<>(20);
            List<String> addGroupNameAll = config.getGroupNames();
            if (!CollectionUtils.isEmpty(addGroupNameAll)) {
                // 先添加已经存在的 分组ID
                if (!CollectionUtils.isEmpty(config.getGroupIds())) {
                    groupIds.addAll(config.getGroupIds());
                }
                // 添加新添加的分组的ID
                addGroupNameAll.forEach(groupName -> {
                    Integer groupId = groupNameMap.getOrDefault(groupName, null);
                    if (Objects.nonNull(groupId)) {
                        groupIds.add(groupId);
                    }
                });

            }
            if (!CollectionUtils.isEmpty(groupIds)) {
                HashSet<Integer> ids = Sets.newHashSet(groupIds);
                config.setGroupIds(Lists.newArrayList(ids));
            }
            // 这里必须要清空，防止后面再次创建
            clearData(config);

        }
    }

    /***
     * 防止再次创建
     */
    private void clearData(SysDialConfig config) {
        config.setAddDestTypeName(null);
        config.setGroupNames(null);
    }

    private Integer toDestTypeInt(String value) {
        try {
            return Integer.valueOf(value);
        } catch (Exception e) {
            logger.error("装换失败error=>", e);
        }
        // 获取 device_type 表里面的 未知 类型的ID
        // 默认为未知
        return BaseConstant.FIGURE_5;
    }

    public List<Group> queryAllGroup(List<Integer> orgIds) {
        List<Group> groupList = sysDialConfigExtendMapper.queryAllGroup(orgIds);
        if (!CollectionUtils.isEmpty(groupList)) {
            groupList.forEach(group -> {
                String groupName = group.getName();
                String groupMessage = languageConfigService.getGroupMessage(group.getId(), LanguageUnits.getDefaultLocaleEnum());
                if (StringUtils.isNotBlank(groupMessage)) {
                    groupName = groupMessage;
                }
                group.setName(groupName);
            });
            return groupList;
        }
        return Collections.EMPTY_LIST;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Group> saveGroup(Set<String> groupNameAll, Integer userId, Integer orgId) {
        if (CollectionUtils.isEmpty(groupNameAll)) {
            return Collections.EMPTY_LIST;
        }
        List<Group> groups = new ArrayList<>(groupNameAll.size());
        List<Group> newGroup = new ArrayList<>(groupNameAll.size());
        synchronized (sysDialConfigExtendMapper) {
            // 判断是否存在了
            Map<String, Group> existsGroupMap = new HashMap<>(10);
            List<Group> allGroup = queryAllGroup(Lists.newArrayList(orgId));
            if (!CollectionUtils.isEmpty(allGroup)) {
                existsGroupMap = allGroup.stream().collect(Collectors.toMap(Group::getName, t -> t));
            }
            for (String groupName : groupNameAll) {
                Group group = existsGroupMap.get(groupName);
                if (Objects.isNull(group)) {
                    group = new Group();
                    group.setName(groupName);
                    group.setDeleteFlag(0);
                    group.setCreateTime(new Date());
                    group.setCreatorId(userId);
                    group.setUpdateTime(new Date());
                    group.setOrgId(orgId);
                    newGroup.add(group);
                } else {
                    groups.add(group);
                }
            }
        }
        if (!CollectionUtils.isEmpty(newGroup)) {
            for (Group group : newGroup) {
                sysDialConfigExtendMapper.insertGroup(group);
            }
            groups.addAll(newGroup);
        }
        return groups;
    }

//    @Override
//    @Transactional(rollbackFor = Exception.class)
//    public List<SysDataTable> saveNetDeviceType(Set<String> nameAll) {
//
//        if (CollectionUtils.isEmpty(nameAll)) {
//            return Collections.EMPTY_LIST;
//        }
//        final List<SysDataTable> sysDataTableList = new ArrayList<>(nameAll.size());
//        final List<SysDataTable> existsSysDataTableList = new ArrayList<>(nameAll.size());
//        synchronized (sysDialConfigExtendMapper) {
//            // 是否存在，存在就直接取值就行了
//            List<DataTable> list = dataTableQueryService.findDataListByKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
//            if (CollectionUtils.isEmpty(list)) {
//                list = new ArrayList<>();
//            }
//            // 已经存在的数据
//            final List<String> codes = list.stream().map(DataTable::getValue).collect(Collectors.toList());
//            final List<String> values = getValue();
//            List<DataTable> dataTables = Lists.newArrayList(list);
//            nameAll.forEach(name -> {
//
//                DataTable table = dataTables.stream().filter(dt -> {
//                    return Objects.equals(dt.getLable(), name);
//                }).findFirst().orElse(null);
//
//                SysDataTable dataTable = new SysDataTable();
//                dataTable.setKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
//                dataTable.setLable(name);
//                dataTable.setStatus(1);
//
//                if (Objects.isNull(table)) {
//                    String tableValue = getDataTableValue(codes, values);
//                    if (!codes.contains(tableValue)) {
//                        codes.add(tableValue);
//                    }
//                    dataTable.setValue(tableValue);
//                    sysDataTableList.add(dataTable);
//                } else {
//                    dataTable.setValue(table.getValue());
//                    dataTable.setId(table.getId());
//                    existsSysDataTableList.add(dataTable);
//                }
//            });
//        }
//
//        // id 的值，充当 value 的值
//        if (!CollectionUtils.isEmpty(sysDataTableList)) {
//            for (SysDataTable dataTable : sysDataTableList) {
//                sysDialConfigExtendMapper.insertNetDeviceType(dataTable);
//            }
//        }
//        sysDataTableList.addAll(existsSysDataTableList);
//        return sysDataTableList;
//    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<SysDataTable> saveNetDeviceType(Set<String> nameAll) {

        if (CollectionUtils.isEmpty(nameAll)) {
            return Collections.EMPTY_LIST;
        }
        final List<DeviceType> sysDataTableList = new ArrayList<>(nameAll.size());
        final List<DeviceType> existsSysDataTableList = new ArrayList<>(nameAll.size());
        synchronized (sysDialConfigExtendMapper) {
            // 是否存在，存在就直接取值就行了
//            List<DataTable> list = dataTableQueryService.findDataListByKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
            List<DataTable> list = dataTableQueryService.findDeviceTypeList();
            if (CollectionUtils.isEmpty(list)) {
                list = new ArrayList<>();
            }
            // 已经存在的数据
            List<DataTable> dataTables = Lists.newArrayList(list);
            nameAll.forEach(name -> {

                DataTable table = dataTables.stream().filter(dt -> {
                    return Objects.equals(dt.getLable(), name);
                }).findFirst().orElse(null);


                DeviceType dataTable = new DeviceType();
                dataTable.setRemarks(name);
                dataTable.setName(name);
                dataTable.setShowCode("OT");
                dataTable.setBuiltin(0);

//                sysDialConfigMapper.insertDeviceType(dataTable);

//                SysDataTable dataTable = new SysDataTable();
//                dataTable.setKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
//                dataTable.setLable(name);
//                dataTable.setStatus(1);


                if (Objects.isNull(table)) {
                    sysDataTableList.add(dataTable);
                } else {
                    dataTable.setCode(table.getValue());
                    dataTable.setId(table.getId());
                    existsSysDataTableList.add(dataTable);
                }
            });
        }

        // id 的值，充当 value 的值
        if (!CollectionUtils.isEmpty(sysDataTableList)) {
            for (DeviceType dataTable : sysDataTableList) {
//                sysDialConfigExtendMapper.insertNetDeviceType(dataTable);
                sysDialConfigMapper.insertDeviceType(dataTable);
            }
        }
            sysDataTableList.addAll(existsSysDataTableList);

            if (CollectionUtils.isEmpty(sysDataTableList)) {
                return Collections.EMPTY_LIST;
            }

            return sysDataTableList.stream().map(deviceType -> {
                SysDataTable dataTable = new SysDataTable();
                dataTable.setId(deviceType.getId());
                dataTable.setLable(deviceType.getName());
                dataTable.setValue(String.valueOf(deviceType.getId()));
                dataTable.setStatus(1);
                dataTable.setKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
                return dataTable;
            }).collect(Collectors.toList());
    }


    private List<String> getValue() {
        List<String> result = new ArrayList<>(300);
        for (int index = 1; index <= 300; index++) {
            result.add(String.valueOf(index));
        }
        return result;
    }

    private String getDataTableValue(List<String> existsCodes, List<String> newValues) {
        if (CollectionUtils.isEmpty(existsCodes)) {
            return "1";
        }
        List<String> newResult = Lists.newArrayList(existsCodes);
        String value = "1";
        for (String number : newValues) {
            if (!newResult.contains(number)) {
                value = number;
                break;
            }
        }
        return value;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Group> saveGroup(SysDialConfig sysDialConfig) {
        List<String> groupNames = sysDialConfig.getGroupNames();
        if (CollectionUtils.isEmpty(groupNames)) {
            return Collections.EMPTY_LIST;
        }
        return sysDialConfigImportExcelAddGroupService.saveGroup(Sets.newHashSet(groupNames), sysDialConfig.getCreatorId(), sysDialConfig.getOrgId());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public SysDataTable saveNetDeviceType(SysDialConfig sysDialConfig) {

        String addDestTypeName = sysDialConfig.getAddDestTypeName();
        if (StringUtils.isBlank(addDestTypeName)) {
            // 不添加自定义目标类型，直接返回
            return null;
        }
        SysDataTable dataTable = null;
        // 是否需要插入到数据库中
        Boolean newAddState = false;
        // 添加类型入库操作
        synchronized (sysDialConfigExtendMapper) {
            String value = "";
            // 是否存在，存在就直接取值就行了
//            List<DataTable> list = dataTableQueryService.findDataListByKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
            List<DataTable> list = dataTableQueryService.findDeviceTypeList();
            if (CollectionUtils.isEmpty(list)) {
                list = new ArrayList<>();
            }
            DataTable table = list.stream().filter(dt -> {
                return Objects.equals(dt.getLable(), addDestTypeName);
            }).findFirst().orElse(null);
            if (Objects.nonNull(table)) {
                value = table.getValue();
                newAddState = false;
            } else {
                newAddState = true;
                // 查询已经存在的所有的数据
                List<String> codes = list.stream().map(DataTable::getValue).collect(Collectors.toList());

//                        sysDialConfigExtendMapper.queryNetDeviceTypeCode(SysDataTableParam.NET_DEVICE_TYPE_KEY, null);
                // 生成随机数
                List<String> values = getValue();
                value = getDataTableValue(codes, values);
            }
            dataTable = new SysDataTable();
            dataTable.setKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
            dataTable.setLable(addDestTypeName);
            dataTable.setStatus(1);
            dataTable.setValue(value);
        }
        if (dataTable == null) {
            logger.error("保存自定义目标类型失败 , 生成对象为空");
            throw new RuntimeException(MessageEnum.FAIL.lable());
        }
        if (newAddState) {
            sysDialConfigExtendMapper.insertNetDeviceType(dataTable);
        }
        return dataTable;
    }
}
