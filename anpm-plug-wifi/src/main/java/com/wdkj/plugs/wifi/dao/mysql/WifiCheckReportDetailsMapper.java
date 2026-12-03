package com.wdkj.plugs.wifi.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.model.po.SysCodeTable;
import com.wdkj.plugs.model.po.SysParamPO;
import com.wdkj.plugs.model.po.WifiCheckReportDetailsPO;
import com.wdkj.plugs.model.po.WifiCheckReportDetailsQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * wifi检测报告详情记录 Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2022-08-15
 */
@Mapper
public interface WifiCheckReportDetailsMapper {

    /**
     * 新增记录
     *
     * @param domainEntity wifi检测报告详情记录
     * @return 操作成功记录数
     */
    int insert(@Param("record") WifiCheckReportDetailsPO domainEntity);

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
     * @param domainEntity wifi检测报告详情记录
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") WifiCheckReportDetailsPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity wifi检测报告详情记录
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") WifiCheckReportDetailsPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    WifiCheckReportDetailsPO selectByPrimaryKey(@Param("id") Integer id);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    int countBySelective(@Param("record") WifiCheckReportDetailsQuery queryCondition);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<WifiCheckReportDetailsPO> selectBySelective(@Param("record") WifiCheckReportDetailsQuery queryCondition, PageBounds pageBounds);


    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    PageList<WifiCheckReportDetailsPO> selectExtDateBySelective(@Param("record") WifiCheckReportDetailsQuery queryCondition, PageBounds pageBounds);


    /**
     * 根据配置参数键值类别获取参数列表
     */
    List<DataTable> getParamListByKey(@Param("key") String key);

    /**
     * 根据配置参数键值类别获取参数列表
     */
    List<DataTable> getParamListByKeyEn(@Param("key") String key);


    SysParamPO getSysParam(@Param("apiKey") String paramKey);
}
