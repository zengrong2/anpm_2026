package com.wdkj.plugs.specquality.dao.click;

import com.wdkj.plugs.model.bo.SpecqualityListQuery;
import com.wdkj.plugs.model.bo.SpecqualityQuery;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import com.wdkj.plugs.model.po.VSnmpRunTime;
import com.wdkj.plugs.model.vo.VSpecqualityAnalysisInfo;
import com.wdkj.plugs.model.vo.VSpecqualityAnalysisTop;
import com.wdkj.plugs.model.vo.VTaskAnalysisDurationInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 专线质差分析数据库接口
 *
 * @author WuJuncheng
 * @date 2021/08/03
 */
@Mapper
public interface ISpecqualityClickDao {

    List<Integer> getBrokenOrDegradTaskNum(@Param("query") SpecqualityQuery specqualityQuery,
                                           @Param("specialIds") List<Integer> specialIds);


    List<VSpecqualityAnalysisTop> getSpecqualityDataTop(@Param("specialIds") List<Integer> specialIds,
                                                        @Param("query") SpecqualityQuery specqualityQuery);

    List<VSpecqualityAnalysisInfo> getSpecialData(@Param("specialIds") List<Integer> specialIds,
                                                  @Param("query") SpecqualityListQuery specqualityListQuery);


    List<VSpecqualityAnalysisInfo> getSpecialDataTemp(@Param("specialIds") List<Integer> taskIds,
                                                      @Param("query") SpecqualityQuery specqualityListQuery);

    @Deprecated
    List<SpecialRunTimeInfoPo> getRunTimeTaskList(@Param("specialIds") List<Integer> taskIds, @Param("query") SpecqualityQuery specqualityListQuery);

    List<SpecialRunTimeInfoPo> getRunTimeTaskListTemp(@Param("specialIds") List<Integer> taskIds, @Param("query") SpecqualityQuery specqualityListQuery);

    List<SpecialRunTimeInfoPo> getOldRunTimeTaskListTemp(@Param("ids") List<Integer> ids, @Param("queryStartTimeLong") Long oldStartTime, @Param("queryEndTimeLong") Long oldEndTime);


    List<VTaskAnalysisDurationInfo> queryTaskEventDurationOfTime(@Param("taskIds") List<Integer> taskIds,
                                                                 @Param("eventIdStr") String eventIdStr, @Param("startTime") Long startTime, @Param("endTime") Long endTime, @Param("isFault") Integer isFault);


    @Deprecated
    Integer getSpecqualityDataNum(@Param("specialIds") List<Integer> specialIds,
                                  @Param("query") SpecqualityQuery specqualityQuery);


    /*****************************************************************************************************/
    /**之前的写法（已经废弃）**/
    /*****************************************************************************************************/

    @Deprecated
    List<VSpecqualityAnalysisInfo> getFaultSpecialData(@Param("specialIds") List<Integer> specialIds,
                                                       @Param("specqualityQuery") SpecqualityListQuery specqualityListQuery);


    @Deprecated
    List<VSpecqualityAnalysisTop> getBrokenSpecTop(@Param("specialIds") List<Integer> specialIds,
                                                   @Param("specqualityQuery") SpecqualityQuery specqualityQuery);


    @Deprecated
    List<VSpecqualityAnalysisTop> getFaultBrokenSpecTop(@Param("specialIds") List<Integer> specialIds,
                                                        @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    List<VSpecqualityAnalysisTop> getDegradationSpecTop(@Param("specialIds") List<Integer> specialIds,
                                                        @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    List<VSpecqualityAnalysisTop> getFaultDegradationSpecTop(@Param("specialIds") List<Integer> specialIds,
                                                             @Param("specqualityQuery") SpecqualityQuery specqualityQuery);


    /*@Deprecated
    List<Map<String, String>> devFlowSpeed(SpecqualityListQuery specqualityListQuery);*/

    @Deprecated
    Integer getFaultBrokenSpecNum(@Param("specialIds") List<Integer> specialIds,
                                  @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    Integer getBrokenSpecNum(@Param("specialIds") List<Integer> specialIds,
                             @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    Integer getDegradationSpecNum(@Param("specialIds") List<Integer> specialIds,
                                  @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    Integer getFaultDegradationSpecNum(@Param("specialIds") List<Integer> specialIds,
                                       @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    Integer getErrorSpecNum(@Param("specialIds") List<Integer> specialIds,
                            @Param("specqualityQuery") SpecqualityQuery specqualityQuery);

    @Deprecated
    Integer getFaultErrorSpecNum(@Param("specialIds") List<Integer> specialIds,
                                 @Param("specqualityQuery") SpecqualityQuery specqualityQuery);


}
