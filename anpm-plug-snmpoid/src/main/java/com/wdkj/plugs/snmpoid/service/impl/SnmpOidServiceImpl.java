package com.wdkj.plugs.snmpoid.service.impl;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.bo.SnmpOidQuery;
import com.wdkj.plugs.model.po.SnmpOid;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.snmpoid.dao.ISnmpOidDao;
import com.wdkj.plugs.snmpoid.service.ISnmpOidService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.DevFactoryEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class SnmpOidServiceImpl implements ISnmpOidService {

    @Autowired
    private ISnmpOidDao snmpOidMapper;

    @Override
    public PageList<SnmpOid> list(SnmpOidQuery snmpOidQuery, Integer pageNo, Integer pageSize) {
        int pageNoLen = pageNo;
        int pageSizeLen = pageSize;
        boolean devFactoryCommon = false;
        if (StringUtils.isNotBlank(snmpOidQuery.getDevFactory()) &&
                StringUtils.equals(snmpOidQuery.getDevFactory(), BaseConstant.STRING_0)) {
            pageNoLen = 1;
            pageSizeLen = 10000;
            devFactoryCommon = true;
        }
        PageBounds pageBounds = new PageBounds(pageNoLen, pageSizeLen);
        PageList<SnmpOid> pageList = snmpOidMapper.queryByPage(snmpOidQuery, pageBounds);
        if (CollectionUtils.isEmpty(pageList)) {
            return pageList;
        }
        // 是否是 公共oid
        if (devFactoryCommon) {
            List<DeviceFactory> deviceFactories = snmpOidMapper.querySystemDeviceFactoryList();
            if (CollectionUtils.isEmpty(deviceFactories)) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
            }
            List<Integer> deviceFactoryIds = deviceFactories.stream().map(DeviceFactory::getId).collect(Collectors.toList());
            Map<String, List<SnmpOid>> groupDataMap = pageList.stream().filter(snmpOid -> {
                return deviceFactoryIds.contains(Integer.valueOf(snmpOid.getFactory()));
            }).collect(Collectors.groupingBy(SnmpOid::getFactory));
            int size = groupDataMap.size();
            List<SnmpOid> snmpOids = groupDataMap.getOrDefault(String.valueOf(DevFactoryEnum.SNMP_DEV_SIKE.code()), Lists.newArrayList());
            List<SnmpOid> commonOid = new ArrayList<>(50);
            for (SnmpOid snmpOid : snmpOids) {
                String oid = snmpOid.getOid();
                int total = 0;
                for (Map.Entry<String, List<SnmpOid>> entry : groupDataMap.entrySet()) {
                    long count = entry.getValue().stream().filter(soid -> {
                        return StringUtils.equals(soid.getOid(), oid);
                    }).count();
                    if (count > 0) {
                        total += 1;
                    }
                }
                if (total >= size) {
                    commonOid.add(snmpOid);
                }
            }


            int totalCount = commonOid.size();
            if (totalCount <= 0) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
            }
            // 公共的oid 厂商显示为空
            commonOid.forEach(snmpOid -> {
                snmpOid.setFactory(null);
            });
            List<List<SnmpOid>> partition = Lists.partition(commonOid, pageSize);
            if (CollectionUtils.isEmpty(partition)) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
            }
            if (pageNo > partition.size()) {
                return new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, totalCount));
            }
            return new PageList(partition.get(pageNo - 1), new Paginator(pageNo, pageSize, totalCount));
        }
        return pageList;
    }

    //1.4版本的验证
    @Override
    public boolean isExist(SnmpOid snmpOid) {
        String devModel = snmpOid.getModel();
        if (StringUtils.isEmpty(devModel)) {
            //通过设备厂家和设备型号查询到设备id
            Integer num = snmpOidMapper.validateExistByNameFactoryModelNew(snmpOid.getOidNameCn(), snmpOid.getFactory(), snmpOid.getOid());
            if (num != null && num > 0) {
                return true;
            }
            return false;
        } else {
            String[] models = devModel.split(",");
            boolean exists = false;
            for (String model : models) {
                Integer num = snmpOidMapper.validateExistByNameFactoryModel(snmpOid.getOidNameCn(), snmpOid.getFactory(), snmpOid.getOid(), model);
                if (num != null && num > 0) {
                    return true;
                }
            }
            return exists;
        }
    }


    @Override
    public int save(SnmpOid snmpOid) {
        //通过查询oid中文名称，找到英文名称
        String oidName = snmpOidMapper.selectOidName(snmpOid.getOidNameCn());
        snmpOid.setOidName(oidName);
        snmpOid.setDelFlag(0);
        // 创建不能创建系统内置的OID
        snmpOid.setSystemState(0);
        snmpOid.setModelId(snmpOid.getModelIds());
        return snmpOidMapper.insert(snmpOid);
    }


    @Override
    public boolean isExist2(SnmpOid snmpOid) {
        String devModel = snmpOid.getModel();
        if (StringUtils.isEmpty(devModel)) {
            Integer num = snmpOidMapper.validateExistWithoutModelWithId(snmpOid.getOidNameCn(), snmpOid.getFactory(), snmpOid.getOid(), snmpOid.getId());
            if (num != null && num > 0) {
                return true;
            }
            return false;
        }
        String[] models = devModel.split(",");
        //boolean exists = false;
        for (String model : models) {
            Integer num = snmpOidMapper.validateExistWithModelWithId(snmpOid.getOidNameCn(), snmpOid.getFactory(), snmpOid.getOid(), model, snmpOid.getId());
            if (num != null && num > 0) {
                return true;
            }
        }
        return false;
    }


    @Override
    public void update(SnmpOid snmpOid) {
        snmpOidMapper.update(snmpOid);
    }


    @Override
    public void delete(List<Integer> ids) {
        snmpOidMapper.delete(ids);

    }


    @Override
    public List<String> getOidNameList() {

        return snmpOidMapper.selectOidNameList();
    }


    @Override
    public List<String> getDevModelList(String model, Integer factory) {

        return snmpOidMapper.getDevModelList(model, factory);
    }


    @Override
    public List<DeviceModel> queryDevModelList(DeviceModelQuery deviceModelQuery) {
        return snmpOidMapper.queryDevModelList(deviceModelQuery);
    }

    @Override
    public SnmpOid getById(Integer id) {
        return snmpOidMapper.selectByPrimaryKey(id);
    }

    @Override
    public Result<?> validation(SnmpOid snmpOid) {
        String[] modelNameArr = snmpOid.getModel().split(",");
        for (String modelName : modelNameArr) {
            Integer count = snmpOidMapper.getCountBy(snmpOid.getOidNameCn(), snmpOid.getFactory(), modelName, snmpOid.getId());
            if (count > 0) {
                return new Result<>(MessageEnum.OID_VALIDATION_ERROR, MessageEnum.OID_VALIDATION_ERROR.lable());
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


}
