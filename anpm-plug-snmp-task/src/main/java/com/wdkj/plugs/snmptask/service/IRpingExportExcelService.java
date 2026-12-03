package com.wdkj.plugs.snmptask.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.RpingQuery;

//import javax.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;

/**
 * description: rping任务导出
 **/
public interface IRpingExportExcelService {

    void excelExport(RpingQuery query, User user) throws IOException;

    void repeatExcelExport(HttpServletResponse res, List<List<Object>> repeatVoList);
}
