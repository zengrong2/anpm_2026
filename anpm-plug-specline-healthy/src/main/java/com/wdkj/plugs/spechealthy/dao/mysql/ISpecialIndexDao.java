package com.wdkj.plugs.spechealthy.dao.mysql;

import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * @ClassName SpecialIndexMapper
 * @Description TODO
 * @Author Mr.xie
 * @Date 2020/1/14 15:39
 */
@Mapper
@Repository
public interface ISpecialIndexDao {


    List<SpecialFaultAndId> finFaultBySpeIds(@Param("specialIds") List<Integer> specialIds,@Param("startTime") String startTime, @Param("endTime") String endTime);

    List<VSpecialIndex> getMapSpecialDataNewDev(@Param("orgIdList") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialIndexQuery specialIndexQuery,@Param("provinceCodes")List<String> provinceCodes);

    List<SnmpRepeat> getSnmpReatInfo() throws Exception;

    List<Map<String, String>> getDialConfig() throws Exception;
    /**
     * 健康档案-运营商
     *
     * @param specialIndexQuery
     * @return
     * @throws Exception
     */
    List<VSpecialExOperator> getSpecialOptNewDev(SpecialIndexQuery specialIndexQuery);



    List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

    /**
     * 使用新表进行的查询，
     *
     * @param orgIds
     * @param userId
     * @param specialIndexQuery
     * @return
     * @throws Exception
     */
    /*List<VSpecialIndexSortInfo> getSnmpSpecialDataNewDev(@Param("orgIdList") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialIndexQuery specialIndexQuery);*/

    List<VSpecialIndexSortInfo> getSnmpSpecialDataNewDevTemp(@Param("orgIdList") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialIndexQuery specialIndexQuery);

    List<SpecialMatchFlow> querySpecialMatchFlow(@Param("specialIds") List<Integer> specialIdAll);

    @Deprecated
    List<VSpecialIndex> getSpecialProbeList(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<String> getSpecialDataTime(Map<String, Object> map) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialSnmpHourTime(Map<String, Object> map) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialProbeHourTime(Map<String, Object> map) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialSnmpFaultTime(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialFaultTime> getSpecialProbeFaultTime(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialOperator> getOptSpecialList(SpecialIndexQuery specialIndexQuery) throws Exception;

    /**
     * 获取运营商专线数据-linkIds,可用率,优良率
     *
     * @param specialIndexQuery
     * @return
     * @throws Exception
     */
    @Deprecated
    List<VSpecialOperator> getOptProbeSpecial(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialIndex> getSpecialJustSnmpList(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialIndex> getSpecialReverseSnmpList(SpecialIndexQuery specialIndexQuery) throws Exception;

    @Deprecated
    List<VSpecialIndex> getSnmpSpecialDataList(@Param("orgIdList") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialIndexQuery specialIndexQuery);

    @Deprecated
    List<VSpecialIndex> getProbeSpecialDataList(@Param("orgIdList") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialIndexQuery specialIndexQuery);

    List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<Integer> selectSpecialIdByGroupIds(@Param("groupIds") List<Integer> groupIds);

    List<SpecialTaskGroupPo> selectGroupAll();

    List<OrgVo> findSysOrgByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<SnmpRepeat> findSnmpRepeat(@Param("orgIds")List<Integer> orgIds);

    List<EngineRoute> findEngineRoute(@Param("orgIds")List<Integer> orgIds);

    List<EngineRoute> findEngineRouteTemp(@Param("orgIds")List<Integer> orgIds,@Param("startTime") Long startTime, @Param("endTime") Long endTime, @Param("query") SpecialIndexQuery query);

    List<RunTimeDataPo> getRunTimeDataList(@Param("startTime") Long startTime,
                                           @Param("endTime") Long endTime,
                                           @Param("type") Integer type,
                                           @Param("taskIds") List<Integer> taskIds);

    List<ExtractDialQualityData> findEventExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);

}
