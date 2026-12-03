package com.wdkj.plugs.devicediscover.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.devicediscover.dao.DeviceInfoImportDataRecordMapper;
import com.wdkj.plugs.devicediscover.service.IDeviceImportDataRecordServer;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
@Service
public class DeviceInfoImportDataRecordServerImpl implements IDeviceImportDataRecordServer {

    private static Logger logger = LoggerFactory.getLogger(DeviceInfoImportDataRecordServerImpl.class);

    @Autowired
    private DeviceInfoImportDataRecordMapper deviceInfoImportDataRecordMapper;


    @Override
    public SnmpRepeatImportDataRecordPO save(SnmpRepeatImportDataRecordPO specialImportDataRecordPO) {
        try {
            deviceInfoImportDataRecordMapper.insert(specialImportDataRecordPO);
        } catch (Exception e) {
            logger.warn("保存导入记录报错, error->", e);
        }
        return specialImportDataRecordPO;
    }

    @Override
    public SnmpRepeatImportDataRecordPO getById(Integer id) {
        try {
            return deviceInfoImportDataRecordMapper.selectByPrimaryKey(id);
        } catch (Exception e) {
            logger.warn("查询导入记录报错, error->", e);
        }
        return null;
    }

    @Override
    public void delete(Integer id) {
        if (Objects.isNull(id)) {
            return;
        }
        try {
            deviceInfoImportDataRecordMapper.deleteByPrimaryKey(Lists.newArrayList(id));
        } catch (Exception e) {
            logger.warn("删除导入记录报错, error->", e);
        }
    }
}
