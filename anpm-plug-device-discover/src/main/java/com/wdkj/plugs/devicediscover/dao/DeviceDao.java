package com.wdkj.plugs.devicediscover.dao;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.po.RpingTaskRGroup;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.device.*;
import com.wdkj.plugs.model.vo.VRingCmd;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.Date;
import java.util.List;

/**
 * @class: DeviceDao
 * @description:
 * @author: lh
 * @create: 2023-02-28 17:17
 **/

@Mapper
@Component
public interface DeviceDao {


    /**
     * 分页查询
     *
     * @param query
     * @param orgIds
     * @param pageBounds
     * @return
     */
    PageList<Device> list(@Param("query") DeviceQuery query, @Param("orgIds") List<Integer> orgIds, PageBounds pageBounds, @Param("groupIds") String[] groupIds);

    List<Device> list(@Param("query") DeviceQuery query, @Param("orgIds") List<Integer> orgIds, @Param("groupIds") String[] groupIds);


    /***
     *  此接口，主要用于为前端提供 设备下拉查询进行服务
     * @author zxq(956607644 @ qq.com)
     * @date 2025/6/13 15:17
     * @param query
     @param orgIds
     @param groupIds
      * @return java.util.List<com.wdkj.plugs.model.po.device.Device>
     */
    List<Device> listDeviceNameAll(@Param("query") DeviceQuery query, @Param("orgIds") List<Integer> orgIds, @Param("groupIds") String[] groupIds);


    /**
     * 新增
     *
     * @param device
     * @return
     */
    int add(Device device);

    int batchAdd(@Param("devices") List<Device> devices);

    /**
     * 修改
     *
     * @param device
     * @return
     */
    int update(Device device);

    int updateGroupIds(Device device);

    int updateData(@Param("id") Integer id, @Param("devId") Integer devId);

    /**
     * 删除
     *
     * @param ids
     * @return
     */
    int delete(Integer[] ids);

    /**
     * 根据设备id查询采集任务
     *
     * @param ids
     * @return
     */
    int querySnmpDevInfoByDevId(Integer[] ids);

    int queryRpingDevInfoByDevId(Integer[] ids);

    /**
     * 根据设备id查询采集任务
     *
     * @param id
     * @return
     */
    List<JSONObject> getSnmpTaskByDevId(@Param("id") Integer id);

    /**
     * 根据id查询
     *
     * @param id
     * @return
     */
    Device getById(Integer id);

    /**
     * 查询
     *
     * @param orgIds
     * @return
     */
    List<Device> getDeviceDataList(@Param("orgIds") List<Integer> orgIds);

    /**
     * 根据名称和组织id查询数据
     *
     * @param deviceName
     * @param orgId
     * @return
     */
    List<Device> getDataByNameAndOrgId(@Param("deviceName") String deviceName, @Param("orgId") Integer orgId);

    List<Device> getDataByIpAndOrgId(@Param("deviceIp") String deviceIp, @Param("orgId") Integer orgId);

    Integer queryByGetherCode(@Param("getherCode") String getherCode, @Param("orgIds") List<Integer> orgIds);

    Integer queryByGetherCodeAndAuthorizedOrg(@Param("getherCode") String getherCode, @Param("orgId") Integer orgId);

    Integer devCheckUnique(@Param("getherCode") String getherCode, @Param("deviceIp") String deviceIp, @Param("id") Integer id);

    Integer queryIdByGroup(@Param("groupName") String groupName, @Param("orgId") Integer orgId);

    List<Group> queryGroupAll();

    Integer queryIdByDeviceCode(@Param("deviceCode") String deviceCode);

    List<Device> queryDeviceAll();

    Integer queryIdByFactoryName(@Param("factoryName") String factoryName);

    Integer queryIdByModelName(@Param("modelName") String modelName, @Param("factory") Integer factory, @Param("deviceType") Integer deviceType);

    List<DeviceModel> queryModelNameAll();

    List<Integer> queryIdByVoucherName(@Param("voucherName") String voucherName, @Param("orgIds") List<Integer> orgIds);


    List<Integer> queryIdByVoucherNameAndType(@Param("voucherName") String voucherName, @Param("orgIds") List<Integer> orgIds, @Param("voucherType") Integer voucherType);

    List<DeviceVoucher> queryDeviceVoucherAll();

    Integer queryMaxId();

    List<Integer> querySnmpDevInfoDevIds();

    Integer queryByCode(@Param("deviceCode") String deviceCode, @Param("id") Integer id);

    String queryDevTypeShowCode(@Param("deviceType") Integer deviceType);

    String queryFactoryShowCode(@Param("factoryId") Integer factoryId);

    List<InterfaceDataTable> findListByKey(InterfaceDataTable interfaceDataTable);

    void deleteSnmpGoupRelById(@Param("devId") Integer devId);

    void saveSnmpGroupRel(@Param("groupId") Integer groupId, @Param("devId") Integer devId);

    void deleteSpecialMatchFlowByDevId(@Param("ids") Integer[] ids);

    void deletePhysicTopoTaskByDevId(@Param("ids") Integer[] ids);

    /**
     * 根据设备ids或者端口ids删除线路表
     *
     * @param devIds
     * @return
     */
    int deletePhysicTopoLinksByIds(@Param("devIds") Integer[] devIds, @Param("portIds") Integer[] portIds);

    /**
     * 根据设备id查询线路表
     *
     * @param devIds
     * @param devIds
     * @return
     */
    int queryPhysicTopoLinksByIds(@Param("devIds") Integer[] devIds, @Param("portIds") Integer[] portIds);

    /**
     * 根据设备ids或者端口ids删除端口表
     *
     * @param devIds
     * @return
     */
    int deleteSnmpDevPortByIds(@Param("devIds") Integer[] devIds, @Param("portIds") Integer[] portIds);

    /**
     * 根据设备ids或者端口ids删除mac表
     *
     * @param devIds
     * @return
     */
    int deleteSnmpDevMacByIds(@Param("devIds") Integer[] devIds, @Param("portIds") Integer[] portIds);

    /**
     * 根据设备ids或者端口ids删除arp表
     *
     * @param devIds
     * @return
     */
    int deleteSnmpDevArpByIds(@Param("devIds") Integer[] devIds, @Param("portIds") Integer[] portIds);

    /**
     * 根据设备ids或者端口ids删除rel表
     *
     * @param devIds
     * @return
     */
    int deleteSnmpPortRelByIds(@Param("devIds") Integer[] devIds, @Param("portIds") Integer[] portIds);

    void updateSnmpTask(@Param("snmpTask") JSONObject snmpTask);

    void updateSnmpDevInfo(@Param("devFactoryId") Integer factory, @Param("taskId") Integer id);

    String getModelCode(@Param("showDeviceCode") String showDeviceCode);

    /**
     * 根据设备类型ID、厂商ID、设备型号展示名称查询设备型号实体
     *
     * @param deviceTypeId    设备类型ID
     * @param factoryId       厂商ID
     * @param showDeviceModel 设备型号展示名称
     * @return
     */
    DeviceModel getDeviceModel(@Param("deviceTypeId") Integer deviceTypeId, @Param("factoryId") Integer factoryId, @Param("showDeviceModel") String showDeviceModel);

    Integer getSnmpDevInfoIdByDevId(@Param("devId") Integer devId);

    List<Integer> findSnmpTaskRGroupByGroupId(@Param("groupId") Integer groupId);

    void insertSnmpTaskRGroup(@Param("taskId") Integer taskId, @Param("groupId") Integer groupId);

    void deleteSnmpTaskRGroupByGroupIdAndTaskId(@Param("taskId") Integer taskId, @Param("groupId") String groupId);

    void deleteSnmpTaskRGroupByGroupIdAndDevId(@Param("devId") Integer devId, @Param("groupId") String groupId);

    void deleteSnmpTaskRGroupByGroupIdsAndTaskId(@Param("taskId") Integer taskId, @Param("groupIds") List<String> groupIds);

    List<Integer> getEngineAlarmIdByDevId(@Param("ids") List<Integer> ids,
                                          @Param("alarmTypes") List<Integer> alarmTypes);


    void deleteEngineAlarmByAlarmIds(@Param("alarmIds") List<Integer> alarmIds,
                                     @Param("alarmTypes") List<Integer> alarmTypes,
                                     @Param("history") Integer history);

    void deleteEngineAlarmDeriveHistoryByAlarmIds(@Param("alarmIds") List<Integer> alarmIds,
                                                  @Param("alarmTypes") List<Integer> alarmTypes,
                                                  @Param("history") Integer history);


    void deleteEngineAlarmByDevIds(
            @Param("devIds") List<Integer> alarmIds,
            @Param("alarmTypes") List<Integer> alarmTypes,
            @Param("history") Integer history);

    void deleteEngineAlarmDeriveHistoryByDevIds(@Param("devIds") List<Integer> alarmIds,
                                                @Param("alarmTypes") List<Integer> alarmTypes,
                                                @Param("history") Integer history);


    void deleteEngineAlarmByPostIds(
            @Param("portIds") List<Integer> portIds,
            @Param("alarmTypes") List<Integer> alarmTypes,
            @Param("history") Integer history);

    void deleteEngineAlarmDeriveHistoryByPostIds(@Param("postIds") List<Integer> postIds,
                                                 @Param("alarmTypes") List<Integer> alarmTypes,
                                                 @Param("history") Integer history);


    List<Org> queryOrgByName(@Param("name") String name, @Param("orgIds") List<Integer> orgIds);

    List<String> findByGetherCodeAndAuthorizedOrg(@Param("getherCode") String getherCode, @Param("orgId") Integer orgId);


    @Deprecated
    Integer deviceCheckUniqueByDeviceIpAndGetherAuthorizedOrgIds(@Param("deviceIp") String deviceIp,
                                                                 @Param("orgIds") List<Integer> orgIds,
                                                                 @Param("deviceId") Integer deviceId);

    String queryGetherCodeByGetherId(@Param("getherId") Integer getherId);

    List<SysGether> queryGetherAll();

    List<Integer> getDevicePostIdByDevId(@Param("deviceIds") List<Integer> deviceIds);

    List<Integer> getSnmpRpeatByDevId(@Param("deviceIds") List<Integer> deviceIds);

    int queryDeviceCodeIsExists(@Param("deviceCode") String deviceCode);

    List<DevicePortNumber> queryPortNumber(@Param("deviceIds") List<Integer> devIds);

    List<Integer> findRpingTaskRGroupByDevId(@Param("devId") Integer devId);

    void insertRpingTaskRGroupBatch(@Param("rpingTaskRGroups") List<RpingTaskRGroup> rpingTaskRGroups);

    List<DeviceVoucher> findDeviceVoucher(@Param("orgIds") List<Integer> orgIds);

    /**
     * 查询任务命令
     */
    List<VRingCmd> queryRpingCmd(RpingQuery rpingQuery);

    List<RpingTask> queryRpingTaskByDeviceId(@Param("deviceId") Integer deviceId);

    int batchUpdateRpingTask(@Param("list") List<RpingTask> tasks);


    void batchInsertCleanTaskExcute(@Param("taskIds") List<Integer> taskIds, @Param("nowTime") Date nowTime);

    void batchUpdateCleanTaskExcute(@Param("taskIds") List<Integer> taskIds, @Param("nowTime") Date nowTime);

}
