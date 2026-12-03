package com.wdkj.plugs.rppath.service;

import java.util.List;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpQuery;
import com.wdkj.plugs.model.vo.VSnmpIpPairVo;

/**
 * description: snmp业务类接口
 * author: Zhangjun
 * date: 2020-03-16 11:36
 **/
public interface IRpPathService {

	/**
	 * ip设备列表
	 *
     * @param factory
     * @param orgId
     * @param orgIds
     * @param creatorId
* @return
	 */
	List<String> getDevIpList(Integer factory, Integer orgId, List<Integer> orgIds, Integer creatorId);

	/**
	 * 查询snmp监测趋势列表
	 * @param snmpQuery
	 * @return
	 */
	PageList<VSnmpIpPairVo> getTrendList(SnmpQuery snmpQuery);

	/**
	 * 查询snmp监测趋势列表
	 * @param snmpQuery
	 * @return
	 */
	VSnmpIpPairVo getTrendListByLinkId(SnmpQuery snmpQuery);

	/**
	 * 获取趋势数据
	 * @param snmpQuery
	 * @return
	 */
	VSnmpIpPairVo getTrend(SnmpQuery snmpQuery);

    String getOrgNameById(Integer orgId);

	VSnmpIpPairVo getRepeatInfo(Integer linkId, SnmpQuery snmpQuery);
}
