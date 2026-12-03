package com.wdkj.plugs.alarm.list.utils;

import java.util.List;

import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.utils.enu.MessageEnum;

/**
 * @作者: luosh
 * @创建时间: 2021/03/22
 * @描述: 
 * @备注: 
 */
public class ResultUtils {
	
	/**
	 * 错误
	 * @param <T> 数据类型
	 * @param data 数据内容
	 * @return 返回包装结果
	 */
	public static <T> Result<T> FAIL(T data) {	
		return new Result<T>(
			MessageEnum.FAIL,
			data
		);
	}
	
	/**
	 * 成功
	 * @param <T> 数据类型
	 * @param data 数据内容
	 * @return 返回包装结果
	 */
	public static <T> Result<T> OK(T data) {
		return new Result<T>(
			MessageEnum.SUCCESS,
			data
		);
	}
	
	/**
	 * 成功列表
	 * @param <T> 数据类型
	 * @param data 数据内容
	 * @return 返回包装结果列表
	 */
	public static <T> Result<List<T>> OK(List<T> data) {
		return new Result<List<T>>(
			MessageEnum.SUCCESS,
			data
		);
	}

}
