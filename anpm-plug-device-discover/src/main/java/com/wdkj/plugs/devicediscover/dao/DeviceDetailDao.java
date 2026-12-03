package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.InterfaceDataTable;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;


/**
 * @class: DeviceDetailDao
 * @description:
 * @author: penglei
 * @create: 2023-03-24
 **/

@Mapper
@Component
public interface DeviceDetailDao {

    /**
     * 查询网络邻居数据
     *
     * @param param
     * @return
     */
    PageList<Map<String, Object>> networkNeighbor(Map<String, Object> param, PageBounds pageBounds);

    /**
     * 根据端口id查询Arp
     *
     * @param param
     * @return
     */
    PageList<Map<String, Object>> queryArp(Map<String, Object> param, PageBounds pageBounds);

    /**
     * 根据端口id查询Mac
     *
     * @param param
     * @return
     */
    PageList<Map<String, Object>> queryMac(Map<String, Object> param, PageBounds pageBounds);

    /**
     * 根据设备id查询端口
     *
     * @param param
     * @param pageBounds
     * @return
     */
    PageList<SnmpDevPortVo> queryPorts(Map<String, Object> param, PageBounds pageBounds);

    /**
     * 根据设备id查询端口
     *
     * @param param
     * @return
     */
    List<SnmpDevPortVo> queryPorts(Map<String, Object> param);

    /**
     * 根据设备id查询端口
     *
     * @param deviceId
     * @param orgIds
     * @param queryManualAddition 是否查询手动添加的接口
     * @return
     */
    List<DevPort> queryDevicePorts(@Param("deviceId") Integer deviceId,@Param("queryManualAddition") Integer queryManualAddition, @Param("orgIds") List<Integer> orgIds);

    RateVo queryRate(Integer devId, Integer rateType);

    void updateFlowCongestionAlarm(@Param("portId")Integer portId, @Param("flowCongestionAlarm")Integer flowCongestionAlarm);

    Map<String, Object> getFlowCongestionAlarmByPortId(@Param("portId")Integer portId);

    List<InterfaceDataTable> queryInterfaceInfoSelect();

    String findSysDataTableByKey(@Param("key")String key);
}
