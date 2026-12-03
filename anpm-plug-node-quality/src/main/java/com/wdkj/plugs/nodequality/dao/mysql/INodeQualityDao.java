package com.wdkj.plugs.nodequality.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;


@Mapper
public interface INodeQualityDao {

    /**
     * 获得所有任务数量
     *
     * @param orgIds
     * @return
     */
    @Deprecated
    List<Integer> getTaskNumber(@Param("orgIds") List<Integer> orgIds, @Param("nodeQualityQuery") NodeQualityQuery nodeQualityQuery);

    /**
     * 获取任务事件列表
     *
     * @param nodeQualityEventListQuery
     * @return
     */
    /*List<VNodeQualityEventInfo> getTaskEventList(@Param("nodeQualityEventListQuery")NodeQualityEventListQuery nodeQualityEventListQuery,
                                                 @Param("type")Integer type, PageBounds pageBounds,@Param("beokenIds")List<Integer> beokenIds,
                                                 @Param("degradationIds")List<Integer> degradationIds,@Param("loseIds")List<Integer> loseIds,
                                                 @Param("beokenType")Integer beokenType,@Param("degradationType")Integer degradationType,@Param("loseType")Integer loseType);*/
    @Deprecated
    List<VNodeQualityEventInfo> getTaskEventList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                 @Param("type") Integer type, @Param("eventIds") List<String> eventIds,
                                                 @Param("beokenType") Integer beokenType, @Param("degradationType") Integer degradationType, @Param("loseType") Integer loseType);


    List<VNodeQualityEventInfo> getTaskEngineEventList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                       @Param("type") Integer type, @Param("eventIds") List<String> eventIds,
                                                       @Param("beokenType") Integer beokenType, @Param("degradationType") Integer degradationType, @Param("loseType") Integer loseType);

    List<VNodeQualityEventInfo> getTaskEngineEventHistoryList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                              @Param("type") Integer type, @Param("eventIds") List<String> eventIds,
                                                              @Param("beokenType") Integer beokenType, @Param("degradationType") Integer degradationType, @Param("loseType") Integer loseType);


    @Deprecated
    List<VNodeQualityEventInfo> getTaskAlarmtList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                  @Param("type") Integer type, @Param("alarmtIds") List<String> alarmtIds,
                                                  @Param("beokenType") Integer beokenType, @Param("degradationType") Integer degradationType, @Param("loseType") Integer loseType);

    List<VNodeQualityEventInfo> getTaskEngineAlarmtList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                        @Param("type") Integer type, @Param("alarmtIds") List<Integer> alarmtIds,
                                                        @Param("beokenType") Integer beokenType, @Param("degradationType") Integer degradationType, @Param("loseType") Integer loseType);


    List<VNodeQualityEventInfo> getTaskEngineAlarmtHistoryList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                               @Param("type") Integer type, @Param("alarmtIds") List<Integer> alarmtIds,
                                                               @Param("beokenType") Integer beokenType, @Param("degradationType") Integer degradationType, @Param("loseType") Integer loseType);

    List<SnmpRepeat> getSnmpReatInfo();

    List<SpecialData> getSpecialData();

    List<Map<String, String>> getDialConfig();

    LogEventRoute getTopologyByTracertId(@Param("tracertId") Integer tracertId);

    //查询节点名称
    List<BizIpRPort> getNodesName();


    @Deprecated
    PageList<VTaskEventInfo> getFaultTaskList(@Param("taskEventListQuery") TaskEventListQuery taskEventListQuery, PageBounds pageBounds,
                                              @Param("startTime") long startTime, @Param("endTime") long endTime);

    Link getLinkById(@Param("linkId") Integer linkId);

    @Deprecated
    List<Map<String, String>> getTaskIdAndLink(@Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);

    @Deprecated
    List<Map<String, String>> getTaskIdAndLink2(@Param("taskAnalysisQuery") TaskAnalysisQuery taskAnalysisQuery);

    Integer getTaskNumberAll(@Param("orgIds") List<Integer> orgIds, @Param("taskIds") List<Integer> taskIds);

    @Deprecated
    List<Integer> getTaskIds(@Param("orgIds") List<Integer> orgIds);

    List<EngineLinkVo> findEngineLinkByLinkIds(@Param("routeIds") List<String> routeIds);

    List<EngineLinkVo> findEngineLinkByLinkIdsOptimize(@Param("linkIds") List<Integer> linkIds);

    @Deprecated
    List<EngineLinkVo> findEngineLink();

    @Deprecated
    List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("eventIds") List<String> eventIds, @Param("startTime") String startTime, @Param("endTime") String endTime);

    @Deprecated
    List<VNodeQualityEventInfo> findAllAlarmEngineEventByIds(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findAllEventRealTimeAndHistoryByTime(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findAllEventRealTimeByTime(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findAllEventHistoryByTime(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findAllAlarmRealTimeAndHistoryByTime(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findAllAlarmRealTimeByTime(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<Map<String, Object>> findAllAlarmRealTimeByTimeMap(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findAllAlarmHistoryByTime(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<Map<String, Object>> findAllAlarmHistoryByTimeMap(@Param("alarmtIds") List<String> alarmtIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<Integer> findTaskIdsByOrgIds(@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    List<Integer> getAllEventIds(NodeQualityListQuery nodeQualityListQuery);

    @Deprecated
    List<Integer> getAllAlarmIds(NodeQualityListQuery nodeQualityListQuery);

    List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityAlarmEventInfo> findEngineAlarmDeriveData(@Param("eventIds") List<Integer> eventIds);

    List<VNodeQualityAlarmEventInfo> findHistoryEngineAlarmDeriveData(@Param("eventIds") List<Integer> eventIds);

    List<VNodeQualityEventInfo> findEngineEventData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryEngineEventData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    @Deprecated
    List<VLinkEventIdsInfo> getLinkEventIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkRealTimeEventIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkHistoryEventIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkEngineEventIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkEngineEventHistoryIdList(NodeQualityListQuery nodeQualityListQuery);

    List<Map<String, Object>> getLinkEngineEventIdListMap(NodeQualityListQuery nodeQualityListQuery);

    List<Map<String, Object>> getLinkEngineEventHistoryIdListMap(NodeQualityListQuery nodeQualityListQuery);


    @Deprecated
    List<VLinkEventIdsInfo> getLinkAlarmIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkRealTimeAlarmIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkHistoryAlarmIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkEngineAlarmIdList(NodeQualityListQuery nodeQualityListQuery);

    List<VLinkEventIdsInfo> getLinkEngineAlarmHistoryIdList(NodeQualityListQuery nodeQualityListQuery);

    List<Map<String, Object>> getLinkEngineAlarmIdListMap(NodeQualityListQuery nodeQualityListQuery);

    List<Map<String, Object>> getLinkEngineAlarmHistoryIdListMap(NodeQualityListQuery nodeQualityListQuery);

    String findEngineAlarmDeriveDataStr(@Param("eventIds") List<Integer> eventIdAll);

    String findHistoryEngineAlarmDeriveDataStr(@Param("eventIds") List<Integer> eventIdAll);

    List<Map<String, Object>> findEngineAlarmDeriveDataMap(@Param("eventIds") List<Integer> eventIdAll);

    List<Map<String, Object>> findHistoryEngineAlarmDeriveDataMap(@Param("eventIds") List<Integer> eventIdAll);

    List<Map<String, Object>> findEngineAlarmDeriveDataMapByEventIdStr(@Param("eventIds") String eventIdStr);

    List<Map<String, Object>> findHistoryEngineAlarmDeriveDataMapByEventIdStr(@Param("eventIds") String eventIdStr);

    List<Map<String, Object>> findEngineEventDataMap(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<Map<String, Object>> findHistoryEngineEventDataMap(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<Map<String, Object>> findNewAllEngineEventByIdsMap(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<Map<String, Object>> findHistoryAllEngineEventByIdsMap(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findDialTaskConfigTypesByTaskId(@Param("taskIds") List<Integer> taskIds);

    List<VNodeQualityEventInfo> findEngineRouteByTaskId(@Param("taskIds") List<Integer> taskIds);

    Integer getCountTotalLinkIds(@Param("query")NodeQualityListQuery query);
}
