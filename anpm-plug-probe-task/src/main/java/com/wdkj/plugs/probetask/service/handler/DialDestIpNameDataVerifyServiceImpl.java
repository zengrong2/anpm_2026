package com.wdkj.plugs.probetask.service.handler;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_50;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述： 目标名称 验证
 */
@Component
public class DialDestIpNameDataVerifyServiceImpl implements IExcelDataVerifyService {
	@Autowired
	private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_DEST_IP_NAME_PARAM.getCode();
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
        // 目标名称
        String destName = SysDialConfigTemplateImportExcelEnum.CELL_10.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(destName));

        StringBuffer errorMsg = new StringBuffer();
        List<Object> excelData = obj.getData();
        // 目标名称
        Integer colNumber = titleNumberRelation.getOrDefault(destName, -1);
        Object value = excelData.get(colNumber);
        if (Objects.nonNull(value.toString()) && StringUtils.isNotBlank(value.toString())) {
//            String error = CheckParamsUtils.sqlOrHtmlFilter(value.toString(), "目标名称");
//            if (StringUtils.isNotBlank(error)) {
//                if (errorMsg.length() > 0) {
//                    errorMsg.append(BaseConstant.SEMICOLON_CN);
//                }
//                errorMsg.append("[" + destName + "]不能含有特殊字符");
//            }
            if (value.toString().length() > FIGURE_50) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + destName + localeMessage.getMessage("probeTask.CE5CIL"));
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
        return true;
    }
}
