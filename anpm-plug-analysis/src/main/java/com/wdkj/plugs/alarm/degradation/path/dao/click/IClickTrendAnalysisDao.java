package com.wdkj.plugs.alarm.degradation.path.dao.click;


import com.wdkj.plugs.model.bo.GongHangIndexBo;
import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description:
 * Created by liupan ON 2021/4/1
 */
@Mapper
public interface IClickTrendAnalysisDao {


	List<VDelayAndLosePointInfo> getNodesDelayAndLosePoints(TrendRequestQuery trendRequestQuery);

	List<VPointInfo> getLinkLosePoints(TrendRequestQuery trendRequestQuery);

	Long getLinkLosePointCount(TrendRequestQuery trendRequestQuery);

	Long getLinkDelayPointCount(TrendRequestQuery trendRequestQuery);

	List<VPointInfo> getLinkDelayPoints(TrendRequestQuery trendRequestQuery);

	Long getHealthyDataPointCount(TrendRequestQuery trendRequestQuery);

	List<VDataPointInfo> getHealthyDataPoints(TrendRequestQuery trendRequestQuery);

	Long getDataPointCount(TrendRequestQuery trendRequestQuery);

	List<VDataPointInfo> getDataPoints(TrendRequestQuery trendRequestQuery);

	VData selectIndexLink(@Param("gongHangIndexBo")GongHangIndexBo queryParam);


    List<VSpecialFlowVo> getSpecialFlowTrend(TrendRequestQuery trendRequestQuery);

	Long getDataPointCount2(TrendQuery trendQuery);

	List<VTrendDataPointInfo> getDataPoints2(TrendQuery trendQuery);
}
