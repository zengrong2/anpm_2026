package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.po.SnmpOid;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.model.vo.DeviceModelVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;


/**
 * @class: DeviceModelDao
 * @description:
 * @author: penglei
 * @create: 2023-03-07
 **/

@Mapper
@Component
public interface DeviceModelDao {

    /**
     * 新增
     * @param deviceModel
     * @return
     */
    int add(DeviceModel deviceModel);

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
    DeviceModelVo getById(Integer id);

    /**
     * 分页查询
     * @param deviceModelQuery
     * @param pageBounds
     * @return
     */
    PageList<DeviceModelVo> list(@Param("deviceModelQuery") DeviceModelQuery deviceModelQuery, PageBounds pageBounds);

    /**
     * 修改
     * @param deviceModel
     * @return
     */
    int update(@Param("deviceModel") DeviceModel deviceModel);

    /**
     * 更新设备型号的同时更新设备（设备厂商、类型、型号）
     * @param deviceModel
     * @return
     */
    int updateDevice(@Param("deviceModel") DeviceModel deviceModel);

    /**
     * 检查是否有重复的名称、oid
     * @param name
     * @param oid
     * @param id
     * @return
     */
    Integer getByNameAndOid(@Param("name") String name, @Param("oid") String oid, @Param("id") Integer id);
    /**
     * 根据设备厂商或者设备类型查询设备型号
     * @param deviceType
     * @param deviceFactory
     * @return
     */
    Integer getByParam(@Param("deviceType") Integer deviceType, @Param("deviceFactory") Integer deviceFactory);
    /**
     * 查询设备型号列表
     * @param deviceModelQuery
     * @return
     */
    List<DeviceModel> queryList(@Param("deviceModelQuery") DeviceModelQuery deviceModelQuery);

    /**
     * 根据设备型号id查询是否是系统内置
     * @param id id
     * @return boolean
     */
    boolean checkBuiltIn(@Param("id") Integer id);

    /**
     * 根据设备型号Code 查询设备型号
     * @param deviceType 设备类型
     * @param factory 设备厂商
     * @param showCode 设备型号编码
     * @return Integer
     */
    Integer getByCode(@Param("deviceType") Integer deviceType,@Param("factory") Integer factory,@Param("showCode") String showCode);

    Integer getByfactoryAndModel(@Param("factoryId")Integer deviceFactory, @Param("name")String name, @Param("id")Integer id);

    Integer getOidById(@Param("deviceModelId") Integer id);

    List<SnmpOid> getOidByModelId(@Param("deviceModelId") Integer id);

    void updateOid(@Param("id")Integer id, @Param("model") String model);
}
