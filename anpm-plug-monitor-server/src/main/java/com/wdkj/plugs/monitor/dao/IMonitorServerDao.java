package com.wdkj.plugs.monitor.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.MonitorServer;
import com.wdkj.plugs.model.po.MonitorServerSubserver;
import com.wdkj.plugs.model.vo.MonitorServerVo;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

public interface IMonitorServerDao {

    PageList<Map<String,Object>> queryMonitorByPage(@Param("startTime") String startTime, @Param("endTime") String endTime, PageBounds pageBounds);

	PageList<MonitorServerVo> queryServerList(PageBounds pageBounds);

	Integer getCountByName(@Param("name")String name, @Param("id")Integer id);

	void saveServer(MonitorServer monitorServer);

	Integer getCountByIp(@Param("ip")String ip, @Param("id")Integer id);

	MonitorServer getById(@Param("id")Integer id);

	void updateServer(MonitorServer monitorServer);

	void deleteServer(@Param("id")Integer id);

	void deleteProcess(@Param("serverId")Integer serverId);

	void deleteData(@Param("serverId")Integer serverId);

	void deleteDataDisk(@Param("serverId")Integer serverId);

	List<Map<String,Object>> getPartitionStorage(@Param("startTime") String startTime, @Param("endTime") String endTime,@Param("id") Integer id);

	PageList<Map<String, Object>> getProcess(PageBounds pageBounds);

	List<Map<String,Object>> getSeverUseRate(@Param("startTime") String startTime, @Param("endTime") String endTime,@Param("id") Integer id);

	List<Map<String,Object>> getSeverUseRateHour(@Param("startTime") String startTime, @Param("endTime") String endTime,@Param("id") Integer id);

	Map<String,Object> getSeverCountRate(@Param("startTime") String startTime, @Param("endTime") String endTime,@Param("id") Integer id);

	List<Map<String,Object>> getProcessUseRate(@Param("startTime") String startTime, @Param("endTime") String endTime,@Param("id") Integer id);

	Map<String,Object> getProcessCountRate(@Param("startTime") String startTime, @Param("endTime") String endTime,@Param("id") Integer id);

    List<MonitorServerSubserver> getSubServersById(@Param("id") Integer id);

	void deleteSubServer(@Param("id") Integer id);

	void addSubServer(MonitorServerSubserver monitorServerSubserver);
}