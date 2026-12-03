package com.wdkj.plugs.probetask.enums;

public enum OperatorTypeEnumEnum {

    INSERT(1),
    UPDATE(2),
    DELETE(3),
    TASK_DELETE(5);

    private final Integer value;

    OperatorTypeEnumEnum(Integer value) {
        this.value = value;
    }

    public Integer getValue() {
        return value;
    }

}
