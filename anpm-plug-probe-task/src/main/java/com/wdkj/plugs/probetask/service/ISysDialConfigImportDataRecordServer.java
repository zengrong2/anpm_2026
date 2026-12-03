package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
public interface ISysDialConfigImportDataRecordServer {

    SysDialConfigImportDataRecordPO save(SysDialConfigImportDataRecordPO sysDialConfigImportDataRecordPO);

    void delete(Integer id);

    SysDialConfigImportDataRecordPO getById(Integer id);
}
