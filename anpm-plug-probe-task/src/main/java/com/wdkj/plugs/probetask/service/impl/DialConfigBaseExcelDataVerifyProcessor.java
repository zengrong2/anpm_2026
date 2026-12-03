package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.model.to.DialConfigImportData;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigExcelTypeEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.probetask.service.ISysDialConfigImportExcelDataVerifyHandle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/28
 * 描述：excel 导入验证处理数据（公共的验证方法）
 */
@Component
public class DialConfigBaseExcelDataVerifyProcessor extends AbstractExcelDataVerifyProcessor {

    @Resource
    private ISysDialConfigImportExcelDataVerifyHandle sysDialConfigImportExcelVerifyService;

    private static Logger logger = LoggerFactory.getLogger(DialConfigBaseExcelDataVerifyProcessor.class);

    @Override
    public SysDialConfigExcelTypeEnum getType() {
        return SysDialConfigExcelTypeEnum.BASE_VERIFY_IMPORT;
    }

    @Override
    public List<String> getTableTitleName() {
        return Lists.newArrayList();
    }

    @Override
    public SysDialConfigVerifyEnum[] getAddExecSysDialConfigVerifyType() {
        return new SysDialConfigVerifyEnum[]{
                SysDialConfigVerifyEnum.DIAL_SERIAL_NUMBER_PARAM,
                SysDialConfigVerifyEnum.DIAL_ORG_GROUP_PARAM,
                SysDialConfigVerifyEnum.DIAL_TASK_TYPE,
                SysDialConfigVerifyEnum.DIAL_DEST_IP_AND_DEST_POST_PARAM
        };
    }

    @Override
    public VExcel doExcelVerify(DialConfigImportData importData) {
        logger.info("公共的验证类执行....");
        return super.doExcelVerify(importData);
    }

    @Override
    public IExcelDataVerifyService getIExcelDataVerifyService(SysDialConfigVerifyEnum configVerifyEnum) {
        return sysDialConfigImportExcelVerifyService.getExcelDataVerifyService(configVerifyEnum.getCode());
    }

    @Override
    public String getExportFilePath(List<Object> titleList) {
        return null;
    }
}
