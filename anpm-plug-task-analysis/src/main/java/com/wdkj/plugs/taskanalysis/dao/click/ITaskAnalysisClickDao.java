package com.wdkj.plugs.taskanalysis.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.TaskAnalysisListQuery;
import com.wdkj.plugs.model.bo.TaskAnalysisQuery;
import com.wdkj.plugs.model.bo.TaskAnalysisTopQuery;
import com.wdkj.plugs.model.vo.VBrokenRouteTopology;
import com.wdkj.plugs.model.vo.VTaskAnalysisInfo;
import com.wdkj.plugs.model.vo.VTaskAnalysisTop;
import com.wdkj.plugs.model.vo.VTaskRouteTopology;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;


@Mapper
public interface ITaskAnalysisClickDao {

    /**
     * 获取链路平均时延
     * @param param
     * @return
     */
    VTaskRouteTopology getEventLinkGraphDelayOrLoss(Map<String, Object> param);

    /**
     *
     * @param taskAnalysisQuery 条件
     * @param tasks 涉及计划id
     * @param eventType 事件类型1中断，2劣化
     * @return
     */
    List<Integer> getBrokenOrDegradTaskNum(TaskAnalysisQuery taskAnalysisQuery, List<Integer> tasks,Integer eventType);

    List<VTaskAnalysisInfo> getBrokenOrDegradTask(TaskAnalysisQuery taskAnalysisQuery, List<Integer> tasks,Integer eventType);

    /**
     *
     * @param tasks 查询任务id
     * @param taskAnalysisTopQuery 查询条件
     * @param isFault 是否故障0否，1是
     * @return
     */
    List<VTaskAnalysisTop> getBrokenAndDegradTaskTop(List<String> tasks, TaskAnalysisTopQuery taskAnalysisTopQuery,Integer eventType,Integer isFault);

    /**
     *
     * @param tasks 查询任务id
     * @param taskAnalysisListQuery 查询条件
     * @param pageBounds
     * @param isFault 是否故障0否，1是
     * @return
     */
    List<VTaskAnalysisInfo> getTaskAnalysisList(List<String> tasks, TaskAnalysisListQuery taskAnalysisListQuery,Integer isFault);

    List<VTaskAnalysisInfo> getTaskAnalysisListTemp(List<String> tasks, Long startTime,Long endTime,Integer isFault);

    List<VTaskAnalysisInfo> getRunTimeTaskAnalysisList(List<String> tasks, TaskAnalysisListQuery taskAnalysisListQuery);

    List<VTaskAnalysisInfo> getRunTimeTaskAnalysisListTemp(@Param("tasks")  List<String> tasks, @Param("startTime") Long startTime,@Param("endTime") Long endTime );

    List<VTaskAnalysisInfo> getOldRunTimeTaskAnalysisListTemp(@Param("tasks")  List<String> tasks, @Param("startTime") Long startTime,@Param("endTime") Long endTime );
}
