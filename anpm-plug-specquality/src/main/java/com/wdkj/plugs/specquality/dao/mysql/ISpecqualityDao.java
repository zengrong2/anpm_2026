package com.wdkj.plugs.specquality.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.bo.SpecqualityQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.model.vo.VSpecqualityAnalysisTop;
import com.wdkj.plugs.model.vo.VSpecqualityEventInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 专线质差分析数据库接口
 *
 * @author WuJuncheng
 * @date 2021/08/03
 */
@Mapper
public interface ISpecqualityDao {
    /**
     * 获得所有专线数量
     *
     * @param specqualityQuery 专线质差分析请求对象
     * @return 专线数量
     */
    Integer getSpecNumber(@Param("query") SpecqualityQuery specqualityQuery);

    List<Integer> getSpecialId(@Param("query") SpecqualityQuery specqualityQuery);

    List<VSpecqualityAnalysisTop> getSpecialList(@Param("query") SpecqualityQuery specqualityQuery);

    List<VSpecqualityAnalysisTop> getSpecialDataPageList(@Param("query") SpecqualityQuery specqualityQuery);

    List<VSpecqualityAnalysisTop> getSpecialDataPageListTemp(@Param("query") SpecqualityQuery specqualityQuery,@Param("startTimeQuery") Long startTimeQuery,@Param("endTimeQuery") Long endTimeQuery);

    List<SpecialMatchFlow> getFlowDev(@Param("specialIdAll") List<Integer> specialIdAll);



    @Deprecated
    PageList<VSpecqualityEventInfo> getSpecialEventList(@Param("query") SpecqualityEventListQuery query, PageBounds pageBounds);


    List<VSpecqualityEventInfo> getSpecialEngineEventList(@Param("query") SpecqualityEventListQuery query);
    List<VSpecqualityEventInfo> getSpecialEngineHistoryEventList(@Param("query") SpecqualityEventListQuery query);




    @Deprecated
    PageList<VSpecqualityEventInfo> getSpecialAlarmEventList(@Param("query") SpecqualityEventListQuery query, PageBounds pageBounds);


    List<VSpecqualityEventInfo> getSpecialEngineAlarmList(@Param("query") SpecqualityEventListQuery query);

    List<VSpecqualityEventInfo> getSpecialEngineAlarmHistoryList(@Param("query") SpecqualityEventListQuery query);

    @Deprecated
    List<SysDialConfig> getSysDialConfigDataList(@Param("ids") List<Integer> ids);


    @Deprecated
    List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("taskIds") List<Integer> taskIds, @Param("startTime") String startTime, @Param("endTime") String endTime);

    @Deprecated
    List<VNodeQualityEventInfo> findAllAlarmEngineEventByIds(@Param("taskIds") List<Integer> taskIds, @Param("startTime") String startTime, @Param("endTime") String endTime);


    /**
     * 查询专线事件集合
     *
     * @param specqualityQuery 查询参数
     * @param pageBounds       分页参数
     * @return 结果集
     */
    @Deprecated
    PageList<VSpecqualityEventInfo> getSpecEventList(@Param("specqualityQuery") SpecqualityEventListQuery specqualityQuery,
                                                     PageBounds pageBounds);

    @Deprecated
    PageList<VSpecqualityEventInfo> getSpecFaultList(@Param("specqualityQuery") SpecqualityEventListQuery specqualityQuery,
                                                     PageBounds pageBounds);

    List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("taskIds") List<Integer> taskIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("taskIds") List<Integer> taskIds, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findEngineEventData(@Param("taskIds") List<Integer> ids, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryEngineEventData(@Param("taskIds") List<Integer> ids, @Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findEngineAlarmDeriveData(@Param("eventIds") List<Integer> eventIds);

    List<VNodeQualityEventInfo> findHistoryEngineAlarmDeriveData(@Param("eventIds") List<Integer> eventIds);

    List<VNodeQualityEventInfo> findEngineAlarmDeriveDataByEventIds(@Param("eventIds") String eventIds);

    List<VNodeQualityEventInfo> findHistoryEngineAlarmDeriveDataByEventIds(@Param("eventIds") String eventIds);

    List<RunTimeDataPo> getRunTimeDataList(@Param("startTime") Long startTime,
                                           @Param("endTime") Long endTime,
                                           @Param("type") Integer type,
                                           @Param("taskIds") List<Integer> taskIds);

    List<Integer> selectSpecialIdByGroupIds(@Param("groupIds") List<Integer> groupIds);

    List<SpecialTaskGroupPo> selectGroupAll();

    List<Map<String, Object>> getSpecialLinkData(@Param("linkIds") List<Integer> linkIds);

    List<ExtractDialQualityData> findEventExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

    List<ExtractDialQualityData> findAlarmExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);
}
