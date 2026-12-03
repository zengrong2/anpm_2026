package com.wdkj.plugs.snmpoid.service;


import java.util.List;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.bo.SnmpOidQuery;
import com.wdkj.plugs.model.po.SnmpOid;
import com.wdkj.plugs.model.po.device.DeviceModel;


public interface ISnmpOidService {

	/**
	 * 查询列表
	 * @param SnmpOid
	 */
	PageList<SnmpOid> list(SnmpOidQuery snmpOidQuery, Integer pageNo, Integer pageSize);

	/**
	 * 判断是否存在
	 * @param SnmpOid
	 */
	boolean isExist(SnmpOid snmpOid);

	/**
	 * 保存
	 * @param SnmpOid
	 */
	int save(SnmpOid snmpOid);

	/**
	 * 判断是否存在
	 * @param SnmpOid
	 */
	boolean isExist2(SnmpOid snmpOid);

	/**
	 * 更新
	 * @param SnmpOid
	 */
	void update(SnmpOid snmpOid);

	/**
	 * 删除
	 * @param ids
	 */
	void delete(List<Integer> ids);

	/**
	 * 查询oid名称列表数据
	 * 
	 */
	List<String> getOidNameList();

	/**
	 * 获取所有型号
	 * 
	 */
	List<String> getDevModelList(String model,Integer factory);

	SnmpOid getById(Integer id);

	/**
	 * 相同名称、厂商、型号不允许添加
	 * @param snmpOid
	 * @return
	 */
	Result<?> validation(SnmpOid snmpOid);


	List<DeviceModel> queryDevModelList(DeviceModelQuery deviceModelQuery);

}
