package com.wdkj.plugs.home.dao.mysql;

import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.po.AlarmStatisticsNumOptimize;
import com.wdkj.plugs.model.po.TaskStatisticsNumOptimize;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

/**
 * @ClassName HomePageMapper
 * @Description
 * @Author Mr.zou
 * @Date 2020/2/8 15:53
 */
@Mapper
@Repository
public interface IHomeOptimizationDao {

    /**
     * 获取专线总数
     *
     * @param param
     * @Return java.util.Map<java.lang.String, java.lang.Long>
     * @date 2020/2/8
     */
    @Deprecated
    Map<String, Long> getSpecialNum(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getSpecialBrokenCount(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getSpecialDegrCount(HomeQuery param) throws Exception;

    @Deprecated
    Map<String, Long> getSpecialNormalCount(HomeQuery param) throws Exception;

    @Deprecated
    List<Map<String, Object>> getSpecialWarnCount(HomeQuery param) throws Exception;

    @Deprecated
    List<String> getSpecialSnmpIp(HomeQuery param);

    //获取专线A、Zip
    List<String> getSpecialAZIp();

    Integer getSpecNumber(@Param("homeQuery") HomeQuery homeQuery);

    List<Integer> getSpecialId(@Param("homeQuery") HomeQuery homeQuery);

    @Deprecated
    Integer getErrorSpecialNum(@Param("homeQuery") HomeQuery homeQuery);

    @Deprecated
    Integer getBrokenOrDegradTaskNum(@Param("homeQuery") HomeQuery homeQuery, @Param("faultType") Integer faultType);

    @Deprecated
    Integer getUnStatusTaskNum(@Param("homeQuery") HomeQuery homeQuery);

    @Deprecated
    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimize(@Param("homeQuery") HomeQuery homeQuery);


    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimizeByEngineAlarmDerive(@Param("homeQuery") HomeQuery homeQuery);
    List<AlarmStatisticsNumOptimize> getAlarmStatisticsNumOptimizeByEngineAlarmDeriveHistory(@Param("homeQuery") HomeQuery homeQuery);

    List<TaskStatisticsNumOptimize> getTaskStatisticsNumOptimize(@Param("homeQuery") HomeQuery homeQuery);
}
