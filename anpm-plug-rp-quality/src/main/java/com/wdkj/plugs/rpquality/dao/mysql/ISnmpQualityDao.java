package com.wdkj.plugs.rpquality.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Mapper
public interface ISnmpQualityDao {

	int selectLinkDetailTotal(Integer page_no, Integer page_size, SnmpQualityQuery snmpQualityQuery);

	List<VSnmpQualityInfo> selectLinkCount(Integer linkId, String startTime);

	List<Integer> selectTotal(SnmpQualityQuery snmpQualityQuery);

	/**
	 * 查询筛选条件的链路
	 */
	List<LinkInfo> getLinkInfos(SnmpQualityQuery snmpQualityQuery);

	/**
	 * 查询所有筛选链路的时延劣化记录
	 */
	List<VSnmpDegradationTOPN> getDegraList(@Param("linkIds") String linkIds, @Param("startTime") String startTime, @Param("endTime") String endTime);

	/**
	 * 查询所有筛选链路的丢包劣化记录
	 */
	List<VSnmpDegradationTOPN> getLossList(@Param("linkIds") String linkIds, @Param("startTime") String startTime, @Param("endTime") String endTime);

	/**
	 * 查询所有筛选链路的中断统计
	 */
	ArrayList<VSnmpBrokenTOPN> getBrokenList(@Param("linkIds") String linkIds, @Param("startTime") String startTime, @Param("endTime") String endTime);

	/**
	 * 4.查询链路统计的数据
	 * @return
	 */
	List<VSnmpQualityInfo> getSnmpStatisticList(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery, PageBounds pageBounds);


	/**
	 * 5.查询当前链路ID的事件列表
	 */
	@Deprecated
	PageList<VSnmpEventInfo> getEventInfos(PageBounds pageBounds,@Param("taskId") String taskId, @Param("startTime") String startTime,
										   @Param("endTime") String endTime, @Param("userId") Integer userId,@Param("query") SnmpQualityQuery snmpQualityQuery);


	List<VSnmpEventInfo> getEngineEventInfos(@Param("taskId") String taskId, @Param("startTime") String startTime,
											 @Param("endTime") String endTime, @Param("userId") Integer userId,@Param("query") SnmpQualityQuery snmpQualityQuery);


	List<VSnmpEventInfo> getEngineEventHistoryInfos(@Param("taskId") String taskId, @Param("startTime") String startTime,
										   @Param("endTime") String endTime, @Param("userId") Integer userId,@Param("query") SnmpQualityQuery snmpQualityQuery);




	@Deprecated
	PageList<VSnmpEventInfo> getEventInfosFault(PageBounds pageBounds,@Param("taskId") String taskId, @Param("startTime") String startTime,
										   @Param("endTime") String endTime, @Param("userId") Integer userId,@Param("query") SnmpQualityQuery snmpQualityQuery);


	List<VSnmpEventInfo> getEventInfosByEngineAlarm(@Param("taskId") String taskId, @Param("startTime") String startTime,
												@Param("endTime") String endTime, @Param("userId") Integer userId,@Param("query") SnmpQualityQuery snmpQualityQuery);

	List<VSnmpEventInfo> getEventInfosByEngineAlarmHistory(@Param("taskId") String taskId, @Param("startTime") String startTime,
												@Param("endTime") String endTime, @Param("userId") Integer userId,@Param("query") SnmpQualityQuery snmpQualityQuery);

	/**
	 * 5.1获取链路的总事件条数
	 * @return
	 */
	int getEventInfoTotal(@Param("linkId") String linkId, @Param("startTime") String startTime, @Param("endTime") String endTime, @Param("userId") Integer userId);

	/**
	 * 6. 查询链路事件详情
	 * @return
	 */
	VSnmpLinkDetail selectLinkDetails(@Param("linkId") String linkId, @Param("startEnvetTime") String startEventTime, @Param("endEnvetTime") String endEventTime);

	/**
	 * 6. 查询链路事件详情
	 * @return
	 */
	List<VSnmpLinkDetail> selectLinkDetailsList(@Param("linkId") String linkId, @Param("startEnvetTime") String startEventTime, @Param("endEnvetTime") String endEventTime);

	int getLinkCountDataTotal(@Param("linkIds") String linkIds, @Param("startTime") String startTime, @Param("endTime") String endTime);


	//获取中断top数据
	List<VSnmpBrokenTOPN> getBrokenTopInfo(@Param("snmpQualityQuery") SnmpQualityQuery snmpQualityQuery);

	//获取中断top数据
	List<VSnmpDegradationTOPN> getDegradationTopInfo(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	//获取top中继信息
	List<SnmpRepeat> getSnmpLinkInfo(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	Integer getSnmpTotalNum(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	Integer getSnmpBrokenNum(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	Integer getSnmpDegradationNum(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	Integer getSnmpErrorNum(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);


    List<VSnmpBrokenTOPN> getFaultBrokenTop(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	List<VSnmpDegradationTOPN> getFaultDegradationTop(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	List<VSnmpQualityInfo> getFaultSnmpStatisticList(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery, PageBounds pageBounds);

	PageList<VSnmpEventInfo> getFaultEventInfos(PageBounds pageBounds,
											@Param("linkId") String linkId, @Param("startTime") String startTime, @Param("endTime") String endTime,  @Param("userId") Integer userId);

	List<Integer> getSnmpNumber(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	@Deprecated
	List<Map<String, Object>> getSnmpAndLink(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	List<Map<String, Object>> getSnmpAndLink2(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

    List<Map<String, Object>> getSnmpAndLink2Temp(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	List<Integer> getSnmpNumberByDate(@Param("snmpQualityQuery")SnmpQualityQuery snmpQualityQuery);

	List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

	List<VNodeQualityEventInfo> findAllAlarmEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

	List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

	List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

	List<VNodeQualityEventInfo> findEngineEventData(@Param("taskIds")List<Integer> taskIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

	List<VNodeQualityEventInfo> findHistoryEngineEventData(@Param("taskIds")List<Integer> taskIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

	List<VNodeQualityEventInfo> findEngineAlarmDeriveData(@Param("eventIds")List<Integer> eventIds);

	List<VNodeQualityEventInfo> findHistoryEngineAlarmDeriveData(@Param("eventIds")List<Integer> eventIds);


	List<VNodeQualityEventInfo> findEngineAlarmDeriveDataByEventStr(@Param("eventIds") String eventIds);

	List<VNodeQualityEventInfo> findHistoryEngineAlarmDeriveDataByEventStr(@Param("eventIds") String  eventIds);

	List<RunTimeDataPo> getRunTimeDataList(@Param("startTime") Long startTime,
										   @Param("endTime") Long endTime,
										   @Param("type") Integer type,
										   @Param("taskIds") List<Integer> taskIds);

	List<OrgVo> findSysOrgByOrgIds(@Param("orgIds")List<Integer> orgIds);

	List<EngineRoute> queryEngineRoutes(@Param("bizDataIds")List<Integer> bizDataIds);

    List<ExtractDialQualityData> findEventExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<ExtractDialQualityData> findAlarmExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);
}
