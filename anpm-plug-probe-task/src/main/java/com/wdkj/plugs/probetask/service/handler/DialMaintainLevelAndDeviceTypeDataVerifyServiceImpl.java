package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MaintainLevelEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.SEMICOLON_CN;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述： *运维等级，*目标类型 验证
 */
@Component
public class DialMaintainLevelAndDeviceTypeDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(2);
    private Map<Integer, String> maintainLevelDataMap = Maps.newLinkedHashMap();
//    private Map<String, String> destTypeDataMap = Maps.newLinkedHashMap();

    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Resource
    private DialDataSaveAndUpdateVerifyServiceImpl dialDataSaveAndUpdateVerifyService;


    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_MAINTAIN_LEVEL_AND_DEVICE_TYPE_PARAM.getCode();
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

        String maintainLevel = SysDialConfigTemplateImportExcelEnum.CELL_13.getName();
        String destType = SysDialConfigTemplateImportExcelEnum.CELL_14.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(maintainLevel, destType));
        StringBuffer errorMsg = new StringBuffer();
        List<Object> excelData = obj.getData();

        // 运维等级
        Integer colNumber = titleNumberRelation.getOrDefault(maintainLevel, -1);
        Object value = excelData.get(colNumber);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            if (!dataEditState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + maintainLevel + localeMessage.getMessage("probeTask.ItemCannotBe"));
            }
        } else {
            Collection<String> maintainLevels = maintainLevelDataMap.values();
            if (!maintainLevels.contains(value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + maintainLevel + localeMessage.getMessage("probeTask.IIEI"));
            }
        }

        // 目标类型
        colNumber = titleNumberRelation.getOrDefault(destType, -1);
        value = excelData.get(colNumber);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            if (!dataEditState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + destType + localeMessage.getMessage("probeTask.ItemCannotBe"));
            }
        } else {
            // 2023年11月13日 取消目标名称的输入验证
//            Set<String> destTypes = destTypeDataMap.keySet();
//            if (!destTypes.contains(value.toString())) {
//                if (errorMsg.length() > 0) {
//                    errorMsg.append(SEMICOLON_CN);
//                }
//                errorMsg.append("[" + destType + localeMessage.getMessage("probeTask.IIEI"));
//            }
            // 目前只判断长度限制
            if (value.toString().length() > BaseConstant.FIGURE_40) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append(String.format(MessageEnum.COMMON_PROMPT_PLACEHOLDER_LENGTH.lable(), destType, 1, BaseConstant.FIGURE_40));
            }
        }

        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public Object convertValue(Object data) {
        return data;
    }

    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations, List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }

        if (CollectionUtils.isEmpty(maintainLevelDataMap)) {
            for (MaintainLevelEnum value : MaintainLevelEnum.values()) {
                maintainLevelDataMap.put(value.code(), value.lable());
            }
        }

//        if (CollectionUtils.isEmpty(destTypeDataMap)) {
//            //查询目标类型配置的信息数据
//            List<DataTable> dataTables = dataTableQueryService.findDataListByKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
//            if (!CollectionUtils.isEmpty(dataTables)) {
//                dataTables.forEach(dataTable -> {
//                    destTypeDataMap.put(dataTable.getLable(), dataTable.getValue());
//                });
//            }
//        }
    }

    @Override
    public boolean clearCache() {
        titleNumberRelation.clear();
        maintainLevelDataMap.clear();
//        destTypeDataMap.clear();
        return true;
    }
}
