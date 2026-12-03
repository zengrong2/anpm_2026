package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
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
 * 描述：事件参数 时延劣化经验值 ，时延劣化灵敏度，tos  验证
 */
@Component
public class DialEventParamDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(2);

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_DELAY_THRESHOLD_SENS_PARAM.getCode();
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
        // 时延劣化灵敏度（1-10个等级）
        String sens = SysDialConfigTemplateImportExcelEnum.CELL_23.getName();
        // 时延劣化经验值（1-3000）
        String delayThreshold = SysDialConfigTemplateImportExcelEnum.CELL_24.getName();
        // TOS 值
        String tosCell = SysDialConfigTemplateImportExcelEnum.CELL_27.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(sens, delayThreshold, tosCell));
        StringBuffer errorMsg = new StringBuffer();
        List<Object> excelData = obj.getData();
        //时延劣化灵敏度
        Integer colNumber = titleNumberRelation.getOrDefault(sens, -1);
        Object value = excelData.get(colNumber);
        isNum(sens, errorMsg, value, 1, 10, 0);
        // 时延劣化经验值
        colNumber = titleNumberRelation.getOrDefault(delayThreshold, -1);
        value = excelData.get(colNumber);
        isNum(delayThreshold, errorMsg, value, 1, 3000, 0);
        // tos
        colNumber = titleNumberRelation.getOrDefault(tosCell, -1);
        value = excelData.get(colNumber);
        isNum(tosCell, errorMsg, value, 0, 7, 1);
//        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
//            if (errorMsg.length() > 0) {
//                errorMsg.append(BaseConstant.SEMICOLON_CN);
//            }
//            errorMsg.append("[" + tosCell + localeMessage.getMessage("probeTask.CanNotBeEmpty"));
//        } else {
//            isNum(tosCell, errorMsg, value, 0, 7, 1);
//        }
        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


    private void isNum(String lossDegradationThreshold, StringBuffer errorMsg, Object value, Integer min, Integer max, Integer tosCell) {
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            String val = value.toString();
            String error = "";
            if (Objects.nonNull(tosCell) && tosCell == 1) {
                error = verifyNum2(val, min, max);
            } else {
                error = verifyNum(val, min, max);
            }
            if (StringUtils.isNotBlank(error)) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + lossDegradationThreshold + localeMessage.getMessage("probeTask.IIEI") + error);
            }
        }
    }

    private String verifyNum2(String value, Integer min, Integer max) {
        try {
            int val = Integer.parseInt(value);
            if (val < min) {
                return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
            }
            if (val > max) {
                return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
            }
        } catch (Exception e) {
            return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
        }
        return null;
    }

    private String verifyNum(String value, int min, int max) {
        if (!IPPoolUtil.isNum(value)) {
            return localeMessage.getMessage("probeTask.MBANOAII") + min + "-" + max;
        }
        try {

            int val = Integer.parseInt(value);
            if (val < min) {
                return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
            }
            if (val > max) {
                return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
            }
        } catch (Exception e) {
            return localeMessage.getMessage("probeTask.OnlyAllowedInput") + min + "-" + max;
        }
        return null;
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
