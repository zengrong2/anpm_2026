package com.wdkj.plugs.probetask.enums;

import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：模板文件导入excel验证
 * excel 列对应的标题行
 * 序号
 * *机构
 * 分组
 * *拨测类型
 * *探针IP
 * 探针端口
 * 目标IP
 * MAC
 * *是否为动态IP
 * 目标端口
 * 目标名称
 * *起始TTL
 * *TTL受限跳数
 * *运维等级
 * *目标类型
 * 拨测频率
 * 发包个数
 * 包大小
 * 中断阈值
 * 时延劣化阈值
 * 丢包劣化阈值
 * 路由波动告警
 * 定位到目标中断时不产生中断事件
 */
public enum SysDialConfigTemplateImportExcelEnum {


//    CELL_0(0, "序号"),
//    CELL_1(1, "机构"),
//    CELL_2(2, "分组"),
//    CELL_3(3, "拨测类型"),
//    CELL_4(4, "探针IP"),
//    CELL_5(5, "探针端口"),
//    CELL_6(6, "目标IP"),
//    CELL_7(7, "MAC"),
//    CELL_8(8, "是否为动态IP"),
//    CELL_9(9, "目标端口"),
//    CELL_10(10, "目标名称"),
//    CELL_11(11, "起始TTL"),
//    CELL_12(12, "TTL受限跳数"),
//    CELL_13(13, "运维等级"),
//    CELL_14(14, "目标类型"),
//    CELL_15(15, "拨测频率"),
//    CELL_16(16, "发包个数"),
//    CELL_17(17, "包大小"),
//    CELL_18(18, "中断阈值"),
//    CELL_19(19, "时延劣化阈值"),
//    CELL_20(20, "丢包劣化阈值"),
//    CELL_21(21, "路由波动告警"),
//    CELL_22(22, "定位到目标中断时不产生中断事件"),
//    CELL_23(23, "时延劣化灵敏度"),
//    CELL_24(24, "时延劣化经验值");



    CELL_0(0, "SysDialConfigExportExcelEnum.No"),
    CELL_1(1, "SysDialConfigExportExcelEnum.Org"),
    CELL_2(2, "SysDialConfigExportExcelEnum.Group"),
    CELL_3(3, "SysDialConfigExportExcelEnum.DialType"),
    CELL_4(4, "SysDialConfigExportExcelEnum.ProbeIP"),
    CELL_5(5, "SysDialConfigExportExcelEnum.ProbePort"),
    CELL_6(6, "SysDialConfigExportExcelEnum.TargetIP"),
    CELL_7(7, "SysDialConfigExportExcelEnum.MAC"),
    CELL_8(8, "SysDialConfigExportExcelEnum.DynamicIP"),
    CELL_9(9, "SysDialConfigExportExcelEnum.TargetPort"),
    CELL_10(10, "SysDialConfigExportExcelEnum.TargetName"),
    CELL_11(11, "SysDialConfigExportExcelEnum.InitialTTL"),
    CELL_12(12, "SysDialConfigExportExcelEnum.TTLLimitedHops"),
    CELL_13(13, "SysDialConfigExportExcelEnum.MaintenanceLevel"),
    CELL_14(14, "SysDialConfigExportExcelEnum.TargetType"),
    CELL_15(15, "SysDialConfigExportExcelEnum.DialFrequency"),
    CELL_16(16, "SysDialConfigExportExcelEnum.SendPacketsNums"),
    CELL_17(17, "SysDialConfigExportExcelEnum.PackageSize"),
    CELL_18(18, "SysDialConfigExportExcelEnum.Interrupt"),
    CELL_19(19, "SysDialConfigExportExcelEnum.Delay"),
    CELL_20(20, "SysDialConfigExportExcelEnum.PacketLossDegradation"),
    CELL_21(21, "SysDialConfigExportExcelEnum.RouteFluctuationAlarm"),
    CELL_22(22, "SysDialConfigExportExcelEnum.InterruptEvent"),
    CELL_23(23, "SysDialConfigExportExcelEnum.DelayDegradationSensitivity"),
    CELL_24(24, "SysDialConfigExportExcelEnum.DelayDegradationExperienceValue"),
    CELL_25(25, "SysDialConfigExportExcelEnum.DestLocalhost"),
    CELL_26(26, "SysDialConfigExportExcelEnum.NetMonitoring"),
    CELL_27(27, "SysDialConfigExportExcelEnum.TOS"),
    CELL_32(32, "SysDialConfigExportExcelEnum.sessionPathTrack");
    ;

    private final Integer code;
    private final String name;

    private static final Map<Integer, SysDialConfigTemplateImportExcelEnum> DATA_MAP = new HashMap<>();

    static {
        for (SysDialConfigTemplateImportExcelEnum value : SysDialConfigTemplateImportExcelEnum.values()) {
            DATA_MAP.put(value.code, value);
        }
    }

    public static SysDialConfigTemplateImportExcelEnum of(Integer code) {
        SysDialConfigTemplateImportExcelEnum excelEnum = DATA_MAP.get(code);
        if (Objects.isNull(excelEnum)) {
            throw new RuntimeException("[" + code + "] 不存在");
        }
        return excelEnum;
    }

    SysDialConfigTemplateImportExcelEnum(Integer code, String name) {
        this.code = code;
        this.name = name;
    }

    public static String[] getLabel() {
        Collection<SysDialConfigTemplateImportExcelEnum> values = DATA_MAP.values();
        String[] result = new String[values.size()];
        int index = 0;
        for (SysDialConfigTemplateImportExcelEnum value : values) {
            result[index] = value.getName();
            index++;
        }
        return result;
    }

    public static SysDialConfigTemplateImportExcelEnum[] noUpdateCell() {

        return new SysDialConfigTemplateImportExcelEnum[]{
                // 序号
                SysDialConfigTemplateImportExcelEnum.CELL_0,
                // 机构
//                 SysDialConfigTemplateImportExcelEnum.CELL_1,
                // 拨测类型
//                SysDialConfigTemplateImportExcelEnum.CELL_3,
                // 探针IP
                SysDialConfigTemplateImportExcelEnum.CELL_4,
                // 目标IP
                SysDialConfigTemplateImportExcelEnum.CELL_6,
                // MAC
                SysDialConfigTemplateImportExcelEnum.CELL_7,
                // 是否为动态IP
                SysDialConfigTemplateImportExcelEnum.CELL_8,
                // 拨测频率
                SysDialConfigTemplateImportExcelEnum.CELL_15,
                //发包个数
                SysDialConfigTemplateImportExcelEnum.CELL_16,
                // 包大小
                SysDialConfigTemplateImportExcelEnum.CELL_17,
                // net 监控
                SysDialConfigTemplateImportExcelEnum.CELL_26,
                // TOS 监控
                SysDialConfigTemplateImportExcelEnum.CELL_27,
                //
                SysDialConfigTemplateImportExcelEnum.CELL_32,
        };
    }

    public Integer getCode() {
        return code;
    }

    public String getName() {
        return EnumTypeHandleUtils.getMessage(name);
    }
}
