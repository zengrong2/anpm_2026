package com.wdkj.plugs.monitor.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.MonitorServer;
import com.wdkj.plugs.model.vo.MonitorServerVo;

import java.text.ParseException;
import java.util.List;
import java.util.Map;


public interface IMonitorServerService {

	PageList<Map<String,Object>> list(Integer pageNo, Integer pageSize, String startTime, String endTime);

	PageList<MonitorServerVo> serverList(Integer pageNo, Integer pageSize);

	boolean isHasName(MonitorServer monitorServer);

	void saveServer(MonitorServer monitorServer);

	boolean isHasIp(MonitorServer monitorServer);

	MonitorServer getById(Integer id);

	void updateServer(MonitorServer monitorServer);

	void deleteServer(Integer id);

	Result<?> parameterCheck(MonitorServer monitorServer);

	List<Map<String, Object>> getPartitionStorage(String startTime, String endTime, Integer id);

	PageList<Map<String, Object>> getProcess(Integer pageNo, Integer pageSize);

	Map<String, Object> getSeverUseRate(String startTime, String endTime, Integer id) throws ParseException;

	Map<String, Object> getProcessData(String startTime, String endTime, Integer id) throws ParseException;

	Result<?> verifyServer(MonitorServer monitorServer);

}
