package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.YesAndNoEnum;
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

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述： 目标IP，MAC，*是否为动态IP，目标端口，目标名称,跨NAT监测 验证
 */
@Component
public class DialDestMacAndDestPortDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(5);

    @Resource
    private DialDataSaveAndUpdateVerifyServiceImpl dialDataSaveAndUpdateVerifyService;

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_DEST_IP_AND_DEST_POST_PARAM.getCode();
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
        // 得到当前数据是否是编辑操作，如果是 就不验证目标Ip和Mac只能填写一项。
        Result<String> verifyHandler = dialDataSaveAndUpdateVerifyService.verifyHandler(obj);
        if (MessageEnum.SUCCESS.code() == verifyHandler.getCode()) {
            if (IExcelDataVerifyService.ADD_STATE.equals(verifyHandler.getData().toString())) {
                dataEditState = false;
            } else {
                dataEditState = true;
            }
        }
        String destIp = SysDialConfigTemplateImportExcelEnum.CELL_6.getName();
        String mac = SysDialConfigTemplateImportExcelEnum.CELL_7.getName();
        String dynamicIp = SysDialConfigTemplateImportExcelEnum.CELL_8.getName();
        String destPost = SysDialConfigTemplateImportExcelEnum.CELL_9.getName();
        String configType = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        String netMonitoring = SysDialConfigTemplateImportExcelEnum.CELL_26.getName();
        String sessionPathTrack = SysDialConfigTemplateImportExcelEnum.CELL_32.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(destIp, mac, dynamicIp, destPost, configType, netMonitoring,sessionPathTrack));


        List<Object> excelData = obj.getData();
        StringBuffer errorMsg = new StringBuffer();

        Integer colNumberSessionPathTrack = -1;
        Object valueSessionPathTrack = null;

        Integer colNumber = -1;
        Object value = null;
        // 新增数据，才会验证 目标IP和Mac地址 必填
        if (!dataEditState) {
            // 动态Ip
            // (1)是动态IP，目标IP个MAC必填一下 (2)不是目标IP，必须填写目标IP
            colNumber = titleNumberRelation.getOrDefault(dynamicIp, -1);
            value = excelData.get(colNumber);
            if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + dynamicIp + localeMessage.getMessage("probeTask.ItemCannotBe"));
            } else {
                // 是动态IP
                if (!Objects.equals(YesAndNoEnum.YES.lable(), value.toString()) &&
                        !Objects.equals(YesAndNoEnum.NO.lable(), value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    errorMsg.append("[" + dynamicIp + localeMessage.getMessage("probeTask.IIEI"));
                }

            }

            // mac
            int macColNumber = titleNumberRelation.getOrDefault(mac, -1);
            Object macValue = excelData.get(macColNumber);

            // 目标IP
            Integer destIpColNumber = titleNumberRelation.getOrDefault(destIp, -1);
            Object destIpObj = excelData.get(destIpColNumber);

            // 如果是动态ip任务  则  目标ip和目标mac只能填写一个  不是的话  无所谓
            if (StringUtils.isNotBlank(destIpObj.toString()) && StringUtils.isNotBlank(macValue.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append(localeMessage.getMessage("probeTask.OOTIATMCBFI"));
            }
            if (StringUtils.isBlank(destIpObj.toString()) && StringUtils.isBlank(macValue.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append(localeMessage.getMessage("probeTask.TTIATMMBFIO"));
            }
            if (StringUtils.isNotBlank(destIpObj.toString()) && StringUtils.isBlank(macValue.toString())) {
                if (!IPPoolUtil.isIp(destIpObj.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + destIp + localeMessage.getMessage("probeTask.IIEI"));
                }
            }
            if (StringUtils.isBlank(destIpObj.toString()) && StringUtils.isNotBlank(macValue.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                if (!CheckUtil.checkMAC(macValue.toString())) {
                    errorMsg.append("[" + mac + localeMessage.getMessage("probeTask.IIEI"));
                }
            }

            // 当 mac 不为 空的时候 ， 动态IP必须为是。
            if (StringUtils.isNotBlank(macValue.toString())) {
                if (Objects.equals(YesAndNoEnum.NO.lable(), value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + dynamicIp + localeMessage.getMessage("probeTask.IIEIWTMINEIMBADI"));
                }
            }
        }
        // 拨测类型
        colNumber = titleNumberRelation.getOrDefault(configType, -1);
        Object configTypeObj = excelData.get(colNumber);

        //目标端口，基于TCP协议时为必填项，基于UDP协议时为选填（未填写时在20-60000范围内随机生成）；基于其它协议时不需要填写；
        colNumber = titleNumberRelation.getOrDefault(destPost, -1);
        value = excelData.get(colNumber);


        colNumberSessionPathTrack = titleNumberRelation.getOrDefault(sessionPathTrack, -1);
        valueSessionPathTrack = excelData.get(colNumberSessionPathTrack);

        if (Objects.equals(ConfigTypeEnum.TCP_TRACE_7.lable(), configTypeObj.toString())) {

            if (Objects.isNull(valueSessionPathTrack) && StringUtils.isBlank(valueSessionPathTrack.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append(this.localeMessage.getMessage("probeTask.WTDTTIT") + sessionPathTrack + localeMessage.getMessage("probeTask.CanNotBeEmpty"));
            } else if (
                    !Objects.equals(YesAndNoEnum.YES.lable(), valueSessionPathTrack.toString()) &&
                            !Objects.equals(YesAndNoEnum.NO.lable(), valueSessionPathTrack.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }

                errorMsg.append("[" + sessionPathTrack + this.localeMessage.getMessage("probeTask.IIEI"));
            }


            if (StringUtils.isBlank(value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append(localeMessage.getMessage("probeTask.WTDTTIT") + destPost + localeMessage.getMessage("probeTask.CanNotBeEmpty"));
            } else {
                if (!IPPoolUtil.isNum(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + destPost + localeMessage.getMessage("probeTask.MustBeANumber"));
                } else {
                    try {
                        Integer port = Integer.valueOf(value.toString());
                        if (port < FIGURE_20 || port > FIGURE_60000) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + destPost + localeMessage.getMessage("probeTask.TheRangeIs2060000"));
                        }
                    } catch (Exception e) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(BaseConstant.SEMICOLON_CN);
                        }
                        errorMsg.append("[" + destPost + localeMessage.getMessage("probeTask.TheRangeIs2060000"));
                    }
                    // 新增才会验证 跨NAT监测
                    if (!dataEditState) {
                        verifyNetMonitoring(netMonitoring, excelData, errorMsg);
                    }
                }

            }
        } else if (Objects.equals(configTypeObj, ConfigTypeEnum.UDP_TRACE_4.lable()) ||
                Objects.equals(configTypeObj, ConfigTypeEnum.UDP_TRACE_SIP.lable())) {
            //如果是UDP协议，那么目标端口是选填，如果填写了需要验证端口
            if (Objects.nonNull(value.toString()) && StringUtils.isNotBlank(value.toString())) {
                if (!IPPoolUtil.isNum(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + destPost + localeMessage.getMessage("probeTask.MustBeANumber"));
                } else {
                    try {
                        Integer port = Integer.valueOf(value.toString());
                        if (port < FIGURE_20 || port > FIGURE_60000) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + destPost + localeMessage.getMessage("probeTask.TheRangeIs2060000"));
                        }
                    } catch (Exception e) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(BaseConstant.SEMICOLON_CN);
                        }
                        errorMsg.append("[" + destPost + localeMessage.getMessage("probeTask.TheRangeIs2060000"));
                    }

//                    // 新增才会验证 跨NAT监测
                    if (!dataEditState) {
                        verifyNetMonitoring(netMonitoring, excelData, errorMsg);
                    }
                }
            }
        } else {
            // 其他拨测类型，跨NAT监测 不验证
//            if (!dataEditState) {
//                verifyOtherNetMonitoring(netMonitoring, excelData, errorMsg);
//            }
        }
        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


    public void verifyNetMonitoring(String netMonitoring, List<Object> excelData, StringBuffer errorMsg) {
        // 验证 跨NAT监测
        int netMonitoringIndex = titleNumberRelation.getOrDefault(netMonitoring, -1);
        Object netMonitoringValue = excelData.get(netMonitoringIndex);
        if (Objects.isNull(netMonitoringValue) || StringUtils.isBlank(netMonitoringValue.toString())) {
//            if (errorMsg.length() > 0) {
//                errorMsg.append(SEMICOLON_CN);
//            }
//            errorMsg.append("[" + netMonitoring + localeMessage.getMessage("probeTask.ItemCannotBe"));
        } else {
            // 是动态IP
            if (!Objects.equals(YesAndNoEnum.YES.lable(), netMonitoringValue.toString()) &&
                    !Objects.equals(YesAndNoEnum.NO.lable(), netMonitoringValue.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + netMonitoring + localeMessage.getMessage("probeTask.IIEI"));
            }

        }
    }


    public void verifyOtherNetMonitoring(String netMonitoring, List<Object> excelData, StringBuffer errorMsg) {
        // 验证 跨NAT监测
        int netMonitoringIndex = titleNumberRelation.getOrDefault(netMonitoring, -1);
        Object netMonitoringValue = excelData.get(netMonitoringIndex);
        if (Objects.nonNull(netMonitoringValue) && StringUtils.isNotBlank(netMonitoringValue.toString())) {
            if (!Objects.equals(YesAndNoEnum.NO.lable(), netMonitoringValue.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + netMonitoring + localeMessage.getMessage("probeTask.IIEI"));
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
