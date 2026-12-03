package com.wdkj.plugs.rphealthy.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpHealthQuery;
import com.wdkj.plugs.model.po.SnmpHealthEventInfoData;
import com.wdkj.plugs.model.po.SnmpHealthExtractInfoData;
import com.wdkj.plugs.model.po.SnmpHealthRunTimeData;
import com.wdkj.plugs.model.po.SpecialRunTimeInfoPo;
import com.wdkj.plugs.model.vo.VSnmpHealthData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * description: snmp报表
 * author: zj
 * date: 2020-03-17 12:55
 **/
@Mapper
public interface ISnmpHealthClickDao {

    /**
     * 查询snmp报表数据
     *
     * @param snmpHealthQuery
     * @return
     */
    @Deprecated
    List<VSnmpHealthData> getSnmpHealthData(@Param("snmpHealthQuery") SnmpHealthQuery snmpHealthQuery, PageBounds pageBounds);


    @Deprecated
    PageList<VSnmpHealthData> getHealthPathData(@Param("healthQuery") SnmpHealthQuery healthQuery, @Param("ids") List<Integer> ids);

    @Deprecated
    SnmpHealthQuery getExtractTime(SnmpHealthQuery healthQuery, List<Integer> ids);

    @Deprecated
    List<SnmpHealthRunTimeData> queryRunTimeData(@Param("healthQuery") SnmpHealthQuery healthQuery);

    List<SnmpHealthRunTimeData> queryRunTimeDataTemp(@Param("taskIds") List<Integer> taskIds , @Param("healthQuery") SnmpHealthQuery healthQuery);

    List<SnmpHealthExtractInfoData> querySnmpExtractData(@Param("healthQuery") SnmpHealthQuery healthQuery);

    @Deprecated
    List<SnmpHealthEventInfoData> querySnmpEventData(@Param("healthQuery") SnmpHealthQuery healthQuery);


    List<SnmpHealthEventInfoData> querySnmpEventDataTemp(@Param("taskIds") List<Integer> taskIds ,@Param("healthQuery") SnmpHealthQuery healthQuery);

    List<SnmpHealthRunTimeData> getOldRunTimeTaskListTemp(@Param("ids") List<Integer> ids, @Param("queryStartTimeLong") Long oldStartTime, @Param("queryEndTimeLong") Long oldEndTime);

}
