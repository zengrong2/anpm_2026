package com.wdkj.plugs.legalResourcePool.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.bo.CheckoutReportQuery;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.LegalResourcePoolVo;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface LegalResourcePoolDao {

    PageList<LegalResourcePoolVo> getPageList(@Param("legalResourcePoolQuery")LegalResourcePoolQuery legalResourcePoolQuery, PageBounds pageBounds);

    void insert(LegalResourcePool legalResourcePool);

    void deleteByIds(@Param("ids")List<Integer> ids);

    void updateByPrimaryKey(LegalResourcePool legalResourcePool);

    LegalResourcePoolVo queryDataById(@Param("id")Integer id);

    CodeTable getDefDictConfigByKey(@Param("key")String key);

    void updateIllegalAccessAlarmSwitch(@Param("id")Integer id, @Param("status")Integer status);

    List<Map<String, Object>> resourcePoolNetworkNeighbor();

    List<IllegalAlarmDevPortInfo> resourcePoolQueryPorts();

    List<Map<String, Object>> resourcePoolQueryMac();

    List<Map<String, Object>> resourcePoolQueryArp();

    List<LegalResourcePool> findLegalResourcePool();

    void insertLegalResourcePoolAccessDevices(LegalResourcePoolAccessDevices legalResourcePoolAccessDevices);

    List<LegalResourcePoolVo> findLegalResourcePoolVoList(@Param("legalResourcePoolQuery")LegalResourcePoolQuery legalResourcePoolQuery);

    LegalResourcePoolVo getLegalResourcePoolVoByMac(@Param("mac")String mac);

    List<Integer> findLegalResourcePoolIdsByMac(@Param("mac")String mac);

    LegalResourcePoolVo findLegalResourcePoolIdsByMacAndNotId(@Param("mac")String mac,@Param("id")Integer id);

    List<LegalResourcePoolAccessDevices> findLegalResourcePoolAccessDevicesByAlarmId(@Param("alarmId")Integer alarmId);

    LegalResourcePoolVo getLegalResourcePoolVoById(@Param("id")Integer id);

    void saveIllegalAccessAlarmProcessRecords(IllegalAccessAlarmProcessRecords illegalAccessAlarmProcessRecords);

    PageList<IllegalAccessAlarmProcessRecords> getIllegalAccessAlarmProcessRecordsListByAlarmId(@Param("alarmId")Integer alarmId, PageBounds pageBounds);

    List<LegalResourcePoolAccessDevices> findLegalResourcePoolAccessDevicesListByAlarmId(@Param("alarmId")Integer alarmId);

    void updateEngineAlarmRecoveryedById(@Param("alarmId")Integer alarmId);

    void updateByPrimaryKeyStatus(LegalResourcePool legalResourcePool);

    List<Map<String, Object>> resourcePoolQuerySnmpDevPortMac();

    SysDataTable getSysDataTableByKey(@Param("key")String key);

    Integer updateLegalResourcePoolUpdateStatus(@Param("id")Integer id, @Param("status")Integer status,@Param("updateDate")String updateDate);
}