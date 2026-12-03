package com.wdkj.plugs.netdiscover.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.model.bo.NetDataDiscoverQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.to.NetDataDiscoverResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface NetDataDiscoverDao {
    int deleteByPrimaryKey(@Param("ids")List<Integer> ids);

    PageList<NetDataDiscoverResult> getPageList(@Param("discover") NetDataDiscoverQuery discover, PageBounds pageBounds,@Param("creatorId")Integer creatorId,@Param("languageEnum")Integer languageEnum);


    int updateByPrimaryKey(NetDataDiscover record);
    NetDataDiscover queryInfoById(Integer id);
    List<NetDataDiscoverResult> queryRuleDiscover(@Param("orgIds")List<Integer> orgIds);
    Map<String,String> queryDataById(Integer id);
    NetDataDiscover findById(@Param("id")Integer id);
    String getIpByCode(String code);

    List<DataTable> getCodeTableListByKey(@Param("key")String key);

    /*Map<String, Object> getEnterpriseTaskCountById(@Param("orgId")Integer orgId);*/

    Map<String, Object> getSysDialConfigByTaskCode(@Param("taskCode")String taskCode,@Param("orgId")Integer orgId);

    void updateSysDialConfigByIdAndDeviceType(@Param("id")String id, @Param("destType")Integer destType);

    List<CodeTable> getCodeTableListByParentType(@Param("parentType")String parentType);

    Group findGroupById(@Param("groupId")Integer groupId);

    NetRuleDiscover getNetRuleDiscoverById(@Param("ruleId")Integer ruleId);

    int insertNetDeviceType(@Param("record") DeviceType deviceType);

    List<NetDataDiscoverChangesRecord> findNetDataDiscoverChangesRecordByIds(@Param("ids")List<Integer> ids);

    List<NetDataDiscoverResult> findNetDataDiscoverResultList(@Param("discover")NetDataDiscoverQuery discover, @Param("creatorId")Integer creatorId, @Param("languageEnum")Integer languageEnum);

    PageList<NetDataDiscoverChangesRecord> discoverChangesRecordList(@Param("netDataDiscoverId")Integer netDataDiscoverId, PageBounds pageBounds);
}