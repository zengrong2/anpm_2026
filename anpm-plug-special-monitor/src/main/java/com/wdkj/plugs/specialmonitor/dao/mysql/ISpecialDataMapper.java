package com.wdkj.plugs.specialmonitor.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.bo.SpecialMonitorQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import jakarta.annotation.Resource;
//import javax.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Mapper
public interface ISpecialDataMapper {
    @Deprecated
    int insert(SpecialData record);

    @Deprecated
    SpecialData selectByPrimaryKey(Integer id);

    @Deprecated
    int updateByPrimaryKeySelective(SpecialData record);

    @Deprecated
    List<String> getByTaskNum(@Param("specialZIp") String specialZIp);

    @Deprecated
    List<SpecialData> getBySpecialNum(@Param("specialNum") String specialNum);

    @Deprecated
    List<SpecialData> getByReserveSpecialNum(@Param("reserveSpecialNum") String reserveSpecialNum);

    @Deprecated
    List<SpecialData> verify(SpecialDataQuery specialDataQuery);

    @Deprecated
    List<SpecialData> getAllList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("s") SpecialDataQuery specialDataQuery);

    @Deprecated
    void updateBySpecialZIp(SpecialData specialData);

    @Deprecated
    List<Map<String, Object>> getSysDialConfig();

    @Deprecated
    List<Map<String, Object>> getSnmpRepeat();

    @Deprecated
    List<Map<String, Object>> getSnmpTask();

    @Deprecated
    List<Map<String, Object>> getAllOrg();

    @Deprecated
    List<Map<String, String>> getByDisplayId();

    @Deprecated
    List<SpecialData> getByIsNullDisplayId();

    @Deprecated
    List<SnmpRepeat> selectListByZip(@Param("specialZIp") String specialZIp);

    @Deprecated
    void deleteById(@Param("id") Integer id);

    @Deprecated
    void deleteBySpecialId(@Param("id") String id);

    @Deprecated
    void updateSpecialNum(@Param("specialNum") String specialNum, @Param("specialNumNew") String specialNumNew);

    @Deprecated
    ProvincePo getByProvinceId(@Param("provinceId") String provinceId);

    @Deprecated
    ProvincePo getProvinceByName(@Param("name") String name);

    @Deprecated
    Integer getOrgByorgId(@Param("orgId") Integer orgId);

    @Deprecated
    CityPo getCityByName(@Param("cityName") String cityName, @Param("provinceid") String provinceid);

    @Deprecated
    AreaPo getAreaByName(@Param("areaName") String areaName, @Param("cityid") String cityid);

    @Deprecated
    List<Map<String, String>> getDialConfig();

    PageList<SpecialData> queryByPage(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialDataQuery specialDataQuery, PageBounds pageBounds);

    List<CityPo> queryCityAll(@Param("cityIds") List<String> cityIds);

    PageList<SpecialData> queryByPage2(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialMonitorQuery specialMonitorQuery, PageBounds pageBounds);

    PageList<SpecialData> queryByPageAndChinese(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("query") SpecialMonitorQuery specialMonitorQuery, PageBounds pageBounds);

    SysLisk getLinkDataBySpecialId(String id);

//    @Resource
    SysDialConfig getDailConfigById(@Param("id") Integer dialConfigId);

    List<SpecialData> getSpecialDataById(@Param("ids") String[] ids);

    SpecialMatchFlow querySpecialMatchFlow(@Param("specialId") Integer specialId);

    List<EngineRoute> findEngineRouteByLinkIds(@Param("routeIds")List<Integer> routeIds);

    Integer getDialConfigMaxDialIntervalByIds(@Param("bizDataIds")List<Integer> bizDataIds);

    Integer getSpacialDialConfigIdBySpecialId(@Param("specialId") Integer specialId);

    SpecialData findSpacialData(@Param("specialId") Integer specialId);


    SpecialRepeatDialInterval getRepeatDialInterval(@Param("bizDataIds")List<Integer> bizDataIds, @Param("rateType") Integer rateType);
    SpecialRepeatDialInterval getFlowDialIntervalByDevId(@Param("bizDataIds")List<Integer> bizDataIds, @Param("rateType") Integer rateType);

    List<Integer> selectSpecialIdByGroupIds(@Param("groupIds") List<Integer> groupIds);

    List<SpecialTaskGroupPo> selectGroupAll();

    Integer getRepeatDialIntervalToRping(@Param("bizDataIds") List<Integer> bizDataIds);

}
