package com.wdkj.plugs.taskanalysis.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkPo;
import com.wdkj.plugs.model.po.route.EngineLinkRoutePo;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;


@Mapper
public interface ITaskAnalysisDao {

    /**
     * 获得所有任务数量
     * @param orgIds
     * @return
     */
    List<Integer> getTaskNumber(@Param("orgIds") List<Integer> orgIds, @Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);
    /**
     * 获取任务事件列表
     * @param taskEventListQuery
     * @return
     */
    @Deprecated
    List<VTaskEventInfo> getTaskEventList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery,@Param("type")Integer type, PageBounds pageBounds);

    List<VTaskEventInfo> getTaskEngineEventList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery,@Param("type")Integer type);
    List<VTaskEventInfo> getTaskEngineEventHistoryList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery,@Param("type")Integer type);

    List<SnmpRepeat> getSnmpReatInfo();

    List<SpecialData> getSpecialData(@Param("orgIds") List<Integer> orgIds);

    List<Map<String,String>> getDialConfig();

    LogEventRoute getTopologyByTracertId(@Param("tracertId")Integer tracertId);

    //查询节点名称
    List<BizIpRPort> getNodesName();

    @Deprecated
	PageList<VTaskEventInfo> getFaultTaskList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery, PageBounds pageBounds,
			@Param("startTime") long startTime,@Param("endTime") long endTime);

    Link getLinkById(@Param("linkId") Integer linkId);

    List<Map<String, String>> getTaskIdAndLink(@Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);

    List<Map<String, String>> getTaskIdAndLink2(@Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);

    List<Map<String, String>> getTaskIdAndLink2Temp(@Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery,@Param("startTimeQuery") Long startTimeQuery,@Param("endTimeQuery") Long endTimeQuery);

    List<Integer> getTaskNumberAll(@Param("orgIds") List<Integer> orgIds, @Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);

    Integer getTaskCount(@Param("orgIds") List<Integer> orgIds, @Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);

    @Deprecated
    String getDeviceName(@Param("sourceIp")String sourceIp, @Param("ip")String ip,@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    String getDestName(@Param("linkId") Integer linkId, @Param("ip") String ip,@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    String getDevName(@Param("ip") String ip,@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    List<TopoNameIp> getDestNameList(@Param("destIps") List<String> destIps,@Param("linkId")Integer linkId , @Param("orgIds") List<Integer> orgIds);

    @Deprecated
    List<TopoNameIp> getDevNameList(@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    List<VTaskEventInfo> getTaskAlarmEventList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery,@Param("type")Integer type, PageBounds pageBounds);


    List<VTaskEventInfo> getTaskEngineAlarmEventList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery,@Param("type")Integer type);
    List<VTaskEventInfo> getTaskEngineAlarmHistoryEventList(@Param("taskEventListQuery")TaskEventListQuery taskEventListQuery,@Param("type")Integer type);

    List<Device> findDevicesByIds(@Param("devIds")List<Integer> devIds);

    @Deprecated
    SnmpLinkCompletionData getSnmpLinkCompletionDataById(@Param("routeId")Integer routeId);


    List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

    List<VNodeQualityEventInfo> findAllAlarmEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

    /* 拓扑图 二层节点的查询 */
    List<EngineLinkRouteResultPo> queryEngineLinkRouteResultDataByRouteId(@Param("routeId") Integer routeId);

    @Deprecated
    List<EngineLinkRoutePo> queryEngineLinkRouteDataByLinkId(@Param("routeId") Integer routeId);

    List<EngineLinkPo> queryEngineLinkDataByLinkId(@Param("linkIdAll") List<Integer> linkIdAll);

    @Deprecated
    List<GroupTaskInfo> findGroupInfosByTaskIds(@Param("ids")List<Integer> ids);

    List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findEngineAlarmDeriveData(@Param("eventIds") List<Integer> eventIdAll );

    List<VNodeQualityEventInfo> findEngineAlarmDeriveDataTemp(@Param("eventIds") List<Integer> eventIdAll );

    List<VNodeQualityEventInfo> findHistoryEngineAlarmDeriveData(@Param("eventIds") List<Integer> eventIdAll);

    List<VNodeQualityEventInfo> findHistoryEngineAlarmDeriveDataTemp(@Param("eventIds") List<Integer> eventIdAll);

    List<VNodeQualityEventInfo> findEngineEventData(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findFaultEngineEventData(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryEngineEventData( @Param("taskIds") List<Integer> taskIds,@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findFaultHistoryEngineEventData(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<Device> finAllDeviceByOrgIds(@Param("orgIds")List<Integer> orgIds,@Param("ips") List<String> ips);

    List<Device> finAllDeviceByDevIds(@Param("devIds")List<Integer> devIds,@Param("ips")List<String> ips);

    String getPathDedicatedLineMatchRules();

    List<VTaskEventInfo> findDialTaskConfigTypesByTaskId(@Param("taskId")Integer taskId);

    List<VTaskEventInfo> findEngineRouteByTaskId(@Param("taskId")Integer taskId);

    List<ExtractDialQualityData> findEventExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<ExtractDialQualityData> findAlarmExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

}
