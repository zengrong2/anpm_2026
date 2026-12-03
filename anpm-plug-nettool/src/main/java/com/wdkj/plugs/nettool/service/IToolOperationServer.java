package com.wdkj.plugs.nettool.service;

import jakarta.servlet.http.HttpServletRequest;

import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/21
 * 描述：
 */
public interface IToolOperationServer {

    Map<String, Object> toolDb(Map<String, Object> param, HttpServletRequest request);
}
