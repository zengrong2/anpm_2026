package com.wdkj.plugs.probetask.service.impl;

import com.wdkj.plugs.probetask.enums.SysDialConfigExcelTypeEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigExportImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.probetask.service.ISysDialConfigExportExcelService;
import com.wdkj.plugs.probetask.service.ISysDialConfigImportExcelDataVerifyHandle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.Ordered;
import org.springframework.stereotype.Component;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/28
 * 描述：excel 导入 验证处理数据
 */
@Component
public class DialConfigExportImportExcelDataVerifyProcessor extends AbstractExcelDataVerifyProcessor implements InitializingBean, DisposableBean,Ordered {

    private static Logger logger = LoggerFactory.getLogger(DialConfigExportImportExcelDataVerifyProcessor.class);
    @Resource
    private ISysDialConfigImportExcelDataVerifyHandle sysDialConfigImportExcelVerifyService;



    @Override
    public SysDialConfigExcelTypeEnum getType() {
        return SysDialConfigExcelTypeEnum.EXPORT_IMPORT;
    }

    @Override
    public void afterPropertiesSet() throws Exception {

    }


    @Override
    public List<String> getTableTitleName() {
        final List<String> templateTableTitleName = new ArrayList<>(50);
        for (SysDialConfigExportImportExcelEnum value : SysDialConfigExportImportExcelEnum.values()) {
            templateTableTitleName.add(value.getName());
        }
        return templateTableTitleName;
    }

    @Override
    public SysDialConfigVerifyEnum[] getAddExecSysDialConfigVerifyType() {
        return new SysDialConfigVerifyEnum[]{
//                SysDialConfigVerifyEnum.DIAL_SERIAL_NUMBER_PARAM,
                SysDialConfigVerifyEnum.DIAL_ORG_GROUP_PARAM,
                SysDialConfigVerifyEnum.DIAL_TASK_TYPE,
                SysDialConfigVerifyEnum.DIAL_TTL_PARAM,
                SysDialConfigVerifyEnum.DIAL_MAINTAIN_LEVEL_AND_DEVICE_TYPE_PARAM,
                SysDialConfigVerifyEnum.DIAL_DEST_IP_AND_DEST_POST_PARAM,
                SysDialConfigVerifyEnum.DIAL_DEST_IP_NAME_PARAM,
                SysDialConfigVerifyEnum.DIAL_PARAM_PARAM,
                SysDialConfigVerifyEnum.DIAL_ALARM_PARAM,
                SysDialConfigVerifyEnum.DIAL_DELAY_THRESHOLD_SENS_PARAM
        };
    }

    @Override
    public IExcelDataVerifyService getIExcelDataVerifyService(SysDialConfigVerifyEnum configVerifyEnum) {
        return sysDialConfigImportExcelVerifyService.getExcelDataVerifyService(configVerifyEnum.getCode());
    }

    @Override
    public void destroy() throws Exception {
        super.clearCacheData();
    }


    @Override
    public String getExportFilePath(List<Object> titleList) {
        return ISysDialConfigExportExcelService.SysDialConfigExportExcelLanguage.getExcelExportPath();
    }

    @Override
    public int getOrder() {
        return 5;
    }
}
