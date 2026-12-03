package com.wdkj.plugs.rphealthy.dao.mysql;

import com.wdkj.plugs.model.bo.SnmpHealthQuery;
import com.wdkj.plugs.model.po.EngineRoute;
import com.wdkj.plugs.model.po.ExtractDialQualityData;
import com.wdkj.plugs.model.po.RunTimeDataPo;
import com.wdkj.plugs.model.po.StatLinkDayInfo;
import com.wdkj.plugs.model.vo.OrgVo;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.model.vo.VSnmpHealthData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * description: snmp报表
 * author: zj
 * date: 2020-03-17 12:55
 **/
@Mapper
public interface ISnmpHealthDao {

    @Deprecated
    List<VSnmpHealthData> getDeleteRepeat();

    List<Map<Integer, String>> getDevIdsByGroupId();

    @Deprecated
    List<StatLinkDayInfo> getSnmpEvent(@Param("intStartTime")Integer intStartTime, @Param("intEndTime")Integer intEndTime);

    List<VSnmpHealthData> getSnmpIdAndLink(@Param("healthQuery")SnmpHealthQuery healthQuery);

    List<Map<String,Object>> getSnmpIdAndLink2(@Param("healthQuery")SnmpHealthQuery healthQuery);

    List<VNodeQualityEventInfo> findAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") String startTime,@Param("endTime") String endTime);

    List<VNodeQualityEventInfo> findNewAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<VNodeQualityEventInfo> findHistoryAllEngineEventByIds(@Param("taskIds")List<Integer> taskIds,@Param("startTime") Long startTime,@Param("endTime") Long endTime);

    List<OrgVo> findSysOrgByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<EngineRoute> queryEngineRoutes(@Param("bizDataIds")List<Integer> bizDataIds);

    List<RunTimeDataPo> getRunTimeDataList(@Param("startTime") Long startTime,
                                           @Param("endTime") Long endTime,
                                           @Param("type") Integer type,
                                           @Param("taskIds") List<Integer> taskIds);


    List<ExtractDialQualityData> findEventExtractDialQualityData(@Param("startTime") Long startTime, @Param("endTime") Long endTime);
}
