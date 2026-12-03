package com.wdkj.plugs.phystopo.dao.click;

import com.wdkj.plugs.model.vo.VLLDPVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;


@Mapper
@Component
public interface IClickPhysTopoDao {

    /*@Deprecated
    VLLDPVo getLLDPSpeed(@Param("topoId") Integer topoId);*/

    /*List<VLLDPVo> getLldpFlowSpeed(@Param("interfaceIdAll") List<Integer> interfaceIdAll);*/

    List<VLLDPVo> getLldpFlowSpeedBySnmpFlowTableName(@Param("snmpFlowTableName") String snmpFlowTableName,@Param("interfaceIdAll") List<Integer> interfaceIdAll);

    List<Map<String, Object>> getDeviceFlowSpeed(@Param("devIds") List<Integer> devIds);

}