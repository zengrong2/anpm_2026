package com.wdkj.plugs.snmptask.service;


import java.util.List;

import com.wdkj.plugs.model.po.SnmpTask;
import com.wdkj.plugs.model.po.SysGether;

/**
 * description: snmp任务
 * author: liupan
 * date: 2021-03-18 11:36
 **/
public interface ISnmpTaskService{

	void inserts(List<SnmpTask> list, Integer devId, SysGether gether,Integer factory);

	/**
	 * 根据设备id删除任务
	 * @param devId
	 */
	void deleteByDevId(Integer devId);

	/**
	 * 根据设备id获取任务
	 * @param id
	 * @return
	 */
	List<SnmpTask> getListByDevId(Integer id);

	void updateStatusByDevId(Integer devId, Integer status);

   
}
