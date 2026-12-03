package com.wdkj.plugs.probetask.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SysDialAlarmQuery;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.probetask.enums.OperatorTypeEnumEnum;
import org.apache.ibatis.annotations.Param;

import java.io.InputStream;
import java.util.List;
import java.util.Map;


public interface OperatorMessageService {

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

	OperatorMessage saveCollectorTaskDeleteMessage(Integer dataId, Integer dataSource,Integer type);

	/**
	 * 保存操作消息
	 * @param dataId 数据id
	 * @param dataSource 数据来源
	 * @param operatorType 操作类型
	 */
	OperatorMessage saveMessage(Integer dataId, Integer dataSource, OperatorTypeEnumEnum operatorType) ;
}
