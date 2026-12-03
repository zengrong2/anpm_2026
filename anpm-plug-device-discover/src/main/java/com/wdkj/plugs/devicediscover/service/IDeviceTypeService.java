package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceType;

import java.util.List;

/**
 * @class: IDeviceTypeService
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

public interface IDeviceTypeService {


    /**
     * 新增
     * @param deviceType
     * @return
     * @throws Exception
     */
    Result<?> add(DeviceType deviceType);

    /**
     * 删除
     * @param ids
     * @return
     */
    Result<?> delete(String ids);

    /**
     * 根据id获取数据
     * @param id
     * @return
     */
    DeviceType getById(Integer id);

    /**
     * 分页查询
     * @param pageNo
     * @param pageSize
     * @param name
     * @return
     */
    PageList<DeviceType> list(Integer pageNo, Integer pageSize, String name);

    /**
     * 修改
     * @param deviceType
     * @return
     */
    Result<?> update(DeviceType deviceType);
    /**
     * 查询列表
     * @return
     */
    List<DeviceType> queryList();
}
