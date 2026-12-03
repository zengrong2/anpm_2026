package com.wdkj.plugs.taskanalysis.dao.mysql;

import com.wdkj.plugs.model.po.RunTimeDataPo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;


@Mapper
public interface TaskRunTimeDataDao {

    List<RunTimeDataPo> getRunTimeDataList(@Param("startTime")Long startTime, @Param("endTime")Long endTime, @Param("type")Integer type, @Param("groupId")Integer groupId);


}
