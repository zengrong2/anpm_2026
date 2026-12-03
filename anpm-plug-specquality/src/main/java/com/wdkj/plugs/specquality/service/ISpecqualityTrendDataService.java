package com.wdkj.plugs.specquality.service;


import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.VTrendEntity;

import java.util.List;
import java.util.Map;

/**
 * 专线质差分析趋势图
 *
 * @author WuJuncheng
 * @date 2021/08/05
 */
public interface ISpecqualityTrendDataService {

    /**
     * 查询IP、名称、端口信息集合
     *
     * @return 结果信息集合
     */
    List<Map<String, String>> getIpNamePort();

    /**
     * 节点名称查询
     *
     * @return 结果信息
     */
    Map<String, String> getNodesNameMap();

    /**
     * 获取时延丢包趋势图
     *
     * @param trendRequestQuery 请求对象
     * @return 结果信息
     */
    VTrendEntity<?> getDelayAndLostTrend(TrendRequestQuery trendRequestQuery);

    /**
     * 获取专线健康档案流量趋势图
     *
     * @param trendRequestQuery 请求对象
     * @return 结果信息
     */
    /*VTrendEntity<?> getHealthyDataTrend(TrendRequestQuery trendRequestQuery);*/

    /**
     * 查询专线可用率和优良率趋势图
     *
     * @param specialIndexQuery 请求对象
     * @return 结果信息
     */
    Map<String, Object> getGoodRateTrend(SpecialIndexQuery specialIndexQuery);


}
