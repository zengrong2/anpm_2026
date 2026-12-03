package com.wdkj.plugs.specialLineReport.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SpecialLineReport;
import com.wdkj.plugs.model.vo.AddSnmpAlarm;
import com.wdkj.plugs.model.vo.SpecialFlowFirstTime;
import com.wdkj.plugs.model.vo.SpecialLineReportVo;
import com.wdkj.plugs.specialLineReport.dao.click.SpecialLineReportClickDao;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
import com.wdkj.plugs.specialLineReport.service.IAddSnmpAlarmService;
import com.wdkj.plugs.specialLineReport.utils.FileDownloadUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * @author zengrong
 * @date 2022/5/25
 * 新增SNMP告警
 */
@Service
public class AddSnmpAlarmServiceImpl implements IAddSnmpAlarmService {

    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SpecialLineReportServiceImpl.class);

    @Autowired
    private SpecialLineReportDao specialLineReportDao;
    @Autowired
    private SpecialLineReportClickDao specialLineReportClickDao;


    @Autowired
    public IOrgQueryService orgQueryService;

    @Value("${anpm.specialLineReport-path:/web/specialLineReport/}")
    public String specialLineReportPath = "";
    public String categorizePath = "addSnmpAlarm";



    @Override
    public void generateReport(SpecialLineReport specialLineReport,List<Integer> orgIds, HttpServletRequest request) {
        logger.info("开始生成SNMP告警报告，报告ID: {}, 名称: {}", specialLineReport.getId(), specialLineReport.getName());
        /*new Thread(()->{*/
            /*String language = request.getHeader("Accept-Language");
            if(language != null){
                Locale locale ;
                if(language.equals("en")){
                    locale = new Locale("en","US");
                } else {
                    locale = new Locale("zh","CN");
                }
                LocaleContextHolder.setLocale(locale);
            }*/
            try {
                logger.debug("开始调用内部generateReport方法，报告ID: {}", specialLineReport.getId());
                String result = generateReport(specialLineReport,orgIds);
                // 分离文件大小和文件名
                String[] parts = result.split("\\|");
                String fileSize = parts[0];
                String fileName = parts.length > 1 ? parts[1] : "";
                String fileTimeStamp = parts.length > 2 ? parts[2] : "";
                
                logger.info("生成报告完成，报告ID: {}, 文件大小: {}, 文件名: {}, 时间戳: {}", 
                    specialLineReport.getId(), fileSize, fileName, fileTimeStamp);
                
                // 将文件大小和路径信息存入数据库
                try {
                    logger.debug("更新数据库报告状态，报告ID: {}, 状态: {}", specialLineReport.getId(), BaseConstant.FIGURE_2);
                    specialLineReportDao.updateSpecialLineReportStatus(specialLineReport.getId(), BaseConstant.FIGURE_2, 
                        fileSize, fileName, new Date(), fileTimeStamp);
                    logger.info("数据库状态更新成功，报告ID: {}", specialLineReport.getId());
                } catch (Exception dbEx) {
                    logger.error("更新数据库报告状态失败，报告ID: {}", specialLineReport.getId(), dbEx);
                }
            } catch (Exception e) {
                logger.error("生成报告失败，报告ID: {}, 错误类型: {}, 错误信息: {}", 
                    specialLineReport.getId(), e.getClass().getName(), e.getMessage(), e);
                try {
                    specialLineReportDao.updateSpecialLineReportStatus(specialLineReport.getId(), BaseConstant.FIGURE_3, "", "", null, "");
                    logger.info("已将报告状态更新为失败，报告ID: {}", specialLineReport.getId());
                } catch (Exception dbEx) {
                    logger.error("更新失败状态到数据库时出错，报告ID: {}", specialLineReport.getId(), dbEx);
                }
            }
        /*}).start();*/
    }

    /**
     * 生成报告
     * @param specialLineReport 专线报告对象
     * @param orgIds 组织ID列表
     * @return 文件大小|文件名|时间戳 格式的字符串
     */
    private String generateReport(SpecialLineReport specialLineReport, List<Integer> orgIds) {
        logger.debug("开始内部生成报告流程，报告ID: {}, 名称: {}", specialLineReport.getId(), specialLineReport.getName());
        List<AddSnmpAlarm> addSnmpAlarms = new ArrayList<>();
        List<Integer> groupIds = new ArrayList<>();
        
        try {
            if(specialLineReport.getGroupIds() != null && !specialLineReport.getGroupIds().isEmpty()){
                logger.debug("解析组ID字符串: {}", specialLineReport.getGroupIds());
                groupIds = Arrays.stream(specialLineReport.getGroupIds().split(",")).filter(groupId -> groupId != null && !groupId.isEmpty()).map(Integer::parseInt).collect(Collectors.toList());
                logger.info("成功解析组ID，共 {} 个组", groupIds.size());
            } else {
                logger.info("未提供组ID，将使用空组ID列表");
            }
        } catch (NumberFormatException e) {
            logger.error("解析组ID时出错，组ID字符串: {}", specialLineReport.getGroupIds(), e);
        }
        
        logger.info("开始查询专线数据，报告ID: {}, 时间范围: {} 至 {}", 
            specialLineReport.getId(), specialLineReport.getStartTime(), specialLineReport.getEndTime());
        
        List<SpecialData> specialDatas = null;
        try {
            specialDatas = specialLineReportDao.findAddSnmpAlarmSpecialData(
                orgIds, groupIds, specialLineReport.getStartTime(), specialLineReport.getEndTime());
            
            if(specialDatas == null) {
                logger.warn("查询返回的专线数据为null，报告ID: {}", specialLineReport.getId());
                return exportExcelData(addSnmpAlarms, specialLineReport.getName());
            } else if(specialDatas.isEmpty()) {
                logger.warn("未找到专线数据，报告ID: {}, 组织ID: {}, 组ID: {}", 
                    specialLineReport.getId(), orgIds, groupIds);
                return exportExcelData(addSnmpAlarms, specialLineReport.getName());
            }
            
            logger.info("成功查询到专线数据，报告ID: {}, 数据条数: {}", specialLineReport.getId(), specialDatas.size());
        } catch (Exception e) {
            logger.error("查询专线数据时出错，报告ID: {}", specialLineReport.getId(), e);
            return exportExcelData(addSnmpAlarms, specialLineReport.getName());
        }
        
        logger.info("找到{}条专线数据，开始处理，报告ID: {}", specialDatas.size(), specialLineReport.getId());
        
        // 创建ID到专线数据的映射关系
        Map<Integer,SpecialData> specialDataMap;
        try {
            specialDataMap = specialDatas.stream().collect(
                Collectors.toMap(SpecialData::getId, config -> config, (k1, k2) -> k1));
            logger.debug("成功创建专线数据映射关系，映射数量: {}", specialDataMap.size());
        } catch (Exception e) {
            logger.error("创建专线数据映射关系时出错，报告ID: {}", specialLineReport.getId(), e);
            return exportExcelData(addSnmpAlarms, specialLineReport.getName());
        }
        
        // 转换时间格式
        Long startTime = null;
        Long endTime = null;
        try {
            startTime = DateUtil.dateToStampTwo(specialLineReport.getStartTime());
            endTime = DateUtil.dateToStampTwo(specialLineReport.getEndTime());
            logger.debug("时间转换成功，开始时间戳: {}, 结束时间戳: {}", startTime, endTime);
        } catch (Exception e) {
            logger.error("时间格式转换失败，报告ID: {}, 开始时间: {}, 结束时间: {}", 
                specialLineReport.getId(), specialLineReport.getStartTime(), specialLineReport.getEndTime(), e);
            return exportExcelData(addSnmpAlarms, specialLineReport.getName());
        }
        
        logger.info("开始查询专线流量首次记录，报告ID: {}, 时间范围: {} 至 {}", 
            specialLineReport.getId(), startTime, endTime);
            
        List<SpecialFlowFirstTime> specialFlowFirstTimes = null;
        try {
            specialFlowFirstTimes = specialLineReportClickDao.findSpecialFlowFirstTimeByTime(null, startTime, endTime);
            
            if (specialFlowFirstTimes == null) {
                logger.warn("查询返回的专线流量首次记录为null，报告ID: {}", specialLineReport.getId());
                return exportExcelData(addSnmpAlarms, specialLineReport.getName());
            } else if (specialFlowFirstTimes.isEmpty()) {
                logger.warn("未找到专线流量首次记录，报告ID: {}, 时间范围: {} 至 {}", 
                    specialLineReport.getId(), startTime, endTime);
                return exportExcelData(addSnmpAlarms, specialLineReport.getName());
            }
            
            logger.info("成功查询到专线流量首次记录，报告ID: {}, 数据条数: {}", 
                specialLineReport.getId(), specialFlowFirstTimes.size());
        } catch (Exception e) {
            logger.error("查询专线流量首次记录时出错，报告ID: {}", specialLineReport.getId(), e);
            return exportExcelData(addSnmpAlarms, specialLineReport.getName());
        }
        
        logger.info("找到{}条专线流量首次记录，开始处理，报告ID: {}", 
            specialFlowFirstTimes.size(), specialLineReport.getId());
        AtomicInteger processedCount = new AtomicInteger(0);
        int totalSize = specialFlowFirstTimes.size();
        int matchedCount = 0; // 统计匹配到专线数据的记录数
        
        logger.debug("开始遍历处理专线流量首次记录，报告ID: {}", specialLineReport.getId());
        
        for (SpecialFlowFirstTime item : specialFlowFirstTimes) {
            try {
                // 检查专线ID是否有效
                if (item.getSpecialId() == null) {
                    logger.warn("专线流量首次记录的专线ID为null，跳过此记录");
                    continue;
                }
                
                // 获取对应的专线数据
                SpecialData specialData = specialDataMap.get(item.getSpecialId());
                if (specialData != null) {
                    matchedCount++;
                    
                    // 创建AddSnmpAlarm对象
                    AddSnmpAlarm addSnmpAlarm = new AddSnmpAlarm();
                    
                    try {
                        // 设置各字段值，并处理可能的null值
                        addSnmpAlarm.setNetCircName(specialData.getName());
                        addSnmpAlarm.setBackbonename(specialData.getSpecialNum());
                        addSnmpAlarm.setCeIpAddr(specialData.getSpecialZIp());
                        addSnmpAlarm.setCircRate(specialData.getDownstreamBandwidth());
                        addSnmpAlarm.setSiteAvail(null);
                        
                        // 处理时间格式转换
                        if (specialData.getCreateTime() != null) {
                            try {
                                addSnmpAlarm.setAddTime(DateUtil.date2Str(specialData.getCreateTime(), DateUtil.YYYYMMDDHHMMSS));
                            } catch (Exception e) {
                                logger.warn("转换创建时间格式失败，专线ID: {}", specialData.getId(), e);
                                addSnmpAlarm.setAddTime("");
                            }
                        } else {
                            addSnmpAlarm.setAddTime("");
                        }
                        
                        // 转换告警时间
                        if (item.getCreateTs() != null) {
                            try {
                                addSnmpAlarm.setSnmpAlarm(DateUtil.secondToDate(item.getCreateTs()));
                            } catch (Exception e) {
                                logger.warn("转换告警时间格式失败，专线ID: {}", specialData.getId(), e);
                                addSnmpAlarm.setSnmpAlarm("");
                            }
                        } else {
                            addSnmpAlarm.setSnmpAlarm("");
                        }
                        
                        // 添加到结果列表
                        addSnmpAlarms.add(addSnmpAlarm);
                        
                        if (logger.isDebugEnabled() && addSnmpAlarms.size() % 500 == 0) {
                            logger.debug("已添加 {} 条SNMP告警数据", addSnmpAlarms.size());
                        }
                    } catch (Exception e) {
                        logger.error("处理专线数据时出错，专线ID: {}", specialData.getId(), e);
                    }
                } else {
                    if (logger.isDebugEnabled() && processedCount.get() % 500 == 0) {
                        logger.debug("未找到匹配的专线数据，专线ID: {}", item.getSpecialId());
                    }
                }
            } catch (Exception e) {
                logger.error("处理专线流量首次记录时出错，记录ID: {}", 
                    item.getSpecialId(), e);
            }
            
            // 每处理100条记录输出一次日志
            int current = processedCount.incrementAndGet();
            if (current % 100 == 0 || current == totalSize) {
                logger.info("已处理 {}/{} 条记录，报告ID: {}", current, totalSize, specialLineReport.getId());
            }
        }
        
        logger.info("数据处理完成，总记录数: {}, 匹配到专线数据的记录数: {}, 生成SNMP告警数据数: {}", 
            totalSize, matchedCount, addSnmpAlarms.size());
        
        // 检查生成的数据
        if (addSnmpAlarms.isEmpty()) {
            logger.warn("未生成SNMP告警数据，报告ID: {}", specialLineReport.getId());
            return exportExcelData(addSnmpAlarms, specialLineReport.getName());
        }
        
        logger.info("生成了{}条SNMP告警数据，开始导出Excel，报告ID: {}", 
            addSnmpAlarms.size(), specialLineReport.getId());
        
        // 导出Excel数据
        try {
            return exportExcelData(addSnmpAlarms, specialLineReport.getName());
        } catch (Exception e) {
            logger.error("导出Excel数据时出错，报告ID: {}", specialLineReport.getId(), e);
            // 在异常情况下仍然尝试导出空数据
            try {
                return exportExcelData(new ArrayList<>(), specialLineReport.getName());
            } catch (Exception ex) {
                logger.error("尝试导出空数据时也出错，报告ID: {}", specialLineReport.getId(), ex);
                return "0 KB|";
            }
        }
    }
    
    /**
     * 导出Excel数据
     * @param addSnmpAlarms 数据源
     * @param fileName 文件名
     * @return 文件大小|文件名|时间戳 格式的字符串
     */
    private String exportExcelData(List<AddSnmpAlarm> addSnmpAlarms, String fileName) {
        logger.info("开始导出Excel数据，文件名: {}, 数据条数: {}", fileName, 
            (addSnmpAlarms != null ? addSnmpAlarms.size() : 0));
            
        // 即使addSnmpAlarms为空也创建Excel文件
        if (addSnmpAlarms == null) {
            logger.warn("传入的数据源为null，将创建空列表");
            addSnmpAlarms = new ArrayList<>();
        }
        
        // 生成时间戳
        Long currTimeStamp;
        try {
            currTimeStamp = DateUtil.getDatelineLong();
            logger.debug("生成当前时间戳: {}", currTimeStamp);
        } catch (Exception e) {
            logger.error("生成时间戳失败", e);
            currTimeStamp = System.currentTimeMillis() / 1000; // 备用方法获取时间戳
        }
        
        // 创建目录
        String dirPath = specialLineReportPath + categorizePath + File.separator + currTimeStamp;
        logger.debug("准备创建目录: {}", dirPath);
        
        try {
            // 创建目录结构
            Path directory = Paths.get(dirPath);
            if (!Files.exists(directory)) {
                try {
                    Files.createDirectories(directory);
                    logger.info("成功创建目录: {}", dirPath);
                } catch (IOException e) {
                    logger.error("创建目录失败: {}", dirPath, e);
                    // 尝试创建临时目录
                    try {
                        dirPath = System.getProperty("java.io.tmpdir") + File.separator + "anpm_reports" + File.separator + currTimeStamp;
                        directory = Paths.get(dirPath);
                        Files.createDirectories(directory);
                        logger.info("成功创建临时目录: {}", dirPath);
                    } catch (IOException ex) {
                        logger.error("创建临时目录也失败", ex);
                        return "0 KB|";
                    }
                }
            } else {
                logger.debug("目录已存在: {}", dirPath);
            }
            
            // 文件完整路径
            String filePath = dirPath + File.separator + fileName + ".xlsx";
            logger.debug("将创建文件: {}", filePath);
            File file = new File(filePath);
            
            // 检查父目录是否存在
            File parentDir = file.getParentFile();
            if (!parentDir.exists()) {
                logger.warn("父目录不存在，尝试创建: {}", parentDir.getAbsolutePath());
                if (!parentDir.mkdirs()) {
                    logger.error("创建父目录失败: {}", parentDir.getAbsolutePath());
                    return "0 KB|";
                }
            }
            
            // 使用SXSSFWorkbook提高大数据量处理性能
            logger.debug("创建SXSSFWorkbook对象");
            SXSSFWorkbook workbook = null;
            Sheet sheet = null;
            try {
                workbook = new SXSSFWorkbook(100); // 设置内存中保留100行，其余写入临时文件
                sheet = workbook.createSheet("SNMP告警");
                logger.debug("成功创建Excel工作表");
            } catch (Exception e) {
                logger.error("创建Excel工作表失败", e);
                return "0 KB|";
            }
            
            // 创建工作簿样式
            CellStyle headerStyle;
            try {
                headerStyle = workbook.createCellStyle();
                Font headerFont = workbook.createFont();
                headerFont.setBold(true); // 设置字体加粗
                headerStyle.setFont(headerFont);
                headerStyle.setAlignment(HorizontalAlignment.CENTER); // 水平居中
                headerStyle.setVerticalAlignment(VerticalAlignment.CENTER); // 垂直居中
                // 设置淡灰色背景，根据图片调整
                headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
                headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
                // 设置边框颜色和样式
                headerStyle.setBorderTop(BorderStyle.THIN);
                headerStyle.setBorderBottom(BorderStyle.THIN);
                headerStyle.setBorderLeft(BorderStyle.THIN);
                headerStyle.setBorderRight(BorderStyle.THIN);
                // 设置边框颜色为灰色
                headerStyle.setTopBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
                headerStyle.setBottomBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
                headerStyle.setLeftBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
                headerStyle.setRightBorderColor(IndexedColors.GREY_50_PERCENT.getIndex());
                
                logger.debug("成功创建头部样式");
            } catch (Exception e) {
                logger.error("创建头部样式失败", e);
                if (workbook != null) {
                    try {
                        workbook.dispose();
                        workbook.close();
                    } catch (Exception disposeEx) {
                        logger.error("清理工作簿资源失败", disposeEx);
                    }
                }
                return "0 KB|";
            }
            
            // 创建标题行
            Row headerRow;
            try {
                headerRow = sheet.createRow(0);
                headerRow.setHeight((short)500); // 设置行高
                // 根据图片设置标题和列宽
                String[] headers = {"net_circ_name","backbonename","ce_ip_addr", "circ_rate", "site_avail", "add_time", "snmp_alarm"};
                int[] columnWidths = {6000,6000,4000, 4000, 4000, 6000, 6000}; // 列宽设置，单位为1/256个字符宽度
                
                logger.debug("设置表头，共 {} 列", headers.length);
                for (int i = 0; i < headers.length; i++) {
                    try {
                        Cell cell = headerRow.createCell(i);
                        cell.setCellValue(headers[i]);
                        cell.setCellStyle(headerStyle); // 应用样式
                        sheet.setColumnWidth(i, columnWidths[i]); // 设置列宽
                    } catch (Exception e) {
                        logger.error("创建表头列失败，列索引: {}", i, e);
                    }
                }
                logger.debug("成功创建表头");
            } catch (Exception e) {
                logger.error("创建表头行失败", e);
                if (workbook != null) {
                    try {
                        workbook.dispose();
                        workbook.close();
                    } catch (Exception disposeEx) {
                        logger.error("清理工作簿资源失败", disposeEx);
                    }
                }
                return "0 KB|";
            }
            
            // 批量写入数据，每1000条记录输出一次日志
            int totalRecords = addSnmpAlarms.size();
            int batchSize = 1000;
            int batches = (int) Math.ceil((double) totalRecords / batchSize);
            
            logger.info("开始写入Excel数据，总记录数: {}, 分批处理: {} 批", totalRecords, batches);
            
            try {
                for (int batchIndex = 0; batchIndex < batches; batchIndex++) {
                    int startIndex = batchIndex * batchSize;
                    int endIndex = Math.min(startIndex + batchSize, totalRecords);
                    
                    logger.debug("开始处理第 {} 批数据，范围: {}-{}", batchIndex + 1, startIndex, endIndex - 1);
                    
                    // 处理当前批次数据
                    for (int i = startIndex; i < endIndex; i++) {
                        try {
                            AddSnmpAlarm alarm = addSnmpAlarms.get(i);
                            Row row = sheet.createRow(i + 1); // +1 因为第0行是标题
                            
                            // 安全地设置单元格值，防止空指针异常
                            try {
                                row.createCell(0).setCellValue(alarm.getNetCircName() != null ? alarm.getNetCircName() : "");
                                row.createCell(1).setCellValue(alarm.getBackbonename() != null ? alarm.getBackbonename() : "");
                                row.createCell(2).setCellValue(alarm.getCeIpAddr() != null ? alarm.getCeIpAddr() : "");
                                row.createCell(3).setCellValue(alarm.getCircRate() != null ? alarm.getCircRate() : "");
                                row.createCell(4).setCellValue(alarm.getSiteAvail() != null ? alarm.getSiteAvail() : "");
                                row.createCell(5).setCellValue(alarm.getAddTime() != null ? alarm.getAddTime() : "");
                                row.createCell(6).setCellValue(alarm.getSnmpAlarm() != null ? alarm.getSnmpAlarm() : "");
                            } catch (Exception cellEx) {
                                logger.error("设置单元格值时出错，行索引: {}", i + 1, cellEx);
                            }
                        } catch (Exception rowEx) {
                            logger.error("创建行时出错，行索引: {}", i + 1, rowEx);
                        }
                    }
                    
                    logger.info("已处理 {}/{} 批数据", batchIndex + 1, batches);
                }
            } catch (Exception e) {
                logger.error("写入Excel数据时出错", e);
            }
            
            // 写入文件
            logger.info("开始写入文件: {}", filePath);
            FileOutputStream fos = null;
            try {
                fos = new FileOutputStream(file);
                workbook.write(fos);
                logger.info("成功写入文件: {}", filePath);
            } catch (IOException e) {
                logger.error("写入文件失败: {}", filePath, e);
            } finally {
                // 关闭输出流
                if (fos != null) {
                    try {
                        fos.close();
                    } catch (IOException e) {
                        logger.error("关闭文件输出流失败", e);
                    }
                }
                
                // 清理临时文件和关闭工作簿
                try {
                    workbook.dispose(); // 清理临时文件
                    workbook.close();   // 关闭工作簿
                    logger.debug("成功清理和关闭工作簿");
                } catch (Exception e) {
                    logger.error("清理和关闭工作簿失败", e);
                }
            }
            
            // 获取文件大小
            long fileSize = 0;
            String formattedSize = "0 KB";
            String fileNameOnly = "";
            
            try {
                fileSize = file.length();
                logger.debug("文件大小: {} 字节", fileSize);
                
                // 转换为适当的单位
                if (fileSize < 1024) {
                    formattedSize = fileSize + " B";
                } else if (fileSize < 1024 * 1024) {
                    formattedSize = String.format("%.2f KB", fileSize / 1024.0);
                } else {
                    formattedSize = String.format("%.2f MB", fileSize / (1024.0 * 1024));
                }
                
                // 获取文件名
                fileNameOnly = new File(filePath).getName();
                logger.debug("文件名: {}", fileNameOnly);
            } catch (Exception e) {
                logger.error("获取文件信息失败", e);
            }
            
            // 返回文件大小和文件名的组合信息
            String result = formattedSize + "|" + fileNameOnly + "|" + currTimeStamp;
            logger.info("Excel文件生成成功，大小: {}, 文件名: {}, 时间戳: {}, 完整路径: {}", 
                formattedSize, fileNameOnly, currTimeStamp, filePath);
            return result;
            
        } catch (Exception e) {
            logger.error("导出Excel失败，异常类型: {}, 异常信息: {}", e.getClass().getName(), e.getMessage(), e);
            return "0 KB|";
        }
    }
    
    /**
     * 下载SNMP告警Excel文件
     * 
     * @param id 报告ID
     * @param response HTTP响应对象
     * @param user 当前用户
     * @throws IOException 如果文件读取或写入失败
     */
    @Override
    public void downloadFile(Integer id, HttpServletResponse response, User user) throws IOException {
        
        if (id == null) {
            logger.error("下载文件时提供的报告ID为null");
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        
        logger.info("开始下载文件，报告ID: {}, 用户ID: {}", id, user != null ? user.getId() : "unknown");
        
        SpecialLineReportVo specialLineReport = null;
        try {
            specialLineReport = specialLineReportDao.getSpecialLineReportById(id);
            if (specialLineReport == null) {
                logger.error("未找到报告信息，报告ID: {}", id);
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                return;
            }
            logger.debug("成功获取报告信息，报告ID: {}, 名称: {}", id, specialLineReport.getName());
        } catch (Exception e) {
            logger.error("查询报告信息时出错，报告ID: {}", id, e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        
        // 获取文件时间戳和文件名
        Integer currTimeStamp = specialLineReport.getFileTimeStamp();
        String fileName = specialLineReport.getFileName();
        
        if (currTimeStamp == null || fileName == null || fileName.isEmpty()) {
            logger.error("报告文件信息不完整，报告ID: {}, 时间戳: {}, 文件名: {}", 
                id, currTimeStamp, fileName);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        
        // 获取文件路径
        String remoteFilePath = specialLineReportPath + categorizePath + File.separator + currTimeStamp + File.separator + fileName;
        
        // 创建临时文件
        String tempDir = System.getProperty("java.io.tmpdir");
        String localFilePath = tempDir + File.separator + "download_" + System.nanoTime() + "_" + fileName;
        logger.info("创建临时文件: {}", localFilePath);
        
        // 使用FileDownloadUtil下载文件
        boolean downloadSuccess = FileDownloadUtil.downloadFromLocalServer(remoteFilePath, localFilePath);
        
        if (!downloadSuccess) {
            logger.error("远程文件读写时出错，文件: {}, 报告ID: {}", fileName, id);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        
        // 检查下载的文件
        File downloadedFile = new File(localFilePath);
        if (!downloadedFile.exists() || downloadedFile.length() == 0) {
            logger.error("下载的文件不存在或大小为0: {}", localFilePath);
            response.setStatus(HttpServletResponse.SC_NOT_FOUND);
            return;
        }
        
        logger.info("文件下载成功，大小: {} 字节，准备发送到客户端", downloadedFile.length());
        
        // 设置响应头
        try {
            response.setContentType("application/vnd.ms-excel");
            response.setCharacterEncoding("utf-8");
            // 设置文件名，处理中文文件名编码问题
            String encodedFileName = URLEncoder.encode(fileName, "UTF-8").replaceAll("\\+", "%20");
            response.setHeader("Content-Disposition", "attachment;filename=" + encodedFileName);
            response.setHeader("Cache-Control", "no-cache");
            response.setContentLength((int) downloadedFile.length());
            logger.debug("成功设置响应头，文件名: {}, 编码后: {}", fileName, encodedFileName);
        } catch (Exception e) {
            logger.error("设置响应头时出错", e);
            response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
            return;
        }
        
        // 读取文件并写入响应
        FileInputStream fis = null;
        OutputStream os = null;
        try {
            fis = new FileInputStream(downloadedFile);
            os = response.getOutputStream();
            
            byte[] buffer = new byte[8192]; // 使用更大的缓冲区以提高性能
            int len;
            long totalBytes = 0;
            long startTime = System.currentTimeMillis();
            
            while ((len = fis.read(buffer)) > 0) {
                os.write(buffer, 0, len);
                totalBytes += len;
            }
            os.flush();
            
            long endTime = System.currentTimeMillis();
            double transferRate = (totalBytes / 1024.0) / ((endTime - startTime) / 1000.0); // KB/s
            
            logger.info("文件发送成功: {}, 大小: {} 字节, 耗时: {} 毫秒, 速率: {:.2f} KB/s, 用户ID: {}", 
                fileName, totalBytes, (endTime - startTime), transferRate, user != null ? user.getId() : "unknown");
        } catch (IOException e) {
            logger.error("文件读写时出错，文件: {}, 报告ID: {}", fileName, id, e);
            throw e; // 重新抛出异常，由调用者处理
        } finally {
            // 关闭资源
            if (fis != null) {
                try {
                    fis.close();
                } catch (IOException e) {
                    logger.error("关闭文件输入流失败", e);
                }
            }
            
            if (os != null) {
                try {
                    os.close();
                } catch (IOException e) {
                    logger.error("关闭响应输出流失败", e);
                }
            }
            
            // 删除临时文件
            if (downloadedFile.exists()) {
                if (downloadedFile.delete()) {
                    logger.debug("临时文件已删除: {}", localFilePath);
                } else {
                    logger.warn("无法删除临时文件: {}", localFilePath);
                }
            }
        }
    }
}
