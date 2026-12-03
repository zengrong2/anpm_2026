package com.wdkj.plugs.trend.service;

import com.wdkj.plugs.model.bo.device.*;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.TaskSysGatherInfo;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;

import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/11
 * 描述：
 */
public interface TrendServiceApi {

    /***
     * 查询单个节点的设备名称
     */
    NodeIpDeviceName getDeviceName(NodeIpDeviceNameQuery query);

    /***
     * 查询单个节点的设备名称
     */
    NodeIpDeviceName getDeviceNameTemp(NodeIpDeviceNameQuery query,List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames,
                                       List<NodeIpDeviceName> dialTaskNodeIpDeviceNames,List<NodeIpDeviceName> devicePortNodeIpDeviceNames,List<NodeIpDeviceName> deviceNodeIpDeviceNames);

    /***
     * 批量查询目标节点的设备名称
     */
    @Deprecated
    Map<String,NodeIpDeviceName> findDestIpDeviceName(DestIpDeviceNameQuery query);

    /***
     * 查询拨测任务的目标节点的名称
     */
    List<NodeIpDeviceName> findTaskDestIp();

    /***
     * 查询单个节点的设备名称
     */
    void saveOrUpdateInterface(NodeIpDeviceNameQuery query, InterfaceManager interfaceManager);

    /***
     * 批量查询节点的设备名称
     */
    List<NodeIpDeviceName> batchQueryNodeIpByDeviceName(BatchNodeIpDeviceNameQuery query);

    List<NodeIpDeviceName> batchQueryNodeIpByDeviceNameTemp(BatchNodeIpDeviceNameQuery query);

    /***
     *   查询虚拟节点信息
     */
    List<NodeIpDeviceName> queryVirtualHostNode(VirtualHostNodeQuery query);
    /***
     *   多个路径查询虚拟节点信息
     */
    Map<String,NodeIpDeviceName> batchQueryVirtualHostNode(VirtualHostNodeQuery query);

    List<NodeIpDeviceName> findTaskDestIpNameByTaskId(DestIpDeviceNameQuery query);

    List<SpecialDataOperatorCache> findSpecialDataByTaskId(SpecialDataNameQuery query);

    void saveOrUpdateGetherName(NodeIpDeviceNameQuery query);
}
