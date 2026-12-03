package com.wdkj.plugs.snmptask.service;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.vo.VRingCmd;
import com.wdkj.plugs.model.vo.VRingVo;

import java.util.List;

/**
 * description: rping任务增删改查
 **/
public interface IRpingTaskService {

    /**
     * 查询列表
     */
    PageList<VRingVo> queryRpingTasklist(RpingQuery rpingQuery, User user);

    /**
     * 保存/修改记录
     */
    int saveOrUpdateRpingTask(RpingTask rpingTask);
    /**
     * 查询任务命令
     */
    List<VRingCmd> queryRpingCmd(RpingQuery rpingQuery);

    /**
     * 根据主键查询
     */
    RpingTask queryRpingTaskById(Integer taskId);

    /**
     * 获取设备接口IP
     */
    List<String> queryDeviceIpList(Integer deviceId);

    /**
     * 验证任务是否唯一
     */
    int checkUnique(RpingTask rpingTask);

    /**
     * 删除任务
     */
    void delRpingTask(String ids);

    /**
     * 暂停任务
     */
    void pauseRpingTask(String ids);

    /**
     * 启动任务
     */
    void startRpingTask(String ids);


    Object getTaskFrequency();

    Integer queryDeviceRpingLimitNum();

    Integer queryDeviceRpingNum(Integer deviceId);

}
