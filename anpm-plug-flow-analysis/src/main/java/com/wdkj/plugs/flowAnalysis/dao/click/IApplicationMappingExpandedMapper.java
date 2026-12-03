package com.wdkj.plugs.flowAnalysis.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.sflow.ApplicationMappingExpandedQuery;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import com.wdkj.plugs.model.po.sflow.ApplicationMappingExpanded;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/26
 * 描述：
 */
@Mapper
public interface IApplicationMappingExpandedMapper {

    /**
     * 新增记录
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int insert(@Param("record") ApplicationMappingExpanded domainEntity);


    void batchInsert(List<ApplicationMappingExpanded> mappingExpandeds);

    /**
     * 删除记录
     *
     * @param ids 主键集合
     * @return 操作成功记录数
     */
    int deleteByPrimaryKey(@Param("ids") List<String> ids);

    /**
     * 更新记录
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") ApplicationMappingExpanded domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 拨测任务导入数据记录表
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") ApplicationMappingExpanded domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    ApplicationMappingExpanded selectByPrimaryKey(@Param("id") String id);

    /**
     * 删除记录
     *
     * @param queryCondition 查询对象
     * @return 操作成功记录数
     */
    int deleteBySelective(@Param("record") ApplicationMappingExpandedQuery queryCondition);

    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") ApplicationMappingExpandedQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<ApplicationMappingExpanded> selectBySelective(@Param("record") ApplicationMappingExpandedQuery queryCondition, PageBounds pageBounds);
}
