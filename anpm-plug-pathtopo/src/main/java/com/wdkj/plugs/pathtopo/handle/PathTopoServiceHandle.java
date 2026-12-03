package com.wdkj.plugs.pathtopo.handle;

import com.wdkj.plugs.pathtopo.dao.mysql.PathTopoAlarmMapper;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/9/8
 * 描述：
 */
@Service
public class PathTopoServiceHandle {

    @Resource
    private PathTopoAlarmMapper pathTopoAlarmMapper;

    public String queryAlarmIdByStr(List<Integer> taskIds) {
        List<String> taskIdStrs = new ArrayList<>();
        List<String> idStr = pathTopoAlarmMapper.queryEngineAlarmDeriveIdByStr(taskIds);
        if (!CollectionUtils.isEmpty(idStr)) {
            taskIdStrs.addAll(idStr);
        }
        /*idStr = pathTopoAlarmMapper.queryEngineAlarmDeriveHistoryAlarmIdByStr(taskIds);
        if (!CollectionUtils.isEmpty(idStr)) {
            taskIdStrs.addAll(idStr);
        }*/
        // 排序一下，防止Md5的值，有问题
        sortData(taskIdStrs);
        return StringUtils.join(taskIdStrs, ",");
    }

    public String queryAlarmIdByStrGroupIds(List<Integer> groupIds) {
        List<String> taskIdStrs = new ArrayList<>();
        List<String> idStr = pathTopoAlarmMapper.queryEngineAlarmDeriveIdByStrGroupIds(groupIds);
        if (!CollectionUtils.isEmpty(idStr)) {
            taskIdStrs.addAll(idStr);
        }
        /*idStr = pathTopoAlarmMapper.queryEngineAlarmDeriveHistoryAlarmIdByStr(taskIds);
        if (!CollectionUtils.isEmpty(idStr)) {
            taskIdStrs.addAll(idStr);
        }*/
        // 排序一下，防止Md5的值，有问题
        sortData(taskIdStrs);
        return StringUtils.join(taskIdStrs, ",");
    }

    private void sortData(List<String> taskIdStrs) {
        if (CollectionUtils.isEmpty(taskIdStrs)) {
            return;
        }

        Collections.sort(taskIdStrs, (o1, o2) -> {
            Integer id1 = getAlarmId(o1);
            Integer id2 = getAlarmId(o2);
            return id1.compareTo(id2);
        });
    }

    private Integer getAlarmId(String value) {
        try {
            if (StringUtils.isBlank(value)) {
                return 0;
            }
            String[] strs = value.split("_");
            if (strs != null && strs.length >= BaseConstant.FIGURE_2) {
                return Integer.valueOf(strs[0]);
            }
            return 0;
        } catch (Exception e) {
            return 0;
        }
    }
}
