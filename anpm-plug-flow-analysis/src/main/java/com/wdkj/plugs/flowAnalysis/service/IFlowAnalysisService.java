package com.wdkj.plugs.flowAnalysis.service;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.FlowAnalysisFlowQuery;
import com.wdkj.plugs.model.bo.FlowAnalysisQuery;
import com.wdkj.plugs.model.vo.*;

import java.text.ParseException;
import java.util.List;
import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
public interface IFlowAnalysisService {

    Map<String, Object> getPageList(FlowAnalysisQuery flowAnalysisQuery);

    Result<?> delete(String deviceIds);

    FlowAnalysisFlowStatisticsVo findFlowanalysisByDevIdAndInterfaceId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Map<String, Object> getPageApplyList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException;

    Map<String, Object> getPageSourceList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException;

    Map<String, Object> getPageDestList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException;

    Map<String, Object> getPageDialogList(FlowAnalysisFlowQuery flowAnalysisFlowQuery) throws ParseException;

    FlowAnalysisTrendVo findApplyFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    FlowAnalysisTrendVo findSourceFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    FlowAnalysisTrendVo findDestFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    FlowAnalysisTrendVo findDialogFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDeviceVo> findDeviceList(FlowAnalysisQuery flowAnalysisQuery);

    List<FlowAnalysisInterfaceVo> findDeviceInterfaceList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Result<?> checkParameter(FlowAnalysisFlowQuery flowAnalysisFlowQuery, User user);
}
