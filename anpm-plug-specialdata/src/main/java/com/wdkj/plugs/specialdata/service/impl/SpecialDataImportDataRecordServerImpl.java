package com.wdkj.plugs.specialdata.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import com.wdkj.plugs.specialdata.dao.SpecialDataImportDataRecordMapper;
import com.wdkj.plugs.specialdata.service.ISpecialDataImportDataRecordServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
@Service
public class SpecialDataImportDataRecordServerImpl implements ISpecialDataImportDataRecordServer {

    private static Logger logger = LoggerFactory.getLogger(SpecialDataImportDataRecordServerImpl.class);

    @Resource
    private SpecialDataImportDataRecordMapper specialDataImportDataRecordMapper;


    @Override
    public SysDialConfigImportDataRecordPO save(SysDialConfigImportDataRecordPO sysDialConfigImportDataRecordPO) {
        try {
            specialDataImportDataRecordMapper.insert(sysDialConfigImportDataRecordPO);
        } catch (Exception e) {
            logger.warn("保存导入记录报错, error->", e);
        }
        return sysDialConfigImportDataRecordPO;
    }

    @Override
    public SysDialConfigImportDataRecordPO getById(Integer id) {
        try {
            return specialDataImportDataRecordMapper.selectByPrimaryKey(id);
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
            specialDataImportDataRecordMapper.deleteByPrimaryKey(Lists.newArrayList(id));
        } catch (Exception e) {
            logger.warn("删除导入记录报错, error->", e);
        }
    }
}
