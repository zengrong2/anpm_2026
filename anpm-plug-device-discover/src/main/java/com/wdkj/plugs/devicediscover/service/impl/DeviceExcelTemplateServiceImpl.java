package com.wdkj.plugs.devicediscover.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.devicediscover.dao.DeviceTypeDao;
import com.wdkj.plugs.devicediscover.service.IDeviceExcelTemplateService;
import com.wdkj.plugs.devicediscover.service.IDeviceTypeService;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/17
 * 描述：
 */
@Service
public class DeviceExcelTemplateServiceImpl implements IDeviceExcelTemplateService {

    private static Logger logger = LoggerFactory.getLogger(DeviceExcelTemplateServiceImpl.class);

    private List<String> deviceTypeCellName = Lists.newArrayList("Device type", "设备类型");

    @Resource
    private DeviceTypeDao deviceTypeDao;
    @Resource
    private IDeviceTypeService deviceTypeService;


    @Override
    public void downloadTemplate(HttpServletResponse response, String fileName) {
        downloadExcelImportTemplate(response, fileName);
    }

    private void downloadExcelImportTemplate(HttpServletResponse response, String filename) {

        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=deviceInfo.xlsx");

            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(filename);
            ExcelUtils.devWriteDataToWorkbook(null, Collections.EMPTY_LIST, book, 0);

            List<Object> titleAll = null;
            List<List<Object>> lists = ExcelUtils.readExcelFirstSheet(book);
            if (!CollectionUtils.isEmpty(lists)) {
                titleAll = lists.get(1);
            }
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book, titleAll);

            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    private void addExcelCellDataValidation(Workbook book, List<Object> titleAll) {
        Sheet sheet = book.getSheetAt(0);
        if (Objects.isNull(sheet)) {
            return;
        }
        if (CollectionUtils.isEmpty(titleAll)) {
            return;
        }
        final int firstRowNum = 2;
        final int endRowIndex = 10000;

        //设备类型
        Integer cellNumber = -1;
        for (int index = 0, size = titleAll.size(); index < size; index++) {
            if (deviceTypeCellName.contains(titleAll.get(index).toString())) {
                cellNumber = index;
                break;
            }
        }
        if (cellNumber >= 0) {
            List<DeviceType> deviceTypes = deviceTypeService.queryList();
            if (CollectionUtils.isEmpty(deviceTypes)) {
                return;
            }
            List<String> deviceTypeNames = deviceTypes.stream().map(DeviceType::getName).collect(Collectors.toList());
            //设备类型
            addDataValidation(sheet, deviceTypeNames.toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);
        }
    }

    /**
     * 解析单元格中的值
     *
     * @param cell 单元格
     * @return 单元格内的值
     */
    private Object getValue(Cell cell) {
        if (null == cell) {
            return "";
        }
        cell.setCellType(Cell.CELL_TYPE_STRING);
        Object value = "";
        switch (cell.getCellType()) {
            case 4:
                value = cell.getBooleanCellValue();
                break;

            case 0:
                // 日期类型，转换为日期
                if (DateUtil.isCellDateFormatted(cell)) {
                    value = cell.getDateCellValue();
                }
                // 数值类型
                else {
                    // 默认返回double，创建BigDecimal返回准确值
                    value = new BigDecimal(cell.getNumericCellValue());
                }
                break;

            default:
                value = cell.toString();
                break;
        }
        return value;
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
