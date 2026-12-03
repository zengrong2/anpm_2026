package com.wdkj.plugs.datacacherefresh.dao.mysql;

import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SysDialConfigImportDataRecordQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.VLinkRouteVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface IDataCacheRefreshDao {

    List<Device> finAllDeviceByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<Device> finAllDeviceByDevIds(@Param("orgIds")List<Integer> orgIds);

    List<DashboardComponent> findDashboardComponentByTypeCode(@Param("typeCode")String typeCode);

    List<User> findOnlineStatusUser();

    List<VLinkRouteVo> getAllPorts();

    List<Org> findAllOrg();

    List<ProbeTaskRGroup> findGroupInfos();

    /**
     * 删除记录
     *
     * @param queryCondition 查询对象
     * @return 操作成功记录数
     */
    int deleteBySelective(@Param("record") SysDialConfigImportDataRecordQuery queryCondition);

    List<SpecialDataOperatorCache> findSpecialDataOperatorByOrgIds(@Param("orgIds") List<Integer> orgIds);

    List<SysGether> queryGether();

    List<VirtHostInfoPO> queryVirtHostInfoPO();

    String getPathTopoDelayLossFlowMinute();

    List<Role> findRoleList();

    public List<Org> queryOrgByTreeNumber(@Param("treeNumber") String treeNumber,@Param("treeLevel") Integer treeLevel,@Param("parentId") Integer parentId,@Param("dataScope") String dataScope,@Param("creatorId") Integer creatorId);

}