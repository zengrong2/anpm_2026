package com.wdkj.plugs.rpmanger.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowQuery;
import com.wdkj.plugs.model.vo.snmp.SnmpRepeatMatchFlowVo;

import java.util.List;

/**
 * 中继任务手动配置关联流量表 服务类
 *
 * @author zhengxingquan
 * @since 2025-09-16
 */
public interface ISnmpRepeatMatchFlowService {

    /**
     * 查询中继任务手动配置关联流量表列表
     *
     * @param query 中继任务手动配置关联流量表请求对象
     * @return 中继任务手动配置关联流量表视图对象集合
     */
    PageList<SnmpRepeatMatchFlowVo> list(SnmpRepeatMatchFlowQuery query);

    /**
     * 获取中继任务手动配置关联流量表信息
     *
     * @param id 中继任务手动配置关联流量表 ID
     * @return 中继任务手动配置关联流量表视图对象
     */
    SnmpRepeatMatchFlowVo getInfoById(Integer id);

    /**
     * 添加中继任务手动配置关联流量表
     *
     * @param data 中继任务手动配置关联流量表 添加对象
     * @return 操作记录数
     */
    void add(SnmpRepeatMatchFlowPO data);

    /**
     * 更新中继任务手动配置关联流量表
     *
     * @param data 中继任务手动配置关联流量表 编辑对象
     * @return 操作记录数
     */
    void update(SnmpRepeatMatchFlowPO data);

    /**
     * 删除中继任务手动配置关联流量表
     *
     * @param ids 中继任务手动配置关联流量表ID集合
     * @return 操作记录数
     */
    void delete(List<Integer> ids);

    void deleteMatchFlow(List<Integer> snmpRepeatIds);

    Device queryDeviceInfo(Integer flowDevId);

    DevPort queryDevicePorts(Integer flowPortId);

    SnmpRepeatMatchFlowPO queryMatchFlow(Long snmpRepeatId);
}
