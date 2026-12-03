package com.wdkj.plugs.specialdata.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.vo.OrgVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Mapper
public interface ISpecialDataDao {
    int insert(SpecialData record);

    SpecialData selectByPrimaryKey(Integer id);

    int updateByPrimaryKeySelective(SpecialData record);

    int importUpdate(SpecialData record);

    String queryDashboard(@Param("id") Integer id);

    int updateDashboard(@Param("name") String name, @Param("id") Integer id);

    PageList<SpecialData> queryByPage(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("s") SpecialDataQuery specialDataQuery, PageBounds pageBounds);

    List<SpecialData> data(@Param("orgIds") List<Integer> orgIds);

    List<Map<String, Object>> getByTaskNum(@Param("specialZIp") String specialZIp, @Param("orgIds") List<Integer> orgIds);

    List<SpecialData> getBySpecialNum(@Param("specialNum") String specialNum);

    List<SpecialData> getListBySpecialNum(@Param("specialNumList") List<String> specialNumList);

    List<SpecialData> getByReserveSpecialNum(@Param("reserveSpecialNum") String reserveSpecialNum);

    List<SpecialData> verify(SpecialDataQuery specialDataQuery);

    List<SpecialData> getAllList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("s") SpecialDataQuery specialDataQuery);


    @Deprecated
    List<Map<String, Object>> getSysDialConfig();

    List<Map<String, Object>> getSnmpRepeat();

    List<Map<String, Object>> getSnmpTask();

    List<Map<String, Object>> getAllOrg();

    @Deprecated
    List<Map<String, String>> getByDisplayId();

    @Deprecated
    List<SpecialData> getByIsNullDisplayId();

    List<SnmpRepeat> selectListByZip(@Param("specialZIp") String specialZIp);

    void deleteById(@Param("ids") List<Integer> ids);

    @Deprecated
    void deleteBySpecialId(@Param("id") String id);

    void updateSpecialNum(@Param("specialNum") String specialNum, @Param("specialNumNew") String specialNumNew);

    CityPo getByCityId(@Param("cityId") String cityId);


    int querySpecialUnrecoveredEvent(@Param("taskId") Integer taskId);

    AreaPo getByAreaId(@Param("areaId") String areaId);

    ProvincePo getByProvinceId(@Param("provinceId") String provinceId);

    ProvincePo getProvinceByName(@Param("name") String name);

    Integer getOrgByorgId(@Param("orgId") Integer orgId);

    CityPo getCityByName(@Param("cityName") String cityName, @Param("provinceid") String provinceid);

    AreaPo getAreaByName(@Param("areaName") String areaName, @Param("cityid") String cityid);

    List<Map<String, String>> getDialConfig();

    SysDialConfig getDialConfigById(@Param("id") Integer id);

    List<Map<String, Object>> getSnmpTaskNumByIp(@Param("specialAIp") String specialAIp, @Param("specialZIp") String specialZIp, @Param("devAIp") String devAIp, @Param("devZIp") String devZIp, @Param("orgIds") List<Integer> orgIds);

    void saveSwitchover(SpecialDataSwitchover switchover);

    void updateState(@Param("ids") List<Integer> ids);

    List<Integer> findEquipmentRelatIds(@Param("ids") List<Integer> ids);

    void updateEquipmentRelat(@Param("ids") List<Integer> ids);

    List<SpecialData> getSpecialData(@Param("specialZIp") String specialZIp);

    Integer getSnmpEventId(@Param("taskNum") String taskNum);

    Integer getProbeEventId(@Param("taskNum") String taskNum);

    @Deprecated
    List<SysOrgPO> getOrgsByOrgId(@Param("orgId") Integer id);

    @Deprecated
    SysOrgPO getCurrentOrgById(@Param("id") Integer id);

    void updateAllBySnmpCode(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("codeList") List<String> codes);

    List<SpecialData> selectAllBySnmpCode(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("codeList") List<String> codes);

    void updateBizLinkIdBySpecialId(@Param("id") Integer id, @Param("linkId") Integer linkId, @Param("state") Integer state);

    void updateDialConfigBySpecialId(@Param("id") Integer id);

    void updateReserverSpecialBy(@Param("reserveSpecial") SpecialData reserveSpecial);

    void updateSpecialByReserveSpecialNum(@Param("reserveSpecialNum") String reserveSpecialNum);

    List<Integer> getSpecialEvent(@Param("id") Integer id);

    void deleteMatchFlow(@Param("ids") List<Integer> ids);

    @Deprecated
    void updateSpecialData(SpecialData specialData);

    List<Integer> selectSpecialIdByGroupIds(@Param("groupIds") List<Integer> groupIds);

    List<Group> selectGroupByOrgId(@Param("orgId") Integer orgId);

    List<Group> selectGroupByOrgIds(@Param("orgIds") List<Integer> orgIds);

    void deleteSpecialGroup(@Param("ids") List<Integer> specialIds);

    void batchInsert(@Param("lists") List<SpecialTaskGroupPo> specialTaskGroupPos);

    List<SpecialTaskGroupPo> selectGroupAll();

    List<Group> queryAllGroup(@Param("orgIds") List<Integer> orgIds);

    int insertGroup(@Param("record") Group record);

    List<SpecialTaskRunStatePo> selectSpecialIdByEventState(@Param("runState") String runState, @Param("ids") List<Integer> specialIds);

    SpecialData getSpecialDataById(@Param("id") Integer id);

    SpecialAssociationPo querySnmpRouteId(@Param("id") Integer snmpRepeatId);

    SpecialAssociationPo queryDialConfigRouteId(@Param("id") Integer dialConfigId);

//    Integer queryDialConfigRouteId(@Param("id")Integer dialConfigId);

    List<OrgVo> findSysOrgByOrgIds(@Param("orgIds") List<Integer> orgIds);


    List<EngineAlarmSpecialDataIpVo> getSpecialDataIpList(@Param("orgIds") List<Integer> orgIds);


    int querySpecialFlowAlarm(@Param("id") Integer id);

    int querySpecialFlowHisAlarm(@Param("id") Integer id);

    void batchInsertCleanTaskExcute(@Param("taskIds") List<Integer> taskIds, @Param("nowTime") Date nowTime);

    void batchUpdateCleanTaskExcute(@Param("taskIds") List<Integer> taskIds, @Param("nowTime") Date nowTime);

    void clearExtractSpecialQualityData(@Param("taskIds") List<Integer> taskIds);
}