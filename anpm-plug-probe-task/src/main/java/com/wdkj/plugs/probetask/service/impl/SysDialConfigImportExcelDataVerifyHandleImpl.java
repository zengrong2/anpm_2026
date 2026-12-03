package com.wdkj.plugs.probetask.service.impl;

import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.probetask.service.ISysDialConfigImportExcelDataVerifyHandle;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：
 */
@Service
public class SysDialConfigImportExcelDataVerifyHandleImpl implements ISysDialConfigImportExcelDataVerifyHandle, ApplicationContextAware {

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigImportExcelDataVerifyHandleImpl.class);
    /***
     * excel 验证用策略模式实现 ，最好用 责任链模式
     */
    private final Map<Integer, IExcelDataVerifyService> sysDialConfigImportExcelVerifyHandler = new HashMap<>(30);


    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        Map<String, IExcelDataVerifyService> beansOfType = applicationContext.getBeansOfType(IExcelDataVerifyService.class);
        if (CollectionUtils.isEmpty(beansOfType)) {
            logger.info("init ExcelDataVerify class empty");
            return;
        }
        for (Map.Entry<String, IExcelDataVerifyService> entry : beansOfType.entrySet()) {
            IExcelDataVerifyService value = entry.getValue();
            sysDialConfigImportExcelVerifyHandler.put(value.getCellIndex(), value);
        }
    }

    @Override
    public IExcelDataVerifyService getExcelDataVerifyService(Integer code) {
        return sysDialConfigImportExcelVerifyHandler.get(code);
    }
}
