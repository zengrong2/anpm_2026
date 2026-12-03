package com.wdkj.plugs.alarm.degradation.path.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.LogDegEventQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoQuery;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Map;

@Mapper
@Repository
public interface LogDegradationEventMapper  {

    /**
     * 劣化分析列表
     * @param clientids
     * @param logDegEventICBCPojo
     * @param pageBounds
     * @return
     */
    PageList<VLogDegEventLink> getDegEventList(@Param("clientids") List<Integer> clientids, @Param("logDegEventICBCPojo") LogDegEventQuery logDegEventICBCPojo, PageBounds pageBounds);

    /**
     * 劣化统计
     * @param clientids
     * @return
     */
    List<VDegEventNumber> getDegEventLinkNumber(@Param("clientids") List<Integer> clientids, @Param("logDegEventICBCPojo") LogDegEventQuery logDegEventICBCPojo);

    /**
     * 劣化链路历史列表
     * @param clientids
     * @param logDegEventInfoICBCPojo
     * @param pageBounds
     * @return
     */
    PageList<VLogDegEventLinkInfo> getDegEvent(@Param("clientids") List<Integer> clientids, @Param("logDegEventICBCPojo") LogDegEventInfoQuery logDegEventInfoICBCPojo, PageBounds pageBounds);


    List<VDegEventNumber> getDegEventLinkDegNumber(List<Integer> clientids, LogDegEventQuery logDegEventICBCPojo);

    List<SpecialData> getSpecialData();

    Map<String, Object> getLogEventRoute(@Param("logTracertId")String log_tracert_id);

    List<Map<String, String>> getDialConfig(@Param("orgId") Integer orgId);

    List<SnmpRepeat> getSnmpReatInfo();

}
