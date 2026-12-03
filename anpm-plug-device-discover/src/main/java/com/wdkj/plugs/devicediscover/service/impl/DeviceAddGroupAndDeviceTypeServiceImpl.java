package com.wdkj.plugs.devicediscover.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.devicediscover.dao.DeviceExtendMapper;
import com.wdkj.plugs.devicediscover.dao.DeviceTypeDao;
import com.wdkj.plugs.devicediscover.service.IDeviceAddGroupAndDeviceTypeService;
import com.wdkj.plugs.devicediscover.service.IDeviceTypeService;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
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
 * @data 2023/11/17
 * 描述：
 */
@Service
public class DeviceAddGroupAndDeviceTypeServiceImpl implements IDeviceAddGroupAndDeviceTypeService {

    private static Logger logger = LoggerFactory.getLogger(DeviceAddGroupAndDeviceTypeServiceImpl.class);

    @Resource
    private DeviceTypeDao deviceTypeDao;

    @Resource
    private IDeviceTypeService deviceTypeService;

    @Resource
    private IDeviceAddGroupAndDeviceTypeService deviceAddGroupAndDeviceTypeService;
    @Resource
    private DeviceExtendMapper deviceExtendMapper;

    private final String showCode = "OT";
    @Resource
    private ILanguageConfigService languageConfigService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Group> saveGroup(Device device) {
        List<String> groupNames = device.getGroupNames();
        if (CollectionUtils.isEmpty(groupNames)) {
            return Collections.EMPTY_LIST;
        }
        return deviceAddGroupAndDeviceTypeService.saveGroup(Sets.newHashSet(groupNames), device.getCreatorId(), device.getOrgId());
    }

    public List<Group> queryAllGroup(List<Integer> orgIds) {
        List<Group> groupList = deviceExtendMapper.queryAllGroup(orgIds);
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
        synchronized (deviceExtendMapper) {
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
                    group.setUpdateTime(new Date());
                    group.setCreatorId(userId);
                    group.setOrgId(orgId);
                    newGroup.add(group);
                } else {
                    groups.add(group);
                }
            }
        }
        if (!CollectionUtils.isEmpty(newGroup)) {
            for (Group group : newGroup) {
                deviceExtendMapper.insertGroup(group);
            }
            groups.addAll(newGroup);
        }
        return groups;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public DeviceType saveDeviceType(Device device) {
        String addDestTypeName = device.getAddDestTypeName();
        if (StringUtils.isBlank(addDestTypeName)) {
            // 不添加自定义目标类型，直接返回
            return null;
        }
        DeviceType deviceType = null;
        // 是否需要插入到数据库中
        Boolean newAddState = false;
        // 添加类型入库操作
        synchronized (deviceTypeDao) {

            deviceType = new DeviceType();
            deviceType.setName(addDestTypeName);
            deviceType.setRemarks(addDestTypeName);
            deviceType.setShowCode(showCode);
            deviceType.setBuiltin(0);

            List<DeviceType> deviceTypeAll = deviceTypeService.queryList();
            if (CollectionUtils.isEmpty(deviceTypeAll)) {
                deviceTypeAll = new ArrayList<>();
            }
            // 是否存在，存在就直接取值就行了
            DeviceType existsDeviceType = deviceTypeAll.stream().filter(type -> Objects.equals(type.getName(), addDestTypeName)).findFirst().orElse(null);
            if (Objects.nonNull(existsDeviceType)) {
                deviceType.setId(existsDeviceType.getId());
                newAddState = false;
            } else {
                newAddState = true;
            }
        }
        if (deviceType == null) {
            logger.error("保存自定义设备类型失败 , 生成对象为空");
            throw new RuntimeException(MessageEnum.FAIL.lable());
        }
        if (newAddState) {
            deviceTypeDao.add(deviceType);
            DeviceType updateDeviceType = new DeviceType();
            updateDeviceType.setId(deviceType.getId());
            updateDeviceType.setCode(String.valueOf(deviceType.getId()));
            deviceTypeDao.updateBySelect(updateDeviceType);
        }
        return deviceType;
    }


}
