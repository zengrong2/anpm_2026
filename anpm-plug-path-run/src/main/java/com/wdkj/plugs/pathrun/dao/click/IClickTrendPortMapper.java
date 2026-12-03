package com.wdkj.plugs.pathrun.dao.click;


import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.VSpecialFlowVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/***
 *
 * @author zxq(956607644 @ qq.com)
 * @date 2023/4.8.24:35
 */
@Mapper
public interface IClickTrendPortMapper {

    List<VSpecialFlowVo> getPortFlowTrend(@Param("query") TrendRequestQuery trendRequestQuery);
}
