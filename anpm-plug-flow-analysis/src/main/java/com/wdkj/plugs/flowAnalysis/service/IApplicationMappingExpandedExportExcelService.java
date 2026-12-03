package com.wdkj.plugs.flowAnalysis.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.sflow.ApplicationMappingExpandedQuery;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;

import jakarta.servlet.http.HttpServletResponse;
import java.io.InputStream;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/26
 * 描述：
 */
public interface IApplicationMappingExpandedExportExcelService {

    void exportSelectData(HttpServletResponse response, User user, ApplicationMappingExpandedQuery query);

    void exportAllData(HttpServletResponse response, User user, ApplicationMappingExpandedQuery query);

    void download(HttpServletResponse response);

    List<String> getTitleList();


    /***
     * 验证Ip是否个发
     */
    boolean validMappingIp(String mappingIp);

    VExcel readExcel(User user, List<Object> title, List<List<Object>> excelList, List<Integer> orgIds);

    void repeatExcelExport(HttpServletResponse response, VExcel repeatVoList);

    List<List<Object>> getExcelList(InputStream inputStream) throws Exception;



    class ApplicationMappingExpandedExportLanguage {

        private static String EXCEL_EXPORT_PATH = "fileTemplate/template.xlsx";

        private static String EXCEL_TEMPLATE_IMPORT_PATH = "fileTemplate/mapping_import.xlsx";
        private static String EXCEL_TEMPLATE_IMPORT_PATH_EN = "fileTemplate/mapping_import_en.xlsx";

        public static String getExcelExportErrorColName() {
            return EnumTypeHandleUtils.getMessage("interfaceManager.ErrorDetails");
        }

        public static String getExcelExportPath() {
            return EXCEL_EXPORT_PATH;
        }

        public static String getExcelTemplateExportPath() {
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                return EXCEL_TEMPLATE_IMPORT_PATH_EN;
            }
            return EXCEL_TEMPLATE_IMPORT_PATH;
        }
    }
}
