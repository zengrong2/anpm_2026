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
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_30;
import static com.wdkj.plugs.utils.constant.BaseConstant.SEMICOLON_CN;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述： *起始TTL，*TTL受限跳数 验证
 */
@Component
public class DialTTLDataVerifyServiceImpl implements IExcelDataVerifyService {
	@Autowired
	private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(2);

    @Resource
    private DialDataSaveAndUpdateVerifyServiceImpl dialDataSaveAndUpdateVerifyService;


    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_TTL_PARAM.getCode();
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

        boolean dataEditState = false;
        // 得到当前数据是否是编辑操作，如果是的话 ， ttl为空，就不需要验证
        Result<String> verifyHandler = dialDataSaveAndUpdateVerifyService.verifyHandler(obj);
        if (MessageEnum.SUCCESS.code() == verifyHandler.getCode()) {
            if (IExcelDataVerifyService.ADD_STATE.equals(verifyHandler.getData().toString())) {
                dataEditState = false;
            } else {
                dataEditState = true;
            }
        }

        // 1. 编辑的时候 （都不填写，就不验证，其余的就验证）

        String startTTL = SysDialConfigTemplateImportExcelEnum.CELL_11.getName();
        String endTTL = SysDialConfigTemplateImportExcelEnum.CELL_12.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(startTTL, endTTL));

        List<Object> excelData = obj.getData();
        StringBuffer errorMsg = new StringBuffer();

        // 起始TTL
        Integer colNumber = titleNumberRelation.getOrDefault(startTTL, -1);
        Object startTtlObj = excelData.get(colNumber);

        // 结束TTL
        colNumber = titleNumberRelation.getOrDefault(endTTL, -1);
        Object endTtlObj = excelData.get(colNumber);


        if (dataEditState) {
            // 编辑数据
            if ((Objects.isNull(startTtlObj) || StringUtils.isBlank(startTtlObj.toString())) &&
                    (Objects.isNull(endTtlObj) || StringUtils.isBlank(endTtlObj.toString()))) {

            } else {
                verify(startTtlObj, startTTL, endTtlObj, endTTL, errorMsg);
            }
        } else {
            // 新增数据，必须验证
            verify(startTtlObj, startTTL, endTtlObj, endTTL, errorMsg);
        }

        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    private void verify(Object startTtlObj, String startTTL, Object endTtlObj, String endTTL, StringBuffer errorMsg) {
        int startTtl = 0;
        if (Objects.isNull(startTtlObj) || StringUtils.isBlank(startTtlObj.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + startTTL + localeMessage.getMessage("probeTask.CanNotBeEmpty"));
        } else {
            startTtl = verifyStartTtl(startTTL, startTtlObj, errorMsg);
        }

        if (Objects.isNull(endTtlObj) || StringUtils.isBlank(endTtlObj.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + endTTL + localeMessage.getMessage("probeTask.CanNotBeEmpty"));
        } else {
            verifyEndTTL(endTTL, endTtlObj, startTtl, errorMsg);
        }
    }


    public int verifyEndTTL(String endTTL, Object endTtlObj, Integer startTtl, StringBuffer errorMsg) {
        if (!IPPoolUtil.isNum(endTtlObj.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + endTTL + localeMessage.getMessage("probeTask.MustBeANumber"));
        }
        int endTtl = 0;
        // 防止程序报错
        try {
            endTtl = Integer.parseInt(endTtlObj.toString());
            if (endTtl < 1) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + endTTL + localeMessage.getMessage("probeTask.IIMBGTOET1"));
            }
            if (endTtl > FIGURE_30) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + endTTL + localeMessage.getMessage("probeTask.MNORISNBGT3"));
            }

            if (endTtl <= startTtl) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + endTTL + localeMessage.getMessage("probeTask.MBGTST"));
            }
        } catch (Exception e) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + endTTL + localeMessage.getMessage("probeTask.IncorrectInput"));
        }
        return endTtl;
    }

    private int verifyStartTtl(String startTTL, Object startTtlObj, StringBuffer errorMsg) {
        int startTtl = 0;
        if (!IPPoolUtil.isNum(startTtlObj.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + startTTL + localeMessage.getMessage("probeTask.MustBeANumber"));
        }
        // 防止程序报错
        try {
            startTtl = Integer.parseInt(startTtlObj.toString());
            if (startTtl < 1) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + startTTL + localeMessage.getMessage("probeTask.IIMBGTOET1"));
            }
        } catch (Exception e) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + startTTL + localeMessage.getMessage("probeTask.IncorrectInput"));
        }
        return startTtl;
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
        return false;
    }
}
