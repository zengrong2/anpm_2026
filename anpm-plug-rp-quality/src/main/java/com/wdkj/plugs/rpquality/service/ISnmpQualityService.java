package com.wdkj.plugs.rpquality.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.bo.TaskEventListQuery;
import com.wdkj.plugs.model.vo.VSnmpEventInfo;
import com.wdkj.plugs.model.vo.VSnmpQualityInfo;
import com.wdkj.plugs.model.vo.VSnmpQualityMap;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

public interface ISnmpQualityService {

	/**
	 * 1.查询页面所有类型的数据
	 * @throws Exception
	 */
//	VSnmpQualityMap selectData(SnmpQualityQuery snmpQualityQuery) throws Exception;
	@Deprecated
	VSnmpQualityMap selectDatas(SnmpQualityQuery snmpQualityQuery) throws Exception;

	/**
	 * 查询中继统计指标
	 * @throws Exception
	 */
	VSnmpQualityMap selectLinkCountIndexData(Integer pageNo, Integer pageSize, SnmpQualityQuery snmpQualityQuery) throws Exception;

	/**
	 * 查询链路事件
	 * @throws Exception
	 */
	MyPage<VSnmpEventInfo> selectEventData(Integer pageNo, Integer pageSize, SnmpQualityQuery snmpQualityQuery,
										   String taskId) throws Exception;

	void exportTaskEventList(SnmpQualityQuery taskEventListQuery, HttpServletResponse response) throws IOException;

}
