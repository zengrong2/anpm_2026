package com.wdkj.plugs.devicediscover.dao;

import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 任务导入数据记录表 Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2024-12-25
 */
@Mapper
public interface DeviceInfoImportDataRecordMapper {

    /**
     * 新增记录
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int insert(@Param("record") SnmpRepeatImportDataRecordPO domainEntity);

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
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") SnmpRepeatImportDataRecordPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") SnmpRepeatImportDataRecordPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    SnmpRepeatImportDataRecordPO selectByPrimaryKey(@Param("id") Integer id);

    void deleteBySelective(@Param("record") SnmpRepeatImportDataRecordPO recordQuery);
}
