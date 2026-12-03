package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DeviceDiscoveryData;
import com.wdkj.plugs.model.po.device.DiscoveryDataQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * @class: DeviceDiscoveryDataDao
 * @description:
 * @author: lh
 * @create: 2023-02-22 14:39
 **/

@Mapper
@Component
public interface DeviceDiscoveryDataDao {

    /**
     * 分页查询
     * @param vo
     * @param orgIds
     * @param pageBounds
     * @return
     */
    PageList<DeviceDiscoveryData> list(@Param("vo") DiscoveryDataQuery vo, @Param("orgIds") List<Integer> orgIds, PageBounds pageBounds);

    /**
     * 根据id查询数据
     * @param id
     * @return
     */
    DeviceDiscoveryData getById(Integer id);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer[] ids);

    /**
     * 修改设备类型
     * @param id
     * @param deviceType
     * @return
     */
    int updateDeviceType(@Param("id") Integer id, @Param("deviceType") Integer deviceType);
    int updateDevId(@Param("ids") Integer[] ids);

    /**
     * 获取规则列表
     * @return
     */
    List<Map<String,Object>> getByDevRuleList(@Param("orgIds") List<Integer> orgIds);
}
