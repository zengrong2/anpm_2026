package com.wdkj.plugs.dashboard.dao;

import com.wdkj.plugs.model.bo.DashboardViewQuery;
import com.wdkj.plugs.model.po.DashboardView;
import com.wdkj.plugs.model.po.SysParamPO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface IDashboardViewDao {
    int deleteByPrimaryKey(Integer id);

    int insert(DashboardView record);

    int insertSelective(DashboardView record);

    DashboardView selectByPrimaryKey(Integer id);

    int updateByPrimaryKeySelective(DashboardView record);

    int updateByPrimaryKey(DashboardView record);

    List<DashboardView> list(@Param("query") DashboardViewQuery query, @Param("userId") Integer userId);

    List<DashboardView> getListByName(@Param("name") String name, @Param("id") Integer id, @Param("orgId") Integer orgId);

    Integer getMaxSortNum();

    void deleteByIds(@Param("ids") String ids);

    DashboardView getAscBean(@Param("sortNum") Integer sortNum, @Param("orgIds") List<Integer> orgIds);

    DashboardView getDescBean(@Param("sortNum") Integer sortNum, @Param("orgIds") List<Integer> orgIds);

    void updateSortNumById(@Param("id") Integer id, @Param("sortNum") Integer sortNum);

    void deleteCommentByViewId(@Param("id") Integer id);

    List<DashboardView> findTemplateList();

    List<DashboardView> findBySelective(@Param("query") DashboardViewQuery query);

    SysParamPO queryRefreshState(@Param("key") String key);

    void saveDashboardRefreshState(@Param("param") SysParamPO sysParamPO);
}