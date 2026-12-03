package com.wdkj.plugs.flowAnalysis.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.FlowAnalysisFlowQuery;
import com.wdkj.plugs.model.bo.FlowAnalysisQuery;
import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.po.SflowDevTrendMap;
import com.wdkj.plugs.model.po.sflow.ApplicationMappingExpanded;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2020/6/23.
 */
@Mapper
public interface FlowAnalysisClickDao {

    List<FlowAnalysisDevInfo> findFlowNumsGroupByDevId(FlowAnalysisQuery flowAnalysisQuery);

    List<FlowAnalysisDevInfo> findInterfaceNumsGroupByDevId(FlowAnalysisQuery flowAnalysisQuery);

    void deleteFlowAnalysisByDevIds(FlowAnalysisQuery flowAnalysisQuery);

    void deleteSflowDataApplyHourByDevIds(@Param("devIds")List<Integer> devIds,@Param("endTime")Long endTime);

    void deleteSflowDataApplyDayByDevIds(@Param("devIds")List<Integer> devIds,@Param("endTime")Long endTime);

    void deleteSflowDataIpHourByDevIds(@Param("devIds")List<Integer> devIds,@Param("endTime")Long endTime);

    void deleteSflowDataIpDayByDevIds(@Param("devIds")List<Integer> devIds,@Param("endTime")Long endTime);

    List<FlowInterfaceSpeedAndRate> findDevIdFlowByDevId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowInterfaceSpeedAndRate> findDevIdFlowHourByDevId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    FlowAnalysisFlowSummaryVo getDevTotalFlowVosByDevId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowInterfaceSpeedAndRate> findDevIdFlowByDevIdAndInterfaceId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowInterfaceSpeedAndRate> findDevIdFlowHourByDevIdAndInterfaceId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisApplyVo> getPageApplyList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<SflowDataVo> getApplyList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<SflowDataApply> findSflowDataApplyList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> getPageSourceList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> getPageDestList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> getPageDialogList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findApplyFlowSpendTrend(@Param("query")FlowAnalysisFlowQuery query,@Param("app")ApplicationMappingExpandedVo app);

    List<FlowAnalysisFlowVo> findApplyFlowSpendHourTrend(@Param("query")FlowAnalysisFlowQuery query,@Param("app")ApplicationMappingExpandedVo app);

    List<FlowAnalysisFlowVo> findSourceFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findSourceFlowSpendHourTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findDestFlowSpendTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findDestFlowSpendHourTrend(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findDialogFlowSpendTrend(@Param("query")FlowAnalysisFlowQuery query);

    List<FlowAnalysisFlowVo> findDialogFlowSpendHourTrend(@Param("query")FlowAnalysisFlowQuery query);

    List<FlowAnalysisInterfaceVo> findInterfaceGroupByDevId(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findOtherApplyFlowSpendTrend(@Param("query")FlowAnalysisFlowQuery query);

    List<FlowAnalysisApplyVo> getPageApplyOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisApplyVo> getPageApplyOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> getPageSourceOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> getPageSourceOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> getPageDestOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> getPageDestOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> getPageDialogOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> getPageDialogOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<SflowDataVo> getApplyOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<SflowDataVo> getApplyOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisApplyVo> getSflowDataApplyOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisApplyVo> getSflowDataApplyOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> findIpPageSourceOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> findIpPageSourceOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> findIpPageDestOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> findIpPageDestOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> findSflowDataIpList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> findSflowDataIpOldHourList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> findSflowDataIpOldDayList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisFlowVo> findOtherSflowDataApplyFlowSpendTrend(@Param("query")FlowAnalysisFlowQuery query);

    List<FlowAnalysisFlowVo> findOtherSflowDataApplyFlowSpendHourTrend(@Param("query")FlowAnalysisFlowQuery query);

    SflowDataVo getExistSflowDataApply(@Param("tableName")String tableName, @Param("deviceId")Integer deviceId, @Param("applyIds")List<String> applyIds);

    List<FlowAnalysisDialogVo> findSflowDataIpUnionList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> findSflowDataIpUnionListTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> findSflowDataIpTopList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDialogVo> findSflowDataIpTopListTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataIpTotal(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataIpTotalTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataIpTotalCount(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataIpTotalCountTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> findSflowDataSourceIpUnionList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> findSflowDataSourceIpUnionListTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> findSflowDataSourceIpTopList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisSourceVo> findSflowDataSourceIpTopListTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataSourceIpTotal(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataSourceIpTotalTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataSourceIpTotalCount(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataSourceIpTotalCountTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> findSflowDataDestIpUnionList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> findSflowDataDestIpUnionListTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> findSflowDataDestIpTopList(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    List<FlowAnalysisDestVo> findSflowDataDestIpTopListTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataDestIpTotal(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataDestIpTotalTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataDestIpTotalCount(FlowAnalysisFlowQuery flowAnalysisFlowQuery);

    Double findSflowDataDestIpTotalCountTemp(FlowAnalysisFlowQuery flowAnalysisFlowQuery);
}
