package com.wdkj.plugs.probetask.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SysDialConfigImportDataRecordQuery;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 拨测任务导入数据记录表 Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2024-12-25
 */
@Mapper
public interface SysDialConfigImportDataRecordMapper {

    /**
     * 新增记录
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int insert(@Param("record") SysDialConfigImportDataRecordPO domainEntity);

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
    int updateByPrimaryKey(@Param("record") SysDialConfigImportDataRecordPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") SysDialConfigImportDataRecordPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    SysDialConfigImportDataRecordPO selectByPrimaryKey(@Param("id") Integer id);

    /**
     * 删除记录
     *
     * @param queryCondition 查询对象
     * @return 操作成功记录数
     */
    int deleteBySelective(@Param("record") SysDialConfigImportDataRecordQuery queryCondition);

    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") SysDialConfigImportDataRecordQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<SysDialConfigImportDataRecordPO> selectBySelective(@Param("record") SysDialConfigImportDataRecordQuery queryCondition, PageBounds pageBounds);


}
