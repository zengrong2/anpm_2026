package com.wdkj.plugs.dashboard.dao;

import com.wdkj.plugs.model.po.DashboardMonitorObj;
import com.wdkj.plugs.model.po.MonitorTaskLinkPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface IDashboardMonitorMapper {

    List<Integer> getObjIdsByCommentId(@Param("componentId") Integer id);

    List<MonitorTaskLinkPO> getTaskLinkId(@Param("taskIds") List<Integer> taskIds, @Param("taskType") Integer taskType);

    List<DashboardMonitorObj> getDashboardMonitorByComponentId(@Param("componentIds") List<Integer> componentIds);

    List<MonitorTaskLinkPO> getTaskName(@Param("taskIds")List<Integer> taskIds, @Param("objType")Integer objType);
}