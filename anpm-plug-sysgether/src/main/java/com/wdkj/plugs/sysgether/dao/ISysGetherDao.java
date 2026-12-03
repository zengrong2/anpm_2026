package com.wdkj.plugs.sysgether.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SysGetherQuery;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VSysGetherCountVo;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ISysGetherDao {
    int deleteByPrimaryKey(Integer id);

    int insert(SysGether record);

    int insertSelective(SysGether record);

    SysGether selectByPrimaryKey(Integer id);

    int updateByPrimaryKeySelective(SysGether record);

    int updateByPrimaryKeyWithBLOBs(SysGether record);

    int updateByPrimaryKey(SysGether record);

    PageList<VSysGetherVo> queryByPage(@Param("userId") Integer userId, @Param("queryObj") SysGetherQuery snmpCollectorQuery, PageBounds pageBounds);

    Integer getCountByIp(@Param("ip") String ip, @Param("type") Integer type, @Param("id") Integer id, @Param("orgId") Integer orgId);

    Integer getCountByName(@Param("name") String name, @Param("type") Integer type, @Param("id") Integer id, @Param("orgId") Integer orgId);

    void deleteByIds(@Param("idList") List<Integer> idList);

    List<VSysGetherVo> getList(@Param("orgIds") List<Integer> orgIds, @Param("type") Integer type);

    List<VSysGetherVo> getAuthorizedOrgList(@Param("orgId") Integer orgId, @Param("type") Integer type);

    Integer getCountSysConfigBySourceIp(@Param("code") String code);

    Integer getSnmpTaskByGetherId(@Param("getherId") Integer getherId);

    void updateSysDialConfigSourceIp(@Param("ip") String ip,@Param("showSourceIp") String showSourceIp, @Param("sourceIp") String sourceIp);

    void updateSnmpDevOrgIdByGatherId(@Param("orgId") Integer orgId, @Param("getherId") Integer getherId);

    void updateSnmpRepeatOrgIdByGatherId(@Param("orgId") Integer orgId, @Param("getherId") Integer getherId);

    List<Integer> getDepartmentOrgIdsByParentId(@Param("parentId") Integer parentId);

    List<VSysGetherCountVo> getDialCount(@Param("getherCodes") List<String> getherCodes);

    List<VSysGetherCountVo> getSnmpCount(@Param("getherIds") List<Integer> getherIds);

    List<VSysGetherCountVo> getRpingCount(@Param("getherIds") List<Integer> getherIds);

    int getDataByCode(@Param("code") String code);

    String getVersion();

    void deleteAlarmByIds(@Param("idList") List<Integer> idList);

    void deleteAlarmHistoryByIds(@Param("idList") List<Integer> idList);

    void deleteAlarmDeriveByIds(@Param("idList") List<Integer> idList);

    void deleteAlarmHistoryDeriveByIds(@Param("idList") List<Integer> idList);

    Integer getDeviceNumByGetherCode(@Param("code")String code);
}
