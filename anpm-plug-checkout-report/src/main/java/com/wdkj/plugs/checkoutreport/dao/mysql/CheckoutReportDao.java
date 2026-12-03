package com.wdkj.plugs.checkoutreport.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.CheckoutReportQuery;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.bo.QualityReportStrategyConditionQuery;
import com.wdkj.plugs.model.po.CheckoutReport;
import com.wdkj.plugs.model.po.Industry;
import com.wdkj.plugs.model.po.QualityReport;
import com.wdkj.plugs.model.vo.CheckoutReportVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface CheckoutReportDao {

    PageList<CheckoutReportVo> getPageList(@Param("checkoutReportQuery") CheckoutReportQuery checkoutReportQuery, PageBounds pageBounds);

    void insert(CheckoutReport checkoutReport);

    Org getOrgById(@Param("orgId")Integer orgId);

    void deleteByIds(@Param("ids") List<Integer> ids);

    Map<String, Object> queryDataById(Integer id);

    CheckoutReportVo getCheckoutReportVoByIds(Integer id);
}