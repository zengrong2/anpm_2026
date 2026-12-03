package com.wdkj.plugs.alarm.list.dao.mysql.engine;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmDeriveQuery;
import com.wdkj.plugs.model.po.alarm.EngineAlarmDerivePO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-03-03
 */
@Mapper
public interface EngineAlarmDeriveMapper {

    /**
     * 新增记录
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    @Deprecated
    int insert(@Param("record") EngineAlarmDerivePO domainEntity);

    /**
     * 删除记录
     *
     * @param ids 主键集合
     * @return 操作成功记录数
     */
    @Deprecated
    int deleteByPrimaryKey(@Param("ids") List<Integer> ids);

    /**
     * 更新记录
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    @Deprecated
    int updateByPrimaryKey(@Param("record") EngineAlarmDerivePO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("entity") EngineAlarmDerivePO domainEntity,@Param("record") EngineAlarmDeriveQuery queryCondition);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelectiveHis(@Param("entity") EngineAlarmDerivePO domainEntity,@Param("record") EngineAlarmDeriveQuery queryCondition);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    @Deprecated
    EngineAlarmDerivePO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    int countBySelective(@Param("record") EngineAlarmDeriveQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    PageList<EngineAlarmDerivePO> selectBySelectivePage(@Param("record") EngineAlarmDeriveQuery queryCondition, PageBounds pageBounds);


    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    List<EngineAlarmDerivePO> selectBySelective(@Param("record") EngineAlarmDeriveQuery queryCondition);

}
