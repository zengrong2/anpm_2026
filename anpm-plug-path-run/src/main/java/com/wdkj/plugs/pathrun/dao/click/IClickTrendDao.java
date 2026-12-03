package com.wdkj.plugs.pathrun.dao.click;


import java.util.List;

import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wdkj.plugs.model.bo.GongHangIndexBo;
import com.wdkj.plugs.model.bo.TrendRequestQuery;

/**
 * Description:
 * Created by liupan ON 2021/4/1
 */
@Mapper
public interface IClickTrendDao {


	Long getNodesDelayAndLosePointCount(TrendRequestQuery trendRequestQuery);

	List<VDelayAndLosePointInfo> getNodesDelayAndLosePoints(TrendRequestQuery trendRequestQuery);

	List<VPointInfo> getLinkLosePoints(TrendRequestQuery trendRequestQuery);

	Long getLinkLosePointCount(TrendRequestQuery trendRequestQuery);

	Long getLinkDelayPointCount(TrendRequestQuery trendRequestQuery);

	List<VPointInfo> getLinkDelayPoints(TrendRequestQuery trendRequestQuery);

	/*Long getHealthyDataPointCount(TrendRequestQuery trendRequestQuery);*/

	/*List<VDataPointInfo> getHealthyDataPoints(TrendRequestQuery trendRequestQuery);*/

	/*Long getDataPointCount(TrendRequestQuery trendRequestQuery);*/

	/*List<VDataPointInfo> getDataPoints(TrendRequestQuery trendRequestQuery);*/

	VData selectIndexLink(@Param("gongHangIndexBo")GongHangIndexBo queryParam);


	List<VData> selectIndexLinkByLinkId(@Param("gongHangIndexBo") GongHangIndexBo queryParam);


    List<VSpecialFlowVo> getSpecialFlowTrend(TrendRequestQuery trendRequestQuery);
}
