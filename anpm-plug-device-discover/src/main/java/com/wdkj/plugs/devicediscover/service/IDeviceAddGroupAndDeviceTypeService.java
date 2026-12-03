package com.wdkj.plugs.devicediscover.service;

import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceType;

import java.util.List;
import java.util.Set;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/17
 * 描述：
 */
public interface IDeviceAddGroupAndDeviceTypeService {

    List<Group> saveGroup(Device device);

    List<Group> saveGroup(Set<String> groupNameAll, Integer userId, Integer orgId);

    DeviceType saveDeviceType(Device device);
}
