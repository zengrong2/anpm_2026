package com.wdkj.plugs.specialdata.service;

import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
public interface ISpecialDataImportDataRecordServer {

    SysDialConfigImportDataRecordPO save(SysDialConfigImportDataRecordPO sysDialConfigImportDataRecordPO);

    void delete(Integer id);

    SysDialConfigImportDataRecordPO getById(Integer id);
}
