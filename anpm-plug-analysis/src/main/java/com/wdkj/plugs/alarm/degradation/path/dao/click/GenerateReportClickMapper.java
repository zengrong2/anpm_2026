package com.wdkj.plugs.alarm.degradation.path.dao.click;

import com.wdkj.plugs.model.bo.GenerateReportQuery;
import com.wdkj.plugs.model.bo.analysis.*;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.vo.VLogDegEventDelayLoss;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;


@Mapper
public interface GenerateReportClickMapper {


    List<TopData> getTopDataList(GenerateReportQuery query,Integer dataType,List<Integer> taskIds);

	List<LinkTopData> getLinkDataList(GenerateReportQuery query, List<Integer> linkIds);

    List<RunTimeData> getRunTimeMap(GenerateReportQuery query, Integer dataType, List<Integer> idList);

	List<AlarmRunTimeData> getRunTimeBy(Integer routeId, Long startTime, Long endTime);

	List<RawData> getRawDataList(String tableName,String destIp, Integer routeId, long startTime, long endTime);
}
