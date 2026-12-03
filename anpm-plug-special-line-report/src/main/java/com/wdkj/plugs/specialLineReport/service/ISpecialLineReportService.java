package com.wdkj.plugs.specialLineReport.service;


import com.fasterxml.jackson.core.JsonProcessingException;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.bo.SpecialLineReportQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.vo.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
public interface ISpecialLineReportService {


    PageList<SpecialLineReportVo> getPageList(SpecialLineReportQuery iconManageQuery);

    Result<?> checkParam(SpecialLineReport specialLineReport);

    Result<?> checkQuarterlyInspectionStatisticsParam(SpecialLineReport specialLineReport);

    Result<?> checkLowOverLimitParam(SpecialLineReport specialLineReport);

    Result<?> checkMonitoringReportParam(SpecialLineReport specialLineReport);

    Result<?> insert(SpecialLineReport specialLineReport,List<Integer> orgIds,HttpServletRequest request);

    Result<?> delete(String ids);

    List<SpecialLineReportVo> findProgressBarlist(SpecialLineReportQuery specialLineReportQuery);

    Result<?> checkSpecialLineReportQueryParam(SpecialLineReportQuery specialLineReportQuery);
}
