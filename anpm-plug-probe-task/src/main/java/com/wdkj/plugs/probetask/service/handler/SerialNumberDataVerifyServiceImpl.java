package com.wdkj.plugs.probetask.service.handler;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.SEMICOLON_CN;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：
 */
@Component
public class SerialNumberDataVerifyServiceImpl implements IExcelDataVerifyService {
	@Autowired
	private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

    private Map<Integer, Integer> serialNumberDuplicationDataMap = new HashMap<>(512);

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_SERIAL_NUMBER_PARAM.getCode();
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
        String titleName = SysDialConfigTemplateImportExcelEnum.CELL_0.getName();

        initData(excelTitleRelations, Lists.newArrayList(titleName));

        Integer number = -1;
        Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
        List<Object> excelData = obj.getData();
        Object value = excelData.get(colNumber);
        StringBuffer errorMsg = new StringBuffer();
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + titleName + localeMessage.getMessage("probeTask.ItemCannotBe"));
        } else {
            try {
                number = Integer.valueOf(value.toString());
                if (number < 1) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + localeMessage.getMessage("probeTask.IIEI"));
                }
            } catch (Exception e) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + titleName + localeMessage.getMessage("probeTask.IIEI"));
            }
        }
        if (number >= 1 && errorMsg.length() == 0) {
            Integer serialNumber = serialNumberDuplicationDataMap.getOrDefault(number, null);
            if (Objects.nonNull(serialNumber)) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + titleName + localeMessage.getMessage("probeTask.ItemInputIs"));
            } else {
                serialNumberDuplicationDataMap.put(number, number);
            }
        }

        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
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
        serialNumberDuplicationDataMap.clear();
        return true;
    }
}
