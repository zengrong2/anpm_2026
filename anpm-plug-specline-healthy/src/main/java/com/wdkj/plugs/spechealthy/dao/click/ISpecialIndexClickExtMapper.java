package com.wdkj.plugs.spechealthy.dao.click;

import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.SpecialEventInfoPo;
import com.wdkj.plugs.model.po.SpecialExtractInfoPo;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/20
 * 描述：
 */
@Mapper
public interface ISpecialIndexClickExtMapper {

    /***
     * 查询专线抽取数据
     */
    List<SpecialExtractInfoPo> querySpecialExtractData(@Param("query") SpecialIndexQuery query);

    /***
     * 查询专线优良率等数据
     */
    List<SpecialEventInfoPo> querySpecialEventData(@Param("query") SpecialIndexQuery query);

    List<SpecialEventInfoPo> querySpecialEventDataTemp(@Param("ids") List<Integer> ids, @Param("query") SpecialIndexQuery specialIndexQuery);

    /***
     * 查询专线运行时长等数据
     */
    @Deprecated
    List<SpecialRunTimeInfoPo> querySpecialRunTimeData(@Param("query") SpecialIndexQuery query);

    List<SpecialRunTimeInfoPo> getRunTimeTaskListTemp(@Param("idList") List<Integer> idList, @Param("query") SpecialIndexQuery query);

    List<SpecialRunTimeInfoPo> getOldRunTimeTaskListTemp(@Param("ids") List<Integer> ids, @Param("queryStartTimeLong") Long oldStartTime, @Param("queryEndTimeLong") Long oldEndTime);


}
