package com.wdkj.plugs.pathtopo.dao.click;

import com.wdkj.plugs.model.bo.path.RouteDedicatedLineFlow;
import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.vo.VTopoData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * @ClassName IPathTopoDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:34
 */
@Mapper
@Component
public interface IClickPathTopoDao {

    VTopoData getPathTopoData(@Param("sql") String sql);

    /*VTopoData getPathTopoFlowData(@Param("devIp")String devIp,@Param("preIp")String preIp, @Param("curIp")String curIp);*/

    /*List<RouteFlowPara> getAllPathTopoFlows(@Param("orgIds")List<Integer> orgIds);*/
    /*List<RouteFlowPara> getAllPathTopoFlows(@Param("orgIds")List<Integer> orgIds,@Param("startTime")Long startTime,@Param("endTime")Long endTime);*/

    List<RouteFlowPara> getAllPathTopoFlowsBySnmpFlowTable(@Param("snmpFlowTableNames")List<String> snmpFlowTableNames,@Param("orgIds")List<Integer> orgIds,@Param("startTime")Long startTime,@Param("endTime")Long endTime);

    List<RouteParaQuery> getLinkDataList(@Param("tableName") String tableName, @Param("routeIds") List<Integer> routeIds, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    List<RouteParaQuery> getLinkDataListBatch(@Param("tableRouteMap")Map<String, Set<Integer>> tableRouteMap, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    List<RouteDedicatedLineFlow> getDedicatedLineFlows(@Param("orgIds")List<Integer> orgIds, @Param("startTime")Long startTime, @Param("endTime")Long endTime);
}
