package com.wdkj.plugs.probetask.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.google.common.collect.Lists;
import com.wdkj.plugs.probetask.enums.SysDialConfigExcelTypeEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyProcessor;
import com.wdkj.plugs.probetask.service.ISysDialConfigImportExcelServiceAdapter;
import org.bouncycastle.asn1.x509.IetfAttrSyntax;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/2
 * 描述：
 */
@Service
public class SysDialConfigImportExcelServiceAdapterImpl implements ISysDialConfigImportExcelServiceAdapter, ApplicationContextAware, DisposableBean {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigImportExcelServiceAdapterImpl.class);
    /***
     * excel 验证用策略模式实现 ，最好用 责任链模式
     */
    private final List<IExcelDataVerifyProcessor> processorMap = new LinkedList<>();

    @Override
    public void destroy() throws Exception {
        logger.info("执行清除销毁操作。。。");
        processorMap.clear();
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {

        Map<String, IExcelDataVerifyProcessor> beansOfType = applicationContext.getBeansOfType(IExcelDataVerifyProcessor.class);
        if (CollectionUtils.isEmpty(beansOfType)) {
            logger.info("init ExcelDataVerify class empty");
            return;
        }
        for (Map.Entry<String, IExcelDataVerifyProcessor> entry : beansOfType.entrySet()) {
            IExcelDataVerifyProcessor value = entry.getValue();
            processorMap.add(value);
        }
    }


    @Override
    public IExcelDataVerifyProcessor getServiceProcessorByTableTitle(List<Object> titleNameArrays) {
        if (CollectionUtils.isEmpty(titleNameArrays)) {
            //模板数据为空
            logger.error("当前 excel 表头信息数据为空");
            return null;
        }
        // 到导入的excel模板列数据
        List<String> titleNameList =
                Lists.newArrayList(titleNameArrays)
                        .stream().map(o -> o.toString()).collect(Collectors.toList());

        IExcelDataVerifyProcessor processor = null;
        for (IExcelDataVerifyProcessor entry : processorMap) {
            // 模板的表头列信息
            List<String> tableTitleName = ((AbstractExcelDataVerifyProcessor) entry).getTableTitleName();
            if (CollectionUtils.isEmpty(tableTitleName)) {
                continue;
            }
            // 判断 导入的excel了表头中是否全部存在 模板的列信息
            int total = 0;
            for (String templateCell : tableTitleName) {
                if (titleNameList.contains(templateCell)) {
                    total++;
                }
            }
            if (total >= tableTitleName.size()) {
                processor = entry;
                break;
            }
        }
        if (Objects.isNull(processor)) {
            throw new RuntimeException(localeMessage.getMessage("probeTask.NMPCWFFTCEH"));
        }
        return processor;
    }
}
