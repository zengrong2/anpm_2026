package com.wdkj.plugs.trend.dao.mysql;

import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.NodeIpDeviceNameQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/11
 * 描述：
 */
@Mapper
public interface TrendApiMapper {

    NodeIpDeviceName queryDialTaskDestName(@Param("query") NodeIpDeviceNameQuery query, @Param("getherCode") String getherCode);

    List<NodeIpDeviceName> queryDialTaskDestNameByGentherCodeAndLinkId(@Param("linkId") Integer linkId,@Param("orgIds") List<Integer> orgIds, @Param("getherCode") String getherCode);

    List<NodeIpDeviceName> batchQueryDialTaskDestName(@Param("query") DestIpDeviceNameQuery query);

    @Deprecated
    List<NodeIpDeviceName> queryDialTaskDestNameAll(@Param("query") NodeIpDeviceNameQuery query);

    SysGether queryGetherByRouteId(@Param("linkId") Integer linkId, @Param("orgIds") List<Integer> orgIds);

    List<SysGether> queryGetherByRouteIds(@Param("linkIds") List<Integer> linkIds, @Param("orgIds") List<Integer> orgIds);

    SysGether queryGetherByNo(@Param("gentherCode") String gentherCode);

    NodeIpDeviceName queryInterfaceManager(@Param("query") NodeIpDeviceNameQuery query, @Param("getherCode") String getherCode);

    List<NodeIpDeviceName> queryInterfaceManagerByGentherCode(@Param("orgIds") List<Integer> orgIds, @Param("getherCode") String getherCode);

    List<NodeIpDeviceName> batchQueryInterfaceManager(@Param("query") DestIpDeviceNameQuery query);

    int saveInterfaceManager(@Param("interfaceManager") InterfaceManager interfaceManager);

    int updateInterfaceManager(@Param("interfaceManager") InterfaceManager interfaceManager);

    NodeIpDeviceName queryDevicePort(@Param("query") NodeIpDeviceNameQuery query, @Param("gentherId") String gentherId);

    List<NodeIpDeviceName> queryDevicePortByGentherId(@Param("gentherId") String gentherId);

    List<NodeIpDeviceName> batchQueryDevicePort(@Param("query") DestIpDeviceNameQuery query);

    NodeIpDeviceName queryDevice(@Param("query") NodeIpDeviceNameQuery query, @Param("gentherId") String gentherId);

    List<NodeIpDeviceName> queryDeviceByGentherId(@Param("orgIds") List<Integer> orgIds, @Param("gentherId") String gentherId);

    List<NodeIpDeviceName> batchQueryDevice(@Param("query") DestIpDeviceNameQuery query);

    List<Integer> queryVirtHostConfigIdByGentherCode(@Param("gentherCode") String gentherCode);

    List<VirtHostInfoPO> queryVirtHostInfoPOByGentherCodes(@Param("gentherCodes") List<String> gentherCodes, @Param("ips") List<String> ips, @Param("orgIds") List<Integer> orgIds);

    List<TaskSysGatherInfo> findTaskSysGatherInfoByTaskIds(@Param("taskIds") List<Integer> taskIds);

    @Deprecated
    List<TaskDestIpNamePo> queryTaskDestIpName(@Param("taskIds") List<Integer> ids, @Param("orgIds") List<Integer> orgIds);

    List<TaskDestIpNamePo> queryInterfaceManagerAndTaskDestIpName();

    List<TaskDestIpNamePo> queryDeviceNameAndPost();

    List<TaskDestIpNamePo> querySnmpDevBaseInfoSysName();

    @Deprecated
    TaskDestIpNamePo getTaskByLinkid(@Param("linkId") Integer linkId);

    @Deprecated
    TaskDestIpNamePo selectTaskDestIpNameById(@Param("taskId") Integer id);

    @Deprecated
    void saveTaskDestIpName(@Param("model") TaskDestIpNamePo taskDestIpNamePo);

    @Deprecated
    void updateTaskDestIpName(@Param("model") TaskDestIpNamePo taskDestIpNamePo);

    @Deprecated
    Integer selectTaskIdByRouteId(@Param("routeId") Integer linkId);

    void updateSysGetherName(@Param("gether") SysGether editGether);
}
