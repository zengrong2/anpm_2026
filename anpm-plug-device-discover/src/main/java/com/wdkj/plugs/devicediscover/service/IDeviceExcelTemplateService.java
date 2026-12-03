package com.wdkj.plugs.devicediscover.service;

import jakarta.servlet.http.HttpServletResponse;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/17
 * 描述：
 */
public interface IDeviceExcelTemplateService {

    void downloadTemplate(HttpServletResponse response, String fileName);
}
