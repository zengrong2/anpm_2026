package com.wdkj.plugs.qualityreportstrategy.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.QualityReportStrategyConditionQuery;
import com.wdkj.plugs.model.po.QualityReportStrategyConditionPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 质量检测报告条件配置表 Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-07-28
 */
@Mapper
public interface QualityReportStrategyConditionMapper {

    /**
     * 新增记录
     *
     * @param domainEntity 质量检测报告条件配置表
     * @return 操作成功记录数
     */
    int insert(@Param("record") QualityReportStrategyConditionPO domainEntity);

    void batchSave(List<QualityReportStrategyConditionPO> lists);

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
     * @param domainEntity 质量检测报告条件配置表
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") QualityReportStrategyConditionPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 质量检测报告条件配置表
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") QualityReportStrategyConditionPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    QualityReportStrategyConditionPO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") QualityReportStrategyConditionQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<QualityReportStrategyConditionPO> selectBySelective(@Param("record") QualityReportStrategyConditionQuery queryCondition, PageBounds pageBounds);


    List<QualityReportStrategyConditionPO> list(@Param("record") QualityReportStrategyConditionQuery queryCondition);

    /**
     * 删除记录
     *
     * @param queryCondition 查询对象
     * @return 操作成功记录数
     */
    int deleteBySelective(@Param("record") QualityReportStrategyConditionQuery queryCondition);

}
