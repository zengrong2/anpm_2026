package com.wdkj.plugs.flowAnalysis.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.sflow.ApplicationMappingExpandedQuery;
import com.wdkj.plugs.model.po.sflow.ApplicationMapping;
import com.wdkj.plugs.model.vo.VExcel;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/26
 * 描述：
 */
public interface IApplicationMappingExpandedServer {


    PageList<ApplicationMapping> page(ApplicationMappingExpandedQuery query);

    List<ApplicationMapping> selectAll(ApplicationMappingExpandedQuery query);

    void add(ApplicationMapping mappingExpanded);

    void update(ApplicationMapping mappingExpanded);

    String validDuplicateIpMappingToError(ApplicationMapping mappingExpanded);


    ApplicationMapping getById(String id);

    void delete(List<String> ids);

    void handleMapping(ApplicationMapping mappingExpanded);

    void exportSelectData(HttpServletResponse request, ApplicationMappingExpandedQuery query, User user);


    void exportAllData(HttpServletResponse request, ApplicationMappingExpandedQuery query, User user);


    void download(HttpServletResponse response);

    VExcel readExcel(MultipartFile file, User user, HttpServletRequest request, List<Integer> orgIds) throws Exception;

    void repeatExcelExport(HttpServletResponse response, String jsonStr);

    void adds(List<List<Object>> excelList, HttpServletRequest request, User user);


    Result<?> checkIsExistData(List<Integer> orgIds, List<String> ids);
}
