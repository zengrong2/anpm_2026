package com.wdkj.plugs.rpquality.dao.click;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.po.VSnmpRunTime;
import com.wdkj.plugs.model.vo.VSnmpBrokenTOPN;
import com.wdkj.plugs.model.vo.VSnmpDegradationTOPN;
import com.wdkj.plugs.model.vo.VSnmpQualityInfo;
import com.wdkj.plugs.model.vo.VTaskAnalysisDurationInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.ArrayList;
import java.util.List;

/**
 * Description:
 * Created by zmh ON 2021/10/14
 */
@Mapper
public interface IClickSnmpQualityDao {

    List<Integer> getBrokenOrDegradTaskNum(SnmpQualityQuery snmpQualityQuery, List<Integer> snmps, Integer eventType);

    List<VSnmpDegradationTOPN> getDegradSnmpTop(List<String> ids, SnmpQualityQuery snmpQualityQuery, Integer eventType, Integer isFault);

    List<VSnmpBrokenTOPN> getBrokenSnmpTop(List<String> ids, SnmpQualityQuery snmpQualityQuery, Integer eventType, Integer isFault);

    PageList<VSnmpQualityInfo> getSnmpCountIndexData(List<Integer> ids, SnmpQualityQuery snmpQualityQuery, PageBounds pageBounds, Integer isFault);

    List<VSnmpQualityInfo> getSnmpCountIndexDataTemp(List<Integer> ids, SnmpQualityQuery snmpQualityQuery, Integer isFault);


    SnmpQualityQuery getExtractTime(SnmpQualityQuery healthQuery, List<String> ids);

    List<VSnmpRunTime> getRunTimeTaskList(List<Integer> ids, SnmpQualityQuery snmpQualityQuery);

    List<VSnmpRunTime> getRunTimeTaskListTemp(@Param("ids") List<Integer> ids, SnmpQualityQuery snmpQualityQuery);

    List<VSnmpRunTime> getOldRunTimeTaskListTemp(@Param("ids") List<Integer> ids,@Param("queryStartTimeLong") Long oldStartTime, @Param("queryEndTimeLong") Long oldEndTime);

    List<VTaskAnalysisDurationInfo> queryTaskEventDurationOfTime(@Param("taskIds") List<Integer> tasks, @Param("startTime") Long startTime, @Param("endTime") Long endTime, @Param("isFault") Integer isFault);



}
