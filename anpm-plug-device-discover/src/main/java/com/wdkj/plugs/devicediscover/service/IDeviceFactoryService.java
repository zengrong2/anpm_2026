package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @class: IDeviceFactoryService
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

public interface IDeviceFactoryService {


    /**
     * 新增
     * @param deviceFactory
     * @return
     * @throws Exception
     */
    Result<?> add(DeviceFactory deviceFactory);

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
    DeviceFactory getById(Integer id);

    /**
     * 分页查询
     * @param pageNo
     * @param pageSize
     * @param keyWord
     * @return
     */
    PageList<DeviceFactory> list(Integer pageNo, Integer pageSize, String keyWord);

    /**
     * 修改
     * @param deviceFactory
     * @return
     */
    Result<?> update(DeviceFactory deviceFactory);

    /**
     * 查询列表
     * @return
     */
    List<DeviceFactory> queryList();
}
