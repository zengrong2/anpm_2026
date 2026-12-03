package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.to.DialConfigImportData;
import com.wdkj.plugs.model.to.SysDialConfigExcelHandleResult;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.probetask.enums.SysDialConfigExcelTypeEnum;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/2
 * 描述：
 */
public interface IExcelDataVerifyProcessor {

    SysDialConfigExcelTypeEnum getType();

    /***
     * 验证数据
     */
    VExcel excelVerify(DialConfigImportData importData);


    void clearCacheData();

    SysDialConfigExcelHandleResult buildModel(DialConfigImportData importData, ExcelDataVerifyServiceProcessor<SysDialConfig> excelDataVerifyServiceProcessor);

    String getExportFilePath(List<Object> titleList);

}
