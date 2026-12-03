package com.wdkj.plugs.dashboard.dao.click;

import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.model.po.MonitorTaskDelayAndLoseInfo;
import com.wdkj.plugs.model.vo.VDelayAndLosePointInfo;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface IDashboardTargetMapper {


	List<Map<String, Object>> getDelay(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getLose(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>>  getSpecialUseRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSpecialFineRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getInSpeed(@Param("query") DashboardTargetQuery query);
	List<Map<String, Object>> getOutSpeed(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getInRateSpeed(@Param("query") DashboardTargetQuery query);
	List<Map<String, Object>> getOutRateSpeed(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSpecialInSpeed(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSpecialOutSpeed(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSpecialInRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSpecialOutRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSnmpUseRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getSnmpFineRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getPathDelay(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getPathLose(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getPathUseRate(@Param("query") DashboardTargetQuery query);

	List<Map<String, Object>> getPathFineRate(@Param("query") DashboardTargetQuery query);


	MonitorTaskDelayAndLoseInfo getDelayAndLoseRateByLinkId(@Param("tableName")String tableName,
															@Param("linkIds") List<Integer> linkIds,
															@Param("curIp") String curIp);


	@Deprecated
	Map<String, Object> getDelayTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getLoseTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object>  getSpecialUseRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getSpecialFineRateTarget(@Param("query") DashboardTargetQuery query);

	/*@Deprecated
	Map<String, Object> getInSpeedTarget(@Param("query") DashboardTargetQuery query,@Param("orgIds")List<Integer> orgIds,@Param("creatorId")Integer creatorId);*/

	/*@Deprecated
	Map<String, Object> getOutSpeedTarget(@Param("query") DashboardTargetQuery query,@Param("orgIds")List<Integer> orgIds,@Param("creatorId")Integer creatorId);*/

	@Deprecated
	Map<String, Object> getSpecialInRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getSpecialOutRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getSnmpUseRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getSnmpFineRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getPathDelayTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getPathLoseTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getPathUseRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getPathFineRateTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getSpecialInSpeedTarget(@Param("query") DashboardTargetQuery query);

	@Deprecated
	Map<String, Object> getSpecialOutSpeedTarget(@Param("query") DashboardTargetQuery query);

}