package com.wdkj.plugs.devicediscover.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.event.BaseAsyncEvent;
import com.wdkj.plugs.core.event.handle.IAsyncEventHandle;
import com.wdkj.plugs.core.event.server.EventHandleService;
import com.wdkj.plugs.core.event.type.IAsyncEventType;
import com.wdkj.plugs.core.event.type.ImportExcelDataEventType;
import com.wdkj.plugs.devicediscover.dao.DeviceDao;
import com.wdkj.plugs.devicediscover.service.DeviceService;
import com.wdkj.plugs.devicediscover.service.IDeviceAddGroupAndDeviceTypeService;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.string.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/9
 * 描述：
 */
@Component
public class DeviceExcelImportEventServerImpl implements IAsyncEventHandle<DeviceExcelImportEventServerImpl.DeviceImportEvent> {


    private static Logger logger = LoggerFactory.getLogger(DeviceExcelImportEventServerImpl.class);

    @Autowired
    private DeviceDao deviceDao;
    @Autowired
    private IDeviceAddGroupAndDeviceTypeService deviceAddGroupAndDeviceTypeService;
    @Autowired
    private DeviceService deviceService;

    @Autowired
    private EventHandleService eventHandleService;
    /***
     *   注入编程式事务
     */
    @Autowired
    private TransactionTemplate transactionTemplate;

    @Override
    public IAsyncEventType getType() {
        return ImportExcelDataEventType.create();
    }

    @Override
    public void handle(DeviceImportEvent event) {
        List<Device> devices = event.getDevices();
        if (CollectionUtils.isEmpty(devices)) {
            return;
        }

        long start = System.currentTimeMillis();
        Set<String> deviceGroupMap = new HashSet<>();
        Set<String> destTypeMap = new HashSet<>();
        for (Device device : devices) {
            List<String> groupNames = device.getGroupNames();
            if (!CollectionUtils.isEmpty(groupNames)) {
                Integer creatorId = device.getCreatorId();
                Integer orgId = device.getOrgId();

                String key =
                        orgId + BaseConstant.PATH_TOPOLOGY_ALARM_DESC_SEMICOLON + creatorId + BaseConstant.PATH_TOPOLOGY_ALARM_DESC_SEMICOLON + StringUtils.join(groupNames, ",");
                deviceGroupMap.add(key);

            }
            String addDestTypeName = device.getAddDestTypeName();
            if (StringUtils.isNotBlank(addDestTypeName)) {
                destTypeMap.add(addDestTypeName);
            }
        }
        transactionTemplate.execute(transactionStatus -> {

            List<DeviceType> deviceTypes = new LinkedList<>();
            List<Group> groups = new LinkedList<>();
            for (String key : deviceGroupMap) {
                String[] strs = key.split(BaseConstant.PATH_TOPOLOGY_ALARM_DESC_SEMICOLON);
                if (strs != null && strs.length >= 3) {
                    Device device = new Device();
                    device.setGroupNames(ListUtils.StringToListStr(strs[2]));
                    device.setCreatorId(Integer.valueOf(strs[1]));
                    device.setOrgId(Integer.valueOf(strs[0]));
                    groups = deviceAddGroupAndDeviceTypeService.saveGroup(device);
                    if (!CollectionUtils.isEmpty(groups)) {
                        groups.addAll(groups);
                    }
                }
            }


            for (String key : destTypeMap) {
                Device device = new Device();
                device.setAddDestTypeName(key);
                DeviceType saveDeviceType = deviceAddGroupAndDeviceTypeService.saveDeviceType(device);
                if (saveDeviceType != null) {
                    deviceTypes.add(saveDeviceType);
                }
            }

            for (Device device : devices) {

                if (!CollectionUtils.isEmpty(device.getGroupNames())) {
                    // 保存分组信息
                    List<Group> groupList = groups.stream().filter(group -> {
                        return Objects.equals(group.getOrgId(), device.getOrgId()) &&
                                device.getGroupNames().contains(group.getName());
                    }).collect(Collectors.toList());

                    List<Integer> groupIds = new ArrayList<>(20);
                    if (!StringUtils.isEmpty(device.getGroupIds())) {
                        groupIds = ListUtils.StringToList(device.getGroupIds());
                    }
                    groupIds.addAll(groupList.stream().map(Group::getId).collect(Collectors.toList()));
                    // 重新设置
                    device.setGroupIds(StringUtils.join(groupIds, ","));
                }


                if (StringUtils.isNotBlank(device.getAddDestTypeName())) {

                    DeviceType type = deviceTypes.stream().filter(deviceType -> {
                        return StringUtils.equals(deviceType.getName(), device.getAddDestTypeName());
                    }).findFirst().orElse(null);

                    if (type != null) {
                        device.setDeviceType(type.getId());
                    }
                }
            }
            List<List<Device>> lists = Lists.partition(devices, BaseConstant.FIGURE_1000);
            for (List<Device> list : lists) {
                deviceDao.batchAdd(list);
            }
            return true;
        });

        logger.info("导入设备时间：{}", System.currentTimeMillis() - start);

    }

    @Override
    public void exceptionHandle(DeviceImportEvent event, Exception e) {
        // TODO 这里可以做重试机制
        if (event.execNumber < 3) {
            try {
                Thread.sleep(200);
            } catch (Exception exception) {
            }
            event.setExecNumber(event.getExecNumber() + 1);
            eventHandleService.handle(event);
        } else {
            logger.error("添加设备信息失败：设备信息：{}", event.getDevices());
        }
    }

    public void importExcel(List<Device> devices) {
        if (CollectionUtils.isEmpty(devices)) {
            return;
        }
        DeviceImportEvent param = new DeviceImportEvent();
        param.setDevices(devices);
        eventHandleService.handle(param);
    }

    static class DeviceImportEvent extends BaseAsyncEvent {

        private List<Device> devices;
        private Integer execNumber = 0;

        @Override
        public IAsyncEventType eventType() {
            return ImportExcelDataEventType.create();
        }

        public List<Device> getDevices() {
            return devices;
        }

        public void setDevices(List<Device> devices) {
            this.devices = devices;
        }

        public Integer getExecNumber() {
            return execNumber;
        }

        public void setExecNumber(Integer execNumber) {
            this.execNumber = execNumber;
        }
    }

}
