package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.SysDialConfigEditOrgRecordPO;

import java.util.List;

/**
 * 拨测任务修改机构记录表 服务类
 *
 * @author zhengxingquan
 * @since 2025-05-21
 */
public interface ISysDialConfigEditOrgRecordService {

    /**
     * 添加拨测任务修改机构记录表
     *
     * @param data 拨测任务修改机构记录表 添加对象
     * @return 操作记录数
     */
    void add(SysDialConfigEditOrgRecordPO data);


    /**
     * 添加拨测任务修改机构记录表
     *
     * @param data 拨测任务修改机构记录表 添加对象
     * @return 操作记录数
     */
    void batchSave(List<SysDialConfigEditOrgRecordPO> data);

    /**
     * 删除拨测任务修改机构记录表
     *
     * @param ids 拨测任务修改机构记录表ID集合
     * @return 操作记录数
     */
    void delete(List<Integer> ids);

    void deleteByTaskIds(List<Integer> taskIds);

    void batchSave(List<SysDialConfig> updateList, User user);
}
