package com.wdkj.plugs.probetask.service;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/7/28
 * 描述：
 */
public interface ExcelDataVerifyServiceProcessor<T> {
    T exec(T data);
}
