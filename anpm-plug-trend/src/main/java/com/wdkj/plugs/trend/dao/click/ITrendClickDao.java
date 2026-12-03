package com.wdkj.plugs.trend.dao.click;

import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.po.RunTimeDataPo;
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
public interface ITrendClickDao {

    //获取节点对时延丢包总点数
    Long getNodesDelayAndLosePointCount(TrendQuery trendQuery);
    //获取节点趋势图
    List<VTrendDelayAndLosePointInfo> getNodesDelayAndLosePoints(TrendQuery trendQuery);
    //获取节点趋势图（小时粒度数据）
    List<VTrendDelayAndLosePointInfo> getNodesDelayAndLosePointsByHour(TrendQuery trendQuery);
    //获取链路时延总点数
    Long getLinkDelayPointCount(TrendQuery trendQuery);
    //获取链路时延信息
    List<VTrendPointInfo> getLinkDelayPoints(TrendQuery trendQuery);
    //获取链路丢包总点数
    Long getLinkLosePointCount(TrendQuery trendQuery);
    //获取链路丢包信息
    List<VTrendDelayAndLosePointInfo> getLinkLosePoints(TrendQuery trendQuery);
    //获取链路丢包信息（查找小时粒度）
    List<VTrendDelayAndLosePointInfo> getLinkLosePointsByHour(TrendQuery trendQuery);
    //获取流量总点数
    Long getDataPointCount(TrendQuery trendQuery);

    //获取流量数据
    List<VTrendDataPointInfo> getDataPoints(TrendQuery trendQuery);

    //获取小时点
    List<String> getHourPoint(@Param("trendQuery") TrendQuery trendQuery);


    List<VTrendGoodAndUsablePointInfo> getGoodUsablePointsDay(TrendQuery trendQuery);
    List<VTrendGoodAndUsablePointInfo> getGoodUsablePointsHour(TrendQuery trendQuery);

    List<VTrendGoodAndUsablePointInfo> getGoodUsablePointsHourTemp(TrendQuery trendQuery);

    List<VRunTime> getRunTime(@Param("trendQuery") TrendQuery trendQuery, @Param("queryType") Integer queryType);

    List<Map<String, Object>> getGoodUsablePointsHourNew(TrendQuery trendQuery);

    List<VRunTime> getRunTimeList(TrendQuery trendQuery);

    List<VSpecialFlowVo> getSpecialFlowTrend(TrendQuery trendRequestQuery);

    List<VRunTime> getOldRunTimeDataList(@Param("trendQuery")  TrendQuery trendQuery);

    List<VTrendGoodAndUsablePointInfo> getOldGoodUsablePointsHourTemp(@Param("trendQuery")  TrendQuery queryOld);
}
