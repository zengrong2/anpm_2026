package com.wdkj.plugs.spechealthy.dao.click;

import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.SpecialExtendEventInfoPo;
import com.wdkj.plugs.model.po.SpecialExtendExtractInfoPo;
import com.wdkj.plugs.model.po.SpecialExtendRunTimeInfoPo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/20
 * 描述： 专线查询扩展类
 */
@Mapper
public interface ISpecialIndexClickExtendMapper {

    /***
     * 查询专线抽取数据
     */
    List<SpecialExtendExtractInfoPo> querySpecialExtractData(@Param("query") SpecialIndexQuery query);

    /***
     * 查询专线优良率等数据
     */
    List<SpecialExtendEventInfoPo> querySpecialEventData(@Param("query") SpecialIndexQuery query);

    /***
     * 查询专线运行时长等数据
     */
    List<SpecialExtendRunTimeInfoPo> querySpecialRunTimeData(@Param("query") SpecialIndexQuery query);
}
