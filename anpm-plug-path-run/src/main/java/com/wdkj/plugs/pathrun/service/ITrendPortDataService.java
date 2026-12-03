package com.wdkj.plugs.pathrun.service;


import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.VTrendEntity;

/***
 *   查询端口 趋势图数据
 * @author zxq(956607644 @ qq.com)
 * @date 2023/4.8.24:14
 */
public interface ITrendPortDataService {

    VTrendEntity<?> getFlowTrend(TrendRequestQuery trendRequestQuery);
}
