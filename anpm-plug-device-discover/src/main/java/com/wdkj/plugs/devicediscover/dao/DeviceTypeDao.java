package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;


/**
 * @class: DeviceTypeDao
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

@Mapper
@Component
public interface DeviceTypeDao {

    /**
     * 新增
     * @param deviceType
     * @return
     */
    int add(DeviceType deviceType);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer[] ids);

    /**
     * 根据id获取数据
     * @param id
     * @return
     */
    DeviceType getById(Integer id);

    /**
     * 分页查询
     * @param name
     * @param pageBounds
     * @return
     */
    PageList<DeviceType> list(@Param("name") String name, PageBounds pageBounds);

    /**
     * 修改
     * @param deviceType
     * @return
     */
    int update(@Param("deviceType") DeviceType deviceType);

    /**
     * 修改
     * @param deviceType
     * @return
     */
    int updateBySelect(@Param("deviceType") DeviceType deviceType);

    /**
     * 检查是否有重复的名称
     * @param name
     * @param id
     * @return
     */

    Integer getByName(@Param("name") String name, @Param("id") Integer id);

    /**
     * 检查是否有重复的类型编码
     * @param showCode
     * @param id
     * @return
     */
    Integer getByCode(@Param("showCode") String showCode, @Param("id") Integer id);

    /**
     * 根据设备类型id查询设备型号
     * @param id
     * @return
     */
    Integer getModelById(@Param("id") Integer id);

    /**
     * 根据设备类型id查询设备
     * @param id
     * @return
     */
    Integer getDeviceById(@Param("id") Integer id);

    /**
     * 查询列表
     * @return
     */
    List<DeviceType> queryList();

    /**
     * 根据设备型号id查询是否是系统内置
     * @param id id
     * @return boolean
     */
    boolean checkBuiltIn(@Param("id") Integer id);

    void deleteSysDialConfigDestType(@Param("deviceTypes")List<Integer> deviceTypes);

    int querySysDialConfigDestType(@Param("deviceTypes") List<Integer> deviceTypes);
}
