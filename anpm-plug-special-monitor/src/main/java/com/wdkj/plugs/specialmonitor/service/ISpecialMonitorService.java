package com.wdkj.plugs.specialmonitor.service;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.bo.SpecialMonitorQuery;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SpecialMatchFlow;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.SysLisk;

import java.util.List;
import java.util.Map;


public interface ISpecialMonitorService {

	/**
	 * : 获取专线列表
	 *
	 * @return
	 */
	PageList<SpecialData> list(User user, SpecialDataQuery specialDataQuery, Integer pageNo, Integer pageSize);

	/**
	 * 返回中文省市区的专线数据
	 *
	 * @param user
	 * @param specialMonitorQuery
	 * @param pageNo
	 * @param pageSize
	 * @return
	 */
	PageList<SpecialData> listAndChinese(User user, SpecialMonitorQuery specialMonitorQuery, Integer pageNo, Integer pageSize);

	SysLisk getLinkDataBySpecialId(String id);

	/*List<Map<String, Object>> getSnmpFlowIp(String[] ids);*/

	List<Map<String, Object>> getTrendMonitorDataBatch(SpecialData specialData, SysLisk link, SpecialMonitorQuery specialMonitorQuery, Map<String, Object> param);


	SpecialMatchFlow querySpecialMatchFlow(Integer id);

	@Deprecated
	List<Map<String, Object>> getTrendData(SpecialMonitorQuery specialMonitorQuery);

	@Deprecated
	Map<String, Object> getTarget(SpecialMonitorQuery specialMonitorQuery);

	@Deprecated
	Map<String, Object> getLinkMonitorData(SpecialData specialData, SysLisk link, SpecialMonitorQuery specialMonitorQuery, Map<String, Object> param, List<Map<String, Object>> trend);

	@Deprecated
	SysDialConfig getDailConfigById(Integer dialConfigId);


}
