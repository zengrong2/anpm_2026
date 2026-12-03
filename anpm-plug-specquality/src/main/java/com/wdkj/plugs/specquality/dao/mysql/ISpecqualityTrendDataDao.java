package com.wdkj.plugs.specquality.dao.mysql;

import com.wdkj.plugs.model.vo.VSpecialFaultTime;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;

/**
 * 专线质差分析趋势图
 *
 * @author WuJuncheng
 * @date 2021/08/05
 */
@Mapper
public interface ISpecqualityTrendDataDao {
	/**
	 * 查询IP、名称、端口信息集合
	 */
	List<Map<String, String>> getIpNamePort();

	/**
	 * 查询节点名称
	 */
	List<Map<String, String>> getNodesName();

	/**
	 * 查询数据上报时间
	 * @param map 查询参数
	 */
	@Deprecated
	List<String> getSpecialDataTime(Map<String, Object> map);

	/**
	 * 查询snmp故障时间
	 * @param map 查询参数
	 */
	@Deprecated
	List<VSpecialFaultTime> getSpecialSnmpHourTime(Map<String, Object> map);

	/**
	 * 查询探针故障时间
	 * @param map 查询参数
	 */
	@Deprecated
	List<VSpecialFaultTime> getSpecialProbeHourTime(Map<String, Object> map);

}
