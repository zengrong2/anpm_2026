package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DeviceDiscoveryData;
import com.wdkj.plugs.model.po.device.DiscoveryDataQuery;

import java.util.List;
import java.util.Map;

/**
 * @class: DeviceDiscoveryDataService
 * @description:
 * @author: lh
 * @create: 2023-02-22 14:33
 **/

public interface DeviceDiscoveryDataService {


    /**
     * 分页查询
     * @param vo
     * @param orgIds
     * @return
     */
    PageList<DeviceDiscoveryData> list(DiscoveryDataQuery vo, List<Integer> orgIds);

    /**
     * 根据id获取详情
     * @param id
     * @return
     */
    DeviceDiscoveryData getById(Integer id);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer... ids);

    /**
     * 修改设备类型
     * @param id
     * @param deviceType
     * @return
     */
    int updateDeviceType(Integer id, Integer deviceType);
    /**
     * 获取规则列表
     * @return
     */
    List<Map<String,Object>> getByDevRuleList(List<Integer> orgIds);
}
