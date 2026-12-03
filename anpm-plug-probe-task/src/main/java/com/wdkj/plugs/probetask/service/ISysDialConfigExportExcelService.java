package com.wdkj.plugs.probetask.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.to.DialConfigExportRepeatResult;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;

import java.util.List;
import java.util.Map;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/2
 * 描述：excel 导出
 */
public interface ISysDialConfigExportExcelService {


//    String EXCEL_EXPORT_ERROR_COL_NAME = "错误详情";

    void exportSelectData(HttpServletRequest request, HttpServletResponse response, User user, SysDialConfigQuery sysDialConfigQuery);

    void exportAllData(HttpServletRequest request, HttpServletResponse response, User user, SysDialConfigQuery sysDialConfigQuery);

    void getGroupMapList(List<Map<String, Object>> groupMapList);

    void exportRepeatExcel(HttpServletResponse response, DialConfigExportRepeatResult excelPojo);

    List<Object> headerColumn(List<Object> titleNameList);

    void exportTaskNodeSelectData(HttpServletResponse response, User user, SysDialConfigQuery sysDialConfigQuery);

    void downloadImportTemplateFile(HttpServletResponse response);


    class SysDialConfigExportExcelLanguage {

        private static String EXCEL_EXPORT_PATH = "fileTemplate/sysDialConfig_export.xlsx";

        private static String EXCEL_EXPORT_PATH_EN = "fileTemplate/sysDialConfig_export_en.xlsx";

        private static String EXCEL_TASK_NODE_EXPORT_PATH = "fileTemplate/taskNodeData.xlsx";
        private static String EXCEL_TASK_NODE_EXPORT_PATH_EN = "fileTemplate/taskNodeData_en.xlsx";

        private static String EXCEL_TEMPLATE_EXPORT_PATH = "fileTemplate/sysDialConfig_template_import.xlsx";
        private static String EXCEL_TEMPLATE_EXPORT_PATH_EN = "fileTemplate/sysDialConfig_template_import_en.xlsx";

        public static String getExcelExportErrorColName() {
            return EnumTypeHandleUtils.getMessage("interfaceManager.ErrorDetails");
        }

        public static String getExcelExportPath() {
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                return EXCEL_EXPORT_PATH_EN;
            }
            return EXCEL_EXPORT_PATH;
        }

        public static String getExcelTemplateExportPath() {
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                return EXCEL_TEMPLATE_EXPORT_PATH_EN;
            }
            return EXCEL_TEMPLATE_EXPORT_PATH;
        }

        public static String getExcelTaskNodeExportPath() {
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                return EXCEL_TASK_NODE_EXPORT_PATH_EN;
            }
            return EXCEL_TASK_NODE_EXPORT_PATH;
        }
    }

}
