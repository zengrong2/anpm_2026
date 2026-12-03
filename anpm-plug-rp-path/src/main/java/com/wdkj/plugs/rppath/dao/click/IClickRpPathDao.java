package com.wdkj.plugs.rppath.dao.click;

import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.po.Snmp;
import com.wdkj.plugs.model.po.SnmpFlow;
import com.wdkj.plugs.model.vo.VSnmpFlowVo;
import org.apache.ibatis.annotations.Mapper;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * description: snmp监测类
 * author: liupan
 * date: 2021-03-25 12:55
 **/
@Mapper
@Component
public interface IClickRpPathDao {

	List<Snmp> getDelayLossTrend(Map<String, Object> param);

	List<Snmp> getDelayLossTrendList2(Map<String, Object> param);

	Snmp getAvgDelayLossTrend(Map<String, Object> param);

	List<SnmpFlow> getSnmpFlowTrend(Map<String, Object> param);

	@Deprecated
	List<SnmpFlow> getSnmpFlowTrendList2(Map<String, Object> param);
	@Deprecated
	List<SnmpFlow> getSnmpFlowTrendList3(Map<String, Object> param);

	List<SnmpFlow> getSnmpFlowTrendList4(Map<String, Object> param);

	SnmpFlow getAvgSnmpFlowTrend(Map<String, Object> param);

	List<SnmpFlow> getSnmpFlowTrend2(Map<String, Object> param);

	/*@Deprecated
	VSnmpFlowVo getSnmpFlow(Map<String, Object> param);*/


}
