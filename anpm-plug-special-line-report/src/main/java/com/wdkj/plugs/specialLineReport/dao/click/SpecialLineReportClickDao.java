package com.wdkj.plugs.specialLineReport.dao.click;

import com.wdkj.plugs.model.po.LineAssessmentChecklist;
import com.wdkj.plugs.model.po.MaxBandwidthAndTimeAndFlow;
import com.wdkj.plugs.model.vo.SnmpFlowVo;
import com.wdkj.plugs.model.vo.SpecialFlowFirstTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface SpecialLineReportClickDao {

    List<SpecialFlowFirstTime> findSpecialFlowFirstTimeByTime(@Param("specialIds")List<Integer> specialIds, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    MaxBandwidthAndTimeAndFlow getMaxBandwidthAndTimeAndFlow(@Param("specialId")Integer specialId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    LineAssessmentChecklist getNinetyEightMaxBandwith(@Param("specialId")Integer specialId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    SpecialFlowFirstTime getSpecialFlowByLastFiveCycles(@Param("specialId")Integer specialId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    List<SnmpFlowVo> getDataPoints(@Param("snmpFlowTableName")String snmpFlowTableName,@Param("devId")Integer devId, @Param("interfaceId")Integer interfaceId, @Param("startTime")Long startTime, @Param("endTime")Long endTime, @Param("levelType")Integer levelType, @Param("levelDuration")Integer levelDuration);
}
