package com.wdkj.plugs.virt.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletResponse;
import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/29
 * 描述：
 */
public interface IVirtHostConfigExcelService {

    String VIRT_HOST_TEMPLATE_EN = "fileTemplate/virt_host_template_en.xlsx";
    String VIRT_HOST_TEMPLATE = "fileTemplate/virt_host_template.xlsx";
    String VIRT_HOST_EXPORT_TEMPLATE = "fileTemplate/template.xlsx";

    default String getExcelExportErrorColName() {
        return EnumTypeHandleUtils.getMessage("interfaceManager.ErrorDetails");
    }

    default String getExcelExportPath() {
        return VIRT_HOST_EXPORT_TEMPLATE;
    }

    default String getExcelImportTemplatePath() {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            return VIRT_HOST_TEMPLATE_EN;
        }
        return VIRT_HOST_TEMPLATE;
    }

    void downloadImportTemplateFile(HttpServletResponse response);

    void exportSelectData(HttpServletResponse response, User user, VirtHostConfigQuery query);

    VExcel readExcel(MultipartFile files, User user) throws Exception;

    List<Object> headerColumn(List<Object> titleNameList);

    void adds(VExcel excelPojo, User user);

    void exportRepeatExcel(HttpServletResponse response, VExcel excelPojo);
}
