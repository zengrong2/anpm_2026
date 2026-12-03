package com.wdkj.plugs.server.component;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.Nullable;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;


public class CustomHandlerInterceptor implements HandlerInterceptor {


    private static final Logger logger = LoggerFactory.getLogger(CustomHandlerInterceptor.class);

    public CustomHandlerInterceptor() {
        logger.info("======CustomHandlerInterceptor====");
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws Exception {

        logger.info("跨域配置----------------------------------------------------");
        // 允许特定源访问，这里设置为允许所有来源，根据需求修改
        /*response.setHeader("Access-Control-Allow-Origin", "*");
        // 允许的方法
        response.setHeader("Access-Control-Allow-Methods", "GET, POST, PUT, DELETE, OPTIONS");
        // 允许的请求头
        response.addHeader("Access-Control-Allow-Credentials", "true");
        response.addHeader("Access-Control-Allow-Headers", "*");
//        response.setHeader("Access-Control-Max-Age", "3600"); // 超时时长
        response.setHeader("Access-Control-Allow-Headers", "x-requested-with"); // 自定义的头信息*/
//		response.setHeader("Content-Security-Policy", "default-src 'self'; script-src 'self'; frame-ancestors 'self'; object-src 'none'");
		/* 返回False 则请求中断 */
		return true;
	}

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           @Nullable ModelAndView modelAndView) throws Exception {
    }

    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler,
                                @Nullable Exception ex) throws Exception {
    }
}
