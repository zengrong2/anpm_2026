package com.wdkj.plugs.probetask.dao;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.model.bo.DashboardTaskQuery;
import com.wdkj.plugs.model.bo.SysDialAlarmQuery;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Mapper
public interface SysDialConfigMapper {
    int deleteByPrimaryKey(Integer id);

    int insert(SysDialConfig record);

    int insertSelective(SysDialConfig record);

    SysDialConfig selectByPrimaryKey(Integer id);

    int updateByPrimaryKeySelective(SysDialConfig record);

    int batchUpdateByPrimaryKeySelective(@Param("records") List<SysDialConfig> records);

    String queryDashboard(@Param("id") Integer id);

    int updateDashboard(@Param("name") String name, @Param("id") Integer id);

    int batachUpdateByPrimaryKeySelective(@Param("record") SysDialConfig record, @Param("orgIds") List<Integer> orgIds);

    int updateByPrimaryKey(SysDialConfig record);

    PageList<VSysDialConfigVo> selectList(@Param("userId") Integer userId, @Param("orgIds") List<Integer> orgIds,
                                          @Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery,
                                          @Param("pageNo") Integer pageNo, @Param("pageSize") Integer pageSize);

    Integer selectListNum(@Param("userId") Integer userId, @Param("orgIds") List<Integer> orgIds,
                          @Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery,
                          @Param("pageNo") Integer pageNo, @Param("pageSize") Integer pageSize);

    @Deprecated
    List<VChildrenSysDialConfigVo> selectChildrenTaskStrategyList(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    List<SysDialConfig> getListBy(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    SysDialConfig getOneByDesc(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    @Deprecated
    List<VSysDialConfigVo> selectAllList(@Param("userId") Integer userId, @Param("orgIds") List<Integer> orgIds, @Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    SysDefaultValue getDefaultValueById(@Param("id") Integer id);

    List<VSysSetting> getSetingList();

    void updateManualAlarm(SysDialAlarmQuery sysDialAlarmQuery);

    String getRoutePath(Integer parseInt);

    void updateHighAlarm(SysDialAlarmQuery sysDialAlarmQuery);

    List<SysGether> getProbeByIp(@Param("ip") String ip);

    List<CodeTable> getCodeTableListByParentType(@Param("parentType") String parentType);

    List<Map<String, Object>> getRunState();

    List<String> getProbeIpListByOrgId(@Param("orgId") Integer orgId);

    Integer getCount();

    SysGether getProbeByIpAndOrgId(@Param("sourceIp") String sourceIp, @Param("orgId") Integer orgId);

    List<SysGether> getProbeListByOrgId(@Param("orgId") Integer orgId);

    Group getGroupById(@Param("groupId") Integer groupId);

    void saveSnmpGroupRel(@Param("id") Integer id, @Param("groupId") Integer groupId);

    void deleteSnmpGoupRelById(@Param("id") Integer id);

    List<Integer> getGroupIdsById(@Param("id") Integer id);

    void saveDialTaskTime(DialTaskTime dialTaskTime);

    void deleteDialTaskTime(@Param("dialConfigId") Integer dialConfigId);

    List<Map<String, String>> getMsgConfigCon(@Param("id") String id);

    void updateMsgConById(@Param("id") Integer id, @Param("probeTaskIds") String probeTaskIds);

    void deleteMsgConById(@Param("id") Integer id);

    void updateSpecialProbeState(@Param("startState") Integer startState, @Param("id") Integer id);

    void batchUpdateSpecialProbeState(@Param("records") List<SpecialProbeState> records);

    void updateSpecialProbeTask(@Param("id") Integer id);

    List<SysDialConfig> queryTaskInfo(@Param("ids") List<Integer> idList);

    //通过SysDial 的id 获取
    List<SysDialConfig> queryTaskInfoByIds(@Param("ids") List<Integer> idList);

    List<VChildrenSysDialConfigVo> getLinkListByTaskId(@Param("pid") Integer pid);

    List<VChildrenSysDialConfigVo> selectChildrenTaskByparIds(@Param("parids") List<Integer> parids);

    String findpathByRespondIp(@Param("arr") String[] arr, @Param("sourceIp") String sourceIp);

    PageList<VDashboardTaskVo> dashboardTaskList(@Param("userId") Integer userId,
                                                 @Param("orgIds") List<Integer> orgIds,
                                                 @Param("query") DashboardTaskQuery dashboardTaskQuery,
                                                 PageBounds pageBounds);

    List<VDashboardTaskVo> data(@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    Integer selectListCount(@Param("userId") Integer userId, @Param("orgIds") List<Integer> orgIds, @Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    @Deprecated
    Map<String, Object> selectChildrenTaskStrategyCount(@Param("parentId") Integer parentId);

    @Deprecated
    List<Map<String, Object>> selectChildrenTaskStrategyCountList(@Param("ids") List<Integer> ids);

    List<VSysGetherVo> getGetherList(@Param("orgIds") List<Integer> orgIds, @Param("type") Integer type);

    VSysGetherVo getGethers(@Param("orgIds") List<Integer> orgIds, @Param("getherCode") String getherCode, @Param("sourceIp") String sourceIp);

    SysGether getSysGetherByProbeCodeAndLastDeviceIp(@Param("probeCode") String probeCode, @Param("lastDeviceIp") String lastDeviceIp);

    List<SysDialConfig> findSysDialConfigByGetherCodeAndOrgId(@Param("probeCode") String probeCode, @Param("orgId") Integer orgId);

    List<SysDialConfig> findSysDialConfigByParentIdsAndLastDeviceIp(@Param("sysDialConfigIds") List<Integer> sysDialConfigIds, @Param("lastDeviceIp") String lastDeviceIp);

    List<SysDialConfig> findSysDialConfigByIds(@Param("ids") List<Integer> ids);

    List<SysDialConfigTaskNumPo> findSysDialConfigTaskNumByIds(@Param("ids") List<Integer> ids);

    void batchUpdatePaishengAndUpdateTs(@Param("dias") List<SysDialConfig> dias, @Param("nowTimeStamp") Long nowTimeStamp);

    void batchDeleteUpdatePaishengAndUpdateTs(@Param("taskIds") List<Integer> ids,@Param("updateTs") Date date, @Param("nowTimeStamp") Long nowTimeStamp);

    void batchUpdatePaisheng(@Param("dias") List<SysDialConfig> dias, @Param("nowTimeStamp") Long nowTimeStamp);

    void batchDeleteDialTaskTime(@Param("ids") List<Integer> ids);

    void batchDeleteDialTask(@Param("ids") List<Integer> ids);

    void batchDeleteGoupRelById(@Param("ids") List<Integer> ids);

    void batchUpdateSpecialProbeTask(@Param("ids") List<Integer> ids);

    void batchUpdateNetDataDiscoverByTaskNum(@Param("taskNums") List<String> taskNums);

    void deleteNodeRouteData(@Param("ids") List<Integer> ids);

    void batchInsertCleanTaskExcute(@Param("taskIds") List<Integer> taskIds, @Param("nowTime") Date nowTime);

    void batchUpdateCleanTaskExcute(@Param("taskIds") List<Integer> taskIds, @Param("nowTime") Date nowTime);


    List<Map<String, Object>> findGroupInfosByTaskId(@Param("id") Integer id);

    List<Map<String, Object>> findGroupInfosByTaskIds(@Param("ids") List<Integer> ids);

    List<Map<String, Object>> findGroupInfosByTaskIdPage(@Param("lastMaxId") Integer lastMaxId);

    List<Map<String, Object>> findGroupByTaskIds(@Param("groupIds") List<Integer> groupIds);

    List<DialTaskTimePo> getDateTimes(@Param("taskIds") List<Integer> taskIds);

    Integer getSysDialConfigMaxId();

    List<JSONObject> getDict(@Param("type") String type);

    Group getGroupByName(@Param("name") String name, @Param("orgId") Integer orgId);


    PageList<EngineRoute> getEngineRoutes(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery, PageBounds pageBounds);

    SysDialConfig getById(@Param("id") Integer Id);

    List<RouteBarChart> findRouteBarChartByTaskId(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    List<DataTable> getDataTableByKey(@Param("key") String key);

    List<EngineRouteTaskLinkNumPo> getEngineRouteCount(@Param("taskIds") List<Integer> taskIds);

    List<EngineRouteView> getNewestRoute(@Param("taskIds") List<Integer> taskIds);

    List<EngineRouteView> getNewestRoutePage(@Param("lastMaxId") Integer lastMaxId);

    RouteBarChart getRouteBarChartLastByTaskId(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery, @Param("firstOldRouteId") Integer firstOldRouteId);

    RouteBarChart getEngineRouteCodeByRouteId(@Param("routeId") Integer routeId);

    RouteBarChart getRouteBarChartFirstByTaskId(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    List<VSysGetherVo> getherCodeAll(@Param("getherCodeAll") List<String> getherCodeAll);

    void batchUpdatePeertopeerTopologyByTaskIds(@Param("taskIds") List<Integer> taskIds);

    List<SysDialConfig> findSysDialConfigByGetherCode(@Param("getherCode") String getherCode);

    List<EngineRoute> findEngineRouteByTaskIds(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    List<NodeIpDeviceName> findDeviceDestNameByOrgIds(@Param("orgIds") List<Integer> orgIds);

    List<NodeIpDeviceName> findDeviceInterfaceNameByOrgIdsAndProbeIds(@Param("orgIds") List<Integer> orgIds, @Param("getherCodes") List<String> getherCodes);

    List<NodeIpDeviceName> findDeviceNameByOrgIdsAndProbeIds(@Param("orgIds") List<Integer> orgIds, @Param("probeIds") List<Integer> probeIds);

    List<SysGether> findSysGetherByProbeIds(@Param("probeIds") List<Integer> probeIds);

    List<TaskNodeDeviceInterfaceIpData> findTaskNodeDeviceInterfaceIpData(@Param("orgIds") List<Integer> orgIds);

    List<SysDialConfig> calculateGetherPacketNumByGetherIp(@Param("getherIp") String getherIp, @Param("keyList") List<String> keyList);

    VSysGetherVo getGethersByGetherCode(@Param("getherCode") String getherCode);

    List<Integer> getDeviceTypeByDestType(@Param("destType") Integer destType);

    DeviceType findDeviceNameByName(@Param("destTypeName") String destTypeName);

    void insertDeviceType(DeviceType newDeviceType);

    List<SysDialConfigDynamicIpVO> findDestIpToMac(@Param("mac") String mac, @Param("getherCode") String getherCode);

    void batchDeleteDashboardComponentCoordinateByTaskIds(@Param("taskIds") List<Integer> taskIds);

    void batchDeleteDashboardMonitorTargetSpreadTaskByTaskIds(@Param("taskIds") List<Integer> taskIds);

    Integer queryTaskConfigTypeById(@Param("id") Integer taskId);

    VSysGetherVo getGethersBySourceIp(@Param("sourceIp") String sourceIp, @Param("orgId") Integer orgId);

    SysDialConfig selectBySelective(@Param("sysDialConfigQuery") SysDialConfigQuery sysDialConfigQuery);

    List<SysDialConfig> findUpdateSysDialConfigByIds(@Param("ids") List<Integer> ids);

    List<OrgVo> findSysOrgByOrgIds(@Param("orgIds") List<Integer> orgIds);

    List<Group> queryGroups();


    Integer queryDialConfigAssociatedSpecial(@Param("ids") List<Integer> ids);

    List<SysDialConfigStartStatePo> selectStartStateByPrimaryKey(@Param("ids") List<Integer> idList);

    void clearExtractDialQualityData(@Param("taskIds") List<Integer> taskIds);
}