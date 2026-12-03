package com.wdkj.plugs.qualityreport.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.po.QualityReport;

import java.util.List;
import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
public interface IQualityReportService {


    /**
     * 质量检测报告列表
     *
     * @return 操作记录数
     */
    PageList<QualityReport> getPageList(User user,QualityReportQuery qualityReportQuery, Integer pageNo, Integer pageSize);

    /*Map<String, Object> getEntoutReport(QualityReportQuery qualityReportQuery);

    Map<String, Object> getEntinReport(QualityReportQuery qualityReportQuery);*/

    Map<String, Object> getIntranetReport(String reportCode);

    Map<String, Object> getSpecialReport(String reportCode);

    Map<String, Object> getRepeatReport(String reportCode);

    Map<String, Object> getWiFiReport(String reportCode);

    Map<String, Object> getMainReport(String reportCode);

    Map<String, Object> getFirstReport(String reportCode);

    void delete(List<Integer> ids);
}
