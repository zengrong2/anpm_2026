package com.wdkj.plugs.dashboard.dao;

import com.wdkj.plugs.model.po.DashboardAggregation;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.VDashboardAggregation;
import com.wdkj.plugs.model.vo.dashboard.DashboardAggregationIndicatorVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Repository;

import java.util.List;

@Mapper
@Repository
public interface IDashboardAggregationDao {
    int deleteByPrimaryKey(String id);

    int insert(DashboardAggregation record);

    DashboardAggregation selectByPrimaryKey(String code);

    int updateByPrimaryKeySelective(DashboardAggregation record);

    List<VDashboardAggregation> getListByViewId(@Param("viewId") Integer viewId);

    List<VDashboardAggregation> getListByName(@Param("name") String name, @Param("id") String id, @Param("viewId") Integer viewId);


    int deleteByIds(@Param("ids") List<String> ids);

    void deleteByViewId(@Param("viewId") Integer viewId);

    List<VDashboardAggregation> getListByComponentIds(@Param("componentIds")List<Integer> componentIds);


    List<DashboardAggregationIndicatorVo> findDashboardAggregationTask(@Param("taskType") Integer objectType,
                                                                       @Param("taskIds") List<Integer> taskIds,
                                                                       @Param("orgIds") List<Integer> orgIds,
                                                                       @Param("orderBy") Integer orderBy);



    List<DashboardAggregationIndicatorVo> queryDeviceData(@Param("orgIds") List<Integer> orgIds,
                                                          @Param("taskIds") List<Integer> taskIds);

    List<VDashboardAggregation> findListByViewId(@Param("viewIds") List<Integer> componentIds);

    List<DashboardAggregationIndicatorVo> findDashboardAggregationPathTopologyTask(@Param("orgIds") List<Integer> orgIds);

    List<DashboardAggregationIndicatorVo> findDashboardAggregationPhysicTopologyTask(@Param("orgIds") List<Integer> orgIds);


    List<DashboardAggregation> findAggregationByComponentIds(@Param("componentIds") List<Integer> componentIds);
}