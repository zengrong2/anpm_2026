package com.wdkj.plugs.setting.service;

import java.util.List;
import java.util.Map;

import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.vo.DefHighFrequencyMonitor;
import com.wdkj.plugs.model.vo.DefOrdinaryDialTest;
import com.wdkj.plugs.model.vo.DefProbeMonitor;
import com.wdkj.plugs.model.vo.DefRelayCollect;
import com.wdkj.plugs.model.vo.DefUrgentNotice;

/**
 * @作者: luosh
 * @创建时间: 2021/04/01
 * @描述: 默认值管理服务
 * @备注:
 */
public interface IDefaultManagerService {

	/**
	 * 获取探针监控
	 * 
	 * @return 返回探针监控配置值
	 */
	Result<DefProbeMonitor> getProbeMonitor();

	/**
	 * 修改探针监控
	 * 
	 * @param def 默认值配置对象
	 * @return 返回修改结果信息
	 */
	Result<String> modifyProbeMonitor(DefProbeMonitor def);

	/**
	 * 获取紧急通知
	 * 
	 * @return 返回紧急通知配置值
	 */
	Result<DefUrgentNotice> getUrgentNotice();

	/**
	 * 修改紧急通知
	 * 
	 * @param def 默认值配置对象
	 * @return 返回修改结果信息
	 */
	Result<String> modifyUrgentNotice(DefUrgentNotice def);

	/**
	 * 获取普通拨测
	 * 
	 * @return 返回普通拨测配置值
	 */
	Result<DefOrdinaryDialTest> getOrdinaryDialTest();

	/**
	 * 修改普通拨测
	 * 
	 * @param def 默认值配置对象
	 * @return 返回修改结果信息
	 */
	Result<String> modifyOrdinaryDialTest(DefOrdinaryDialTest def);

	/**
	 * 获取高频监控
	 * 
	 * @return 返回高频监控配置值
	 */
	Result<DefHighFrequencyMonitor> getHighFrequencyMonitor();

	/**
	 * 修改高频监控
	 * 
	 * @param def 默认值配置对象
	 * @return 返回修改结果信息
	 */
	Result<String> modifyHighFrequencyMonitor(DefHighFrequencyMonitor def);

	/**
	 * 获取中继采集
	 * 
	 * @return 返回中继采集配置值
	 */
	Result<DefRelayCollect> getRelayCollect();

	/**
	 * 修改中继采集
	 * 
	 * @param def 默认值配置对象
	 * @return 返回修改结果信息
	 */
	Result<String> modifyRelayCollect(DefRelayCollect def);

	List<Map<String, Object>> getCodeTableChildInfos(String parentType);

	/**
	 * 批量更新codeTable的数据
	 * @param codes
	 * @return 
	 * @throws Exception 
	 */
	String bactchUpdateCodeTables(String codes) throws Exception;


    CodeTable getSysCodeTableParam(String key, String parentKey);

    void initLanguage();

}
