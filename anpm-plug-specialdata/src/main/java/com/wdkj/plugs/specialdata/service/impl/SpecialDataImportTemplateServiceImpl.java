package com.wdkj.plugs.specialdata.service.impl;

import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.specialdata.service.ISpecialDataImportTemplateService;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/22
 * 描述：
 */
@Service
public class SpecialDataImportTemplateServiceImpl implements ISpecialDataImportTemplateService {

    private static Logger logger = LoggerFactory.getLogger(SpecialDataImportTemplateServiceImpl.class);

    @Resource
    private InternationalizationControlService internationalizationControlService;

    @Override
    public void downloadTemplate(HttpServletResponse response, String templatePath) {
        downloadTemplate(response, null, Collections.EMPTY_LIST, templatePath);
    }

    @Override
    public void downloadTemplate(HttpServletResponse response, List<String> titleList, List<List<Object>> repeatVoList, String templatePath) {
        downloadExcelImportTemplate(response, titleList, repeatVoList, templatePath);
    }

    @Override
    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) {
        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=specialDataError.xlsx");
            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(filename);
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    private void downloadExcelImportTemplate(HttpServletResponse response, List<String> titleList, List<List<Object>> repeatVoList, String filename) {

        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=deviceInfo.xlsx");

            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(filename);
            ExcelUtils.devWriteDataToWorkbook(titleList, repeatVoList, book, 0);
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book);

            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    private void addExcelCellDataValidation(Workbook book) {
        Sheet sheet = book.getSheetAt(0);
        if (Objects.isNull(sheet)) {
            return;
        }
        final int firstRowNum = 1;
        final int endRowIndex = 10000;

        //运营商
        Integer cellNumber = 4;
        List<String> internationOperators = null;
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            internationOperators = internationOperatorList.stream().map(DataTable::getLable).collect(Collectors.toList());
        }
        if (CollectionUtils.isEmpty(internationOperators)) {
            return;
        }
        //运营商
        addDataValidation(sheet, internationOperators.toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);
    }

    private void addDataValidation(Sheet sheet, String[] textList, int firstRowNum, int endRowIndex, int firstCol, int endCol) {

        DataValidationHelper helper = sheet.getDataValidationHelper();
        //加载下拉列表内容
        DataValidationConstraint constraint = helper.createExplicitListConstraint(textList);
        constraint.setExplicitListValues(textList);
        //设置数据有效性加载在哪个单元格上。四个参数分别是：起始行、终止行、起始列、终止列
        CellRangeAddressList regions = new CellRangeAddressList((short) firstRowNum, (short) endRowIndex, (short) firstCol, (short) endCol);
        //数据有效性对象
        DataValidation validation = helper.createValidation(constraint, regions);
        sheet.addValidationData(validation);
    }

    public Workbook getExportExcelWorkbook(String excelPath) {
        String excelExportPath = excelPath;
        Workbook book = null;
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + excelExportPath);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource]  {}  Error={}", excelExportPath, e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + excelExportPath;
            file = new File(path);
        }
        try {
            InputStream is = new FileInputStream(file);
            book = new XSSFWorkbook(is);
        } catch (FileNotFoundException e) {
            logger.error("文件： {}，没有找到  Error=>", excelExportPath, e);
        } catch (IOException e) {
            logger.error("Error=>", e);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
        if (Objects.isNull(book)) {
            logger.error("------------------------------");
            logger.error("GetResource[ClassPathResource:{}] Workbook is null", excelExportPath);
            logger.error("------------------------------");
        }
        return book;
    }
}
