package com.wdkj.plugs.qualityreportstrategy.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.QualityReportStrategyQuery;
import com.wdkj.plugs.model.po.QualityReportStrategy;

import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/5/20
 */
public interface IQualityReportStrategyService {


    /**
     * 监测节点组管理列表
     *
     * @return 操作记录数
     */
    PageList<QualityReportStrategy> getPageList(User user, QualityReportStrategyQuery qualityReportStrategyQuery, Integer pageNo, Integer pageSize);

    /**
     * 新增数据
     */
    Result<?> insert(QualityReportStrategy qualityReportStrategy);

    /**
     * 修改数据
     */
    Result<?> update(QualityReportStrategy qualityReportStrategy);

    /**
     * 启动或暂停
     */
    Result<?> updateStatus(String ids, Integer status);

    /**
     * 查询详情
     */
    Map<String, Object> queryDataById(Integer id);

    /**
     * 删除数据
     */
    Result<?> delete(String ids, User user);

    /**
     * 参数校验
     */
    Result<?> checkParam(QualityReportStrategy qualityReportStrategy);

    /**
     * 报告提供者名称
     */
    String getProviderName(Integer orgId);


    void saveQualityReportStrategyCondition(QualityReportStrategy qualityReportStrategy);
}
