package com.wdkj.plugs.spechealthy.dao.click;

import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.SpecialFlowInfoPo;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * @ClassName SpecialIndexMapper
 * @Description TODO
 * @Author Mr.xie
 * @Date 2020/1/14 15:39
 */
@Mapper
@Repository
public interface ISpecialIndexClickDao {


    List<VSpecialIndex> getSpecialHealthData(@Param("query") SpecialIndexQuery specialIndexQuery);

    /***
     *  运营商
     */  
    List<VSpecialExOperator> getProbeSpecialOpt(@Param("query") SpecialIndexQuery specialIndexQuery);


    Map<String, Object> getSpecialIndexDelayLoss(@Param("query") SpecialIndexQuery specialIndexQuery);


    List<SpecialFlowInfoPo> getFlowSpeeds(@Param("specialIdList") List<Integer> specialIdList,
                                          @Param("startTime") String startTime,
                                          @Param("endTime") String endTime);


    @Deprecated
    List<VSpecialFaultTime> getSpecialData(Map<String, Object> map) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialRunTime(Map<String, Object> map);

    List<VRunTime> getSpecialRunDataTime(@Param("query") SpecialIndexQuery query);

    List<VSpecialFaultTime> getSpecialGoodUsable(@Param("query") SpecialIndexQuery query);

    List<VRunTime> getOldRunTimeDataList(@Param("query") SpecialIndexQuery queryOld);

    List<VSpecialFaultTime> getOldGoodUsablePointsHourTemp(@Param("query") SpecialIndexQuery queryOld);


    @Deprecated
    Map<String, Object> getDelayLoss(String tableName, @Param("linkId") Integer linkId, @Param("query") SpecialIndexQuery specialIndexQuery);

    @Deprecated
    List<VSpecialOperator> getOptSnmpSpecial(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialSnmpFaultTime(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialProbeFaultTime(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialIndex> getSpecialJustSnmpList(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialIndex> getSpecialReverseSnmpList(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialIndex> getSpecialProbeList(SpecialIndexQuery specialIndexQuery) throws Exception;

    /*@Deprecated
    List<Map<String, String>> devFlowSpeed(SpecialIndexQuery specialIndexQuery);*/

    @Deprecated
    List<VSpecialIndex> getSpecialHealthDataUsingRawData(@Param("query") SpecialIndexQuery specialIndexQuery);

    @Deprecated
    Map<String, String> getFlowSpeed(@Param("specialIndexQuery") SpecialIndexQuery specialIndexQuery);

    @Deprecated
    List<String> getSpecialDataTime(Map<String, Object> map) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialHourTime(Map<String, Object> map) throws Exception;

    @Deprecated
    List<String> getSpecialDataTimePeriod(Map<String, Object> map) throws Exception;
}
