package com.wdkj.plugs.probetask.enums;

import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：模板文件导入excel验证
 * excel 列对应的标题行
 * <p>
 * 任务编号
 * 最后活跃时间
 * 探针IP
 * 探针端口
 * 分组
 * 运维等级
 * 目标IP
 * MAC
 * 是否为动态IP
 * 目标名称
 * 目标类型
 * 目标端口
 * 机构
 * 拨测类型
 * 路径数
 * 任务状态
 * 监测状态
 * 拨测频率
 * 发包个数
 * 包大小
 * 中断阈值
 * 时延劣化阈值
 * 丢包劣化阈值
 * 路由波动告警
 * 定位到目标中断时不产生中断事件
 * 起始TTL
 * TTL受限跳数
 * 时延劣化灵敏度
 * 时延劣化经验值
 * <p>
 * 这些列不能编辑修改：
 * 任务编号，最后活跃时间，机构、拨测类型、探针、探针端口、目标IP、目标端口、MAC、动态IP、拨测频率、发包个数、包大小，
 * 路径数，监测状态
 */
public enum SysDialConfigExportImportExcelEnum {

    CELL_0(0, "SysDialConfigExportExcelEnum.No"),
    CELL_1(1, "SysDialConfigExportExcelEnum.TaskNumber"),
    CELL_2(2, "SysDialConfigExportExcelEnum.LastActiveTime"),
    CELL_3(3, "SysDialConfigExportExcelEnum.ProbeIP"),
    CELL_4(4, "SysDialConfigExportExcelEnum.ProbePort"),
    CELL_5(5, "SysDialConfigExportExcelEnum.Group"),
    CELL_6(6, "SysDialConfigExportExcelEnum.MaintenanceLevel"),
    CELL_7(7, "SysDialConfigExportExcelEnum.TargetIP"),
    CELL_8(8, "SysDialConfigExportExcelEnum.MAC"),
    CELL_9(9, "SysDialConfigExportExcelEnum.DynamicIP"),
    CELL_10(10, "SysDialConfigExportExcelEnum.TargetName"),
    CELL_11(11, "SysDialConfigExportExcelEnum.TargetType"),
    CELL_12(12, "SysDialConfigExportExcelEnum.TargetPort"),
    CELL_13(12, "SysDialConfigExportExcelEnum.Org"),
    CELL_14(14, "SysDialConfigExportExcelEnum.DialType"),
    CELL_15(15, "SysDialConfigExportExcelEnum.PathsNumber"),
    CELL_16(16, "SysDialConfigExportExcelEnum.TaskStatus"),
    CELL_17(17, "SysDialConfigExportExcelEnum.MonitorState"),
    CELL_18(18, "SysDialConfigExportExcelEnum.DialFrequency"),
    CELL_19(19, "SysDialConfigExportExcelEnum.SendPacketsNums"),
    CELL_20(20, "SysDialConfigExportExcelEnum.PackageSize"),
    CELL_21(21, "SysDialConfigExportExcelEnum.Interrupt"),
    CELL_22(22, "SysDialConfigExportExcelEnum.Delay"),
    CELL_23(23, "SysDialConfigExportExcelEnum.PacketLossDegradation"),
    CELL_24(24, "SysDialConfigExportExcelEnum.RouteFluctuationAlarm"),
    CELL_25(25, "SysDialConfigExportExcelEnum.InterruptEvent"),
    CELL_26(26, "SysDialConfigExportExcelEnum.InitialTTL"),
    CELL_27(27, "SysDialConfigExportExcelEnum.TTLLimitedHops"),

    CELL_28(28, "SysDialConfigExportExcelEnum.DelayDegradationSensitivity"),
    CELL_29(29, "SysDialConfigExportExcelEnum.DelayDegradationExperienceValue"),
    CELL_30(30, "SysDialConfigExportExcelEnum.DestLocalhost"),
    CELL_31(31, "SysDialConfigExportExcelEnum.NetMonitoring"),
    // TOS 监控
    CELL_32(32, "SysDialConfigExportExcelEnum.TOS"),
    // TOS 监控
    CELL_33(33, "SysDialConfigExportExcelEnum.sessionPathTrack");

//    CELL_0(0, "序号"),
//    CELL_1(1, "任务编号"),
//    CELL_2(2, "最后活跃时间"),
//    CELL_3(3, "探针IP"),
//    CELL_4(4, "探针端口"),
//    CELL_5(5, "分组"),
//    CELL_6(6, "运维等级"),
//    CELL_7(7, "目标IP"),
//    CELL_8(8, "MAC"),
//    CELL_9(9, "是否为动态IP"),
//    CELL_10(10, "目标名称"),
//    CELL_11(11, "目标类型"),
//    CELL_12(12, "目标端口"),
//    CELL_13(12, "机构"),
//    CELL_14(14, "拨测类型"),
//    CELL_15(15, "路径数"),
//    CELL_16(16, "任务状态"),
//    CELL_17(17, "监测状态"),
//    CELL_18(18, "拨测频率"),
//    CELL_19(19, "发包个数"),
//    CELL_20(20, "包大小"),
//    CELL_21(21, "中断阈值"),
//    CELL_22(22, "时延劣化阈值"),
//    CELL_23(23, "丢包劣化阈值"),
//    CELL_24(24, "路由波动告警"),
//    CELL_25(25, "定位到目标中断时不产生中断事件"),
//    CELL_26(26, "起始TTL"),
//    CELL_27(27, "TTL受限跳数"),
//
//    CELL_28(28, "时延劣化灵敏度"),
//    CELL_29(29, "时延劣化经验值");

    private final Integer code;
    private final String name;

    private static final Map<Integer, SysDialConfigExportImportExcelEnum> DATA_MAP = new HashMap<>();

    static {
        for (SysDialConfigExportImportExcelEnum value : SysDialConfigExportImportExcelEnum.values()) {
            DATA_MAP.put(value.code, value);
        }
    }

    public static SysDialConfigExportImportExcelEnum of(Integer code) {
        SysDialConfigExportImportExcelEnum excelEnum = DATA_MAP.get(code);
        if (Objects.isNull(excelEnum)) {
            throw new RuntimeException("[" + code + "] 不存在");
        }
        return excelEnum;
    }

    SysDialConfigExportImportExcelEnum(Integer code, String name) {
        this.code = code;
        this.name = name;
    }

    public Integer getCode() {
        return code;
    }

    public String getName() {
        return EnumTypeHandleUtils.getMessage(name);
    }
}
