package com.wdkj.plugs.probetask.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.DashboardTaskQuery;
import com.wdkj.plugs.model.bo.SysDialAlarmQuery;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import org.apache.ibatis.annotations.Param;

import java.io.InputStream;
import java.util.List;
import java.util.Map;


public interface SysDialConfigService {

    /**
     * 任务策略管理查询
     *
     * @param orgIds
     * @param sysDialConfigQuery
     * @param pageNo
     * @param pageSize
     * @return
     */
    MyPage<VSysDialConfigVo> selectList(User user, SysDialConfigQuery sysDialConfigQuery,
                                        Integer pageNo, Integer pageSize);

    @Deprecated
    MyPage<VSysDialConfigVo> selectAllPage(User user, SysDialConfigQuery sysDialConfigQuery, Integer pageNo, Integer pageSize);

    /**
     * 子任务策略管理查询
     *
     * @param sysDialConfigQuery
     * @return
     */
    @Deprecated
    List<VChildrenSysDialConfigVo> selectChildrenTaskStrategyList(SysDialConfigQuery sysDialConfigQuery);

    @Deprecated
    List<VChildrenSysDialConfigVo> selectChildrenTaskByparIds(@Param("parids") List<Integer> parids);

    List<VChildrenSysDialConfigVo> getLinkListByTaskId(Integer pid);

    /**
     * 根据ids修改状态
     *
     * @param ids
     * @param status
     */
    Result<?> updateStatus(String ids, Integer startState, Integer count);

    /**
     * ip段重复验证
     *
     * @param sysDialConfig
     * @return
     */
    List<SysDialConfig> ipValidation(SysDialConfigQuery sysDialConfigQuery) throws Exception;

    /**
     * 删除
     *
     * @param ids
     * @return
     */
    Result<?> delete(String ids, Integer count);

    /**
     * 验证任务
     *
     * @param sysDialConfig
     * @return
     */
    List<SysDialConfig> validationTask(SysDialConfig sysDialConfig);

    String setTaskCode(Integer configType, String routePath);

    /**
     * 保存
     *
     * @param sysDialConfig
     */
    SysDialConfig save(SysDialConfig sysDialConfig) throws ServiceException;

    /**
     * 处理拨测任务nat类型
     *
     * @param sysDialConfig
     */
    SysDialConfig handleNatTask(SysDialConfig sysDialConfig);


    /**
     * 根据id更新
     *
     * @param sysDialConfig
     */
    void updateById(SysDialConfig sysDialConfig) throws ServiceException;


    /**
     * 导入数据更新
     *
     * @param sysDialConfig
     */
    void importExcelDataUpdate(SysDialConfig sysDialConfig) throws ServiceException;

    /**
     * 根据查询条件查询
     *
     * @param sysDialConfigQuery
     * @return
     */
    List<VSysDialConfigVo> selectAllList(User user, SysDialConfigQuery sysDialConfigQuery);

    /**
     * 修改任务的目标名称
     *
     * @param config
     * @return
     */
    void updateTaskDestIpName(SysDialConfig config);

    Map<Integer, String> queryDialConfigVoDestIpName(List<Integer> taskIds);

    List<List<Object>> getExcelList(InputStream inputStream) throws Exception;

    List<List<Object>> makeUp(List<Object> title, List<List<Object>> excleList);

    /**
     * @param excelPojo
     * @param sysDialConfigQuery
     * @return
     */
    @Deprecated
    List<List<Object>> checkIpSection(VExcel excelPojo, SysDialConfigQuery sysDialConfigQuery) throws Exception;

    @Deprecated
    List<List<Object>> checkSysProbeIpedConfig(VExcel excelPojo);

    void adds(VExcel excelData, SysDialConfigQuery sysDialConfigQuery, User user, Integer licenseNum);

    /**
     * 验证端口号
     *
     * @param
     * @param configType
     * @param sourcePort
     * @param destPort
     */
    Result<?> validationPort(Integer taskType, Integer configType, Integer sourcePort, Integer destPort) throws Exception;

    List<VSysSetting> getSetingList();

    void updateAlarmConfig(SysDialAlarmQuery sysDialAlarmQuery);

    @Deprecated
    Map<String, Map<String, String>> getDevMap();

    @Deprecated
    String getTaskType(Integer configType);

    boolean getProbeByIp(String sourceIp);

    void updateTaskPlans(String ids, SysDialConfig sysDialConfig);

    Result<?> validationFlag(String string, boolean statusFlag);

    List<Map<String, Object>> getRunState();

    Result<?> lisenceCheck();

    Integer getLisenceNum();

    SysDialConfig setRandomPort(SysDialConfig sysDialConfig);

    @Deprecated
    SysGether getProbeByIpAndOrgId(String sourceIp, Integer orgId);

    boolean isDelGroup(List<Integer> groupIds);

    List<Integer> getGroupIds(Integer id);

    List<SysDialConfig> queryTaskInfo(Integer[] idList);


    List<SysDialConfig> queryTaskInfoByIds(Integer[] idList);

    List<SysDialConfig> validationTaskAdd(SysDialConfig sysDialConfig);

    String findpathByRespondIp(String[] arr, String sourceIp);

    PageList<VDashboardTaskVo> dashboardTaskList(User user, DashboardTaskQuery dashboardTaskQuery);

    List<VDashboardTaskVo> data(List<Integer> orgIds);

    @Deprecated
    Map<String, Object> selectChildrenTaskStrategyCount(Integer parentId);

    @Deprecated
    List<Map<String, Object>> selectChildrenTaskStrategyCountList(List<Integer> ids);

    List<VSysGetherVo> getGetherList(List<Integer> orgIds, Integer type);

    VSysGetherVo getGethers(List<Integer> orgIds, String getherCode, String sourceIp);

    List<VSysGetherVo> getGethers(List<String> getherCodeAll);

    Map<String, Object> getDialDefaultConfig();

    Result<?> validationDestIpPassNode(SysDialConfig sysDialConfig);

    @Deprecated
    List<Map<String, Object>> findGroupInfosByTaskId(Integer id);

    List<Map<String, Object>> findGroupInfosByTaskIds(List<Integer> id);

    List<Map<String, Object>> findGroupByTaskIds(List<Integer> groupIds);

    List<DialTaskTimePo> getDateTimes(List<Integer> taskIds);

    Object getTaskFrequency();

    Object getDnatTaskFrequency();


    void checkPacketParam(Integer dialInterval, Integer packetNum, Integer packetSize) throws ServiceException;

    PageList<EngineRoute> getEngineRoutes(SysDialConfigQuery sysDialConfigQuery);

    EngineRoute getEngineActiveRoute(Integer taskId);

    PageList<EngineRoute> getEngineRoutesByTaskId(Integer taskId);

    List<RouteBarChart> findRouteBarChartByTaskId(SysDialConfigQuery sysDialConfigQuery);

    List<CodeTable> getCodeTableListByParentType(String parentType);

    List<DataTable> getDataTableByKey(String key);

    List<EngineRouteTaskLinkNumPo> getEngineRouteCount(List<Integer> ids);

    List<EngineRouteView> getNewestRoute(List<Integer> taskIds);

    Boolean calculateGetherPacketNum(Integer dialInterval, Integer packetNum, String getherCode, Boolean isAdd);

    List<EngineRoute> findEngineRouteByTaskIds(SysDialConfigQuery sysDialConfigQuery);

    List<NodeIpDeviceName> findDeviceDestNameByOrgIds(List<Integer> orgIds);

    List<NodeIpDeviceName> findDeviceInterfaceNameByOrgIdsAndProbeIds(List<Integer> orgIds, List<String> getherCodes);

    List<NodeIpDeviceName> findDeviceNameByOrgIdsAndProbeIds(List<Integer> orgIds, List<Integer> probeIds);

    List<SysGether> findSysGetherByProbeIds(List<Integer> probeIds);

    List<TaskNodeDeviceInterfaceIpData> findTaskNodeDeviceInterfaceIpData(List<Integer> orgIds);

    Double calculateGetherPacketNumByGetherIp(String getherIp, List<String> keyList);

    VSysGetherVo getGethersByGetherCode(String getherCode);

    List<Integer> getDeviceTypeByDestType(Integer destType);

    List<SysDialConfigDynamicIpVO> findDestIpToMac(String mac, String getherCode, Integer taskId);

    VSysGetherVo getGethersBySourceIp(String sourceIp, Integer orgId);

    SysDialConfig getDialConfigBySelective(SysDialConfig sysDialConfig);

    List<OrgVo> findSysOrgByOrgIds(List<Integer> orgIds);

    MyPage<VSysDialConfigVo> selectTaskStrategyList(SysDialConfigQuery sysDialConfigQuery, User user);

    void saveDialTaskTime(SysDialConfig sysDialConfig);


    Integer queryDialConfigAssociatedSpecial(List<Integer> ids);
}
