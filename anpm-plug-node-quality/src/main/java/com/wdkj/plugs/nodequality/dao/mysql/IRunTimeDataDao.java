package com.wdkj.plugs.nodequality.dao.mysql;

import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.vo.VNodeQualityInfoOptimize;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;


@Mapper
public interface IRunTimeDataDao {

    List<RunTimeDataPo> getRunTimeDataList(Long startTime, Long endTime, Integer type);

    List<VNodeQualityInfoOptimize> findExtractNodeQualityData(Long startTime, Long endTime, Integer type,List<Integer> orgIds);

}
