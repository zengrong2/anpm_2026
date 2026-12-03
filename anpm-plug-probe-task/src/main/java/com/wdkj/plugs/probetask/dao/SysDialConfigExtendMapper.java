package com.wdkj.plugs.probetask.dao;

import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.to.SysDialConfigImportResult;
import com.wdkj.plugs.model.to.SysDialConfigOrgResult;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/1
 * 描述：
 */
@Mapper
public interface SysDialConfigExtendMapper {

    List<Group> queryAllGroup(@Param("orgIds") List<Integer> orgIds);

    List<SysDialConfigImportResult> queryAllDialConfig();

    List<SysDialConfigOrgResult> queryAllDialConfigOrg();

    List<SysGether> queryGetherAll(@Param("orgIds") List<Integer> orgIds);

    List<String> getProbeIpListByOrgId(@Param("orgIds") List<Integer> orgIds);

    List<String> getProbeIpListByAuthorizedOrgId(@Param("orgId") Integer orgIds);


    List<SysGether> getGetherListByAuthorizedOrgId(@Param("orgId") Integer orgIds);

    String getOrgTreeNumberByOrgId(@Param("orgId") Integer orgId);

    List<Integer> findOwnAndBranchOrgIdByTreeNumber(@Param("treeNumber") String treeNumber);

    int insertGroup(@Param("record") Group record);

    @Deprecated
    int insertNetDeviceType(@Param("record") SysDataTable dataTable);

    @Deprecated
    int updateNetDeviceType(@Param("record") SysDataTable dataTable);

    @Deprecated
    List<String> queryNetDeviceTypeCode(@Param("key") String netDeviceTypeKey,@Param("lable") String lable);
}
