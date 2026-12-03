package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import com.wdkj.plugs.probetask.dao.SysDialConfigImportDataRecordMapper;
import com.wdkj.plugs.probetask.service.ISysDialConfigImportDataRecordServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/25
 * 描述：
 */
@Service
public class SysDialConfigImportDataRecordServerImpl implements ISysDialConfigImportDataRecordServer {

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigImportDataRecordServerImpl.class);

    @Resource
    private SysDialConfigImportDataRecordMapper sysDialConfigImportDataRecordMapper;


    @Override
    public SysDialConfigImportDataRecordPO save(SysDialConfigImportDataRecordPO sysDialConfigImportDataRecordPO) {
        try {
            sysDialConfigImportDataRecordMapper.insert(sysDialConfigImportDataRecordPO);
        } catch (Exception e) {
            logger.warn("保存导入记录报错, error->", e);
        }
        return sysDialConfigImportDataRecordPO;
    }

    @Override
    public SysDialConfigImportDataRecordPO getById(Integer id) {
        try {
            return sysDialConfigImportDataRecordMapper.selectByPrimaryKey(id);
        }catch (Exception e){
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
            sysDialConfigImportDataRecordMapper.deleteByPrimaryKey(Lists.newArrayList(id));
        }catch (Exception e){
            logger.warn("删除导入记录报错, error->", e);
        }
    }
}
