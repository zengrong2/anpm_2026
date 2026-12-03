package com.wdkj.plugs.pathhealthy.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.wdkj.plugs.model.bo.RouteQuery;
import com.wdkj.plugs.model.po.BizIpRPort;
import com.wdkj.plugs.model.po.ExtractDialQualityData;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.SysLisk;
import com.wdkj.plugs.model.vo.VEventCount;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.model.vo.VRouteInfo;
import com.wdkj.plugs.model.vo.VTaskRouteInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description:
 * Created by zoujian ON 2021/1/21.
 */
@Mapper
public interface IPathHealthyDao {

    //获取路径列表信息
    List<VRouteInfo> getRouteList(RouteQuery routeQuery, PageBounds pageBounds);

    //查询节点名称
    List<BizIpRPort> getNodesName();

    List<VRouteInfo> getTaskIdAndLink(@Param("routeQuery") RouteQuery routeQuery);

    List<VRouteInfo> getTaskIdAndLinkByTaskId(@Param("routeQuery") RouteQuery routeQuery);

    List<Integer> getLinListByTaskId(@Param("id") Integer taskId);

    List<VRouteInfo> getLinkDataById(@Param("linkIds") String linkIds);

    List<SysLisk> getAllLinkList();

    VRouteInfo getMaxValue(@Param("routeQuery") RouteQuery routeQuery,@Param("taskId")  Integer taskId);

    List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

    List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VTaskRouteInfo> getRouteIdMap(List<Integer> idList);

    List<RunTimeDataPo> getRunTimeDataList(long startTime, long endTime, int type, String groupId);

    List<VEventCount> findEventCount(Long startTime, Long endTime);

    List<ExtractDialQualityData> findEventExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);
}
