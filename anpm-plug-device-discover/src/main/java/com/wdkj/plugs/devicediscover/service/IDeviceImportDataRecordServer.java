package com.wdkj.plugs.devicediscover.service;

import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
public interface IDeviceImportDataRecordServer {

    SnmpRepeatImportDataRecordPO save(SnmpRepeatImportDataRecordPO snmpRepeatImportDataRecordPO);

    void delete(Integer id);

    SnmpRepeatImportDataRecordPO getById(Integer id);
}
