package com.wdkj.plugs.devicediscover.service;

import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.utils.enu.OperatorTypeEnumEnum;


public interface IDeviceMangerOperatorMessageService {

	/**
	 * 新增操作
	 * @param dataId 数据id
	 * @param dataSource 数据来源
	 */
	OperatorMessage saveInsertMessage(Integer dataId, Integer dataSource) ;

	/**
	 * 修改
	 * @param dataId 数据id
	 * @param dataSource 数据来源
	 */
	OperatorMessage saveUpdateMessage(Integer dataId, Integer dataSource) ;

	/**
	 * 删除
	 * @param dataId 数据id
	 * @param dataSource 数据来源
	 */
	OperatorMessage saveDeleteMessage(Integer dataId, Integer dataSource) ;

	/**
	 * 保存操作消息
	 * @param dataId 数据id
	 * @param dataSource 数据来源
	 * @param operatorType 操作类型
	 */
	OperatorMessage saveMessage(Integer dataId, Integer dataSource, OperatorTypeEnumEnum operatorType) ;
}
