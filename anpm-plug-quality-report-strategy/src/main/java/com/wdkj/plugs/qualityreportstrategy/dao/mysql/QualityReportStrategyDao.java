package com.wdkj.plugs.qualityreportstrategy.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.EntoutMonitorGroupQuery;
import com.wdkj.plugs.model.bo.QualityReportStrategyQuery;
import com.wdkj.plugs.model.po.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface QualityReportStrategyDao {
    int deleteByPrimaryKey(@Param("ids")List<Integer> ids);

    PageList<QualityReportStrategy> getPageList(@Param("qualityReportStrategyQuery") QualityReportStrategyQuery qualityReportStrategyQuery, PageBounds pageBounds);

    int insert(QualityReportStrategy qualityReportStrategy);

    int updateByPrimaryKey(QualityReportStrategy qualityReportStrategy);
    int updateStatus(@Param("ids")List<Integer> ids,@Param("status")Integer status);
    int queryCountById(Integer id);
    int queryCountByOrgId(Integer orgId,Integer type);
    Map<String,Object> queryDataById(@Param("id")Integer id);

    Integer repeatCheck(@Param("id")Integer id, @Param("orgId") Integer orgId, @Param("name") String name);
    Integer checkExist(@Param("id")Integer id, @Param("orgId") Integer orgId);

    Integer checkStrategyByType(@Param("type")Integer type, @Param("orgId") Integer orgId, @Param("id")Integer id);

    Org getOrg(@Param("orgId") Integer orgId);

    Org getLevelOneFirst();

    Integer checkExistByOrgs(@Param("id")Integer id, @Param("orgIds")List<Integer> orgIds);
}