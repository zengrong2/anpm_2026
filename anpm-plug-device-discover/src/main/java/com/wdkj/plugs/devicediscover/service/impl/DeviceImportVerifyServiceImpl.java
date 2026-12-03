package com.wdkj.plugs.devicediscover.service.impl;

import com.wdkj.plugs.core.dao.IOrgQueryDao;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.devicediscover.dao.DeviceDao;
import com.wdkj.plugs.devicediscover.dao.DeviceDiscoveryDataDao;
import com.wdkj.plugs.devicediscover.dao.click.DeviceDetailClickDao;
import com.wdkj.plugs.devicediscover.service.DeviceImportVerifyService;
import com.wdkj.plugs.devicediscover.service.IDevPortService;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/17
 * 描述：
 */
@Service
public class DeviceImportVerifyServiceImpl implements DeviceImportVerifyService {


    private static Logger logger = LoggerFactory.getLogger(DeviceImportVerifyServiceImpl.class);

    @Autowired
    private DeviceDao deviceDao;
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private IOrgQueryDao iOrgQueryDao;
    @Autowired
    private IDevPortService devPortService;
    @Autowired
    private DeviceDiscoveryDataDao deviceDiscoveryDataDao;

    @Autowired
    private DeviceDetailClickDao deviceDetailClickDao;

    @Override
    public QueryDeviceDTO queryData(List<Integer> userOrgIds) {
        QueryDeviceDTO deviceDTO = new QueryDeviceDTO();
        // 采集器
        List<SysGether> getherList = deviceDao.queryGetherAll();
        if (!CollectionUtils.isEmpty(getherList)) {
            deviceDTO.setGetherList(getherList);
        }
        List<Org> orgs = orgQueryService.queryOrgByIds(userOrgIds);
        if (!CollectionUtils.isEmpty(orgs)) {
            // 用户机构
            deviceDTO.setUserOrgList(orgs);
        }
        List<Group> groups = deviceDao.queryGroupAll();
        if (!CollectionUtils.isEmpty(groups)) {
            // 用户分组
            deviceDTO.setGroupList(groups);
        }
        // 设备编码
        List<Device> deviceAll = deviceDao.queryDeviceAll();
        if (!CollectionUtils.isEmpty(deviceAll)) {
            deviceDTO.setDeviceCodeList(deviceAll.stream().map(Device::getDeviceCode).collect(Collectors.toSet()));
            deviceDTO.setDeviceList(deviceAll);
            deviceDTO.setDevideMaxId(deviceAll.stream().mapToInt(Device::getId).max().getAsInt());
        }
        // 设备型号
        List<DeviceModel> deviceModels = deviceDao.queryModelNameAll();
        if (!CollectionUtils.isEmpty(deviceModels)) {
            deviceDTO.setDeviceModelList(deviceModels);
        }
        // 设备凭证
        List<DeviceVoucher> deviceVouchers = deviceDao.queryDeviceVoucherAll();
        if (!CollectionUtils.isEmpty(deviceVouchers)) {
            deviceDTO.setDeviceVoucherList(deviceVouchers);
        }

        return deviceDTO;
    }


    public static class QueryDeviceDTO {

        private List<Org> userOrgList = new ArrayList<>();
        private List<Group> groupList = new ArrayList<>();
        private Set<String> deviceCodeList = new HashSet<>();
        private List<Device> deviceList = new ArrayList<>();
        private List<DeviceModel> deviceModelList = new ArrayList<>();
        private List<DeviceVoucher> deviceVoucherList = new ArrayList<>();
        private List<SysGether> getherList = new ArrayList<>();
        private Integer devideMaxId = 0;

        public Integer getDevideMaxId() {
            return devideMaxId;
        }

        public void setDevideMaxId(Integer devideMaxId) {
            this.devideMaxId = devideMaxId;
        }

        public List<SysGether> getGetherList() {
            return getherList;
        }

        public void setGetherList(List<SysGether> getherList) {
            this.getherList = getherList;
        }

        public List<DeviceVoucher> getDeviceVoucherList() {
            return deviceVoucherList;
        }

        public void setDeviceVoucherList(List<DeviceVoucher> deviceVoucherList) {
            this.deviceVoucherList = deviceVoucherList;
        }

        public List<DeviceModel> getDeviceModelList() {
            return deviceModelList;
        }

        public void setDeviceModelList(List<DeviceModel> deviceModelList) {
            this.deviceModelList = deviceModelList;
        }

        public List<Device> getDeviceList() {
            return deviceList;
        }

        public void setDeviceList(List<Device> deviceList) {
            this.deviceList = deviceList;
        }

        public Set<String> getDeviceCodeList() {
            return deviceCodeList;
        }

        public void setDeviceCodeList(Set<String> deviceCodeList) {
            this.deviceCodeList = deviceCodeList;
        }

        public List<Group> getGroupList() {
            return groupList;
        }

        public void setGroupList(List<Group> groupList) {
            this.groupList = groupList;
        }

        public List<Org> getUserOrgList() {
            return userOrgList;
        }

        public void setUserOrgList(List<Org> userOrgList) {
            this.userOrgList = userOrgList;
        }
    }
}
