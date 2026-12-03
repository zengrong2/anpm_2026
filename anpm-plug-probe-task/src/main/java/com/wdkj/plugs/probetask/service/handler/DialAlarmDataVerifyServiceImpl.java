package com.wdkj.plugs.probetask.service.handler;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import cn.hutool.core.util.StrUtil;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.YesAndNoEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：中断阈值,时延劣化阈值,丢包劣化阈值,路由波动告警,定位到目标中断时不产生中断事件 验证
 */
@Component
public class DialAlarmDataVerifyServiceImpl implements IExcelDataVerifyService {
	@Autowired
	private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(8);

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_ALARM_PARAM.getCode();
    }

    @Override
    public boolean verifyBefore(Object data) {
        if (Objects.isNull(data)) {
            return false;
        }
        return data instanceof DialConfigImportExcelResult;
    }

    @Override
    public Result<String> verifyHandler(Object data) {

        DialConfigImportExcelResult obj = (DialConfigImportExcelResult) data;

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return new Result<>(MessageEnum.FAIL);
        }
        String InterruptThreshold = SysDialConfigTemplateImportExcelEnum.CELL_18.getName();
        String delayDegradationThreshold = SysDialConfigTemplateImportExcelEnum.CELL_19.getName();
        String lossDegradationThreshold = SysDialConfigTemplateImportExcelEnum.CELL_20.getName();
        String routeAlarm = SysDialConfigTemplateImportExcelEnum.CELL_21.getName();
        String targetInterrupt = SysDialConfigTemplateImportExcelEnum.CELL_22.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(targetInterrupt, routeAlarm, lossDegradationThreshold, delayDegradationThreshold, InterruptThreshold));
        StringBuffer errorMsg = new StringBuffer();
        List<Object> excelData = obj.getData();
        //中断阈值
        Integer colNumber = titleNumberRelation.getOrDefault(InterruptThreshold, -1);
        Object value = excelData.get(colNumber);
        isNum(InterruptThreshold, errorMsg, value);
        // 时延劣化阈值
        colNumber = titleNumberRelation.getOrDefault(delayDegradationThreshold, -1);
        value = excelData.get(colNumber);
        isNum(delayDegradationThreshold, errorMsg, value);
        // 丢包劣化阈值
        colNumber = titleNumberRelation.getOrDefault(lossDegradationThreshold, -1);
        value = excelData.get(colNumber);
        isLossNum(lossDegradationThreshold, errorMsg, value);
        // 路由波动告警
        colNumber = titleNumberRelation.getOrDefault(routeAlarm, -1);
        value = excelData.get(colNumber);
        isYesOrNo(routeAlarm, errorMsg, value);

        // 定位到目标中断时不产生中断事件
        colNumber = titleNumberRelation.getOrDefault(targetInterrupt, -1);
        value = excelData.get(colNumber);
        isYesOrNo(targetInterrupt, errorMsg, value);

        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    private void isYesOrNo(String routeAlarm, StringBuffer errorMsg, Object value) {
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            if (!Objects.equals(YesAndNoEnum.YES.lable(), value.toString()) &&
                    !Objects.equals(YesAndNoEnum.NO.lable(), value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + routeAlarm + localeMessage.getMessage("probeTask.IIEI"));
            }
        }
    }

    private void isLossNum(String lossDegradationThreshold, StringBuffer errorMsg, Object value) {
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            String[] lossDegradationThresholds = StringUtils.split(value.toString(), ",");
            if (lossDegradationThresholds.length != BaseConstant.FIGURE_3) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + lossDegradationThreshold + localeMessage.getMessage("probeTask.IIEI"));
            } else {
                String error = verifyNum(lossDegradationThresholds[0], 1, 100);
                if (StringUtils.isNotBlank(error)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    errorMsg.append("[" + lossDegradationThreshold + localeMessage.getMessage("probeTask.III") + error);
                    return;
                }
                error = verifyNum(lossDegradationThresholds[1], 0, 1000);
                if (StringUtils.isNotBlank(error)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    errorMsg.append("[" + lossDegradationThreshold + localeMessage.getMessage("probeTask.III") + error);
                    return;
                }
                error = verifyNum(lossDegradationThresholds[2], 1, 100);
                if (StringUtils.isNotBlank(error)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    errorMsg.append("[" + lossDegradationThreshold + localeMessage.getMessage("probeTask.III") + error);
                    return;
                }
            }
        }
    }

    private String verifyNum(String value, int min, int max) {
        if (!StrUtil.isNumeric(value)) {
            return localeMessage.getMessage("probeTask.MBANOAII") + min + "-" + max;
        }
        try {

            int val = Integer.parseInt(value);
            if (val < min) {
                return localeMessage.getMessage("probeTask.MBGTOET") + min;
            }
            if (val > max) {
                return localeMessage.getMessage("probeTask.MBLTOET") + max;
            }
        } catch (Exception e) {
            return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
        }
        return null;
    }

    private void isNum(String delayDegradationThreshold, StringBuffer errorMsg, Object value) {
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            if (!StrUtil.isNumeric(value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + delayDegradationThreshold + localeMessage.getMessage("probeTask.IIIIOAII0"));
                return;
            }
            // 防止程序报错
            try {
                int val = Integer.parseInt(value.toString());
                if (val < BaseConstant.FIGURE_0) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    errorMsg.append("[" + delayDegradationThreshold + localeMessage.getMessage("probeTask.IIIIOAII0"));
                    return;
                }
                if (val > BaseConstant.FIGURE_1000) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    errorMsg.append("[" + delayDegradationThreshold + localeMessage.getMessage("probeTask.IIIIOAII0"));
                    return;
                }
            } catch (Exception e) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + delayDegradationThreshold + localeMessage.getMessage("probeTask.IIIIOAII0"));
            }
        }
    }

    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations, List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }
    }

    @Override
    public Object convertValue(Object data) {
        return data;
    }

    @Override
    public boolean clearCache() {
        titleNumberRelation.clear();
        return true;
    }
}
