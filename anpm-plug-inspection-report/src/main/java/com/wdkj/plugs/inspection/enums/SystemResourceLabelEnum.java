package com.wdkj.plugs.inspection.enums;

/**
 * @author wangzx
 * @date 2025/3/14 14:47
 * @desciption: TODO
 */
public enum SystemResourceLabelEnum {
    CPU("cpu", "CPU利用率"),
    MEM("mem", "内存使用率"),
    DISK("disk", "磁盘空间使用率"),
    TIME_DIFF_CALCULATOR("TimeDiffCalculator", "系统时间差校验"),
    ;

    private String code;
    private String label;

    SystemResourceLabelEnum(String code, String label) {
        this.code = code;
        this.label = label;
    }

    public String getCode() {
        return code;
    }

    public String getLabel() {
        return label;
    }
}
