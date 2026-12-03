package com.wdkj.plugs.alarm.list.dao.click;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

import com.wdkj.plugs.model.vo.DialData;
/**
 * @作者: liupan
 * @创建时间: 2021/04/20
 * @描述: 
 * @备注: 
 */
@Mapper
public interface IClickFaultDataDao {

	/**
	 * 获取节点拨测数据
	 * @param params 条件查询参数
	 * @return 返回对应节点第一个拨测数据
	 */
	@Deprecated
	DialData getNodeDialData1(Map<String, Object> params);

}
