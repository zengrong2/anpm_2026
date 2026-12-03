package com.wdkj.plugs.group.service;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.GroupQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.device.Device;

import java.util.List;
import java.util.Map;


public interface IGroupService {

	/**
	 * : 获取专线列表
	 * 
	 * @return
	 */
	PageList<Map<String,Object>>  list(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	/**
	 * 保存
	 * 
	 * @param group
	 */
	void save(Group group);

	/**
	 * 修改
	 * 
	 * @param group
	 */
	void update(Group group);

	/**
	 * 删除
	 * 
	 * @param ids
	 */
	void delete(String ids);

	PageList<Map<String, Object>> groupSnmpList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

    PageList<Map<String, Object>> groupDeviceList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	Group getById(Integer id);

	boolean isHasName(Group group);

	PageList<Map<String, Object>> groupDialList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	PageList<SpecialData> groupSpecList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	PageList<Map<String, Object>> snmpList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

    PageList<Map<String, Object>> deviceList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	PageList<Map<String, Object>> dialList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	PageList<SpecialData> specList(User user, GroupQuery groupQuery, Integer pageNo, Integer pageSize);

	void delTask(String ids, Integer taskType, Integer groupId);

	void addTask(String ids, Integer taskType, Integer groupId);

	boolean isDelTaskByIds(String ids, Integer taskType);

	Result<?> delValidationGroup(String ids);

	List<Group> groupList(Integer orgId);

	List<Group> groupListByOrgIdAll(List<Integer> orgIds);

	List<Group> groupAllList();

	SysDialConfig getProbeTaskById(Integer id);

	SnmpDevInfo getSnmpById(Integer id);

	SpecialData getSpecDataById(Integer id);

    Device getDeviceById(Integer id);
}
