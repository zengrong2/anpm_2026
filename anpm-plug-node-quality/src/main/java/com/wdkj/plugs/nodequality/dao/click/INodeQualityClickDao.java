package com.wdkj.plugs.nodequality.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.math.BigInteger;
import java.util.List;
import java.util.Map;


@Mapper
public interface INodeQualityClickDao {


    /**
     * 获取链路平均时延
     * @param param
     * @return
     */
    VTaskRouteTopology getEventLinkGraphDelayOrLoss(Map<String, Object> param);

    /**
     *
     * @param eventType 事件类型1中断，2劣化
     * @return
     */
    List<VNodeQualityInfo> getBrokenOrDegradTaskNum(@Param("nodeQualityQuery") NodeQualityQuery nodeQualityQuery, @Param("eventType")Integer eventType);


    /**
     *
     * @param nodeQualityQuery
     * @return
     */
    Integer getBrokenOrDegradUnNorNum(@Param("nodeQualityQuery") NodeQualityQuery nodeQualityQuery);

    /**
     *获取中断/劣化top5
     * @return
     */
    List<VNodeQualityTop> getBrokenAndDegradTaskTop(@Param("nodeQualityTopQuery") NodeQualityTopQuery nodeQualityTopQuery, @Param("eventType")Integer eventType);


    List<VNodeQualityTop> getBrokenAndDegradTaskTopTemp(@Param("nodeQualityTopQuery") NodeQualityTopQuery nodeQualityTopQuery, @Param("eventType")Integer eventType);

    /**
     *
     * @param nodeQualityListQuery 查询条件
     * @param pageBounds
     * @return
     */
    PageList<VNodeQualityInfo> getTaskAnalysisList(@Param("nodeQualityListQuery") NodeQualityListQuery nodeQualityListQuery);


    List<VNodeQualityInfo> getBrokenTaskAnalysisList(@Param("nodeQualityListQuery")NodeQualityListQuery nodeQualityListQuery);

    List<VNodeQualityInfo> getDegradationTaskAnalysisList(@Param("nodeQualityListQuery")NodeQualityListQuery nodeQualityListQuery);

    List<VNodeQualityTop> getBrokenTaskBrokenAndDegradTaskTop(@Param("nodeQualityTopQuery") NodeQualityTopQuery nodeQualityTopQuery, @Param("eventType")Integer eventType);

    List<VNodeQualityTop> getDegradationTaskBrokenAndDegradTaskTop(@Param("nodeQualityTopQuery") NodeQualityTopQuery nodeQualityTopQuery, @Param("eventType")Integer eventType);

    List<VNodeQualityInfo> getBrokenTaskBrokenOrDegradTaskNum(@Param("nodeQualityQuery") NodeQualityQuery nodeQualityQuery, @Param("eventType")Integer eventType);

    List<VNodeQualityInfo> getDegradationTaskBrokenOrDegradTaskNum(@Param("nodeQualityQuery") NodeQualityQuery nodeQualityQuery, @Param("eventType")Integer eventType);

    List<VNodeQualityInfo> getTaskAnalysisListTemp(@Param("nodeQualityListQuery") NodeQualityListQuery nodeQualityListQuery,@Param("startTime")Long startTime ,@Param("endTime")Long endTime);

    List<VNodeQualityInfoOptimize> getTaskAnalysisListTempOptimize(@Param("nodeQualityListQuery") NodeQualityListQuery nodeQualityListQuery,@Param("startTime")Long startTime ,@Param("endTime")Long endTime);

    List<VNodeQualityInfo> getBrokenOrDegradTaskNumTemp(@Param("nodeQualityQuery") NodeQualityQuery nodeQualityQuery, @Param("eventType")Integer eventType);
}
