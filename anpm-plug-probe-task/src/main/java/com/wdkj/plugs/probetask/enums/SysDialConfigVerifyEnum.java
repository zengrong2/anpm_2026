package com.wdkj.plugs.probetask.enums;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/28
 * 描述：
 */
public enum SysDialConfigVerifyEnum {

    DIAL_SERIAL_NUMBER_PARAM(0, "序号"),
    DIAL_ORG_GROUP_PARAM(1, "机构、分组"),
    DIAL_TASK_TYPE(2, "拨测类型、探针IP、探针端口"),
    DIAL_TTL_PARAM(3, "起始TTL、TTL受限跳数"),
    DIAL_MAINTAIN_LEVEL_AND_DEVICE_TYPE_PARAM(4, "运维等级、目标类型"),
    DIAL_DEST_IP_AND_DEST_POST_PARAM(5, "目标IP、MAC、是否为动态IP、目标端口"),
    DIAL_DEST_IP_NAME_PARAM(6, "目标名称"),
    DIAL_PARAM_PARAM(7, "拨测频率，发包个数,包大小"),
    DIAL_ALARM_PARAM(8, "中断阈值,时延劣化阈值,丢包劣化阈值,路由波动告警,定位到目标中断时不产生中断事件"),
    DIAL_DATA_DUPLICATION_PARAM(9, "数据重复"),
    DIAL_BUILD_DB_PARAM(10, "组装成数据中的数据记录"),
    DIAL_DELAY_THRESHOLD_SENS_PARAM(11, "时延劣化经验值、时延劣化灵敏度"),
    DIAL_SAVE_UPDATE_VERIFY(12, "数据的新增和编辑验证"),
    DIAL_PACKET_NUM_LIMIT_VERIFY(13, "所有任务加起来发包数据每分钟不允许大于3万的验证处理类");

    private final Integer code;
    private final String name;

    SysDialConfigVerifyEnum(Integer code, String name) {
        this.code = code;
        this.name = name;
    }

    public Integer getCode() {
        return code;
    }

    public String getName() {
        return name;
    }

}
