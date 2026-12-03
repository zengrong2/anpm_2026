package com.wdkj.plugs.qualityreport.dao.mysql;

import com.wdkj.plugs.model.po.WifiCheckReportImagePO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * wifi检测报告图片记录 Mapper 持久化接口
 *
 * @author qiDing
 * @since 2022-05-30
 */
@Mapper
public interface WifiCheckReportImageMapper {

    /**
     * 新增记录
     *
     * @param domainEntity wifi检测报告图片记录
     * @return 操作成功记录数
     */
    int insert(@Param("record") WifiCheckReportImagePO domainEntity);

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
     * @param domainEntity wifi检测报告图片记录
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(@Param("record") WifiCheckReportImagePO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity wifi检测报告图片记录
     * @return 操作成功记录数
     */
    int updateByPrimaryKeyBySelective(@Param("record") WifiCheckReportImagePO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    WifiCheckReportImagePO selectByPrimaryKey(@Param("id") Integer id);

    /**
     * 查询单个记录
     *
     * @param fileName 文件名称
     * @return 消息模板持久化对象
     */
    WifiCheckReportImagePO selectByPrimaryByFileName(@Param("fileName") String fileName);

}
