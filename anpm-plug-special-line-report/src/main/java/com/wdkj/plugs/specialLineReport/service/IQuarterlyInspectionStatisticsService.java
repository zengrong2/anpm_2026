package com.wdkj.plugs.specialLineReport.service;

import com.wdkj.plugs.core.model.po.User;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;

public interface IQuarterlyInspectionStatisticsService {
    /**
     * 下载季度巡检统计Excel文件
     *
     * @param id 文件名
     * @param response HTTP响应对象
     * @param user 当前用户
     * @throws IOException 如果文件读取或写入失败
     */
    void downloadFile(Integer id, HttpServletResponse response, User user) throws IOException;
}
