package com.wdkj.plugs.qualityreport.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.po.Industry;
import com.wdkj.plugs.model.po.QualityReport;
import com.wdkj.plugs.model.po.QualityReportStrategy;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface QualityReportDao {

    PageList<QualityReport> getPageList(@Param("qualityReportQuery") QualityReportQuery qualityReportQuery, PageBounds pageBounds);


    /*Map<String, Object> getEntoutReport(@Param("qualityReportQuery") QualityReportQuery qualityReportQuery);*/

    /*Map<String, Object> getEntinReport(@Param("qualityReportQuery") QualityReportQuery qualityReportQuery);*/

    /**
     * 根据报告CODE查询内网报告内容
     */
    Map<String, Object> getIntranetReportContent(@Param("reportCode") String reportCode);
    /**
     * 根据报告CODE查询专线报告内容
     */
    Map<String, Object> getSpecialReportContent(@Param("reportCode") String reportCode);

    /**
     * 根据报告CODE查询中继报告内容
     */
    Map<String, Object> getRepeatReportContent(@Param("reportCode") String reportCode);

    /**
     * 根据报告CODE查询WIFI报告内容
     */
    Map<String, Object> getWiFiReportContent(@Param("reportCode") String reportCode);

    /**
     * 根据报告CODE查询主报告内容
     */
    Map<String, Object> getMainReportContent(@Param("reportCode") String reportCode);

    /**
     * 根据报告CODE查询首页报告内容
     */
    Map<String, Object> getFirstReportContent(@Param("reportCode") String reportCode);

    Industry getIndustryByOrgId(@Param("orgId")Integer orgId);

    List<QualityReportStrategy> queryReportStrategy(@Param("stragetyIds")List<Integer> stragetyIds);

    void deleteByIds(@Param("ids") List<Integer> ids);

    List<Integer> selectReportStrategyByCustomReport(@Param("ids") List<Integer> ids);

    void updateReportStrategyByReportStatus(@Param("ids") List<Integer> reportStrategyIds);
}