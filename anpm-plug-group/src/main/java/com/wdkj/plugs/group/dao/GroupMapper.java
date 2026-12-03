package com.wdkj.plugs.group.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.GroupQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface GroupMapper {


    int deleteByPrimaryKey(Integer id);

    int insert(Group record);

    int insertSelective(Group record);

    Group selectByPrimaryKey(Integer id);

    int updateByPrimaryKeySelective(Group record);

    int updateByPrimaryKey(Group record);

    PageList<Map<String, Object>> queryByPage(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);
    PageList<Map<String, Object>> queryListAll(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    PageList<Map<String, Object>> groupSnmpList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    PageList<Map<String, Object>> groupDeviceList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);


    PageList<Map<String, Object>> groupDialList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    PageList<Map<String, Object>> snmpList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    PageList<SpecialData> groupSpecList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    PageList<SpecialData> specList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);


    PageList<Map<String, Object>> dialList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    PageList<List<Map<String, Object>>> dialList(@Param("orgIds") List<Integer> orgIds, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

    Integer getCountByName(@Param("name") String name, @Param("id") Integer id, @Param("orgId") Integer orgId);

    List<Integer> getSnmpTaskIdsByGroupId(@Param("groupId") Integer groupId);

    void addSnmpTaskByGroupId(@Param("taskId") Integer id, @Param("groupId") Integer groupId);

    Integer getSnmpDevInfoDevIdById(@Param("id") Integer id);

    String getDeviceGroupIdsById(@Param("id") Integer id);

    void updateDeviceGroupIdByIdAndGroupId(@Param("id") Integer id,@Param("groupId") String groupId);

    void addProbeTaskByGroupId(@Param("taskId") Integer id, @Param("groupId") Integer groupId);

    List<Integer> getProbeTaskIdsByGroupId(@Param("groupId") Integer groupId);

    List<Integer> getDeviceByGroupId(@Param("groupId") Integer groupId);

    List<Integer> getSpecTaskIdsByGroupId(@Param("groupId") Integer groupId);

    SnmpDevInfo getSnmpTaskById(@Param("id") Integer id);

    SysDialConfig getProbeTaskById(@Param("id") Integer id);

    void deleteSnmpTask(@Param("idList") List<Integer> idList, @Param("groupId") Integer groupId);

    void deleteProbeTask(@Param("idList") List<Integer> idList, @Param("groupId") Integer groupId);

    String getToPoGroupSize(@Param("groupId") Integer groupId);

    List<Map<String, String>> getMsgConfigCon(@Param("id") String id);

    void updateMsgConById(@Param("id") Integer id, @Param("probeTaskIds") String probeTaskIds);

    List<Group> groupList(@Param("orgId") Integer orgId);

    List<Group> groupListByOrgIdAll(@Param("orgIds") List<Integer> orgIds);

    List<Group> groupAllList();

    void deleteQualityReportStrategyConditionByGroupId(@Param("groupId") Integer groupId);


    List<SpecialTaskGroupPo> selectGroupAll();

    SpecialData getSpecDataById(@Param("id") Integer id);

    void deleteSpecdataTask(@Param("idList") List<Integer> idList, @Param("groupId") Integer groupId);

    void addSpecdataTaskByGroupId(@Param("taskId") Integer id, @Param("groupId") Integer groupId);

    List<Integer> selectSpecialIdByGroupIds(@Param("groupIds") List<Integer> groupIds);


    List<Org> findOrgAllList();

    void deleteRpingTask(@Param("devIds") List<Integer> devIds, @Param("groupId")Integer groupId);

    Device getDeviceById(@Param("id")Integer id);

    void deleteSnmpTaskGroupByDevIdGroupId(@Param("devIds")List<Integer> devIds, @Param("groupId")Integer groupId);

    PageList<Map<String, Object>> deviceList(@Param("orgIds") List<Integer> orgIds, @Param("userId") Integer userId, @Param("obj") GroupQuery groupQuery, PageBounds pageBounds);

}