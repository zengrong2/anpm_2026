package com.wdkj.plugs.dashboard.dao;

import com.wdkj.plugs.model.po.DashboardAggregation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface IDashboardIndicatorDao {
    List<DashboardAggregation> getIndicatorIdByAggregationId(@Param("componentId") String id);

}