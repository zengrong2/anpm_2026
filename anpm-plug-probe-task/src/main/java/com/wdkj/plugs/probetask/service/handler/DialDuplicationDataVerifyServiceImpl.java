package com.wdkj.plugs.probetask.service.handler;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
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
 * 描述： 机构+探针IP+探针端口（ICMP协议时不判断该项）+拨测协议+目标IP+目标端口（ICMP协议时不判断该项） 判断重复数据 验证
 */
@Component
public class DialDuplicationDataVerifyServiceImpl implements IExcelDataVerifyService {
	@Autowired
	private LocaleMessage localeMessage;

    private final Map<String, Integer> titleNumberRelation = new HashMap<>(10);
    /***
     * 重复数据
     */
    private final Map<String, String> duplicationDataMap = new HashMap<>(255);

    private final List<String> configTypeNames = Lists.newArrayList(
            ConfigTypeEnum.ICMP_TRACE.lable(),
            ConfigTypeEnum.ICMP_PING.lable());

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_DATA_DUPLICATION_PARAM.getCode();
    }

    @Override
    public boolean verifyBefore(Object data) {
        if (Objects.isNull(data)) {
            return false;
        }

        if (data instanceof DialConfigImportExcelResult) {
            DialConfigImportExcelResult excelResult = (DialConfigImportExcelResult) data;
            return excelResult.isExecDuplicationDataProcessor();
        }
        return false;
    }

    @Override
    public Result<String> verifyHandler(Object data) {

        DialConfigImportExcelResult obj = (DialConfigImportExcelResult) data;

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return new Result<>(MessageEnum.FAIL);
        }
        // 机构
        String orgName = SysDialConfigTemplateImportExcelEnum.CELL_1.getName();
        // 探针IP
        String sourceIp = SysDialConfigTemplateImportExcelEnum.CELL_4.getName();
        // 探针端口（ICMP协议时不判断该项）
        String sourcePost = SysDialConfigTemplateImportExcelEnum.CELL_5.getName();
        // 拨测协议
        String taskType = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        // 目标IP
        String destIp = SysDialConfigTemplateImportExcelEnum.CELL_6.getName();
        // 目标MAC
        String destMac = SysDialConfigTemplateImportExcelEnum.CELL_7.getName();
        // 目标端口（ICMP协议时不判断该项）
        String destPost = SysDialConfigTemplateImportExcelEnum.CELL_9.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(orgName, sourceIp, sourcePost, destMac, taskType, destIp, destPost));

        List<Object> excelData = obj.getData();
        StringBuffer errorMsg = new StringBuffer();


        //机构+探针IP+探针端口（ICMP协议时不判断该项）+拨测协议+目标IP(或目标MAC)+目标端口（ICMP协议时不判断该项）
        // 取消机构的判断条件
        StringBuffer bufferKey = new StringBuffer();
        // 机构
//        Integer colNumber = titleNumberRelation.getOrDefault(orgName, -1);
//        Object value = excelData.get(colNumber);
//        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
//            bufferKey.append(value.toString()).append("-");
//        }
        // 探针IP
        Integer colNumber = titleNumberRelation.getOrDefault(sourceIp, -1);
        Object value = excelData.get(colNumber);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            String ip = value.toString();
            // ipv6 简写数据
            ip = IpVerify.getShortIPv6(ip);
            bufferKey.append(ip).append("-");
        }

        // 拨测协议
        colNumber = titleNumberRelation.getOrDefault(taskType, -1);
        value = excelData.get(colNumber);
        boolean isIcmpType = false;
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            bufferKey.append(value.toString()).append("-");

            // 是否是 ICMP协议时
            if (configTypeNames.contains(value.toString())) {
                isIcmpType = true;
            }
        }

        // 目标IP
        colNumber = titleNumberRelation.getOrDefault(destIp, -1);
        Object destIpValue = excelData.get(colNumber);
        if (Objects.nonNull(destIpValue) && StringUtils.isNotBlank(destIpValue.toString())) {
            String ip = destIpValue.toString();
            // ipv6 简写数据
            ip = IpVerify.getShortIPv6(ip);
            bufferKey.append(ip).append("-");
        }

        // 目标MAC
        colNumber = titleNumberRelation.getOrDefault(destMac, -1);
        Object destMacValue = excelData.get(colNumber);
        if (Objects.nonNull(destMacValue) && StringUtils.isNotBlank(destMacValue.toString())) {
            bufferKey.append(destMacValue.toString()).append("-");
        }

        // 是否是 icmp 协议
        if (!isIcmpType) {
            // 探针端口
            colNumber = titleNumberRelation.getOrDefault(sourcePost, -1);
            value = excelData.get(colNumber);
            if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                bufferKey.append(value.toString()).append("-");
            }

            // 目标端口
            colNumber = titleNumberRelation.getOrDefault(destPost, -1);
            value = excelData.get(colNumber);
            if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                bufferKey.append(value.toString());
            }
        }

        String key = bufferKey.toString();
        if (duplicationDataMap.containsKey(key)) {
            errorMsg.append(localeMessage.getMessage("probeTask.DDFOTITT"));
        } else {
            duplicationDataMap.put(key, "1");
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
        duplicationDataMap.clear();
        return false;
    }
}
