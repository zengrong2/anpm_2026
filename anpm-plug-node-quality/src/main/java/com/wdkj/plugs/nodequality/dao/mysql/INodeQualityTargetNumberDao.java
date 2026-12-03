package com.wdkj.plugs.nodequality.dao.mysql;

import com.wdkj.plugs.model.bo.NodeQualityEventListQuery;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


@Mapper
public interface INodeQualityTargetNumberDao {


    @Deprecated
    List<VNodeQualityEventInfo> getTaskEventList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                 @Param("type") Integer type, @Param("eventIds") List<String> eventIds);


    List<VNodeQualityEventInfo> getTaskEngineEventList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                 @Param("type") Integer type, @Param("eventIds") List<String> eventIds);


    List<VNodeQualityEventInfo> getTaskEngineEventHistoryList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                 @Param("type") Integer type, @Param("eventIds") List<String> eventIds);


    @Deprecated
    List<VNodeQualityEventInfo> getTaskAlarmtList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                  @Param("type") Integer type, @Param("alarmtIds") List<String> alarmtIds);


    List<VNodeQualityEventInfo> getTaskEngineAlarmtList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                  @Param("type") Integer type, @Param("alarmtIds") List<String> alarmtIds);


    List<VNodeQualityEventInfo> getTaskEngineAlarmtHistoryList(@Param("nodeQualityEventListQuery") NodeQualityEventListQuery nodeQualityEventListQuery,
                                                  @Param("type") Integer type, @Param("alarmtIds") List<String> alarmtIds);

}
