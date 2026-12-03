package com.wdkj.plugs.pathhealthy.service;

import com.wdkj.plugs.model.bo.RouteQuery;
import com.wdkj.plugs.model.vo.VRouteTrendVo;

import java.text.ParseException;
import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2021/1/21.
 */
public interface IPathHealthyService {

    Map<String, Object> getRouteList(RouteQuery routeQuery) throws ParseException;

    Map<String, Object> getRouteListTemp(RouteQuery routeQuery) throws ParseException;

    Map<String, Object> getLinkRouteList(RouteQuery routeQuery);

    VRouteTrendVo getDelayLossTrend(RouteQuery routeQuery);
}
