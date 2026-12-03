package com.wdkj.plugs.alarm.list.service;

import jakarta.servlet.http.HttpServletResponse;

/**
 * @作者: luosh
 * @创建时间: 2021/03/26
 * @描述: 
 * @备注: 
 */
public interface FaultSSEService {
	
	/**
	 * 新增事件流对象
	 * @param response 响应对象
	 */
	void addEventStream(HttpServletResponse response);
	
	/**
	 * 删除错误的流对象
	 */
	void removeErrorResponse();
	
	/**
	 * 发生数据
	 * @param text 数据文本字符串
	 * @return 返回响应数量
	 */
	int transmitData(String text);

}
