package com.wdkj.plugs.rpmanger.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 中继任务手动配置关联流量表 Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2025-09-16
 */
@Mapper
public interface SnmpRepeatMatchFlowMapper {

    /**
     * 新增记录
     *
     * @param domainEntity 中继任务手动配置关联流量表
     * @return 操作成功记录数
     */
    int insert(@Param("record") SnmpRepeatMatchFlowPO domainEntity);

    /**
     * 删除记录
     *
     * @param ids 主键集合
     * @return 操作成功记录数
     */
    int deleteByPrimaryKey(@Param("ids") List<Integer> ids);

    /**
     * 更新记录
     *
     * @param domainEntity 中继任务手动配置关联流量表
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") SnmpRepeatMatchFlowPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 中继任务手动配置关联流量表
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") SnmpRepeatMatchFlowPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    SnmpRepeatMatchFlowPO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") SnmpRepeatMatchFlowQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<SnmpRepeatMatchFlowPO> selectBySelective(@Param("record") SnmpRepeatMatchFlowQuery queryCondition, PageBounds pageBounds);


    void deleteMatchFlow(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

    Device queryDeviceInfo(@Param("deviceId") Integer deviceId);

    /**
     * 根据设备id查询端口
     *
     * @param id
     * @return
     */
    DevPort queryDevicePorts(@Param("id") Integer id);

    SnmpRepeatMatchFlowPO queryMatchFlow(@Param("snmpRepeatId") Long snmpRepeatId);
}
