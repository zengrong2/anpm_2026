package com.wdkj.plugs.netdiscover.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.model.bo.NetRuleDiscoverQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.NetRuleDiscover;
import com.wdkj.plugs.model.po.NetRuleDiscoverDelete;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.to.NetRuleDiscoverResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;
@Mapper
public interface NetRuleDiscoverDao {

    int deleteById(@Param("ids")List<Integer> ids);
    int deleteDataByRuleId(@Param("ids")List<Integer> ids);
    int deleteExcuteByRuleId(@Param("ids")List<Integer> ids);

    int insert(NetRuleDiscover record);

    PageList<NetRuleDiscoverResult> getPageList(@Param("discover") NetRuleDiscoverQuery discover, PageBounds pageBounds,Integer creatorId);

    List<NetRuleDiscover> queryIpByCode(@Param("getherCode")String getherCode,@Param("orgId")Integer orgId);

    List<NetRuleDiscover> queryNameByOrgId(Integer orgId);

    int queryCountById(Integer id);
    /**
     * 修改发现规则
     *
     */
    void update(NetRuleDiscover netRuleDiscover);
    /**
     * 根据id查询数据
     *
     */
    NetRuleDiscover queryDataById(Integer id);
    /**
     * 禁用/启用
     *
     */
    void updateStatus(@Param("ids")List<Integer> ids,@Param("status") Integer status, @Param("createTime")Date createTime,@Param("creatorId")Integer creatorId,
                      @Param("showDisableProgress")Integer showDisableProgress,@Param("issuanceStatus")Integer issuanceStatus,@Param("beforeIssuanceStatus")Integer beforeIssuanceStatus,
                      @Param("discoveryProgress")String discoveryProgress,@Param("identifyProgress")String identifyProgress);

    void updateStatusById(@Param("id")Integer id,@Param("status") Integer status, @Param("createTime")Date createTime,@Param("creatorId")Integer creatorId,
                      @Param("showDisableProgress")Integer showDisableProgress,@Param("issuanceStatus")Integer issuanceStatus,@Param("beforeIssuanceStatus")Integer beforeIssuanceStatus);

    List<SysGether> findSysGetherByOrgIdAndGetherCode(@Param("getherCode")String getherCode, @Param("orgId")Integer orgId);

    List<DataTable> getCodeTableListByKey(@Param("key")String key);

    List<Group> findGroupById(@Param("groupIds") List<String> groupIds);

    List<NetRuleDiscover> findNetRuleDiscoverByIds(@Param("ids")List<Integer> ids);

    void updateNetRuleExcuteByRuleId(@Param("ruleId")Integer ruleId, @Param("nowDate")Date nowDate);

    int deleteNetDataDiscoverReportDataByRuleIds(@Param("ruleIds")List<Integer> ruleIds);

    void insertNetRuleDiscoverDelete(NetRuleDiscoverDelete netRuleDiscoverDelete);
}