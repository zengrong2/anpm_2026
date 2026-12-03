package com.wdkj.plugs.trend.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.VirtHostInfoQuery;
import com.wdkj.plugs.model.po.VirtHostInfoPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-12-01
 */
@Mapper
public interface VirtHostInfoApiMapper {

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    VirtHostInfoPO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") VirtHostInfoQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    List<VirtHostInfoPO> selectBySelective(@Param("record") VirtHostInfoQuery queryCondition);


}
