package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.DialConfigExportRepeatResult;
import com.wdkj.plugs.model.vo.VSysDialConfigVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.service.ISysDialConfigExportExcelService;
import com.wdkj.plugs.probetask.service.SysDialConfigService;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddressList;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.wdkj.plugs.probetask.service.ISysDialConfigExportExcelService.SysDialConfigExportExcelLanguage.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.ASTERISK;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/2
 * 描述： excel 导出公共类
 */
@Service
public class SysDialConfigExportExcelServiceImpl implements ISysDialConfigExportExcelService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigExportExcelServiceImpl.class);

    @Resource
    private SysDialConfigService sysDialConfigService;
    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private IDataTableQueryService dataTableQueryService;
    @Resource
    private ISysDialConfigExportExcelService sysDialConfigExportExcelService;
    @Resource
    private ILanguageConfigService languageConfigService;

    @Autowired
    private RedisUtil redisUtil;

    /***
     * 下载原始模板数据
     */
    public void downloadImportTemplateFile(HttpServletResponse response,
                                           List<String> title,
                                           List<List<Object>> list,
                                           String fileName) {

        OutputStream os = null;
        Workbook book = null;
        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            os = response.getOutputStream();
            book = getExportExcelWorkbook(fileName);
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            book.close();
            os.flush();
            os.close();
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        } finally {
            try {
                if (book != null) {
                    book.close();
                }
            } catch (IOException e) {
            }
            try {
                if (os != null) {
                    os.close();
                }
            } catch (IOException e) {
            }
        }
    }

    public SXSSFWorkbook getExportExcelWorkbook2(String excelPath) {
        if (StringUtils.isBlank(excelPath)) {
            excelPath = getExcelExportPath();
        }
        String excelExportPath = excelPath;
        SXSSFWorkbook book = null;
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
            book = new SXSSFWorkbook(new XSSFWorkbook(is));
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

    public Workbook getExportExcelWorkbook(String excelPath) {
        if (StringUtils.isBlank(excelPath)) {
            excelPath = getExcelExportPath();
        }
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

    public void excelFile(HttpServletResponse response,
                          List<String> title,
                          List<List<Object>> list) {
        OutputStream os = null;
        SXSSFWorkbook book = null;
        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            os = response.getOutputStream();
            // TODO 这里需不需要采用分页的形式写入数据到excel
            book = getExportExcelWorkbook2(getExcelExportPath());
            ExcelUtils.devWriteDataToWorkbook(title, list, book, 0, 2);
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book, title);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            book.dispose();  // 释放临时文件
            book.close();
            os.flush();
            os.close();
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        } finally {
            try {
                if (book != null) {
                    book.close();
                }
            } catch (IOException e) {
            }
            try {
                if (os != null) {
                    os.close();
                }
            } catch (IOException e) {
            }
        }
    }


    private void addExcelCellDataValidation(Workbook book, List<String> titleAll) {
        Sheet sheet = book.getSheetAt(0);
        if (Objects.isNull(sheet)) {
            return;
        }
        List<String> yesOrNoAll = Lists.newArrayList(EnumTypeHandleUtils.getMessage("probeTask.yes"), EnumTypeHandleUtils.getMessage("probeTask.no"));
        final int firstRowNum = 2;
        final int endRowIndex = 10000;

        Map<String, Integer> titleDataMap = Maps.newHashMap();
        //勾选导入时候，就是空标题 添加下拉选择
        if (CollectionUtils.isEmpty(titleAll)) {
            titleDataMap.put(SysDialConfigTemplateImportExcelEnum.CELL_13.getName(), 6);
            titleDataMap.put(SysDialConfigTemplateImportExcelEnum.CELL_8.getName(), 9);
            titleDataMap.put(SysDialConfigTemplateImportExcelEnum.CELL_14.getName(), 11);
            titleDataMap.put(SysDialConfigTemplateImportExcelEnum.CELL_3.getName(), 16);
            titleDataMap.put(SysDialConfigTemplateImportExcelEnum.CELL_21.getName(), 26);
            titleDataMap.put(SysDialConfigTemplateImportExcelEnum.CELL_22.getName(), 27);
        } else {
            int index = 0;
            for (String title : titleAll) {
                titleDataMap.put(title, index);
                index++;
            }
        }

        int cellNumber = titleDataMap.getOrDefault(SysDialConfigTemplateImportExcelEnum.CELL_13.getName(), -1);
        // 6 运维等级
        addDataValidation(sheet, MaintainLevelEnum.getLableAll(), firstRowNum, endRowIndex, cellNumber, cellNumber);

        // 9 是否为动态IP
        cellNumber = titleDataMap.getOrDefault(SysDialConfigTemplateImportExcelEnum.CELL_8.getName(), -1);
        addDataValidation(sheet, yesOrNoAll.toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);
        // 11 目标类型
        cellNumber = titleDataMap.getOrDefault(SysDialConfigTemplateImportExcelEnum.CELL_14.getName(), -1);
        addDataValidation(sheet, getDeviceType().toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);
        // 14 拨测类型
        cellNumber = titleDataMap.getOrDefault(SysDialConfigTemplateImportExcelEnum.CELL_3.getName(), -1);
        List<String> configTypeAll = Lists.newArrayList(
                ConfigTypeEnum.ICMP_PING.lable(),
                ConfigTypeEnum.ICMP_TRACE.lable(),
                ConfigTypeEnum.TCP_TRACE_7.lable(),
                ConfigTypeEnum.UDP_TRACE_SIP.lable(),
                ConfigTypeEnum.UDP_TRACE_4.lable());

        addDataValidation(sheet, configTypeAll.toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);
        //24 路由波动告警
        cellNumber = titleDataMap.getOrDefault(SysDialConfigTemplateImportExcelEnum.CELL_21.getName(), -1);
        addDataValidation(sheet, yesOrNoAll.toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);
        //25 定位到目标中断时不产生中断事件
        cellNumber = titleDataMap.getOrDefault(SysDialConfigTemplateImportExcelEnum.CELL_22.getName(), -1);
        addDataValidation(sheet, yesOrNoAll.toArray(new String[]{}), firstRowNum, endRowIndex, cellNumber, cellNumber);


        if (CollectionUtils.isEmpty(titleAll)) {
            return;
        }

        //
        //  设置excel表格必填标识
        //
        // 重新赋值
        titleDataMap.clear();
        int index = 0;
        for (String title : titleAll) {
            titleDataMap.put(title, index);
            index++;
        }
        // 必填项 这只列头标识（修改颜色）
        List<String> mustTitleNameList =
                Lists.newArrayList(SysDialConfigTemplateImportExcelEnum.CELL_0.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_1.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_3.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_4.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_8.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_11.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_12.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_13.getName(),
                        SysDialConfigTemplateImportExcelEnum.CELL_14.getName()
//                        SysDialConfigTemplateImportExcelEnum.CELL_27.getName()
                );

        // 字体颜色
        Font redCellStyleFont = getRedCellStyleFont(book);
        final int headRowNum = 1;
        for (String cellName : mustTitleNameList) {
            // 序号
            cellNumber = titleDataMap.getOrDefault(cellName, -1);
            addRequiredIdentification(sheet, headRowNum, cellNumber, redCellStyleFont);
        }

    }

    private void addRequiredIdentification(Sheet sheet, int headRowNum, int cellNumber, Font redCellStyleFont) {


        Row row = sheet.getRow(headRowNum);
        if (row != null) {
            Cell cell = row.getCell(cellNumber);
            String cellValue = cell.getStringCellValue();
            if (StringUtils.isNotBlank(cellValue)) {
                if (cellValue.matches("\\*")) {
                    return;
                }
                cell.setCellValue("*" + cellValue);
                // 将前 1 个字符设置为红色
                cell.getRichStringCellValue().applyFont((short) 0, (short) 1, redCellStyleFont);
            }

        }

    }

    private Font getRedCellStyleFont(Workbook book) {
        CellStyle redStyle = book.createCellStyle();
        Font redFont = book.createFont();
        redFont.setColor(IndexedColors.RED.getIndex());
        redStyle.setFont(redFont);
        return redFont;
    }

    private List<String> getDeviceType() {
//        List<DataTable> netDeviceType = dataTableQueryService.findDataListByKey("netDeviceType");
        List<DataTable> netDeviceType = dataTableQueryService.findDeviceTypeList();
        if (!CollectionUtils.isEmpty(netDeviceType)) {
            return netDeviceType.stream().map(DataTable::getLable).collect(Collectors.toList());
        }
        return Collections.EMPTY_LIST;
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

    public void excelTaskNodeDataFile(HttpServletResponse response,
                                      List<String> title,
                                      List<List<Object>> list) {
        OutputStream os = null;
        Workbook book = null;
        try {

            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            os = response.getOutputStream();
            book = getExportExcelWorkbook(getExcelTaskNodeExportPath());
            ExcelUtils.devWriteDataToWorkbook(title, list, book, 0, 1);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            book.close();
            os.flush();
            os.close();
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        } finally {
            try {
                if (book != null) {
                    book.close();
                }
            } catch (IOException e) {
            }
            try {
                if (os != null) {
                    os.close();
                }
            } catch (IOException e) {
            }
        }
    }

    @Override
    public void downloadImportTemplateFile(HttpServletResponse response) {

        downloadImportTemplateFile(response, null, Collections.EMPTY_LIST, getExcelTemplateExportPath());
    }

    public void excelFile(HttpServletResponse response,
                          List<String> title,
                          Integer titleRowIndex,
                          List<List<Object>> list,
                          Integer dataRowIndex,
                          String path) {

        OutputStream os = null;
        Workbook book = null;
        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            os = response.getOutputStream();
            book = getExportExcelWorkbook(path);
            ExcelUtils.devWriteDataToWorkbook(book, 0, title, titleRowIndex, list, dataRowIndex);
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book, title);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            book.close();
            os.flush();
            os.close();
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        } finally {
            try {
                if (book != null) {
                    book.close();
                }
            } catch (IOException e) {
            }
            try {
                if (os != null) {
                    os.close();
                }
            } catch (IOException e) {
            }
        }
    }

    @Override
    public void exportRepeatExcel(HttpServletResponse response, DialConfigExportRepeatResult excelPojo) {

        List<List<Object>> dataList = Lists.newLinkedList();
        List<List<Object>> excelDataList = excelPojo.getDataList();
        List titleNameList = excelPojo.getTitleNameList();
        // 添加错误详情列
        titleNameList.add(getExcelExportErrorColName());

        if (!CollectionUtils.isEmpty(excelDataList)) {
            List<Object> list = null;
            int titleSize = titleNameList.size();
            for (List<Object> objects : excelDataList) {

                list = Lists.newLinkedList();

                for (int index = 0; index < titleSize; index++) {
                    list.add(objects.get(index));
                }
                dataList.add(list);
            }
        }
        // 处理数据记录
        excelFile(response, titleNameList, 1, dataList, 2, excelPojo.getExportFilePath());
    }

    /***
     *   导出选择的数据
     * @author zxq(956607644 @ qq.com)
     * @date 2023/8/2 10:23
     * @param request
     * @param response
     * @param sysDialConfigQuery  选择的数据记录
     */
    @Override
    public void exportSelectData(HttpServletRequest request, HttpServletResponse response, User user, SysDialConfigQuery sysDialConfigQuery) {
        sysDialConfigExportExcelService.exportAllData(request, response, user, sysDialConfigQuery);
    }

    @Override
    public List<Object> headerColumn(List<Object> titleNameList) {
        // 替换 列头空格和‘*’等符号，排除错误列数据
        List<Object> title = Lists.newLinkedList(titleNameList);
        return title.stream().filter(o -> !Objects.equals(getExcelExportErrorColName(), o.toString()))
                .map(o -> {
                    String titleName = o.toString();
                    if (StringUtils.isNotBlank(titleName)) {
                        titleName = titleName.trim().replaceAll("\\" + ASTERISK, "");
                    }
                    return titleName;
                }).collect(Collectors.toList());
    }

    @Override
    public void getGroupMapList(List<Map<String, Object>> groupMapList) {
        if (!CollectionUtils.isEmpty(groupMapList)) {
            LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
            if (LanguageEnum.ENGLISH.equals(localeEnum)) {
                for (Map<String, Object> group : groupMapList) {
                    Object groupName = group.get("groupName");
                    Object fnKey = group.get("fnKey");
                    if (Objects.nonNull(fnKey) && StringUtils.isNotBlank(fnKey.toString())) {
                        String message = languageConfigService.getMessage(fnKey.toString(), localeEnum);
                        if (StringUtils.isNotBlank(message)) {
                            groupName = message;
                        }
                    }
                    group.put("groupName", groupName);
                }
            }
        }
    }

    @Override
    public void exportAllData(HttpServletRequest request, HttpServletResponse response, User user, SysDialConfigQuery sysDialConfigQuery) {
        exportAllData(response, user, sysDialConfigQuery);

//        // 获取异步上下文
//        AsyncContext asyncContext = request.startAsync();
//        // 设置超时时间（可选）
//        asyncContext.setTimeout(900000); // 设置秒超时
//
//        // 使用新的线程来处理异步任务
//        TreadPoolUtil.getInstance().getExecutor().execute(() -> {
//            try {
//                exportAllData(response, user, sysDialConfigQuery);
//                logger.error("拨测任务下载数据任务处理完成");
//            } catch (Exception e) {
//                logger.error("拨测任务下载数据任务处理失败 error=>", e);
//            } finally {
//                // 完成异步任务后，调用 complete() 来结束异步处理
//                asyncContext.complete();
//            }
//        });
    }

    public void exportAllData(HttpServletResponse response, User user, SysDialConfigQuery sysDialConfigQuery) {

        // 1. 使用异步执行主查询
        CompletableFuture<List<VSysDialConfigVo>> taskFuture = CompletableFuture.supplyAsync(() -> {
            long start1 = System.currentTimeMillis();
            List<VSysDialConfigVo> sysDialConfigBos = sysDialConfigService.selectAllList(user, sysDialConfigQuery);
            logger.info("加载数据 所有的数据 耗时：{}", System.currentTimeMillis() - start1);
            return sysDialConfigBos;
        }).exceptionally(e -> {
            logger.error("加载主数据失败", e);
            return Collections.EMPTY_LIST;
        });


        // 2. 组合查询并处理数据
        CompletableFuture<List<VSysDialConfigVo>> listCompletableFuture = taskFuture.thenComposeAsync(sysDialConfigBos -> {
            if (CollectionUtils.isEmpty(sysDialConfigBos)) {
                return CompletableFuture.completedFuture(sysDialConfigBos);
            }
            // 是否导出全部
            boolean exportAll = CollectionUtils.isEmpty(sysDialConfigQuery.getTaskIds());
            List<Integer> ids = Lists.newLinkedList();
            if (!exportAll) {
                ids.addAll(sysDialConfigBos.stream().map(VSysDialConfigVo::getId).collect(Collectors.toList()));
            }
            //处理最新活跃时间
            CompletableFuture<Map<Integer, String>> routeFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<EngineRouteView> engineRouteAll = sysDialConfigService.getNewestRoute(ids);
                logger.info("加载数据 getNewestRoute 耗时：{}", System.currentTimeMillis() - start);
                if (!CollectionUtils.isEmpty(engineRouteAll)) {
                    return engineRouteAll.stream().collect(Collectors.toMap(EngineRouteView::getBizDataId, EngineRouteView::getReportTimeStr));
                }
                return Collections.EMPTY_MAP;
            });
            //处理机构数据
            CompletableFuture<Map<Integer, String>> orgNameMapFuture = CompletableFuture.supplyAsync(() -> {
                // 机构数据
                long start = System.currentTimeMillis();
                List<Org> orgAll = orgQueryService.queryAllOrg();
                logger.info("加载数据 queryAllOrg 耗时：{}", System.currentTimeMillis() - start);
                if (!CollectionUtils.isEmpty(orgAll)) {
                    return orgAll.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
                }
                return Collections.EMPTY_MAP;
            });


            //  获取设备类型
            CompletableFuture<Map<String, String>> deviceTypeFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<DataTable> netDeviceType = dataTableQueryService.findDeviceTypeList();
                logger.info("加载数据 findDeviceTypeList 耗时：{}", System.currentTimeMillis() - start);
                if (!CollectionUtils.isEmpty(netDeviceType)) {
                    return netDeviceType.stream().collect(Collectors.toMap(DataTable::getValue, DataTable::getLable));
                }
                return Collections.EMPTY_MAP;
            });


            //  获取分组类型
            CompletableFuture<Map<Integer, String>> groupFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                Map<Integer, String> groupNameDataMap = Maps.newLinkedHashMap();
                String cacheKey = CacheKeyGenerator.generateFaultListKey("dashboardTaskList", "groupInfos", null);//缓存key值
                Object redisData = redisUtil.getCompressed(cacheKey);
                Map<Integer, String> probeTaskRGroupsMap = ObjectConvertToVarietyUtil.toIntegerStringMap(redisData);//映射缓存数据
                if (!CollectionUtils.isEmpty(probeTaskRGroupsMap)) {
                    groupNameDataMap.putAll(probeTaskRGroupsMap);
                } else {
                    Map<Integer, List<String>> tempMap = Maps.newLinkedHashMap();
                    List<Map<String, Object>> groupMapList = sysDialConfigService.findGroupInfosByTaskIds(ids);
                    if (!CollectionUtils.isEmpty(groupMapList)) {
                        getGroupMapList(groupMapList);
                        Integer taskId = 0;
                        for (Map<String, Object> objectMap : groupMapList) {
                            taskId = Integer.valueOf(objectMap.getOrDefault("taskid", 0).toString());
                            tempMap.putIfAbsent(taskId, Lists.newLinkedList());
                            tempMap.get(taskId).add(objectMap.getOrDefault("groupName", "").toString());
                        }
                        // 将列表转换为逗号分隔的字符串
                        for (Map.Entry<Integer, List<String>> entry : tempMap.entrySet()) {
                            if (!CollectionUtils.isEmpty(entry.getValue())) {
                                String joinedGroupNames = String.join(",", entry.getValue());
                                groupNameDataMap.put(entry.getKey(), joinedGroupNames);
                            }
                        }
                    }
                }
                logger.info("加载数据 分组 耗时：{}", System.currentTimeMillis() - start);
                return groupNameDataMap;
            });

            //  获取路径数
            CompletableFuture<Map<Integer, Integer>> taskNumLinkFuture = CompletableFuture.supplyAsync(() -> {
                // 查询路径数
                long start = System.currentTimeMillis();
                List<EngineRouteTaskLinkNumPo> engineRouteCountAll = sysDialConfigService.getEngineRouteCount(ids);
                logger.info("加载数据 getEngineRouteCount 耗时：{}", System.currentTimeMillis() - start);
                if (!CollectionUtils.isEmpty(engineRouteCountAll)) {
                    return engineRouteCountAll.stream().collect(Collectors.toMap(EngineRouteTaskLinkNumPo::getTaskId, EngineRouteTaskLinkNumPo::getNumLink));
                }
                return Collections.EMPTY_MAP;
            });

            // 等待查询完成
            // 在thenCompose内部，我们不再使用join，而是返回一个组合后的CompletableFuture
            CompletableFuture<List<VSysDialConfigVo>> combinedFuture =
                    CompletableFuture.allOf(routeFuture, deviceTypeFuture, orgNameMapFuture, groupFuture, taskNumLinkFuture)
                            .thenApplyAsync(v -> {

                                Map<Integer, String> engineRouteNewDataMap = routeFuture.join();
                                Map<String, String> netDeviceDataMap = deviceTypeFuture.join();
                                Map<Integer, String> orgAllMap = orgNameMapFuture.join();
                                Map<Integer, Integer> taskNumLink = taskNumLinkFuture.join();
                                Map<Integer, String> groupNameMap = groupFuture.join();
                                // 合并数据到结果集
                                // 使用并行流处理大量数据
                                sysDialConfigBos.parallelStream().forEach(vo -> {
                                    vo.setLatestActiveTime(engineRouteNewDataMap.getOrDefault(vo.getId(), ""));
                                    vo.setOrgName(orgAllMap.getOrDefault(vo.getOrgId(), ""));
                                    vo.setDeviceTypeName(netDeviceDataMap.getOrDefault(vo.getDestType(), ""));
                                    vo.setGroupNames(groupNameMap.getOrDefault(vo.getId(), ""));
                                    vo.setPathCount(taskNumLink.getOrDefault(vo.getId(), 0));
                                });

                                return sysDialConfigBos;

                            });

            return combinedFuture;
        });

        // 3. 异步处理导出
        CompletableFuture<Void> voidCompletableFuture = listCompletableFuture
                .thenApplyAsync(data -> convertToExportData(data))
                .thenAcceptAsync(exportData -> writeExcel(response, exportData))
                .exceptionally(e -> {
                    logger.error("导出失败", e);
                    return null;
                });

        // 等待完成
        try {
            voidCompletableFuture.join();
        } catch (Exception e) {
            logger.error("处理超时或失败", e);
        }

    }

    private void writeExcel(HttpServletResponse response, List<List<Object>> exportData) {
        // 处理数据记录
        long start = System.currentTimeMillis();
        excelFile(response, Collections.EMPTY_LIST, exportData);
        logger.info("加载数据 excelFile 耗时：{}", System.currentTimeMillis() - start);
    }

    private List<List<Object>> convertToExportData(List<VSysDialConfigVo> vSysDialConfigVos) {
        String normal = localeMessage.getMessage("backup.normal");
        String unknown = localeMessage.getMessage("probeTask.unknown");
        String deleting = localeMessage.getMessage("probeTask.deleting");
        String enable = localeMessage.getMessage("interfaceManager.enable");
        String deterioration = localeMessage.getMessage("alarmList.Deterioration");
        String interrupt = localeMessage.getMessage("alarmList.interrupt");
        String notMatched = localeMessage.getMessage("probeTask.NotMatched");
        String paused = localeMessage.getMessage("probeTask.Paused");
        String no = YesAndNoEnum.NO.lable();
        String yes = YesAndNoEnum.YES.lable();
        String minimumBytes = localeMessage.getMessage("probeTask.MinimumBytes");
        String second = localeMessage.getMessage("alarmDegradationPath.Second");
        String minute = localeMessage.getMessage("nodeQuality.minute");
        String hour = localeMessage.getMessage("alarmDegradationPath.Hour");

        // 任务编号	最后活跃时间	探针IP	探针端口	分组	运维等级	目标IP	MAC	是否为动态IP	目标名称	目标类型	目标端口
        // 机构	拨测类型	会话路径跟踪 路径数	任务状态	监测状态	拨测频率	发包个数	包大小	中断阈值	时延劣化阈值	丢包劣化阈值	路由波动告警
        // 定位到目标中断时不产生中断事件	起始TTL	TTL受限跳数 TOS值

        long start = System.currentTimeMillis();
        List<List<Object>> dataList = Lists.newLinkedList();
        AtomicInteger index = new AtomicInteger(1);
        vSysDialConfigVos.forEach(sysDialConfigBo -> {
            // 替换用户输入的值
            sysDialConfigBo.copyAttribute();
            List<Object> list = Lists.newLinkedList();
            // 序号
            list.add(index.getAndIncrement());
            // 任务编号
            list.add(sysDialConfigBo.getTaskNum());
            // 最后活跃时间
            list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getLatestActiveTime(), ""));
            // 探针IP
            list.add(sysDialConfigBo.getSourceIp());
            // 探针端口
            list.add(getDialConfigSourcePort(sysDialConfigBo.getConfigType(), sysDialConfigBo.getSourcePort()));
            // 分组
            /*list.add(StringUtils.defaultIfBlank(StringUtils.join(groupNameDataMap.get(sysDialConfigBo.getId()), ","), ""));*/
            list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getGroupNames(), ""));
            // 运维等级
            list.add(StringUtils.defaultIfBlank(MaintainLevelEnum.lable(sysDialConfigBo.getMaintainLevel()), ""));
            // 目标IP
            list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getDestIp(), ""));
            // MAC
            list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getDestMac(), ""));
            // 是否为动态IP
            list.add(getYesOrNo(sysDialConfigBo.getDynamicIp(), no, yes));
            // 目标名称
            list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getDestIpName(), ""));
            // 目标类型
            if (Objects.nonNull(sysDialConfigBo.getDestType())) {
                list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getDeviceTypeName(), unknown));
            } else {
                list.add("");
            }
            // 目标端口
            list.add(getDialConfigDestPort(sysDialConfigBo));
            // 目标所在位置
            list.add(StringUtils.defaultIfBlank(sysDialConfigBo.getLocation(), ""));
            // Net 检测
            list.add(getYesOrNo(sysDialConfigBo.getNetState(), no, yes));
            // 机构
            list.add(sysDialConfigBo.getOrgName());
            // 拨测类型
            list.add(StringUtils.defaultIfBlank(ConfigTypeEnum.lable(sysDialConfigBo.getConfigType()), ""));
            // 会话路径跟踪
            String sessionPathTrackStr = "";
            if (null != sysDialConfigBo.getSessionPathTrack()) {
                if (BaseConstant.FIGURE_0 == sysDialConfigBo.getSessionPathTrack()) {
                    sessionPathTrackStr = no;
                } else if (BaseConstant.FIGURE_1 == sysDialConfigBo.getSessionPathTrack()) {
                    sessionPathTrackStr = yes;
                }
            }
            list.add(sessionPathTrackStr);
            // 路径数
            list.add(sysDialConfigBo.getPathCount());
            // 任务状态
            list.add(sysDialConfigBo.getIsPaisheng() == 2 ? deleting : (sysDialConfigBo.getStartState() == 1 ? enable : (sysDialConfigBo.getStartState() == 3 ? notMatched : paused)));
            // 检测状态
            if (sysDialConfigBo.getRunState() != null) {
                list.add(sysDialConfigBo.getRunState() == 1 ? normal : (sysDialConfigBo.getRunState() == 2 ? deterioration : sysDialConfigBo.getRunState() == 3 ? interrupt : ""));
            } else {
                if (sysDialConfigBo.getStartState() == 1) {
                    list.add(normal);
                } else {
                    list.add(unknown);
                }
            }
            // 拨测频率	发包个数	包大小	中断阈值	时延劣化阈值	丢包劣化阈值	路由波动告警 定位到目标中断时不产生中断事件
            // 起始TTL	TTL受限跳数
            list.add(getDialConfigDialInterval(sysDialConfigBo.getDialInterval(), second, minute, hour));
            // 发包个数
            list.add(sysDialConfigBo.getPacketNum());
            // 包大小
            list.add(getDialConfigPacketSize(sysDialConfigBo.getPacketSize(), minimumBytes));
            // 中断阈值
            list.add(sysDialConfigBo.getBeThrValue());
            // 时延劣化阈值
            list.add(sysDialConfigBo.getDeThrValue());
            // 丢包劣化阈值
            list.add(getDialConfigLossDeterioration(sysDialConfigBo));
            // 路由波动告警
            list.add(getYesOrNo(sysDialConfigBo.getSurgeAlarm(), no, yes));
            // 定位到目标中断时不产生中断事件
            list.add(getInterruptState(sysDialConfigBo.getInterruptState(), no, yes));
            String[] ttl = getTtl(sysDialConfigBo.getRoutePath());
            // 起始TTL
            list.add(ttl[0]);
            // TTL受限跳数
            list.add(ttl[1]);
            //时延劣化灵敏度
            if (Objects.nonNull(sysDialConfigBo.getSens())) {
                list.add(sysDialConfigBo.getSens());
            } else {
                list.add("");
            }
            // 时延劣化经验值
            if (Objects.nonNull(sysDialConfigBo.getDelayThreshold())) {
                list.add(sysDialConfigBo.getDelayThreshold());
            } else {
                list.add("");
            }
            // TOS 值
            if (Objects.nonNull(sysDialConfigBo.getTosValue())) {
                list.add(sysDialConfigBo.getTosValue());
            } else {
                list.add("");
            }
            dataList.add(list);
        });
        logger.info("加载数据 dataList 耗时：{}", System.currentTimeMillis() - start);

        return dataList;
    }

    private String getDialConfigLossDeterioration(VSysDialConfigVo sysDialConfigBo) {

        String lrDeThrValueStr = Objects.isNull(sysDialConfigBo.getLrDeThrValue()) ? "" : String.valueOf(sysDialConfigBo.getLrDeThrValue());
        String lrDeContinueNumStr = Objects.isNull(sysDialConfigBo.getLrDeContinueNum()) ? "" : String.valueOf(sysDialConfigBo.getLrDeContinueNum());
        String lrDeReachPerStr = Objects.isNull(sysDialConfigBo.getLrDeReachPer()) ? "" : String.valueOf(sysDialConfigBo.getLrDeReachPer());

        // 丢包劣化生成阈值单次,丢包劣化连续次数,丢包劣化达到
        return String.format("%s,%s,%s", lrDeThrValueStr, lrDeContinueNumStr, lrDeReachPerStr) + "";
    }

    private String getDialConfigPacketSize(Integer packetSize, String minimumBytes) {
        String intervalText = "";
        if (Objects.nonNull(packetSize)) {
            return packetSize < BaseConstant.FIGURE_0 ? minimumBytes : "";
        }
        return intervalText;
    }

    private String getDialConfigDialInterval(Integer dialInterval, String second, String minute, String hour) {
        String intervalText = "";
        if (Objects.nonNull(dialInterval)) {
            int interval = dialInterval / BaseConstant.FIGURE_60;
            if (interval < BaseConstant.FIGURE_1) {
                intervalText = dialInterval + second;
            } else if (interval < BaseConstant.FIGURE_60) {
                intervalText = interval + minute;
            } else {
                interval = interval / BaseConstant.FIGURE_60;
                intervalText = interval + hour;
            }
        }
        return intervalText;
    }

    private String getDialConfigDestPort(VSysDialConfigVo sysDialConfigBo) {
        String destPortText = "";
        Integer destPort = sysDialConfigBo.getDestPort();
        if (sysDialConfigBo.getConfigType() == ConfigTypeEnum.UDP_PING.code() ||
                sysDialConfigBo.getConfigType() == ConfigTypeEnum.ICMP_PING.code() ||
                sysDialConfigBo.getConfigType() == ConfigTypeEnum.ICMP_TRACE.code()
        ) {
            destPortText = "";
        } else {
            destPortText = String.valueOf(destPort);
        }
        return destPortText;
    }

    private String[] getTtl(String routePath) {
        // --1-15--
        if (StringUtils.isBlank(routePath)) {
            return new String[]{"", ""};
        }
        return StringUtils.split(routePath.replaceAll(BaseConstant.BARRE, ""), "-");
    }

    private String getInterruptState(Integer state, String no, String yes) {
        String str = yes;
        if (Objects.nonNull(state) && BaseConstant.FIGURE_1 == state) {
            str = no;
        }
        return str;
    }

    private String getYesOrNo(Integer state, String no, String yes) {
        String str = no;
        if (Objects.nonNull(state) && BaseConstant.FIGURE_1 == state) {
            str = yes;
        }
        return str;
    }

    private String getDialConfigSourcePort(Integer configType, Integer sourcePort) {
        String sourcePortText = "";
        if (configType == ConfigTypeEnum.UDP_PING.code() ||
                configType == ConfigTypeEnum.ICMP_PING.code() ||
                configType == ConfigTypeEnum.ICMP_TRACE.code()
        ) {
            sourcePortText = "";
        } else {
            sourcePortText = String.valueOf(sourcePort);
        }
        return sourcePortText;
    }


    /***
     *   导出选择的数据
     * @author zr(956607644 @ qq.com)
     * @date 2023/8/2 10:23
     * @param response
     * @param sysDialConfigQuery  选择的数据记录
     */
    @Override
    public void exportTaskNodeSelectData(HttpServletResponse response, User user, SysDialConfigQuery
            sysDialConfigQuery) {
        int maxTaskNum = 500;
        if (sysDialConfigQuery.getTaskIds().size() > maxTaskNum) {
            List<Integer> taskIds = sysDialConfigQuery.getTaskIds().stream().limit(maxTaskNum).collect(Collectors.toList());
            sysDialConfigQuery.setTaskIds(taskIds);
        }
        List<EngineRoute> engineRouteList = sysDialConfigService.findEngineRouteByTaskIds(sysDialConfigQuery);
        if (CollectionUtils.isEmpty(engineRouteList)) {
            // 处理数据记录
            excelTaskNodeDataFile(response, Collections.EMPTY_LIST, new ArrayList<>());
        } else {
            List<Integer> probeIds = engineRouteList.stream().map(route -> route.getProbeId()).distinct().collect(Collectors.toList());
            List<String> getherCodes = engineRouteList.stream().map(route -> route.getGetherCode()).distinct().collect(Collectors.toList());

            Map<String, String> sysGetherNameMap = findSysGetherByProbeIds(probeIds);

            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            //设备名称：节点显示节点名称或所属设备名称（显示优先级：目标名称>设备名称（关联显示）>设备名称（设备管理））
            //目标名称
            List<NodeIpDeviceName> deviceDestName = sysDialConfigService.findDeviceDestNameByOrgIds(orgIds);
            Map<String, NodeIpDeviceName> deviceDestNameMap = new HashMap<>();
            for (NodeIpDeviceName nodeIpDeviceName : deviceDestName) {
                deviceDestNameMap.put(nodeIpDeviceName.getIp() + "_" + nodeIpDeviceName.getGetherCode(), nodeIpDeviceName);
            }
            //设备名称（关联显示）
            List<NodeIpDeviceName> deviceInterfaceName = sysDialConfigService.findDeviceInterfaceNameByOrgIdsAndProbeIds(orgIds, getherCodes);
            Map<String, Map<String, NodeIpDeviceName>> deviceInterfaceNameMap = new HashMap<>();
            for (NodeIpDeviceName nodeIpDeviceName : deviceInterfaceName) {
                List<String> interfaceProbeIds = Arrays.asList(nodeIpDeviceName.getProbeId().split(","));
                for (String interfaceProbeId : interfaceProbeIds) {
                    if (null != deviceInterfaceNameMap.get(interfaceProbeId)) {
                        deviceInterfaceNameMap.get(interfaceProbeId).put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                    } else {
                        Map<String, NodeIpDeviceName> deviceInterfaceNameGroupMap = new HashMap<>();
                        deviceInterfaceNameGroupMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                        deviceInterfaceNameMap.put(interfaceProbeId, deviceInterfaceNameGroupMap);
                    }
                }
            }
            //设备名称（设备管理）
            List<NodeIpDeviceName> deviceName = sysDialConfigService.findDeviceNameByOrgIdsAndProbeIds(orgIds, probeIds);
            List<NodeIpDeviceName> newDeviceName = new ArrayList<>();
            //探针名称
            List<Integer> deviceNameProbeIds = new ArrayList<>();
            for (NodeIpDeviceName nodeIpDeviceName : deviceName) {
                if (StringUtils.isNotBlank(nodeIpDeviceName.getProbeId())) {
                    String deviceNameProbeIdsStr[] = nodeIpDeviceName.getProbeId().split(",");
                    for (String deviceNameProbeIdStr : deviceNameProbeIdsStr) {
                        deviceNameProbeIds.add(Integer.parseInt(deviceNameProbeIdStr));
                        nodeIpDeviceName.setProbeId(deviceNameProbeIdStr);
                        newDeviceName.add(nodeIpDeviceName);
                    }
                }
            }
            Map<String, String> deviceNameSysGetherMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(deviceNameProbeIds)) {
                deviceNameProbeIds = deviceNameProbeIds.stream().distinct().collect(Collectors.toList());
                List<SysGether> deviceNameSysGetherList = sysDialConfigService.findSysGetherByProbeIds(deviceNameProbeIds);
                for (SysGether sysGether : deviceNameSysGetherList) {
                    deviceNameSysGetherMap.put(String.valueOf(sysGether.getId()), sysGether.getCode());
                }
            }
            Map<String, Map<String, NodeIpDeviceName>> deviceNameMap = new HashMap<>();
            for (NodeIpDeviceName nodeIpDeviceName : newDeviceName) {
                String getherCode = deviceNameSysGetherMap.get(nodeIpDeviceName.getProbeId());
                if (StringUtils.isNotBlank(getherCode)) {
                    nodeIpDeviceName.setGetherCode(getherCode);
                    if (null != deviceNameMap.get(nodeIpDeviceName.getGetherCode())) {
                        deviceNameMap.get(nodeIpDeviceName.getGetherCode()).put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                    } else {
                        Map<String, NodeIpDeviceName> deviceNameGroupMap = new HashMap<>();
                        deviceNameGroupMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                        deviceNameMap.put(nodeIpDeviceName.getGetherCode(), deviceNameGroupMap);
                    }
                }
            }
            //查询设备下面所有端口ip
            List<TaskNodeDeviceInterfaceIpData> taskNodeDeviceInterfaceIpDatas = sysDialConfigService.findTaskNodeDeviceInterfaceIpData(orgIds);
            Map<String, TaskNodeDeviceInterfaceIpData> taskNodeDeviceInterfaceIpDatasMap = new HashMap<>();
            for (TaskNodeDeviceInterfaceIpData taskNodeDeviceInterfaceIpData : taskNodeDeviceInterfaceIpDatas) {
                if (StringUtils.isNotBlank(taskNodeDeviceInterfaceIpData.getInterfaceIp())) {
                    if (StringUtils.isNotBlank(taskNodeDeviceInterfaceIpData.getProbeIds())) {
                        List<String> probeIdsList = Arrays.asList(taskNodeDeviceInterfaceIpData.getProbeIds().split(","));
                        for (String probeId : probeIdsList) {
                            taskNodeDeviceInterfaceIpDatasMap.put(probeId + "_" + taskNodeDeviceInterfaceIpData.getInterfaceIp(), taskNodeDeviceInterfaceIpData);
                        }
                        /*taskNodeDeviceInterfaceIpData.setProbeIdsList(probeIdsList);*/
                    }
                    /*taskNodeDeviceInterfaceIpDatasMap.put(taskNodeDeviceInterfaceIpData.getInterfaceIp(), taskNodeDeviceInterfaceIpData.getDeviceIp());*/
                    /*taskNodeDeviceInterfaceIpDatasMap.put(taskNodeDeviceInterfaceIpData.getInterfaceIp(), taskNodeDeviceInterfaceIpData);*/
                }
            }
            Map<String, List<TaskNodeData>> nodeIpDeviceNameMap = new HashMap<>();
            for (EngineRoute engineRoute : engineRouteList) {
                Integer probeId = engineRoute.getProbeId();
                String getherCode = engineRoute.getGetherCode();
                List<TaskNodeData> taskNodeDataList = new ArrayList<>();
                String[] routePaths = {};
                if (StringUtils.isNotBlank(engineRoute.getRoutePathLayer())) {
                    routePaths = engineRoute.getRoutePathLayer().split(",");
                    for (int i = 0; i < routePaths.length; i++) {
                        if (StringUtils.isBlank(routePaths[i]) || "*".equals(routePaths[i])) {
                            continue;
                        }
                        TaskNodeData newTaskNodeData = new TaskNodeData();
                        newTaskNodeData.setNodeIp(routePaths[i]);
                        newTaskNodeData.setProbeIp(engineRoute.getProbeIp());
                        newTaskNodeData.setProbeId(probeId);
                        taskNodeDataList.add(newTaskNodeData);
                    }
                }
                if (1 != engineRoute.getReached()) {
                    if (routePaths.length == 0 || !engineRoute.getDestIp().equals(routePaths[routePaths.length - 1])) {
                        TaskNodeData newTaskNodeData = new TaskNodeData();
                        newTaskNodeData.setNodeIp(engineRoute.getDestIp());
                        newTaskNodeData.setProbeIp(engineRoute.getProbeIp());
                        newTaskNodeData.setProbeId(probeId);
                        taskNodeDataList.add(newTaskNodeData);
                    }
                }
                if (null != nodeIpDeviceNameMap.get(getherCode)) {
                    nodeIpDeviceNameMap.get(getherCode).addAll(taskNodeDataList);
                } else {
                    nodeIpDeviceNameMap.put(getherCode, taskNodeDataList);
                }
            }
            List<List<Object>> taskNodeDataAll = new ArrayList<>();
            /**
             * 1使用节点ip匹配任务的目标ip
             * 2使用节点ip匹配关联显示的接口ip  如果匹配到了即可得到设备ip和设备名称
             * 3先使用节点ip匹配设备管理里面的接口管理的
             * 4使用节点ip匹配设备管理的设备ip
             */
            //根据探针分组得map循环设置设备ip+设备名称+探针名称
            for (Map.Entry<String, List<TaskNodeData>> entry : nodeIpDeviceNameMap.entrySet()) {
                //根据探针进行去重
                List<TaskNodeData> originalTaskNodeData = entry.getValue();
                List<TaskNodeData> taskNodeDataGroupList = originalTaskNodeData.stream().collect(Collectors.collectingAndThen(Collectors.toCollection(() -> new TreeSet<>(Comparator.comparing(TaskNodeData::getNodeIp))), ArrayList::new));
                //获取探针名称
                String sysGetherName = sysGetherNameMap.get(entry.getKey());
                //节点显示节点名称或所属设备名称（显示优先级：目标名称>设备名称（关联显示）>设备名称（设备管理））
                for (TaskNodeData taskNodeData : taskNodeDataGroupList) {
                /*String deviceIp = null != taskNodeDeviceInterfaceIpDatasMap ? taskNodeDeviceInterfaceIpDatasMap.get(taskNodeData.getNodeIp()) : "";
                taskNodeData.setDeviceIp(deviceIp);*/
                /*TaskNodeDeviceInterfaceIpData taskNodeDeviceInterfaceIpDataDevice = taskNodeDeviceInterfaceIpDatasMap.get(taskNodeData.getNodeIp());
                if(null != taskNodeDeviceInterfaceIpDataDevice && null != taskNodeDeviceInterfaceIpDataDevice.getProbeIdsList()){
                    if(null != taskNodeData.getProbeId()){
                        if(taskNodeDeviceInterfaceIpDataDevice.getProbeIdsList().contains(String.valueOf(taskNodeData.getProbeId()))){
                            taskNodeData.setDeviceIp(taskNodeDeviceInterfaceIpDataDevice.getDeviceIp());
                        }
                    }
                }*/
                    //目标名称nodeIpDeviceName.getIp()+"_"+nodeIpDeviceName.getGetherCode()
                    NodeIpDeviceName nodeIpDeviceName = deviceDestNameMap.get(taskNodeData.getNodeIp() + "_" + entry.getKey());
                    if (null != nodeIpDeviceName) {
                        taskNodeData.setDeviceName(nodeIpDeviceName.getDeviceName());
                    } else {
                        //设备名称（关联显示）
                        Map<String, NodeIpDeviceName> deviceInterfaceNameGroupMap = new HashMap<>();
                        for (Map.Entry<String, Map<String, NodeIpDeviceName>> deviceInterfaceNameMapEntry : deviceInterfaceNameMap.entrySet()) {
                            if (deviceInterfaceNameMapEntry.getKey().contains(String.valueOf(entry.getKey()))) {
                                deviceInterfaceNameGroupMap = deviceInterfaceNameMapEntry.getValue();
                                break;
                            }
                        }
                        NodeIpDeviceName deviceInterfaceGroupName = deviceInterfaceNameGroupMap.get(taskNodeData.getNodeIp());
                        if (null != deviceInterfaceGroupName) {
                            taskNodeData.setDeviceIp(deviceInterfaceGroupName.getDeviceIp());
                            taskNodeData.setDeviceName(deviceInterfaceGroupName.getDeviceName());
                        } else {
                            //设备名称（设备管理-里面的接口ip））
                            TaskNodeDeviceInterfaceIpData taskNodeDeviceInterfaceIpDataDevice = taskNodeDeviceInterfaceIpDatasMap.get(taskNodeData.getProbeId() + "_" + taskNodeData.getNodeIp());
                            if (null != taskNodeDeviceInterfaceIpDataDevice) {
                                taskNodeData.setDeviceIp(taskNodeDeviceInterfaceIpDataDevice.getDeviceIp());
                                taskNodeData.setDeviceName(taskNodeDeviceInterfaceIpDataDevice.getDeviceName());
                            }
                            //设备名称（设备管理））
                            Map<String, NodeIpDeviceName> deviceNameGroupMap = new HashMap<>();
                            for (Map.Entry<String, Map<String, NodeIpDeviceName>> deviceNameMapEntry : deviceNameMap.entrySet()) {
                                if (deviceNameMapEntry.getKey().contains(String.valueOf(entry.getKey()))) {
                                    deviceNameGroupMap = deviceNameMapEntry.getValue();
                                    break;
                                }
                            }
                            NodeIpDeviceName deviceGroupName = deviceNameGroupMap.get(taskNodeData.getDeviceIp());
                            if (null != deviceGroupName) {
                                taskNodeData.setDeviceName(StringUtils.isNotBlank(taskNodeData.getDeviceName()) ? taskNodeData.getDeviceName() : deviceGroupName.getDeviceName());
                                taskNodeData.setDeviceIp(StringUtils.isNotBlank(taskNodeData.getDeviceIp()) ? taskNodeData.getDeviceIp() : deviceGroupName.getDeviceIp());
                            }
                        }
                    }
                    taskNodeData.setProbeName(sysGetherName);
                    List<Object> taskNodeDataList = new ArrayList<>();
                    taskNodeDataList.add(taskNodeData.getDeviceName());
                    taskNodeDataList.add(taskNodeData.getDeviceIp());
                    taskNodeDataList.add(taskNodeData.getNodeIp());
                    String probeName = null != taskNodeData.getProbeName() ? taskNodeData.getProbeName() : "";
                    taskNodeDataList.add(probeName + "(" + taskNodeData.getProbeIp() + ")");
                    taskNodeDataAll.add(taskNodeDataList);
                }
            }
            // 处理数据记录
            excelTaskNodeDataFile(response, Collections.EMPTY_LIST, taskNodeDataAll);
        }

    }

    private Map<String, String> findSysGetherByProbeIds(List<Integer> probeIds) {
        //探针名称
        List<SysGether> sysGetherList = Lists.newLinkedList();
        if (!CollectionUtils.isEmpty(probeIds)) {
            sysGetherList = sysDialConfigService.findSysGetherByProbeIds(probeIds);
        }
        Map<String, String> sysGetherNameMap = new LinkedHashMap<>();
        for (SysGether sysGether : sysGetherList) {
            String name = sysGether.getName();
            String fnKey = sysGether.getFnKey();
            if (StringUtils.isNotBlank(fnKey)) {
                name = languageConfigService.getMessage(fnKey, LanguageUnits.getDefaultLocaleEnum());
                name = StringUtils.defaultIfBlank(name, sysGether.getName());
            }
            sysGetherNameMap.put(sysGether.getCode(), name);
        }
        return sysGetherNameMap;

    }
}
