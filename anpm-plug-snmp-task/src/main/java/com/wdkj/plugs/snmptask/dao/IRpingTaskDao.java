package com.wdkj.plugs.snmptask.dao;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.po.RpingTaskImportDataRecordPO;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.VRingCmd;
import com.wdkj.plugs.model.vo.VRingVo;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


@Mapper
public interface IRpingTaskDao {

    /**
     * 查询任务列表
     */
    PageList<VRingVo> queryRpingTasklist(@Param("query") RpingQuery query, PageBounds pageBounds);

    /**
     * 查询任务拨测周期
     */
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY)
    List<JSONObject>  queryDialInterval();

    /**
     * 查询最大任务ID
     */
    String queryMaxId();

    /**
     * 验证任务编码是否存在
     */
    Integer queryTaskCodeIsExists(String taskCode);

    /**
     * 查询任务命令
     */
    List<VRingCmd> queryRpingCmd(RpingQuery rpingQuery);

    /**
     * 插入单条记录
     */
    int insertRpingTask(RpingTask rpingTask);

    /**
     * 批量插入
     */
    int batchInsertRpingTask(@Param("list") List<RpingTask> list);

    /**
     * 根据主键更新
     */
    int updateRpingTaskById(RpingTask rpingTask);

    /**
     * 批量更新任务状态
     */
    int updateRpingTaskState(@Param("taskIds") List<Integer> taskIds,
                             @Param("taskState") Integer taskState);

    /**
     * 根据主键查询
     */
    RpingTask queryRpingTaskById(Integer taskId);

    /**
     * 验证任务是否唯一
     */
    int checkUnique(RpingTask rpingTask);

    /**
     * 获取设备端口IP
     */
    List<String> queryDeviceIpList(Integer deviceId);


    List<JSONObject> getDict(@Param("type") String type);
    /**
     * 根据rpingid查询snmpid
     */
    List<Integer> querySnmpRepeatIdList(@Param("taskIds") List<Integer> taskIds);

    /**
     * 根据任务id查询存在中继的任务
     */
    List<Integer> queryTaskIdList(@Param("taskIds") List<Integer> taskIds);

    /**
     * 更新中继状态
     */
    void updateSnmpRepeatState(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds,
                               @Param("state") Integer state);

    /**
     * 清空专线中继关联
     */
    void updateSpecialBysnmpIds(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

    /**
     * 删除物理拓扑中继关联
     */
    void deletePhyLinkData(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

    void batchInsertOperatorMessage(@Param("operatorMessages")List<OperatorMessage> operatorMessages);

    /**
     * 更新专线状态
     */
    void updateSpecialState (@Param("snmpRepeatIds") List<Integer> snmpRepeatIds,
                                      @Param("state") Integer state);
    /**
     * 根据名称查询用户权限范围组织
     */
    List<Org> queryOrgByName(@Param("name") String name, @Param("orgIds") List<Integer> orgIds);

    /**
     * 根据采集器code查询采集器
     */
    VSysGetherVo queryGetherByCodeOrg(@Param("getherCode") String getherCode, @Param("orgId") Integer orgId);

    Device queryDeviceByIpGet(@Param("getherCode") String getherCode, @Param("orgId") Integer orgId, @Param("deviceIp") String  deviceIp);

    Device queryDeviceByIpOrg(@Param("getherCode") String getherCode, @Param("orgId") Integer orgId, @Param("deviceIp") String  deviceIp);

    List<RpingTask> queryRpByCon(@Param("getherCodes") List<String>  getherCodes, @Param("deviceIps") List<String>  deviceIps, @Param("localIps") List<String> localIps, @Param("peerIps") List<String> peerIps);

    int batchUpdateRpingTask(@Param("list") List<RpingTask> tasks);

    Integer queryDeviceRpingLimitNum();

    List<Map<String, Integer>> queryDeviceRpingNumByIps(@Param("deviceIps") List<String> deviceIps);

    int queryDeviceRpingNumById(@Param("deviceId")Integer deviceId);

    /**
     * 获取消息配置
     */
    List<Map<String, String>> getMsgConfigCon(@Param("id") String id);

    void deleteMsgConById(@Param("id") Integer id);

    void updateMsgConById(@Param("id") Integer id, @Param("snmpTaskIds") String snmpTaskIds);

    int insert(@Param("record") RpingTaskImportDataRecordPO domainEntity);

    RpingTaskImportDataRecordPO selectByPrimaryKey(@Param("id") Integer id);

    int deleteByPrimaryKey(@Param("ids") List<Integer> ids);

    int selectSpecialDataAllByRepeatIds(@Param("ids") List<Integer> ids);
}
