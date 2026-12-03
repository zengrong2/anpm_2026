package com.wdkj.plugs.specialdata.service;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/22
 * 描述：
 */
public interface ISpecialDataImportTemplateService {
    void downloadTemplate(HttpServletResponse response, String templatePath);

    void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename);

    void downloadTemplate(HttpServletResponse response, List<String> titleList, List<List<Object>> repeatVoList, String templatePath);
}
