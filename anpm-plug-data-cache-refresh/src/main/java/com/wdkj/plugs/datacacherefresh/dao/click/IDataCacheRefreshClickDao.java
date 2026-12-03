package com.wdkj.plugs.datacacherefresh.dao.click;

import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;
import java.util.Set;

@Mapper
public interface IDataCacheRefreshClickDao {

    List<RouteParaQuery> getLinkDataListBatch(@Param("tableNames") List<String> tableNames, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    List<RouteFlowPara> getSnmpFlowsByTables(@Param("snmpFlowTableNames")List<String> snmpFlowTableNames, @Param("startTime")Long startTime, @Param("endTime")Long endTime);
}