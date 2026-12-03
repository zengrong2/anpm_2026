package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.FlowQuery;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.InterfaceDataTable;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;

import java.util.List;
import java.util.Map;


/**
 * @author penglei
 * @date 2023/03/24
 */
public interface IDeviceDetailService {


    /**
     * 查询网络邻居数据
     * @param param
     * @return
     */
    PageList<Map<String,Object>> networkNeighbor(Map<String,Object> param,Integer pageNo,Integer pageSize);
    /**
     * 根据端口id查询Arp
     * @param param
     * @return
     */
    PageList<Map<String,Object>> queryArp(Map<String,Object> param,Integer pageNo,Integer pageSize);
    /**
     * 根据端口id查询Mac
     * @param param
     * @return
     */
    PageList<Map<String,Object>> queryMac(Map<String,Object> param,Integer pageNo,Integer pageSize);

    /**
     * 根据设备id查询端口
     * @param param
     * @param pageNo
     * @param pageSize
     * @return
     */
    PageList<SnmpDevPortVo> queryInterfaceInfo(Map<String,Object> param, Integer pageNo, Integer pageSize);
    /**
     * 查询snmpFlow数据
     * @param flowQuery
     * @return
     */
    Map<String,Object> querySnmpFlow(FlowQuery flowQuery);

    List<DevPort> queryInterfaceByDeviceId(Integer deviceId,Integer queryManualAddition ,List<Integer> orgIds);

    Result<?> updateFlowCongestionAlarm(Integer portId, Integer flowCongestionAlarm);

    Map<String, Object> getFlowCongestionAlarmByPortId(Integer portId);

    Map<String, List<InterfaceDataTable>> queryInterfaceInfoSelect();

    void saveInterfaceRemarks(DevPort devPort);

}
