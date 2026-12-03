package com.wdkj.plugs.specquality.dao.click;


import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 专线质差分析趋势图
 *
 * @author WuJuncheng
 * @date 2021/08/05
 */
@Mapper
public interface ISpecqualityTrendClickDao {
	/**
	 * 节点对丢包率与时延
	 * @param trendRequestQuery 查询参数
	 */
	Long getNodesDelayAndLosePointCount(TrendRequestQuery trendRequestQuery);

	/**
	 * 节点对丢包率与时延
	 * @param trendRequestQuery 查询参数
	 */
	List<VDelayAndLosePointInfo> getNodesDelayAndLosePoints(TrendRequestQuery trendRequestQuery);

	/**
	 * 链路丢包趋势
	 * @param trendRequestQuery 查询参数
	 */
	List<VPointInfo> getLinkLosePoints(TrendRequestQuery trendRequestQuery);

	/**
	 * 链路丢包趋势点数
	 * @param trendRequestQuery 查询参数
	 */
	Long getLinkLosePointCount(TrendRequestQuery trendRequestQuery);

	/**
	 * 获取链路时延
	 * @param trendRequestQuery 查询参数
	 */
	Long getLinkDelayPointCount(TrendRequestQuery trendRequestQuery);

	/**
	 * 获取链路时延
	 * @param trendRequestQuery 查询参数
	 */
	List<VPointInfo> getLinkDelayPoints(TrendRequestQuery trendRequestQuery);

	/**
	 * 流量总点数
	 * @param trendRequestQuery 查询参数
	 */
	/*Long getHealthyDataPointCount(TrendRequestQuery trendRequestQuery);*/

	/**
	 * 流量数据
	 */
	/*List<VDataPointInfo> getHealthyDataPoints(TrendRequestQuery trendRequestQuery);*/

    List<String> getSpecialDataTime(Map<String, Object> map);

	List<VRunTime> getSpecialRunDataTime(@Param("query") SpecialIndexQuery query);

	List<VSpecialFaultTime> getSpecialGoodUsable(@Param("query") SpecialIndexQuery query);

	List<VSpecialFaultTime> getSpecialFaultTime(Map<String, Object> map);

	List<VRunTime> getOldRunTimeDataList(@Param("query") SpecialIndexQuery queryOld);

	List<VSpecialFaultTime> getOldGoodUsablePointsHourTemp(@Param("query") SpecialIndexQuery queryOld);
}
