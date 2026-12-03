package com.wdkj.plugs.devicediscover.dao.click;

import com.wdkj.plugs.model.vo.SnmpFlowVo;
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
public interface DeviceDetailClickDao {

    /**
     * 查询接口信息
     *
     * @param startTime
     * @param endTime
     * @param devId
     * @param interfaceIds
     * @return
     */
    /*List<SnmpFlowVo> queryInterfaceInfo(@Param("startTime") Integer startTime, @Param("endTime") Integer endTime , @Param("devId") Integer devId, @Param("interfaceIds") List<Integer> interfaceIds);*/

    List<SnmpFlowVo> queryInterfaceInfoBySnmpFlowTable(@Param("startTime") Integer startTime, @Param("endTime") Integer endTime ,@Param("devId") Integer devId, @Param("tableName") String tableName, @Param("interfaceIds") List<Integer> interfaceIds);
    /**
     * 查询snmpFlow数据
     * @param portList
     * @return
     */
    /*@Deprecated
    List<SnmpFlowVo> querySnmpFlow(@Param("portList")List<Integer> portList,@Param("params")Map<String, Object> params);*/

    List<SnmpFlowVo> getDataPoints(@Param("portList")List<Integer> portList,@Param("params")Map<String, Object> params);

    void deleteSflowDataByDevId(@Param("tableName")String tableName, @Param("deviceIds")List<Integer> deviceIds);

    void deleteSflowDataApplyDay(@Param("deviceIds")List<Integer> deviceIds);

    void deleteSflowDataApplyHour(@Param("deviceIds")List<Integer> deviceIds);

    void deleteSflowDataIpDay(@Param("deviceIds")List<Integer> deviceIds);

    void deleteSflowDataIpHour(@Param("deviceIds")List<Integer> deviceIds);
}
