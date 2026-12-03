package com.wdkj.plugs.alarm.list.utils;

import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;

import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/27
 * 描述：
 */
public final class EngineAlarmUtils {

    public static Integer NET_FAULT = FaultTypeEnum.BREAK_DELAY_LOSS_DEGRADATION.code();
    public static Integer NET_BROKEN = FaultTypeEnum.BREAK_OFF.code();
    public static Integer NET_DELAY = FaultTypeEnum.DELAY_DEGRADATION.code();
    public static Integer NET_LOSS = FaultTypeEnum.LOSS_DEGRADATION.code();
    public static Integer NET_URGENT = FaultTypeEnum.URGENT_ALARM.code();
    public static Integer NET_WAVE = FaultTypeEnum.ROUTE_WAVE.code();
    public static Integer NET_CONGESTION = FaultTypeEnum.SPECIAL_JAM.code();
    public static Integer NET_CONGESTION_PORT = FaultTypeEnum.PORT_JAM.code();
    public static Integer NET_COLLECTOR_OFFLINE = FaultTypeEnum.COLLECTOR_OFFLINE.code();
    public static Integer NET_SYSTEM_ALARM = FaultTypeEnum.SYSTEM_ALARM.code();
    public static Integer NET_SPECIAL_PORT_JAM = FaultTypeEnum.SPECIAL_PORT_JAM.code();
    public static Integer NET_ILLEGAL_DEVICE_ACCESS = FaultTypeEnum.ILLEGAL_DEVICE_ACCESS.code();
    public static Integer DEVICE_PORT_STATUS_ALARM = FaultTypeEnum.DEVICE_PORT_STATUS_ALARM.code();


    public static String getSpecialLineStr(Integer isSpecialLine) {
        String isSpecialLineStr = EnumTypeHandleUtils.getMessage("alarmList.other");
        if (Objects.nonNull(isSpecialLine)) {
            if (isSpecialLine == FIGURE_1) {
                isSpecialLineStr = EnumTypeHandleUtils.getMessage("alarmList.dedicatedLine");
            } else if (isSpecialLine == FIGURE_0) {
                isSpecialLineStr = EnumTypeHandleUtils.getMessage("alarmList.EnterpriseNetwork");
            }
        }
        return isSpecialLineStr;

    }

    @Deprecated
    public static String getOperatorStr(Integer operator) {
        if (Objects.isNull(operator)) {
            return EnumTypeHandleUtils.getMessage("alarmList.none");
        }
        //    public static final String[] OPT = new String[]{"", "中国移动", "中国联通", "中国电信", "中国广电", "--", "其他"};
        String[] optList = new String[]{"",
                EnumTypeHandleUtils.getMessage("alarmList.ChinaMobile"),
                EnumTypeHandleUtils.getMessage("alarmList.ChinaUnicom"),
                EnumTypeHandleUtils.getMessage("alarmList.ChinaTelecom"),
                EnumTypeHandleUtils.getMessage("alarmList.CRAT"),
                "--",
                EnumTypeHandleUtils.getMessage("alarmList.other")};

        return optList[operator];
    }

    public static Object getRecoveryedStr(Integer recoveryed) {
        String recoveryedStr = EnumTypeHandleUtils.getMessage("alarmList.NotRestored");
        if (Objects.nonNull(recoveryed) && recoveryed == FIGURE_0) {
            recoveryedStr = EnumTypeHandleUtils.getMessage("alarmList.Restored");
        }
        return recoveryedStr;
    }

    public static Object getRecoveryedCheckStr(Integer recoveryed) {
        String recoveryedStr = "--";
        if (Objects.nonNull(recoveryed)) {
            if (recoveryed == FIGURE_1) {
                recoveryedStr = EnumTypeHandleUtils.getMessage("legalresourcepool.notVerified");
            } else if (recoveryed == FIGURE_4) {
                recoveryedStr = EnumTypeHandleUtils.getMessage("legalresourcepool.verified");
            }
        }
        return recoveryedStr;
    }

    public static String getDealStatusStr(Integer dealStatus) {
        // "已闭环";Closed loop
        String dealStatusStr = EnumTypeHandleUtils.getMessage("alarmList.ClosedLoop");
        if (Objects.nonNull(dealStatus)) {
            if (dealStatus == FIGURE_1) {
                //   "未处理"; Unprocessed
                dealStatusStr = EnumTypeHandleUtils.getMessage("alarmList.NotProcessed");
            } else if (dealStatus == FIGURE_2) {
                // "处理中";
                dealStatusStr = EnumTypeHandleUtils.getMessage("alarmList.Processing");
            }
        }
        return dealStatusStr;
    }

    public static Object getFaultTypeStr(Integer faultType) {
        /**
         * 1：中断 2：劣化 3：丢包劣化 ，4 时延丢包劣化，7：路由波动  8：紧急通知 9:专线拥塞,10 端口告警,11 系统告警 ，12 , 设备接入 13 端口状态改变
         **/
        final String[] faultTypeList = new String[]{"",
                EnumTypeHandleUtils.getMessage("alarmList.interrupt"),
                EnumTypeHandleUtils.getMessage("alarmList.LatencyDegradation"),
                EnumTypeHandleUtils.getMessage("alarmList.PLD"),
                EnumTypeHandleUtils.getMessage("alarmList.Deterioration"),
                "", "",
                EnumTypeHandleUtils.getMessage("alarmList.RouteFluctuation"),
                EnumTypeHandleUtils.getMessage("alarmList.emegencyNotice"),
                EnumTypeHandleUtils.getMessage("alarmList.DLC"),
                EnumTypeHandleUtils.getMessage("alarmList.PortCongestion"),
                EnumTypeHandleUtils.getMessage("alarmList.CollectorOffline"),
                EnumTypeHandleUtils.getMessage("alarmList.IllegalDeviceAccess"),
                EnumTypeHandleUtils.getMessage("alarmList.portStatusAlarm")
        };

        int length = faultTypeList.length;
        if (faultType < FIGURE_0 || faultType > length) {
            return null;
        }
        return faultTypeList[faultType];
    }
}
