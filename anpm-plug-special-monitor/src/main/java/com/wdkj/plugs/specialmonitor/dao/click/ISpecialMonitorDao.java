package com.wdkj.plugs.specialmonitor.dao.click;


import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.bo.SpecialMonitorQuery;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.vo.VRunTime;
import com.wdkj.plugs.model.vo.VSpecialFaultTime;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;


@Mapper
public interface ISpecialMonitorDao {

    @Deprecated
    List<Map<String, Object>> getDelayOrLose(SpecialMonitorQuery specialMonitorQuery);
    @Deprecated
    List<Map<String, Object>> getIntoOrOut(SpecialMonitorQuery specialMonitorQuery);

    List<Map<String, Object>> getUseOrFine(SpecialMonitorQuery specialMonitorQuery);

    @Deprecated
    Map<String, Object> getDelayOrLoseTarget(SpecialMonitorQuery specialMonitorQuery);
    @Deprecated
    Map<String, Object> getIntoOrOutTarget(SpecialMonitorQuery specialMonitorQuery);
    @Deprecated
    Map<String, Object> getUseOrFineTarget(SpecialMonitorQuery specialMonitorQuery);

    /***
     *   新接口，获取 流速数据
     */
    List<Map<String, Object>> getIntoOrOutData(Map<String, Object> param);

    List<Map<String, Object>> getDelayOrLoseDataBatch(Map<String, Object> param);
    @Deprecated
    Map<String, Object> getDelayOrLoseViewData(Map<String, Object> param);

    /*@Deprecated
    List<Map<String, Object>> devFlowSpeed(SpecialMonitorQuery specialMonitorQuery);*/

    List<VRunTime> getSpecialRunDataTime(@Param("query") SpecialMonitorQuery query);

    List<VSpecialFaultTime> getSpecialGoodUsable(@Param("query") SpecialMonitorQuery query);

    List<VRunTime> getOldRunTimeDataList(@Param("query") SpecialMonitorQuery queryOld);

    List<VSpecialFaultTime> getOldGoodUsablePointsHourTemp(@Param("query") SpecialMonitorQuery queryOld);
}