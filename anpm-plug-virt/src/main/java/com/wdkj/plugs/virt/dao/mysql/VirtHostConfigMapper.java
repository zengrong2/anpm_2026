package com.wdkj.plugs.virt.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.VirtHostCollectDataQuery;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.to.VirtHostInfoResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 虚拟机配置 Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-11-28
 */
@Mapper
public interface VirtHostConfigMapper {

    /**
     * 新增记录
     *
     * @param domainEntity 虚拟机配置
     * @return 操作成功记录数
     */
    int insert(@Param("record") VirtHostConfigPO domainEntity);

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
     * @param domainEntity 虚拟机配置
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") VirtHostConfigPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 虚拟机配置
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") VirtHostConfigPO domainEntity);


    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity 虚拟机配置
     * @return 操作成功记录数
     */
    int updateBySelective(@Param("entity") VirtHostConfigPO domainEntity, @Param("record") VirtHostConfigQuery queryCondition);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    VirtHostConfigPO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") VirtHostConfigQuery queryCondition);

    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    List<VirtHostConfigPO> listBySelective(@Param("record") VirtHostConfigQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<VirtHostConfigPO> selectBySelective(@Param("record") VirtHostConfigQuery queryCondition, PageBounds pageBounds);


    List<SysGether> queryGetherAll();

    List<SysGether> getSnmpListByAuthorizedOrgId(@Param("orgId") Integer orgId);

    List<SysGether> getProbeListByAuthorizedOrgId(@Param("orgId") Integer orgId);

    List<VirtHostInfoResult> queryHostInfoByHostId(@Param("taskIds") List<Integer> taskIds);

    List<Integer> getProbeListByNames(@Param("name") String keyWords);

    List<VirtHostConfigPO> selectHostConfigs(@Param("query")VirtHostCollectDataQuery query);

	List<VirtHostConfigPO> selectByIds(List<Integer> ids);

    List<VirtHostConfigPO> findVirtHostConfigPOByIds(@Param("ids") List<Integer> ids);
}
