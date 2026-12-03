package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.model.po.SysDialConfig;

import java.util.List;
import java.util.Set;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/13
 * 描述：
 */
public interface ISysDialConfigImportExcelAddGroupService {

    List<Group> saveGroup(Set<String> groupName,Integer userId, Integer orgId);


    List<SysDataTable> saveNetDeviceType(Set<String> name);

    void saveGroupAndNetDeviceType(List<SysDialConfig> saveList, User user);

    @Deprecated
    SysDataTable saveNetDeviceType(SysDialConfig sysDialConfig);

    List<Group> saveGroup(SysDialConfig sysDialConfig);
}
