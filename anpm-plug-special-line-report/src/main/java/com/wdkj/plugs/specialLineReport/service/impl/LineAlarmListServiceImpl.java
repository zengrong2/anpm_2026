package com.wdkj.plugs.specialLineReport.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmDerivePO;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.specialLineReport.dao.click.SpecialLineReportClickDao;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
import com.wdkj.plugs.specialLineReport.service.ILineAlarmListService;
import com.wdkj.plugs.specialLineReport.service.ILineAssessmentChecklistService;
import com.wdkj.plugs.specialLineReport.utils.FileDownloadUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.convertKbs.ConvertKbsUnitUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.StringUtils;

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
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.TASK_INTERVAL;

/**
 * @author zengrong
 * 线路告警清单
 * @date 2022/5/25
 */
@Service
public class LineAlarmListServiceImpl implements ILineAlarmListService {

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
    public String categorizePath = "lineAlarmList";

    /**
     * 并发线程数
     */
    public Integer concurrentThreadsNum = 1;

    private final ExecutorService executorService = TreadPoolUtil.getInstance().getExecutor();

    @Override
    public void generateReport(SpecialLineReport specialLineReport, List<Integer> orgIds, HttpServletRequest request) {
        /*new Thread(() -> {*/
            /*String language = request.getHeader("Accept-Language");
            if (language != null) {
                Locale locale;
                if (language.equals("en")) {
                    locale = new Locale("en", "US");
                } else {
                    locale = new Locale("zh", "CN");
                }
                LocaleContextHolder.setLocale(locale);
            }*/
            try {
                String result = generateReport(specialLineReport, orgIds);
                // 分离文件大小和文件名
                String[] parts = result.split("\\|");
                String fileSize = parts[0];
                String fileName = parts.length > 1 ? parts[1] : "";
                String fileTimeStamp = parts.length > 2 ? parts[2] : "";

                logger.info("生成报告完成，文件大小: {}, 文件名: {}", fileSize, fileName);
                // 将文件大小和路径信息存入数据库
                specialLineReportDao.updateSpecialLineReportStatus(specialLineReport.getId(), BaseConstant.FIGURE_2, fileSize, fileName, new Date(), fileTimeStamp);
            } catch (Exception e) {
                specialLineReportDao.updateSpecialLineReportStatus(specialLineReport.getId(), BaseConstant.FIGURE_3, "", "", null, "");
                logger.error("生成报告失败", e);
            }
        /*}).start();*/
    }

    /**
     * 生成报告
     *
     * @param specialLineReport
     * @return 文件大小
     */
    private String generateReport(SpecialLineReport specialLineReport, List<Integer> orgIds) {
        logger.info("开始生成报告: {}, 组织ID: {}", specialLineReport.getName(), orgIds);
        long startTimeMillis = System.currentTimeMillis();
        
        List<BreakAlarmDetails> breakAlarmDetailss = new ArrayList<>();
        List<AlarmFrequencyStatistics> alarmFrequencyStatisticss = new ArrayList<>();
        List<Integer> groupIds = new ArrayList<>();
        List<EngineAlarmDerivePO> engineAlarmDerivePOs = new ArrayList<>();
        List<SpeciaInspectionReportVo> specialDatas = new ArrayList<>();
        Map<Integer, SpeciaInspectionReportVo> specialDataMap = new HashMap<>();
        Long startTime = null;
        Long endTime = null;
        
        try {
            // 解析分组ID
            if (!StringUtils.isEmpty(specialLineReport.getGroupIds())) {
                try {
                    groupIds = Arrays.stream(specialLineReport.getGroupIds().split(",")).filter(groupId -> !StringUtils.isEmpty(groupId)).map(Integer::parseInt).collect(Collectors.toList());
                    logger.info("解析分组ID成功, 分组数量: {}", groupIds.size());
                } catch (Exception e) {
                    logger.error("解析分组ID失败: {}", specialLineReport.getGroupIds(), e);
                }
            }
            
            startTime = DateUtil.dateToStampTwo(specialLineReport.getStartTime());
            endTime = DateUtil.dateToStampTwo(specialLineReport.getEndTime());
            logger.info("查询时间范围: {} 至 {}", specialLineReport.getStartTime(), specialLineReport.getEndTime());
            
            // 查询所有中断告警数据
            try {
                logger.info("开始查询中断告警数据...");
                engineAlarmDerivePOs = specialLineReportDao.findEngineAlarmDerivePOByCondition(orgIds, startTime, endTime);
                logger.info("查询中断告警数据完成, 数量: {}", engineAlarmDerivePOs != null ? engineAlarmDerivePOs.size() : 0);
            } catch (Exception e) {
                logger.error("查询中断告警数据失败", e);
                engineAlarmDerivePOs = new ArrayList<>();
            }

            // 查询专线数据
            try {
                logger.info("开始查询专线数据...");
                specialDatas = specialLineReportDao.findBreakAlarmDetailsSpecialData(orgIds, groupIds);
                logger.info("查询专线数据完成, 数量: {}", specialDatas != null ? specialDatas.size() : 0);
            } catch (Exception e) {
                logger.error("查询专线数据失败", e);
                specialDatas = new ArrayList<>();
            }
            
            if (!CollectionUtils.isEmpty(specialDatas)) {
                try {
                    specialDataMap = specialDatas.stream().collect(
                        Collectors.toMap(SpeciaInspectionReportVo::getDialConfigId, config -> config, (k1, k2) -> k1));
                    logger.info("专线数据映射创建完成, 大小: {}", specialDataMap.size());
                } catch (Exception e) {
                    logger.error("创建专线数据映射失败", e);
                }
            } else {
                logger.warn("未找到专线数据, 将直接导出空Excel");
                return exportExcelData(breakAlarmDetailss, alarmFrequencyStatisticss, specialLineReport.getName());
            }
            
            /**
             * 处理中断告警明细
             */
            logger.info("开始处理中断告警明细...");
            if(!CollectionUtils.isEmpty(engineAlarmDerivePOs)){
                try {
                    Map<Integer, SpeciaInspectionReportVo> finalSpecialDataMap = specialDataMap;
                    int processedAlarmCount = 0;
                    for (EngineAlarmDerivePO item : engineAlarmDerivePOs) {
                        try {
                            SpeciaInspectionReportVo speciaInspectionReportVo = finalSpecialDataMap.get(item.getBizDataId());
                            if(null != speciaInspectionReportVo){
                                BreakAlarmDetails breakAlarmDetails = new BreakAlarmDetails();
                                breakAlarmDetails.setSpecialName(speciaInspectionReportVo.getSpecialName());
                                breakAlarmDetails.setSpecialNum(speciaInspectionReportVo.getSpecialNum());
                                breakAlarmDetails.setAlarmDescription("设备不可达（ICMP PING）");
                                Long alarmeDuration = null;
                                if(null != item.getAlarmStartTime() && null != item.getRecoveryTime()){
                                    alarmeDuration = item.getRecoveryTime()-item.getAlarmStartTime();
                                }
                                if(null != item.getAlarmStartTime()){
                                    breakAlarmDetails.setAlarmStartTime(DateUtil.secondToDateStr(item.getAlarmStartTime()*1000, DateUtil.YYYYMMDDHHMMSS));
                                }
                                if(null != item.getRecoveryTime()){
                                    breakAlarmDetails.setAlarmeEndTime(DateUtil.secondToDateStr(item.getRecoveryTime()*1000, DateUtil.YYYYMMDDHHMMSS));
                                }
                                breakAlarmDetails.setAlarmeDuration(null != alarmeDuration ? String.valueOf(alarmeDuration):"");
                                breakAlarmDetailss.add(breakAlarmDetails);
                                processedAlarmCount++;
                                
                                // 每处理100条记录输出一次日志
                                if (processedAlarmCount % 100 == 0) {
                                    logger.info("已处理 {}/{} 条中断告警记录", processedAlarmCount, engineAlarmDerivePOs.size());
                                }
                            }
                        } catch (Exception e) {
                            logger.error("处理单条中断告警数据失败", e);
                            // 继续处理下一条数据
                        }
                    }
                    logger.info("处理中断告警明细完成, 共处理: {} 条", processedAlarmCount);
                } catch (Exception e) {
                    logger.error("处理中断告警明细失败", e);
                }
            } else {
                logger.warn("无中断告警数据需要处理");
            }

            /**
             * 处理告警次数统计
             */
            logger.info("开始处理告警次数统计...");
            try {
                AtomicInteger processedCount = new AtomicInteger(0);
                int totalSize = specialDatas.size();
                List<CompletableFuture<Void>> futures = new ArrayList<>();
                
                // 对每条数据都创建一个独立的Future任务
                logger.info("开始并行处理专线数据, 总数量: {}, 并发数: {}", totalSize, concurrentThreadsNum);
                for (SpeciaInspectionReportVo item : specialDatas) {
                    Long finalStartTime = startTime;
                    Long finalEndTime = endTime;
                    CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                        try {
                            AlarmFrequencyStatistics alarmFrequencyStatistics = new AlarmFrequencyStatistics();
                            alarmFrequencyStatistics.setSpecialNum(item.getSpecialNum());
                            alarmFrequencyStatistics.setSpecialName(item.getSpecialName());

                            // 并行执行查询并等待它们完成
                            try {
                                CompletableFuture.allOf(
                                    /**
                                     * 查询专线关联拨测任务中断/时延/丢包次数
                                     */
                                    CompletableFuture.runAsync(() -> {
                                        try {
                                            if(null != item.getDialConfigId()){
                                                SpecialLineReportAlarmStatistics dialConfigAlarm = specialLineReportDao.getStatisticsDialConfigAlarmCount(item.getDialConfigId(), finalStartTime, finalEndTime);
                                                if (null != dialConfigAlarm) {
                                                    if (null != dialConfigAlarm.getBreakCount()) {
                                                        alarmFrequencyStatistics.setBreakNum(dialConfigAlarm.getBreakCount());
                                                    }
                                                    if (null != dialConfigAlarm.getDelayCount()) {
                                                        alarmFrequencyStatistics.setTimeDelayNum(dialConfigAlarm.getDelayCount());
                                                    }
                                                    if (null != dialConfigAlarm.getPacketCount()) {
                                                        alarmFrequencyStatistics.setPacketLossNum(dialConfigAlarm.getPacketCount());
                                                    }
                                                }
                                            }
                                        } catch (Exception e) {
                                            logger.error("查询专线关联拨测任务告警数据失败, 专线ID: {}", item.getDialConfigId(), e);
                                        }
                                    }, executorService),
                                    /**
                                     * 查询专线流入/流出拥塞告警次数
                                     */
                                    CompletableFuture.runAsync(() -> {
                                        try {
                                            if(null != item.getId()){
                                                SpecialLineReportAlarmStatistics dialConfigAlarm = specialLineReportDao.getStatisticsSnmpDevPortAlarmCount(item.getId(), finalStartTime, finalEndTime);
                                                if (null != dialConfigAlarm) {
                                                    if (null != dialConfigAlarm.getBreakCount()) {
                                                        alarmFrequencyStatistics.setBreakNum(dialConfigAlarm.getBreakCount());
                                                    }
                                                    if (null != dialConfigAlarm.getDelayCount()) {
                                                        alarmFrequencyStatistics.setTimeDelayNum(dialConfigAlarm.getDelayCount());
                                                    }
                                                    if (null != dialConfigAlarm.getPacketCount()) {
                                                        alarmFrequencyStatistics.setPacketLossNum(dialConfigAlarm.getPacketCount());
                                                    }
                                                }
                                            }
                                        } catch (Exception e) {
                                            logger.error("查询专线流入/流出拥塞告警数据失败, 专线ID: {}", item.getId(), e);
                                        }
                                    }, executorService),
                                    /**
                                     * 查询专线关联端口半双工告警次数
                                     */
                                    CompletableFuture.runAsync(() -> {
                                        try {
                                            if(null != item.getInterfaceId()){
                                                SpecialLineReportAlarmStatistics dialConfigAlarm = specialLineReportDao.getStatisticsHalfDuplexAlarmCount(item.getInterfaceId(), finalStartTime, finalEndTime);
                                                if (null != dialConfigAlarm) {
                                                    if (null != dialConfigAlarm.getHalfDuplexCount()) {
                                                        alarmFrequencyStatistics.setHalfDuplexNum(dialConfigAlarm.getHalfDuplexCount());
                                                    }
                                                }
                                            }
                                        } catch (Exception e) {
                                            logger.error("查询专线关联端口半双工告警数据失败, 接口ID: {}", item.getInterfaceId(), e);
                                        }
                                    }, executorService),
                                    /**
                                     * 专线关联设备设备重启
                                     */
                                    CompletableFuture.runAsync(() -> {
                                        try {
                                            if(null != item.getDevId()){
                                                SpecialLineReportAlarmStatistics deviceRestartAlarm = specialLineReportDao.getStatisticsDeviceRestartAlarmCount(item.getDevId(), finalStartTime, finalEndTime);
                                                if (null != deviceRestartAlarm) {
                                                    if (null != deviceRestartAlarm.getDeviceRestartCount()) {
                                                        alarmFrequencyStatistics.setDeviceRestartNum(deviceRestartAlarm.getDeviceRestartCount());
                                                    }
                                                }
                                            }
                                        } catch (Exception e) {
                                            logger.error("查询专线关联设备重启数据失败, 设备ID: {}", item.getDevId(), e);
                                        }
                                    }, executorService)
                                ).join();
                            } catch (Exception e) {
                                logger.error("并行执行查询失败, 专线: {}", item.getSpecialName(), e);
                            }

                            synchronized (alarmFrequencyStatistics) {
                                alarmFrequencyStatisticss.add(alarmFrequencyStatistics);
                            }

                            // 每处理100条记录输出一次日志
                            int current = processedCount.incrementAndGet();
                            if (current % 100 == 0 || current == totalSize) {
                                logger.info("已处理 {}/{} 条告警次数统计记录", current, totalSize);
                            }
                        } catch (Exception e) {
                            logger.error("处理单条专线告警次数统计失败, 专线: {}", item.getSpecialName(), e);
                        }
                    }, executorService);

                    futures.add(future);

                    // 当累积了concurrentThreadsNum个任务后，等待其中一个完成
                    if (futures.size() >= concurrentThreadsNum) {
                        try {
                            CompletableFuture.anyOf(futures.toArray(new CompletableFuture[0])).join();
                            futures.removeIf(CompletableFuture::isDone);
                        } catch (Exception e) {
                            logger.error("等待任务完成失败", e);
                        }
                    }
                }

                // 等待所有剩余任务完成
                try {
                    logger.info("等待所有剩余任务完成, 剩余任务数: {}", futures.size());
                    CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
                    logger.info("所有告警次数统计任务完成");
                } catch (Exception e) {
                    logger.error("等待所有任务完成失败", e);
                }
            } catch (Exception e) {
                logger.error("处理告警次数统计失败", e);
            }
            
            // 记录总处理时间
            long endTimeMillis = System.currentTimeMillis();
            logger.info("报告生成完成, 总耗时: {} 秒", (endTimeMillis - startTimeMillis) / 1000);
            
            // 导出Excel数据
            logger.info("开始导出Excel数据...");
            try {
                return exportExcelData(breakAlarmDetailss, alarmFrequencyStatisticss, specialLineReport.getName());
            } catch (Exception e) {
                logger.error("导出Excel数据失败", e);
                return "0 KB|";
            }
        } catch (Exception e) {
            logger.error("生成报告过程中发生异常", e);
            return "0 KB|";
        }
    }

    /**
     * 导出Excel数据
     *
     * @param breakAlarmDetails 数据源
     * @param alarmFrequencyStatisticss 数据源
     * @param fileName                 文件名
     * @return 文件大小
     */
    private String exportExcelData(List<BreakAlarmDetails> breakAlarmDetails, List<AlarmFrequencyStatistics> alarmFrequencyStatisticss, String fileName) {
        Long currTimeStamp = DateUtil.getDatelineLong();
        String dirPath = specialLineReportPath+categorizePath + File.separator + currTimeStamp;
        try {
            Path directory = Paths.get(dirPath);
            if (!Files.exists(directory)) {
                Files.createDirectories(directory);
            }

            String filePath = dirPath + File.separator + fileName + ".xlsx";
            File file = new File(filePath);

            SXSSFWorkbook workbook = new SXSSFWorkbook(100);

            // 创建通用单元格样式
            CellStyle headerStyle = createHeaderStyle(workbook);

            // 创建第一个sheet: 中断告警明细
            Sheet sheet1 = workbook.createSheet("中断告警明细");
            // 设置列宽
            int[] columnWidths1 = {6500, 6500, 6000, 6000, 6000, 5000, 5000, 5000, 5000};
            String[] headers1 = {"电路编号", "电路名称", "告警描述", "告警时间", "恢复时间","告警时长", "故障单号", "原因", "详情"};

            createSheetHeader(sheet1, headerStyle, headers1, columnWidths1);

            // 写入中断告警明细数据
            if (!CollectionUtils.isEmpty(breakAlarmDetails)) {
                for (int i = 0; i < breakAlarmDetails.size(); i++) {
                    Row row = sheet1.createRow(i + 1);
                    BreakAlarmDetails detail = breakAlarmDetails.get(i);
                    row.createCell(0).setCellValue(detail.getSpecialNum());
                    row.createCell(1).setCellValue(detail.getSpecialName());
                    row.createCell(2).setCellValue(detail.getAlarmDescription());
                    row.createCell(3).setCellValue(detail.getAlarmStartTime());
                    row.createCell(4).setCellValue(detail.getAlarmeEndTime());
                    row.createCell(5).setCellValue(detail.getAlarmeDuration());
                    row.createCell(6).setCellValue(""); // 工单号，待补充
                    row.createCell(7).setCellValue(""); // 原因，待补充
                    row.createCell(8).setCellValue(""); // 详情，待补充
                }
            }

            // 创建第二个sheet: 告警次数统计
            Sheet sheet2 = workbook.createSheet("告警次数统计");
            // 设置列宽
            int[] columnWidths2 = {4500, 4500, 4000, 6000, 6000, 6000, 5000, 4000,6000};
            String[] headers2 = {"电路编号", "电路名称", "设备不可达","流入利用率超限","流出利用率超限", "网络丢包率高", "网络延时高", "设备重启","半双工传输状态"};

            createSheetHeader(sheet2, headerStyle, headers2, columnWidths2);

            // 写入告警次数统计数据
            if (!CollectionUtils.isEmpty(alarmFrequencyStatisticss)) {
                for (int i = 0; i < alarmFrequencyStatisticss.size(); i++) {
                    Row row = sheet2.createRow(i + 1);
                    AlarmFrequencyStatistics stats = alarmFrequencyStatisticss.get(i);
                    row.createCell(0).setCellValue(stats.getSpecialNum());
                    row.createCell(1).setCellValue(stats.getSpecialName());
                    row.createCell(2).setCellValue(stats.getBreakNum() != null ? stats.getBreakNum() : 0);
                    row.createCell(3).setCellValue(stats.getIntoBandwithOverNum() != null ? stats.getIntoBandwithOverNum() : 0);
                    row.createCell(4).setCellValue(stats.getOutBandwithOverNum() != null ? stats.getOutBandwithOverNum() : 0);
                    row.createCell(5).setCellValue(stats.getTimeDelayNum() != null ? stats.getTimeDelayNum() : 0);
                    row.createCell(6).setCellValue(stats.getPacketLossNum() != null ? stats.getPacketLossNum() : 0);
                    row.createCell(7).setCellValue(stats.getDeviceRestartNum() != null ? stats.getDeviceRestartNum() : 0);
                    row.createCell(8).setCellValue(stats.getHalfDuplexNum() != null ? stats.getHalfDuplexNum() : 0);
                }
            }

            // 写入文件
            try (FileOutputStream fos = new FileOutputStream(file)) {
                workbook.write(fos);
            }
            workbook.dispose();

            // 计算文件大小
            long fileSize = file.length();
            String formattedSize = formatFileSize(fileSize);
            String fileNameOnly = file.getName();

            return formattedSize + "|" + fileNameOnly + "|" + currTimeStamp;

        } catch (Exception e) {
            logger.error("导出Excel失败", e);
            return "0 KB|";
        }
    }

    // 创建表头样式
    private CellStyle createHeaderStyle(SXSSFWorkbook workbook) {
        CellStyle headerStyle = workbook.createCellStyle();
        Font headerFont = workbook.createFont();
        headerFont.setBold(true);
        headerStyle.setFont(headerFont);
        headerStyle.setAlignment(HorizontalAlignment.CENTER);
        headerStyle.setVerticalAlignment(VerticalAlignment.CENTER);
        headerStyle.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
        headerStyle.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        headerStyle.setBorderTop(BorderStyle.THIN);
        headerStyle.setBorderBottom(BorderStyle.THIN);
        headerStyle.setBorderLeft(BorderStyle.THIN);
        headerStyle.setBorderRight(BorderStyle.THIN);
        return headerStyle;
    }

    // 创建sheet表头
    private void createSheetHeader(Sheet sheet, CellStyle headerStyle, String[] headers, int[] columnWidths) {
        Row headerRow = sheet.createRow(0);
        headerRow.setHeight((short) 500);

        for (int i = 0; i < headers.length; i++) {
            sheet.setColumnWidth(i, columnWidths[i]);
            Cell cell = headerRow.createCell(i);
            cell.setCellValue(headers[i]);
            cell.setCellStyle(headerStyle);
        }
    }

    // 格式化文件大小
    private String formatFileSize(long fileSize) {
        if (fileSize < 1024) {
            return fileSize + " B";
        } else if (fileSize < 1024 * 1024) {
            return String.format("%.2f KB", fileSize / 1024.0);
        } else {
            return String.format("%.2f MB", fileSize / (1024.0 * 1024));
        }
    }

    /**
     * 下载SNMP告警Excel文件
     *
     * @param id       文件名
     * @param response HTTP响应对象
     * @param user     当前用户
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
