package com.wdkj.plugs.alarm.list.dao.mysql.engine;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.alarm.EngineRouteChangeQuery;
import com.wdkj.plugs.model.po.alarm.EngineRouteChangePO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-03-15
 */
@Mapper
public interface EngineRouteChangeMapper {

    /**
     * 新增记录
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    int insert(@Param("record") EngineRouteChangePO domainEntity);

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
    int updateByPrimaryKey(@Param("record") EngineRouteChangePO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") EngineRouteChangePO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    EngineRouteChangePO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") EngineRouteChangeQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<EngineRouteChangePO> selectBySelective(@Param("record") EngineRouteChangeQuery queryCondition, PageBounds pageBounds);


}
