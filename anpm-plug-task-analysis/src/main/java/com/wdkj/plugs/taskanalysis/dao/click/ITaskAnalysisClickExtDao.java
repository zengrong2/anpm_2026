package com.wdkj.plugs.taskanalysis.dao.click;

import com.wdkj.plugs.model.vo.VTaskAnalysisDurationInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/4/12
 * 描述：
 */
@Mapper
public interface ITaskAnalysisClickExtDao {

    List<VTaskAnalysisDurationInfo> queryTaskEventDurationOfTime(@Param("taskIds") List<Integer> tasks, @Param("startTime") Long startTime, @Param("endTime") Long endTime, @Param("isFault") Integer isFault);
}
