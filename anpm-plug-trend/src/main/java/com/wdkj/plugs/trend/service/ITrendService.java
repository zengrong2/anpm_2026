package com.wdkj.plugs.trend.service;

import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.VSysDialConfigVo;
import com.wdkj.plugs.model.vo.VTrendEntity;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2020/9/8.
 */
public interface ITrendService {

    //时延丢包
    VTrendEntity getDelayAndLostTrend(TrendQuery trendQuery);


    //可用率优良率
    VTrendEntity getGoodAndUsableRateTrend(TrendQuery trendQuery) throws Exception;

    // 科来查询接口
//    VTrendEntity getGoodAndUsableRateTrendByKelai(TrendQuery trendQuery) throws Exception;

    //流量趋势图
    VTrendEntity getDataTrend(TrendQuery trendQuery);

    //IPname 端口
    @Deprecated
    List<BizIpRPort> getIpNamePort();

    VSysDialConfigVo getPathType(List<Integer> linkIds);

    LinkInfo getLinkInfoByIds(List<Integer> linkIds);

    LinkInfo getLinkInfoByIp(String linkId, String ip, String sourceIp);

    // 根据本端IP、对端IP和设备ip查询本端和对端设备名称与端口
    Map<String, String> getDevNameAndPort(String srcIp, String destIp, String devIp);

    SysDialConfig getDialConfigBySelective(SysDialConfig sysDialConfig);

    EngineRoute getEngineActiveRoute(Integer taskId);

    EngineRoute getEngineActiveRouteBySelective(SysDialConfig configQuery);

    SysGether getGetherBySourceIp(String sourceIp);

    SysDialConfig getTaskByDestIp(String sourceIp, String destIp, Integer configType);

    VTrendEntity getSpecialDataTrend(TrendQuery trendQuery);

    SpecialMatchFlow querySpecialMatchFlow(Integer speciaId);
}
