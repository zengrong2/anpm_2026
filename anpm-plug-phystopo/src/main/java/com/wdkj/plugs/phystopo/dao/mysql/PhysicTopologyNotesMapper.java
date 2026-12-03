package com.wdkj.plugs.phystopo.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.PhysicTopologyNotesQuery;
import com.wdkj.plugs.model.po.PhysicTopologyNotesPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-08-25
 */
@Mapper
public interface PhysicTopologyNotesMapper {

    /**
     * 新增记录
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    int insert(@Param("record") PhysicTopologyNotesPO domainEntity);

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
     * @param domainEntity
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") PhysicTopologyNotesPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") PhysicTopologyNotesPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    PhysicTopologyNotesPO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") PhysicTopologyNotesQuery queryCondition);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    PhysicTopologyNotesPO selectByPrimaryBySelective(@Param("record") PhysicTopologyNotesQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<PhysicTopologyNotesPO> selectBySelective(@Param("record") PhysicTopologyNotesQuery queryCondition, PageBounds pageBounds);

    List<PhysicTopologyNotesPO> list(@Param("record") PhysicTopologyNotesQuery queryCondition);


}
