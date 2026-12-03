package com.wdkj.plugs.dashboard.dao;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Map;

@Mapper
@Repository
public interface IDashboardComponentDao {
	int deleteByPrimaryKey(Integer id);

	int insert(DashboardComponent record);

	DashboardComponent selectByPrimaryKey(Integer id);

	int updateByPrimaryKeySelective(DashboardComponent record);

	int updateByPrimarySelective(@Param("component") DashboardComponent record,@Param("ids") List<Integer> ids);

	List<VDashboardComponent> getListByViewId(@Param("viewId") Integer viewId);

	List<VDashboardComponent> getListByName(@Param("name") String name, @Param("id") Integer id, @Param("viewId") Integer viewId);

	List<Map<String, String>> typeList();

	int deleteByIds(@Param("ids")String ids);

	void deleteByViewId(@Param("viewId")Integer viewId);

	List<Map<String, String>> provinceList();

	void deleteMonitorObjByViewId(@Param("viewId")Integer viewId);

	void saveMonitorObj(@Param("obj")DashboardMonitorObj obj);

	void deleteMonitorObjByComentId(@Param("componentId")Integer componentId);

	List<SysDialConfigVO> getDialTaskList();

	List<DashboardBackgroundImage> findPathTopologyBackgroundImageList(@Param("topoIds")List<Integer> topoIds);

	List<DashboardBackgroundImage> findPhysicTopologyBackgroundImageList(@Param("topoIds")List<Integer> topoIds);

	DashboardBackgroundImage getDefaultBackgroundImage();

    List<DashboardComponent> findComponentByViewId(Integer viewId);

	/**
	 * 监测目标任务分布图
	 */
	void deleteDashboardMonitorTargetSpreadTaskByComentId(@Param("dashboardComponentId")Integer dashboardComponentId);

	void deleteDashboardComponentCoordinateByComentId(@Param("dashboardComponentId")Integer dashboardComponentId, @Param("userId")Integer userId);

	DashboardComponentCoordinate getDashboardComponentCoordinateByComponentIdAndUserId(@Param("dashboardComponentId")Integer dashboardComponentId, @Param("userId")Integer userId);

	List<MonitorTargetSpreadTaskInfo> findMonitorTargetSpreadTaskInfoByComponentIds(@Param("componentIds")List<Integer> componentIds);

	BackgroundImageVo getBackgroundImageVoById(@Param("backgroundImageId")Integer backgroundImageId);

	List<Integer> findSysDialConfigIdsByIds(@Param("taskIds")List<Integer> taskIds);

	void deleteByViewIdAndNotComponentIds(@Param("viewId")Integer viewId, @Param("componentIds")List<Integer> componentIds);

	int insertDashboardComponentCoordinate(@Param("dashboardComponentCoordinate")DashboardComponentCoordinate dashboardComponentCoordinate);

	int batchUpdateDashboardComponentCoordinateById(@Param("dashboardComponentCoordinates") List<DashboardComponentCoordinate> dashboardComponentCoordinates);

	DashboardComponentCoordinate queryDashboardComponentCoordinates(@Param("userId") Integer userId,@Param("dashboardComponentId") Integer dashboardComponentId,@Param("taskId") Integer taskId);

	VDashboardComponent getVDashboardComponentById(@Param("dashboardComponentId")Integer dashboardComponentId);

	List<DashboardMonitorTargetSpreadTask> findMonitorTargetSpreadTaskByComponentIdAndUserId(@Param("dashboardComponentId")Integer dashboardComponentId);

	List<DashboardComponentCoordinate> findDashboardComponentCoordinateByComponentIdAndUserId(@Param("dashboardComponentId")Integer dashboardComponentId, @Param("userId")Integer userId);

	List<VSysDialConfigVo> findTaskByTaskIds(@Param("taskIds")List<Integer> taskIds);

	List<Integer> findMonitorTargetSpreadTaskIdByComponentId(@Param("dashboardComponentId")Integer dashboardComponentId);

	void deleteDashboardMonitorTargetSpreadTaskByDashboardComponentId(@Param("dashboardComponentId")Integer dashboardComponentId);

	List<Integer> findByDashboardComponentIdAndUserId(@Param("dashboardComponentId")Integer dashboardComponentId, @Param("userId")Integer userId);

	void deleteCoordinateByComponentIdAndUserIdAndTaskIds(@Param("dashboardComponentId")Integer dashboardComponentId, @Param("userId")Integer userId,@Param("taskIds") List<Integer> taskIds);

	void batchInsertDashboardMonitorTargetSpreadTasks(List<DashboardMonitorTargetSpreadTask> dashboardMonitorTargetSpreadTasks);

    List<VDashboardComponentTopoInfo> findPathTopoNameByIds(@Param("topoIds")List<String> topoIds);

	void deleteComponentTaskGroupByComponentId(@Param("dashboardComponentId")Integer dashboardComponentId);

	void batchInsertComponentTaskGroup(List<DashboardComponentTaskGroup> dashboardComponentTaskGroups);

    void deleteComponentRealAlarmConfigByComponentId(@Param("dashboardComponentId")Integer dashboardComponentId);

	void batchInsertComponentRealAlarmConfig(List<DashboardComponentRealAlarmConfig> dashboardComponentRealAlarmConfigs);

    List<DashboardComponentTaskGroupVo> findComponentTaskGroupVoByComponentId(@Param("componentId")Integer componentId);

    List<DashboardComponentRealAlarmConfig> findComponentRealAlarmConfigByComponentId(@Param("componentId")Integer componentId);

    List<DashboardComponentRealAlarmConfig> getDashboardComponentRealAlarmConfigListByComponentId(@Param("componentIds")List<Integer> componentIds);

    List<DashboardComponentTaskGroup> getDashboardComponentTaskGroupListByComponentId(@Param("componentIds") List<Integer> componentIds);

	List<VDashboardComponent> getListAll();

	List<Integer> findDashboardComponentByTypeCode(@Param("typeCode")String typeCode);

    List<User> findOnlineStatusUser();
}