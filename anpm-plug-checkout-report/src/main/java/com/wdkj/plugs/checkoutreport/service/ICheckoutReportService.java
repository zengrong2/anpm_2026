package com.wdkj.plugs.checkoutreport.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.CheckoutReportQuery;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.po.CheckoutReport;
import com.wdkj.plugs.model.po.QualityReport;
import com.wdkj.plugs.model.vo.CheckoutReportVo;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
public interface ICheckoutReportService {


    /**
     * 质量检测报告列表
     *
     * @return 操作记录数
     */
    PageList<CheckoutReportVo> getPageList(User user, CheckoutReportQuery checkoutReportQuery, Integer pageNo, Integer pageSize);


    Result<?> insert(HttpServletRequest request,CheckoutReport checkoutReport, List<Integer> orgIds);

    Result<?> checkParam(CheckoutReport checkoutReport);

    Map<String, Object> queryDataById(Integer id);

    Result<?> delete(String ids, User user);

    CheckoutReportVo getCheckoutReportVoByIds(Integer id);
}
