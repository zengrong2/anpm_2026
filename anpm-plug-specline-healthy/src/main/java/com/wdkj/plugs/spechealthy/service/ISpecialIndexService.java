package com.wdkj.plugs.spechealthy.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.vo.VSpecialIndex;
import com.wdkj.plugs.model.vo.VSpecialIndexSortInfo;

import java.util.List;
import java.util.Map;

/**
 * @ClassName ISpecialIndexService
 * @Description TODO
 * @Author Mr.xie
 * @Date 2020/1/14 15:42
 */
public interface ISpecialIndexService {

    /**
     * 查询专线可用率和优良率趋势图
     *
     * @param specialIndexQuery
     * @Return java.util.Map<java.lang.String, java.util.List < java.util.List < java.lang.String>>>
     * @date 2020/7/2
     */
    Map<String, Object> getGoodRateTrend(SpecialIndexQuery specialIndexQuery) throws Exception;

    /**
     * 查询专线运营商无责优良率、可用率(抽取表)
     *
     * @Return java.util.Map<java.lang.String, java.util.List < java.util.Map < java.lang.String, java.lang.Object>>>
     * @date 2020/9/9
     */
    @Deprecated
    Map<String, List<Map<String, Object>>> getOptExtractNrGoodRate(SpecialIndexQuery specialIndexQuery);

    Map<String, Object> getSpecialExtractIndexList(SpecialIndexQuery specialIndexQuery, User user);

    List<VSpecialIndexSortInfo> querySpecialExportIndexList(SpecialIndexQuery specialIndexQuery, User user);

    Map<String, Object> getSpecialExtractIndexListNew(SpecialIndexQuery specialIndexQuery, User user);
    /**
     * 获取设备信息
     *
     * @param
     * @Return java.util.List<com.cba.core.entity.SpecialIndex>
     * @date 2020/1/14
     */
    Map<String, Map<String, String>> getDevMap() throws Exception;

    List<VSpecialIndex> getSpecialExtractMap(SpecialIndexQuery specialIndexQuery, User user) throws Exception;


}
