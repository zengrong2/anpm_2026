package com.wdkj.plugs.specialdata.service;

import com.wdkj.plugs.model.po.SpecialImportDataRecordPO;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
public interface ISpecialImportDataRecordServer {

    SpecialImportDataRecordPO save(SpecialImportDataRecordPO specialImportDataRecordPO);

    void delete(Integer id);

    SpecialImportDataRecordPO getById(Integer id);
}
