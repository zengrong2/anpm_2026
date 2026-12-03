package com.wdkj.plugs.alarm.degradation.path.dao.mysql;

import com.wdkj.plugs.model.bo.GenerateReportQuery;
import com.wdkj.plugs.model.bo.analysis.*;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;
import java.util.List;

@Mapper
@Repository
public interface GenerateReportMapper {

    List<AlarmCountData> getAlarmCount(GenerateReportQuery query, List<Integer> alarmTypeList,List<Integer> idList,Integer dataType);

    Integer getAllAlarmCount(GenerateReportQuery query, List<Integer> alarmTypeList,Integer dataType,List<Integer> taskIds);

    List<ReportTaskData> getDialTaskData(GenerateReportQuery query,List<Integer> idList);

    List<ReportTaskData> getSpecialData(GenerateReportQuery query,List<Integer> idList);

    List<ReportTaskData> getRepeatData(GenerateReportQuery query,List<Integer> idList);

    String getOrgName(Integer orgId);

    Integer getTaskCount(List<Integer> orgIds,List<Integer> groupIds);

    Integer getRepeatCount(List<Integer> orgIds);

    Integer getSpecialCount(List<Integer> orgIds);

    List<DialTaskInfoData> getDialTaskInfo(List<Integer> orgIds,List<Integer> groupIds);

    List<SpecialTaskInfoData> getSpecialTaskInfo(List<Integer> orgIds);

    List<WifiInfoData> getWifiInfo(List<Integer> orgIds);

    List<FlowAlarmData> getFlowAlarmList(@Param("query") GenerateReportQuery query,
                                         @Param("specialIds")  List<Integer> specialIds,
                                         @Param("orgIds") List<Integer> orgIds);

    List<RunTimeDataPo> getRunTimeDataList(GenerateReportQuery query, Integer type,List<Integer> taskIds);

    List<RepeatTaskInfoData> getRepeatTaskInfo(List<Integer> orgIds);

    List<GroupIdData> getDialGroupIdList(GenerateReportQuery query,List<Integer> taskIds,List<Integer> groupIds);

    List<GroupIdData> getRepeatGroupIdList(GenerateReportQuery query,List<Integer> taskIds,List<Integer> groupIds);

    List<GroupIdData> getSpecialGroupIdList(GenerateReportQuery query);

    List<AlarmData> getAlarmDataList(GenerateReportQuery query);

    List<TaskInfoData> getTaskInfoList(List<Integer> taskIds);

    String getEventRoutePath(Integer alarmId);

    Integer getAlarmCountByTask(Integer taskId, Integer taskType, Integer alarmType ,GenerateReportQuery query);

	void updateReportPath(Integer recordId, String path);

    void updateReportStatus(Integer status, Integer recordId,String failInfo);

    List<Integer> getTaskIdList(List<Integer> orgIds, List<Integer> groupIds);

    List<Integer> getRepeatIdList(List<Integer> orgIds);

    List<Integer> getSpecialIdList(List<Integer> orgIds);

	List<Integer> getLinkIdList(List<Integer> routeIds);

    List<Integer> getRouteIdList(List<Integer> taskIds);

	List<VNodeQualityEventInfo> findAllAlarmEngineEventByIds( long startTime, long endTime);

	String selectLinkIp(Integer linkId);

	String getAlarmIp(Integer eventId);

	String findGatherCodeBy(Integer taskId);

    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(Integer routeId);

    List<Device> findDevicesByIds(List<Integer> devIds);

    String getAlarmPreIp(Integer eventId);

    List<Integer> getGroupIds(List<Integer> orgIds);

    List<String> getSpecialIpList(Integer routeId);

	Integer queryLinkId(Integer routeId, String alarmIp);

	List<RepeatIdData> getRepeatGroupInfo(List<Integer> taskIds);

	String getGroupName(Integer groupId);

	void updateTime(Integer time, Integer recordId);

    Integer getRouteIdByEventId(@Param("eventId") Integer eventId);
}
