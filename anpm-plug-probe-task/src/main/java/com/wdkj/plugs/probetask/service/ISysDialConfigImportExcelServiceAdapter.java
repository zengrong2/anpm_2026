package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.probetask.enums.SysDialConfigExcelTypeEnum;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：
 */
public interface ISysDialConfigImportExcelServiceAdapter {

    IExcelDataVerifyProcessor getServiceProcessorByTableTitle(List<Object> titleNameArrays);
}
