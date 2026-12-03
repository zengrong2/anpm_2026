package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;


/**
 * @class: DeviceFactoryDao
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

@Mapper
@Component
public interface DeviceFactoryDao {

    /**
     * 新增
     * @param deviceFactory
     * @return
     */
    int add(DeviceFactory deviceFactory);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(@Param("ids") List<Integer> ids);

    /**
     * 根据id获取数据
     * @param id
     * @return
     */
    DeviceFactory getById(Integer id);

    /**
     * 分页查询
     * @param keyWord
     * @param pageBounds
     * @return
     */
    PageList<DeviceFactory> list(@Param("keyWord") String keyWord, PageBounds pageBounds);

    /**
     * 查询列表
     * @return
     */
    List<DeviceFactory> queryList();

    /**
     * 修改
     * @param deviceFactory
     * @return
     */
    int update(@Param("deviceFactory") DeviceFactory deviceFactory);

    /**
     * 检查是否有重复的名称、oid
     * @param name
     * @param oid
     * @param id
     * @return
     */
    Integer getByNameAndOid(@Param("name") String name, @Param("oid") String oid, @Param("id") Integer id);

    /**
     * 检查是否有重复的厂商编码
     * @param showCode
     * @param id
     * @return
     */
    Integer getByCode(@Param("showCode") String showCode, @Param("id") Integer id);

    /**
     * 检查厂商表是否有重复的OID
     * @param oid
     * @param id
     * @return
     */
    Integer getFactoryOidByOid(@Param("oid") String oid, @Param("id") Integer id);

    /**
     * 检查oid表是否有重复的OID
     * @param oid
     * @param id
     * @return
     */
    Integer getOidOidCountByOid(@Param("oid") String oid, @Param("id") Integer id);

    /**
     * 检查model表是否有重复的OID
     * @param oid
     * @param id
     * @return
     */
    Integer getModelOidCountByOid(@Param("oid") String oid, @Param("id") Integer id);

    /**
     * 根据设备厂商id查询设备型号
     * @param id id
     * @return Integer
     */
    Integer getModelById(@Param("id") Integer id);

    /**
     * 根据设备厂商id查询设备厂商
     * @param id id
     * @return Integer
     */
    Integer getDeviceById(@Param("id") Integer id);

    /**
     * 根据设备厂商id查询是否是系统内置
     * @param factoryId factoryId
     * @return boolean
     */
    boolean checkBuiltIn(@Param("factoryId") Integer factoryId);

    int getOidById(@Param("factoryId") Integer factoryId);
}
