package com.wdkj.plugs.home.dao.mysql;

import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.po.AlarmStatisticsNumOptimize;
import com.wdkj.plugs.model.po.TaskStatisticsNumOptimize;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * @ClassName IHomeRelayDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/4/23 10:38
 */
@Mapper
@Repository
public interface IHomeRelayDao {


    List<Integer> getSnmpNumber(@Param("homeQuery") HomeQuery homeQuery);

    Integer getSnmpNumberByDate(@Param("homeQuery") HomeQuery homeQuery);

    @Deprecated
    Integer getErrorSnmpNum(@Param("homeQuery")HomeQuery homeQuery);

    @Deprecated
    Integer getBrokenOrDegradTaskNum(@Param("homeQuery")HomeQuery homeQuery,@Param("faultType") Integer brokenType);

    @Deprecated
    Integer getUnStatusTaskNum(@Param("homeQuery")HomeQuery homeQuery);


    //获取中继本对端ip
    List<String> getRelaySrcAndDestIp();

    @Deprecated
    Map<String, Long> getLinkBrokenCount(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getLinkDegrCount(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getLinkNormalCount(HomeQuery param) throws Exception;

    //获取中继数量
    @Deprecated
    Map<String,Long> getRelayNum(HomeQuery param);

    @Deprecated
    List<Map<String, Object>> getRelayWarnCount(HomeQuery param);

    @Deprecated
    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimize(@Param("homeQuery")HomeQuery homeQuery);

    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimizeByEngineAlarmDerive(@Param("homeQuery")HomeQuery homeQuery);
    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimizeByEngineAlarmDeriveHistory(@Param("homeQuery")HomeQuery homeQuery);

    List<TaskStatisticsNumOptimize> getTaskStatisticsNumOptimize(@Param("homeQuery") HomeQuery homeQuery);
}

