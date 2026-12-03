package com.wdkj.plugs.rpmanger.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.bo.SnmpRepeatQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.OrgVo;
import com.wdkj.plugs.model.po.device.Device;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Mapper
public interface IRpMangerDao {

    int deleteByPrimaryKey(Long id);

    int insert(SnmpRepeat record);

    int insertSelective(SnmpRepeat record);

    SnmpRepeat selectByPrimaryKey(Long id);

    SnmpRepeat selectByById(Integer id);

    /**
     * 查询重复名称
     *
     * @param id
     * @param repeatName
     * @return
     */
    List<SnmpRepeat> selectByName(@Param("id") Long id, @Param("repeatName") String repeatName);

    String queryDashboard(@Param("id") Integer id);

    int updateDashboard(@Param("name") String name, @Param("id") Integer id);

    int updateByPrimaryKeySelective(SnmpRepeat record);

    int exportUpdateByPrimaryKeySelective(SnmpRepeat record);

    int updateByPrimaryKey(SnmpRepeat record);

    List<Map<String, Object>> getRepeatList(@Param("repeatQuery") SnmpRepeatQuery repeatQuery, @Param("orgIds") List<Integer> clientids, @Param("creatorId") Integer creatorId);

    PageList<Map<String, Object>> getRepeatListPage(@Param("repeatQuery") SnmpRepeatQuery repeatQuery, @Param("orgIds") List<Integer> clientids, @Param("creatorId") Integer creatorId, PageBounds pageBounds);

    List<SnmpRepeat> verify(@Param("repeatQuery") SnmpRepeatQuery repeatQuery,
                            @Param("orgIds") List<Integer> orgIds,
                            @Param("creatorId") Integer creatorId,
                            @Param("orgId") Integer orgId);



    List<SnmpRepeatImportDataVerify> importDataVerify(
                            @Param("orgIds") List<Integer> orgIds,
                            @Param("creatorId") Integer creatorId,
                            @Param("orgId") Integer orgId);

    void updateAlarmConfig(@Param("snmpRepeatQuery") SnmpRepeatQuery snmpRepeatQuery, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId);

    void updateRepeatHide(@Param("ids") String ids, @Param("hideFlag") Integer hideFlag);

    PageList<Map<String, Object>> getHideRepeatList(@Param("snmpRepeatQuery") SnmpRepeatQuery snmpRepeatQuery, @Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, PageBounds bounds);

    SnmpRepeat getSnmpRepeatById(@Param("id") Integer id);

    List<SnmpTask> getSnmpTask(@Param("devId") Integer devId);

    List<SnmpRepeat> getRepeatState(@Param("ids") String ids);

    List<String> getRepeatCodeList(@Param("ids") String ids);

    int selectSpecialDataAllByRepeatIds(@Param("ids") List<Integer> ids);

    void updatePeerSnmpRepeat(SnmpRepeat snmpRepeat);

    @Deprecated
    void removeBindWithSpecial(@Param("codeList") List<String> codeList);

    List<Integer> getSpecialDataBySnmpCode(@Param("codes") String codes);

    Integer getRepeatStateById(@Param("id") Integer id);

    int deletePhyLinkData(@Param("routeIds") List<Integer> routeIds);

    int updateSpecialBysnmpIds(@Param("ids") List<Integer> ids);

    Integer querySnmpDevInfoByDeviceId(@Param("deviceId") Integer deviceId);

    List<Group> queryGroups();

    List<SpecialData> getSpecialBysnmpIds(@Param("ids") List<Integer> idList);

    List<Map<String, String>> getMsgConfigCon(@Param("id") String id);

    void updateMsgConById(@Param("id") Integer id, @Param("snmpTaskIds") String snmpTaskIds);

    void deleteMsgConById(@Param("id") Integer id);


    List<CodeTable> getCodeTableListByParentType(@Param("parentType") String parentType);

    void deleteRepeatAlarm(@Param("ids") List<Integer> ids);

    void deleteRepeatAlarmHistory(@Param("ids") List<Integer> ids);

    void deleteRepeatAlarmDerive(@Param("ids") List<Integer> ids);

    void deleteRepeatAlarmDeriveHistory(@Param("ids") List<Integer> ids);

    List<Map<String, String>> getDevPortInfo();

    List<Map<String, String>> getDevPortInfoTemp();

    List<Map<String, String>> getDevPortInfoTempByDestIps(@Param("destIps")List<String> destIps);

    List<SnmpTaskRunStatePo> selectSpecialIdByEventState(@Param("runState") Integer runState, @Param("ids") List<Integer> specialIds);

    List<Device> getDeviceDataList(@Param("orgIds") List<Integer> orgIds, @Param("getherCode") String getherCode);

    String getSysgetherCodeById(@Param("devId") Integer devId);

    List<Integer> queryRouteIdBySnmpIds(@Param("ids") List<Integer> idList);

    List<String> getDeviceInfoByDeviceIp(@Param("ips") List<String> peerIps, @Param("orgIds") List<Integer> orgIds);
    PageList<Map<String, Object>> getRepeatPageList(@Param("repeatQuery") SnmpRepeatQuery repeatQuery, @Param("orgIds") List<Integer> clientids, @Param("creatorId") Integer creatorId,PageBounds pageBounds);


    List<Map<String, Object>> data(@Param("orgIds") List<Integer> clientids);


    List<OrgVo> findSysOrgByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<Map<String, Object>> queryPeerIpNames(@Param("peerIps")List<String> peerIps);

    void updateDeleteStateByIds(@Param("taskIds") List<Integer> clientids);

    void batchInsertCleanTaskExcute(@Param("taskIds")List<Integer> taskIds,@Param("nowTime") Date nowTime);

    void batchUpdateCleanTaskExcute(@Param("taskIds")List<Integer> taskIds,@Param("nowTime") Date nowTime);

    void clearExtractSnmpQualityData(@Param("taskIds") List<Integer> taskIds);
}
