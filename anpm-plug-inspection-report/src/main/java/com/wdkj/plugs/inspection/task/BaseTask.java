package com.wdkj.plugs.inspection.task;

import com.wdkj.plugs.inspection.entrty.StateMsg;
import com.wdkj.plugs.inspection.enums.TaskEnum;
import org.apache.commons.lang3.tuple.Pair;
import org.springframework.beans.factory.InitializingBean;

import java.util.LinkedHashMap;

/**
 * @author wangzx
 * @date 2025/3/18 11:32
 * @desciption: TODO
 */
public interface BaseTask extends InitializingBean {
    Pair<LinkedHashMap<String, StateMsg>, LinkedHashMap<String, LinkedHashMap<String, StateMsg>>> doTask();

    TaskEnum getInfo();

    @Override
    default void afterPropertiesSet() {
        TaskManager.registryTask(getInfo().order, this);
    }
}
