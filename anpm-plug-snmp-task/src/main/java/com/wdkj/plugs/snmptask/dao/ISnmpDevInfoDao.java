package com.wdkj.plugs.snmptask.dao;

import java.util.Date;
import java.util.List;
import java.util.Map;

import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceDiscoveryData;
import com.wdkj.plugs.model.po.device.DeviceGetherPo;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpDevInfoQuery;
import com.wdkj.plugs.model.vo.VSnmpDevInfoVo;

@Mapper
public interface ISnmpDevInfoDao {
    int deleteByPrimaryKey(Integer id);

    int insert(SnmpDevInfo record);

    int insertSelective(SnmpDevInfo record);

    SnmpDevInfo selectByPrimaryKey(Integer id);

    SnmpDevInfo findById(@Param("id") Integer id);

    int updateById(SnmpDevInfo record);

    int updateValueNotNullById(SnmpDevInfo record);

	PageList<VSnmpDevInfoVo> queryByPage(@Param("userId")Integer userId,@Param("orgIds")List<Integer> orgIds,@Param("obj") SnmpDevInfoQuery snmpDevInfoQuery,
			PageBounds pageBounds);

	List<SnmpDevInfo> getByDevIpAndDeleteFlag(@Param("devIp")String devIp, @Param("deleteFlag")Integer deleteFlag);

	List<VSnmpDevInfoVo> getList(@Param("userId")Integer userId,@Param("orgIds")List<Integer> orgIds,@Param("obj")SnmpDevInfoQuery snmpDevInfoQuery);

	List<SnmpDevInfo> getByDeleteFlag(@Param("deleteFlag")Integer deleteFlag);

	void updateByDevIpAndDelFlag(SnmpDevInfo sdi);

	void updateAlarmConfig(Map<String, Object> param);

	SysGether getGetherById(@Param("getherId")Integer getherId);

	Integer getCountByIds(@Param("query")SnmpDevInfoQuery query);

	SnmpDevInfo getById(@Param("id")Integer id);

	Integer getDevIdById(@Param("id")Integer id);

	void deleteSnmpRepeatByDevIp(@Param("devIp")String devIp);

	void updateSnmpReaeptOrgIdByDevId(@Param("orgId")Integer orgId,@Param("getherId")Integer gatherId,@Param("devId") Integer devId);

	List<Integer> getDevIdListBy(@Param("snmpDev")SnmpDevInfo snmpDevInfo);

	List<SysGether> getGetherListByOrgId(@Param("orgId")Integer orgId);

	List<SnmpDevInfo> getByOrgIdAndDevIp(@Param("snmpDev")SnmpDevInfo snmpDevInfo);

	void saveSnmpGroupRel(@Param("id")Integer id,@Param("groupId") Integer groupId,@Param("devId") Integer devId);

	List<Integer> getGroupIdsById(@Param("id")Integer id);

	void deleteSnmpGoupRelById(@Param("id")Integer id,@Param("devId")Integer devId);

	Group getGroupById(@Param("groupId")Integer groupId);
	List<Group> queryGroups();
	String queryFactoryCodeById(@Param("id") Integer id);

	void deleteGroupRelByTaskId(@Param("taskId")Integer taskId);

	List<Map<String, String>> getMsgConfigCon(@Param("id")String id);

	void updateMsgConById(@Param("id")Integer id,@Param("probeTaskIds") String probeTaskIds);

    void setTaskCode(@Param("taskCode") String taskCode,@Param("id") Integer id);

    void updateSpecialTaskState(@Param("status")Integer status,@Param("snmpDevIds")List<Integer> snmpDevIds);
	void updateSpecialSnmpTask(@Param("snmpDevId")Integer snmpDevId);

	void updateSnmpReaeptDelByDevId(@Param("id")Integer id);

	void updateRepeatStatus(@Param("status")Integer status,@Param("snmpDevId")Integer snmpDevId);
	void updateDevStatus(@Param("status")Integer status,@Param("devId")Integer devId);
	void updateTaskCode(@Param("taskCode")String taskCode,@Param("failInfo")String failInfo);
	void updateData(@Param("taskCode")String taskCode,@Param("id")Integer id);

    int getDevRepeatCount(@Param("id") Integer id);
    int getDevModelCount(@Param("devModel") String devModel);
    Integer queryDataByDevId(@Param("devId") Integer devId);
    Integer queryByDevId(@Param("devId") Integer devId);
	Device getByDevId(@Param("devId") Integer devId);

	List<CodeTable> getCodeTableByParentType(@Param("parentType") String parentType);

	Integer getSnmpDevInfoByDevId(@Param("id") String id);

	List<Integer> findSnmpDevInfoByDevId(@Param("ids") List<Integer> ids);

	List<Integer> findsnmpRepeatIdsByDevId(@Param("devId")Integer devId);


	List<Integer> findSnmpRepeatDevIdsById(@Param("snmpDevId")Integer snmpDevId);

	void batchInsertOperatorMessage(@Param("operatorMessages")List<OperatorMessage> operatorMessages);

	@Deprecated
	List<VSnmpDevInfoVo> findVSnmpDevInfoVoList(@Param("userId")Integer userId,@Param("orgIds")List<Integer> orgIds,@Param("obj") SnmpDevInfoQuery snmpDevInfoQuery);

	List<VSnmpDevInfoVo> findVSnmpDevInfoVoList2(@Param("userId")Integer userId,@Param("orgIds")List<Integer> orgIds,@Param("obj") SnmpDevInfoQuery snmpDevInfoQuery);


	void updateDeviceRepeatedErrorStatusByIds(@Param("devIds")List<Integer> devIds);

    List<DeviceGetherPo> queryDeviceGetherByDevIds(@Param("ids") List<Integer> ids);

	List<SysGether> queryGetherAll();

	List<DeviceVoucher> queryDeviceVoucher();

	void deleteSnmpFlowData(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

	int selectSpecialDataAllByRepeatIds(@Param("snmpTaskIds") List<Integer> snmpTaskIds);


	void batchInsertCleanTaskExcute(@Param("taskIds")List<Integer> taskIds,@Param("nowTime") Date nowTime);

	void batchUpdateCleanTaskExcute(@Param("taskIds")List<Integer> taskIds,@Param("nowTime") Date nowTime);


	List<SnmpDevInfo> findSnmpDevInfoByIds(@Param("ids") List<Integer> ids);


	void updateStatusByIds(@Param("ids") List<Integer> ids ,@Param("status") Integer status , @Param("updateTime") Date updateTime);
}
