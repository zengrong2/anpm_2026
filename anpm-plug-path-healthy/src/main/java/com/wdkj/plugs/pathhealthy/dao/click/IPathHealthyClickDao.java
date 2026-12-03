package com.wdkj.plugs.pathhealthy.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.RouteQuery;
import com.wdkj.plugs.model.po.SysDailConfigTrend;
import com.wdkj.plugs.model.vo.VRouteDelayLossInfo;
import com.wdkj.plugs.model.vo.VRouteInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description:
 * Created by zoujian ON 2021/1/21.
 */
@Mapper
public interface IPathHealthyClickDao {
    //获取路径时延丢包信息
    List<VRouteDelayLossInfo> getDelayLossRateOfRoute(RouteQuery routeQuery);


    List<SysDailConfigTrend> getDelayLossTrend(RouteQuery routeQuery);

//    PageList<VRouteInfo> getPathData(@Param("routeQuery") RouteQuery routeQuery, @Param("ids") List<Integer> ids);

    //获取链路信息;
    List<VRouteInfo> getLinkPathData(@Param("routeQuery") RouteQuery routeQuery);

    List<VRouteInfo> getPathDataByKelai(@Param("routeQuery") RouteQuery routeQuery, @Param("ids") List<Integer> ids);

    PageList<VRouteInfo> getPathData(@Param("routeQuery") RouteQuery routeQuery);

    PageList<VRouteInfo> getPathDataTemp(@Param("routeQuery") RouteQuery routeQuery);



    @Deprecated
    PageList<VRouteInfo> getPathDataTempOne(@Param("routeQuery") RouteQuery routeQuery);

    PageList<VRouteInfo> getPathDataTempTwo(@Param("routeQuery") RouteQuery routeQuery);

    List<VRouteInfo> getPathDataTempError(@Param("startTime") long startTime, @Param("endTime") long endTime);

    List<VRouteInfo> getPathDataTempOneTemp(@Param("startTime") long startTime, @Param("endTime") long endTime);

    List<VRouteInfo> getOldRunTimeListTemp(@Param("tasks") List<Integer> taskIds, @Param("startTime") long startTime, @Param("endTime") long endTime);
}
