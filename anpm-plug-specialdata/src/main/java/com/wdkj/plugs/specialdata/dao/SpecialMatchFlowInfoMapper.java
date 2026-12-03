package com.wdkj.plugs.specialdata.dao;

import com.wdkj.plugs.model.po.SnmpInterfaceInfo;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @ClassName ISpecialMatchFlowDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2022/4/19 14:29
 */
@Mapper
public interface SpecialMatchFlowInfoMapper {

    List<SnmpInterfaceInfo> getInterfaceInfo();

    SpecialMatchFlow querySpecialMatchFlow(@Param("specialId") Integer specialId);

    List<SpecialMatchFlow> batchQuerySpecialMatchFlow(@Param("specialIds") List<Integer> specialIds);

    void saveMatchFlow(@Param("lists") List<SpecialMatchFlow> flows);

    void updateMatchFlow(@Param("entity") SpecialMatchFlow matchFlow);

    Device queryDeviceInfo(@Param("deviceId") Integer deviceId);

    /**
     * 根据设备id查询端口
     *
     * @param id
     * @return
     */
    DevPort queryDevicePorts(@Param("id") Integer id);


}
