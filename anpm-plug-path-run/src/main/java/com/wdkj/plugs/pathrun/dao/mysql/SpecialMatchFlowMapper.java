package com.wdkj.plugs.pathrun.dao.mysql;

import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.vo.RateVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/24
 * 描述：
 */
@Mapper
public interface SpecialMatchFlowMapper {

    SpecialMatchFlow querySpecialMatchFlow(@Param("specialId") Integer specialId);

    RateVo queryRate(Integer devId, int rateType);

    SpecialData querySpecialDataById(@Param("id") Integer specialId);

    @Deprecated
    String querySpecialCodeTable(@Param("code")  String code);
}
