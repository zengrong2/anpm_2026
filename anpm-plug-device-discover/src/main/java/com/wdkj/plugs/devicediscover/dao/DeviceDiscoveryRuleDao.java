package com.wdkj.plugs.devicediscover.dao;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRule;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRuleAction;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRuleCondition;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.to.DeviceDiscoveryRuleResult;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.ArrayList;
import java.util.List;

/**
 * @description:  mapper
 * @author: guoyang
 * @date: 2023/3/7
 **/
@Mapper
public interface DeviceDiscoveryRuleDao {

    void add(DeviceDiscoveryRule deviceDiscoveryRule);

    void addCondtions(@Param("conditions") List<DeviceDiscoveryRuleCondition> conditionsList);

    void addAction(@Param("action") DeviceDiscoveryRuleAction action);

    SysGether getGetherByCode(@Param("getherCode") String getherCode, @Param("type") Integer type);

    void updateSelective(DeviceDiscoveryRule deviceDiscoveryRule);

    void deleteConditionByRuleId(@Param("ruleId") Integer id);

    void deleteActionByRuleId(@Param("ruleId") Integer id);

    void updateStatus(@Param("ids") List<Integer> ids, @Param("status")Integer status);

    void deleteRuleById(@Param("ids") List<Integer> ids);

    DeviceDiscoveryRule getById(Integer id);

    DeviceDiscoveryRuleAction getActionByRuleId(@Param("ruleId") Integer id);

    List<DeviceDiscoveryRuleCondition> getConditionByRuleId(@Param("ruleId") Integer id);

    List<DeviceDiscoveryRule> getListById(@Param("ids") List<Integer> ids, @Param("delFlag") Integer delFlag);

    List<Group> getGroupInfoById(@Param("groupIds") List<Integer> groupIds, @Param("deleteFlag") Integer deleteFlag);


    PageList<DeviceDiscoveryRuleResult> getPage(@Param("deviceDiscoveryRuleQuery") DeviceDiscoveryRuleQuery deviceDiscoveryRuleQuery,  PageBounds pageBounds);

    List<JSONObject> getDict(String type);


    JSONObject getSysCodeTable(@Param("key") String key);

    List<DeviceDiscoveryRule> getListbyGetherCode(@Param("code") String code);

    void deleteDiscoveryDataByRuleId(List<Integer> ids);

    List<DeviceDiscoveryRule> getByRuleName(String name);
}
