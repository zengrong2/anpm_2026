package com.wdkj.plugs.rpmanger.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;
import com.wdkj.plugs.rpmanger.dao.mysql.RpManageImportDataRecordMapper;
import com.wdkj.plugs.rpmanger.service.RpManageImportDataRecordServer;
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
public class RpManageImportDataRecordServerImpl implements RpManageImportDataRecordServer {

    private static Logger logger = LoggerFactory.getLogger(RpManageImportDataRecordServerImpl.class);

    @Autowired
    private RpManageImportDataRecordMapper rpManageImportDataRecordMapper;


    @Override
    public SnmpRepeatImportDataRecordPO save(SnmpRepeatImportDataRecordPO specialImportDataRecordPO) {
        try {
            rpManageImportDataRecordMapper.insert(specialImportDataRecordPO);
        } catch (Exception e) {
            logger.warn("保存导入记录报错, error->", e);
        }
        return specialImportDataRecordPO;
    }

    @Override
    public SnmpRepeatImportDataRecordPO getById(Integer id) {
        try {
            return rpManageImportDataRecordMapper.selectByPrimaryKey(id);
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
            rpManageImportDataRecordMapper.deleteByPrimaryKey(Lists.newArrayList(id));
        } catch (Exception e) {
            logger.warn("删除导入记录报错, error->", e);
        }
    }
}
