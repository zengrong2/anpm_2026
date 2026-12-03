package com.wdkj.plugs.specialLineReport.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.specialLineReport.dao.click.SpecialLineReportClickDao;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
import com.wdkj.plugs.model.po.AlarmFrequencyStatistics;
import com.wdkj.plugs.model.po.LineMonitoringReport;
import com.wdkj.plugs.model.po.LineMonitoringReportFlow;
import com.wdkj.plugs.model.po.LineMonitoringReportPort;
import com.wdkj.plugs.model.po.SpecialLineReport;
import com.wdkj.plugs.specialLineReport.service.ILineMonitoringReportService;
import com.wdkj.plugs.specialLineReport.utils.FileDownloadUtil;
import com.wdkj.plugs.specialLineReport.utils.FileUtils;
import com.wdkj.plugs.specialLineReport.utils.ImageUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.flow.DataUnitUtils;

import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import com.wdkj.plugs.utils.trend.TrendUtils;

// iText PDF相关导入
//import com.itextpdf.text.Document;
//import com.itextpdf.text.Element;
//import com.itextpdf.text.Font;
//
//import com.itextpdf.text.Paragraph;
//import com.itextpdf.text.Phrase;
//import com.itextpdf.text.Chunk;
//import com.itextpdf.text.Rectangle;
//import com.itextpdf.text.BaseColor;
//import com.itextpdf.text.pdf.BaseFont;
//import com.itextpdf.text.pdf.PdfPCell;
//import com.itextpdf.text.pdf.PdfPTable;
//import com.itextpdf.text.pdf.PdfWriter;
//import com.itextpdf.text.pdf.draw.LineSeparator;
//
//import org.jfree.chart.ChartFactory;
//import org.jfree.chart.JFreeChart;
//import org.jfree.chart.plot.XYPlot;
//import org.jfree.chart.plot.PlotOrientation;
//import org.jfree.chart.renderer.xy.XYLineAndShapeRenderer;
//import org.jfree.chart.axis.NumberAxis;
//import org.jfree.chart.axis.DateAxis;
//import org.jfree.data.time.Second;
//import org.jfree.data.time.TimeSeries;
//import org.jfree.data.time.TimeSeriesCollection;
//import org.jfree.data.xy.XYDataset;
import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.image.BufferedImage;
import java.text.DecimalFormat;
import java.util.Date;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.apache.commons.lang3.StringUtils;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.TASK_INTERVAL;

/**
 * @author zengrong
 * 线路巡检报告
 * @date 2022/5/25
 */
@Service
public class LineMonitoringReportServiceImpl implements ILineMonitoringReportService {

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
    public String categorizePath = "lineMonitoringReport";
    /**
     * 并发线程数
     */
    public Integer concurrentThreadsNum = 1;

    private final ExecutorService executorService = TreadPoolUtil.getInstance().getExecutor();

    @Value("${server.report.template-path}")
    public String templatePath;


    @Value("${server.report.tool-path}")
    public String toolPath;


    @Override
    public void generateReport(SpecialLineReport specialLineReport, List<Integer> orgIds, HttpServletRequest request) {
        /*new Thread(() -> {*/
//            String language = request.getHeader("Accept-Language");
//            if (language != null) {
//                Locale locale;
//                if (language.equals("en")) {
//                    locale = new Locale("en", "US");
//                } else {
//                    locale = new Locale("zh", "CN");
//                }
//                LocaleContextHolder.setLocale(locale);
//            }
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
        String templateHtmlPath = templatePath + "html" + File.separator;

        String templateBMapPath = templateHtmlPath + "speciaLlineReport"+File.separator+"lineMonitoringReport";

        logger.info("开始生成报告: {}, 组织ID: {}", specialLineReport.getName(), orgIds);
        long startTimeMillis = System.currentTimeMillis();

        List<AlarmFrequencyStatistics> alarmFrequencyStatisticss = new ArrayList<>();
        List<Integer> groupIds = new ArrayList<>();
        List<SpeciaInspectionReportVo> specialDatas = new ArrayList<>();
        Map<Integer, SpeciaInspectionReportVo> specialDataMap = new HashMap<>();
        Long startTime = null;
        Long endTime = null;

        try {
            // 解析分组ID
            if (StringUtils.isNotBlank(specialLineReport.getGroupIds())) {
                try {
                    groupIds = Arrays.stream(specialLineReport.getGroupIds().split(",")).filter(groupId -> StringUtils.isNotBlank(groupId)).map(Integer::parseInt).collect(Collectors.toList());
                    logger.info("解析分组ID成功, 分组数量: {}", groupIds.size());
                } catch (Exception e) {
                    logger.error("解析分组ID失败: {}", specialLineReport.getGroupIds(), e);
                }
            }

            startTime = DateUtil.dateToStampTwo(specialLineReport.getStartTime());
            endTime = DateUtil.dateToStampTwo(specialLineReport.getEndTime());
            logger.info("查询时间范围: {} 至 {}", specialLineReport.getStartTime(), specialLineReport.getEndTime());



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
                return  "0kb||";
            }


            /**
             * 处理告警次数统计
             */
            logger.info("开始处理告警次数统计...");
            Long currTimeStamp = DateUtil.getDatelineLong();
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
                            /**
                             * LineMonitoringReport是报表的标头信息/巡检信息/巡检结果信息数据
                             */
                            LineMonitoringReport lineMonitoringReport = new LineMonitoringReport();
                            lineMonitoringReport.setCustomerName(specialLineReport.getCustomerName());
                            lineMonitoringReport.setReportProvider(specialLineReport.getReportProvider());
                            lineMonitoringReport.setSpecialNum(item.getSpecialNum());
                            lineMonitoringReport.setBandwidth(item.getDownstreamBandwidth());
                            lineMonitoringReport.setIpAddress(item.getSpecialZIp());
                            lineMonitoringReport.setOrgName(item.getOrgName());
                            // 初始化告警数量和内容
                            AtomicInteger alarmCount = new AtomicInteger(0);
                            List<String> alarmContents = Collections.synchronizedList(new ArrayList<>());
                            //设备端口列表
                            List<LineMonitoringReportPort> lineMonitoringReportPorts = new ArrayList<>();
                            //流量趋势图
                            LineMonitoringReportFlow lineMonitoringReportFlow = new LineMonitoringReportFlow();

                            // 并行执行查询并等待它们完成
                            try {
                                CompletableFuture.allOf(
                                        /**
                                         * 查询专线关联拨测任务所在位置字段
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            try {
                                                if(null != item.getDialConfigId()){
                                                    String sysDialConfigLocation = specialLineReportDao.getSysDialConfigLocationById(item.getDialConfigId());
                                                    if (StringUtils.isNotBlank(sysDialConfigLocation)) {
                                                        lineMonitoringReport.setInstallationAddress(sysDialConfigLocation);
                                                    }
                                                }
                                            } catch (Exception e) {
                                                logger.error("查询专线关联拨测任务所在位置字段数据失败, 拨测ID: {}", item.getDialConfigId(), e);
                                            }
                                        }, executorService),
                                        /**
                                         * 查询设备型号取设备描述 snmp_dev_base_info表sys_descr字段
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            try {
                                                if(null != item.getDevId()){
                                                    String snmpDevBaseInfoSysDescr = specialLineReportDao.getSnmpDevBaseInfoById(item.getDevId());
                                                    if (StringUtils.isNotBlank(snmpDevBaseInfoSysDescr)) {
                                                        lineMonitoringReport.setDeviceModel(snmpDevBaseInfoSysDescr);
                                                    }
                                                }
                                            } catch (Exception e) {
                                                logger.error("查询设备型号数据失败, 拨测ID: {}", item.getDialConfigId(), e);
                                            }
                                        }, executorService),
                                        /**
                                         * 专线关联拨测任务中断/时延/丢包告警
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            try {
                                                if(null != item.getDialConfigId()){
                                                    logger.debug("查询拨测任务告警数据: 拨测任务ID={}", item.getDialConfigId());
                                                    SpecialLineReportAlarmStatistics dialConfigAlarm = specialLineReportDao.getStatisticsDialConfigNoRecoverAlarmCount(item.getDialConfigId(), finalStartTime, finalEndTime);
                                                    if (null != dialConfigAlarm) {
                                                        if (null != dialConfigAlarm.getBreakCount()) {
                                                            alarmCount.addAndGet(dialConfigAlarm.getBreakCount());
                                                            alarmContents.add("设备不可达（ICMP PING）");
                                                        }
                                                        if (null != dialConfigAlarm.getDelayCount()) {
                                                            alarmCount.addAndGet(dialConfigAlarm.getDelayCount());
                                                            alarmContents.add("网络延时高（ICMP PING）");
                                                        }
                                                        if (null != dialConfigAlarm.getPacketCount()) {
                                                            alarmCount.addAndGet(dialConfigAlarm.getPacketCount());
                                                            alarmContents.add("网络丢包率高（ICMP PING）");
                                                        }
                                                        logger.debug("成功获取拨测任务告警数据: 拨测任务ID={}", item.getDialConfigId());
                                                    } else {
                                                        logger.debug("未找到拨测任务告警数据: 拨测任务ID={}", item.getDialConfigId());
                                                    }
                                                }
                                            } catch (Exception e) {
                                                logger.error("查询拨测任务告警数据失败: 拨测任务ID={}", item.getDialConfigId(), e);
                                            }
                                            // 已在try块中处理
                                        }, executorService),
                                        /**
                                         * 关联接口拥塞告警
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            try {
                                                if(null != item.getDevId()){
                                                    logger.debug("查询接口拥塞告警数据: 专线ID={}", item.getId());
                                                    // 根据错误信息调整方法签名
                                                    SpecialLineReportAlarmStatistics snmpDevPortAlarm = specialLineReportDao.getStatisticsSnmpDevPortNoRecoverAlarmCount(item.getDevId(), finalStartTime, finalEndTime);
                                                    if (null != snmpDevPortAlarm) {
                                                        if (null != snmpDevPortAlarm.getIntoRateCount()) {
                                                            alarmCount.addAndGet(snmpDevPortAlarm.getIntoRateCount());
                                                            alarmContents.add("接口 + portName + : 流入链路带宽利用率 >80%");
                                                        }
                                                        if (null != snmpDevPortAlarm.getOutRateCount()) {
                                                            alarmCount.addAndGet(snmpDevPortAlarm.getOutRateCount());
                                                            alarmContents.add("接口  + portName + : 流出链路带宽利用率 >80%");
                                                        }
                                                        logger.debug("成功获取接口拥塞告警数据: 专线ID={}", item.getId());
                                                    } else {
                                                        logger.debug("未找到接口拥塞告警数据: 专线ID={}", item.getId());
                                                    }
                                                }
                                            } catch (Exception e) {
                                                logger.error("查询接口拥塞告警数据失败: 专线ID={}", item.getId(), e);
                                            }
                                            // 已在try块中处理
                                        }, executorService),
                                        /**
                                         * 最近5个周期是否有数据
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            if(null != item.getDevId()){
                                                RateVo rate = specialLineReportDao.queryDeviceFlowGatherRate(item.getDevId(), 2);
                                                if (rate != null) {
                                                    Integer taskDialInterval = 0;
                                                    Integer rateUnit = rate.getRateUnit();
                                                    Integer rateRate = rate.getRate();
                                                    if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_MINUTE)) {
                                                        taskDialInterval = rateRate * TASK_INTERVAL;
                                                    } else if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                                                        taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
                                                    }
                                                    Long localEndTime = DateUtil.getDatelineLong();
                                                    Long localStartTime = localEndTime - (taskDialInterval * 5);
                                                    SpecialFlowFirstTime specialFlowFirstTime = specialLineReportClickDao.getSpecialFlowByLastFiveCycles(item.getId(), localStartTime, localEndTime);
                                                    if (null != specialFlowFirstTime) {
                                                        alarmCount.incrementAndGet();
                                                        alarmContents.add("无法采集指标数据（SNMP协议）");
                                                    }
                                                }
                                            }
                                        }, executorService),
                                        /**
                                         * 查询设备设备端口列表
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            if(null != item.getDevId()){
                                                List<LineMonitoringReportPort> dbLineMonitoringReportPorts = specialLineReportDao.queryPortsByDevId(item.getDevId());
                                                if(!CollectionUtils.isEmpty(dbLineMonitoringReportPorts)){
                                                    lineMonitoringReportPorts.addAll(dbLineMonitoringReportPorts);
                                                }
                                            }
                                        }, executorService),
                                        /**
                                         * 查询设备流量趋势图数据
                                         */
                                        CompletableFuture.runAsync(() -> {
                                            if(null != item.getInterfaceId()){
                                                Integer levelType = 2;
                                                Integer levelDuration = 1;
                                                String startDate = DateUtil.secondToDateStr(finalStartTime*1000, DateUtil.YYYYMMDDHHMMSS);
                                                String endDate = DateUtil.secondToDateStr(finalEndTime*1000, DateUtil.YYYYMMDDHHMMSS);
                                                TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startDate, endDate, TrendUtils.DELAYLOSE_TREND_TYPE, true);
                                                if(null != level && 1 == level.ordinal()){
                                                    levelType = 3;
                                                }
                                                //根据查询出来的端口查询snmp_flow
                                                if(null != item.getDevId()){
                                                    String snmpFlowTableName = DynamicTableContext.genSnmpFlowTableName(item.getDevId());
                                                    List<SnmpFlowVo> list = specialLineReportClickDao.getDataPoints(snmpFlowTableName,item.getDevId(),item.getInterfaceId(),finalStartTime,finalEndTime,levelType,levelDuration);
                                                    if(!CollectionUtils.isEmpty(list)){
                                                        LineMonitoringReportFlow dbLineMonitoringReportFlow = extractedFlowData(list,levelType, levelDuration,startDate,endDate);
                                                        BeanUtils.copyProperties(dbLineMonitoringReportFlow, lineMonitoringReportFlow);

                                                    }
                                                }
                                            }
                                        }, executorService)
                                ).join();
                            } catch (Exception e) {
                                logger.error("并行执行查询失败, 专线: {}", item.getSpecialName(), e);
                            }
                            // 设置累计的告警数量和内容
                            if(alarmCount.get()>0){
                                lineMonitoringReport.setInspectionResult(String.join(",", alarmContents));
                            }else{
                                lineMonitoringReport.setInspectionResult("巡检设备运行正常,无异常报警");
                            }
                            synchronized (lineMonitoringReport) {
                                // 生成PDF数据
                                logger.info("开始导出Excel数据...");
                                try {
                                    String reportName = specialLineReport.getName()+"-"+lineMonitoringReport.getSpecialNum()+"-线路巡检报告";
                                    exportPDFData(lineMonitoringReport, lineMonitoringReportPorts,lineMonitoringReportFlow, reportName,currTimeStamp,templateBMapPath);
                                } catch (Exception e) {
                                    logger.error("导出Excel数据失败", e);
                                }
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
            String dirPath = specialLineReportPath  + categorizePath + File.separator + currTimeStamp;

            // 创建ZIP文件
            try {
                String zipFilePath = dirPath + File.separator +specialLineReport.getName()+".zip";
                logger.info("开始创建ZIP文件: {}", zipFilePath);

                // 获取目录中的所有PDF文件
                File directory = new File(dirPath);
                File[] pdfFiles = directory.listFiles((dir, name) -> name.toLowerCase().endsWith(".pdf"));

                if (pdfFiles != null && pdfFiles.length > 0) {
                    // 创建ZIP输出流
                    try (FileOutputStream fos = new FileOutputStream(zipFilePath);
                         ZipOutputStream zipOut = new ZipOutputStream(fos)) {

                        // 添加每个PDF文件到ZIP
                        int successCount = 0;
                        for (File pdfFile : pdfFiles) {
                            try {
                                ZipEntry zipEntry = new ZipEntry(pdfFile.getName());
                                zipOut.putNextEntry(zipEntry);

                                // 读取PDF文件内容并写入ZIP
                                try (FileInputStream fis = new FileInputStream(pdfFile)) {
                                    byte[] buffer = new byte[1024];
                                    int length;
                                    while ((length = fis.read(buffer)) > 0) {
                                        zipOut.write(buffer, 0, length);
                                    }
                                }

                                zipOut.closeEntry();
                                successCount++;
                                logger.debug("成功添加文件到ZIP: {}", pdfFile.getName());
                            } catch (Exception e) {
                                logger.error("添加文件到ZIP失败: {}", pdfFile.getName(), e);
                            }
                        }

                        logger.info("ZIP文件创建完成, 成功添加 {} 个文件, 总文件数: {}", successCount, pdfFiles.length);
                    }

                    // 获取ZIP文件大小
                    File zipFile = new File(zipFilePath);
                    // 格式化文件大小
                    String fileSize = formatFileSize(zipFile.length());
                    logger.info("ZIP文件大小: {}", fileSize);

                    //压缩成功后把dirPath目录下的所有PDF删除掉
                    try {
                        int deletedCount = 0;
                        for (File pdfFile : pdfFiles) {
                            // 强制调用垃圾回收以释放文件句柄
                            System.gc();

                            // 尝试删除文件，并在失败时重试
                            boolean deleted = false;
                            for (int attempt = 0; attempt < 3 && !deleted; attempt++) {
                                if (pdfFile.delete()) {
                                    deletedCount++;
                                    deleted = true;
                                    logger.debug("成功删除PDF文件: {}", pdfFile.getName());
                                } else {
                                    // 等待一小段时间再尝试
                                    try {
                                        Thread.sleep(100);
                                    } catch (InterruptedException ie) {
                                        Thread.currentThread().interrupt();
                                    }
                                }
                            }

                            if (!deleted) {
                                // 如果还是无法删除，尝试在JVM退出时删除
                                pdfFile.deleteOnExit();
                                logger.warn("无法删除PDF文件，已标记为在JVM退出时删除: {}", pdfFile.getAbsolutePath());
                            }
                        }
                        logger.info("删除了 {} 个PDF文件", deletedCount);
                    } catch (Exception e) {
                        logger.error("删除PDF文件时发生错误", e);
                    }
                    //ZIP打包成功后删除flowTrend文件夹
                    String flowTrend = dirPath+File.separator + "flowTrend";
                    try {
                        File flowTrendDir = new File(flowTrend);
                        if (flowTrendDir.exists() && flowTrendDir.isDirectory()) {
                            // 递归删除目录下的所有文件
                            deleteDirectory(flowTrendDir);
                            logger.info("成功删除flowTrend文件夹: {}", flowTrend);
                        } else {
                            logger.warn("flowTrend文件夹不存在或不是目录: {}", flowTrend);
                        }
                    } catch (Exception e) {
                        logger.error("删除flowTrend文件夹时发生错误: {}", flowTrend, e);
                    }

                    return fileSize + "|" + specialLineReport.getName() + ".zip" + "|" + currTimeStamp;
                } else {
                    logger.warn("目录中没有PDF文件, 无法创建ZIP: {}", dirPath);
                }
            } catch (Exception e) {
                logger.error("创建ZIP文件失败", e);
            }

            return "0 KB||" + currTimeStamp;
        } catch (Exception e) {
            logger.error("生成报告过程中发生异常", e);
            return "0 KB||";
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


    private LineMonitoringReportFlow extractedFlowData(List<SnmpFlowVo> list,  Integer level, Integer duration,String queryStartTime2,String queryEndTime) {
        LineMonitoringReportFlow lineMonitoringReportFlow = new LineMonitoringReportFlow();
        String dateTime = null;
        Map<String, SnmpFlowVo> dataCacheMap = new LinkedHashMap<>();
        for (SnmpFlowVo flowVo : list) {
            dateTime = flowVo.getCreateTsStr();
            if (Objects.nonNull(dateTime)) {
                dataCacheMap.putIfAbsent(dateTime, flowVo);
            }
        }
        List<String> timeList = new ArrayList<>();
        if (level.equals(2)) {
            // 分钟为粒度时，需要挪点进行匹配
            String startTime = list.get(0).getCreateTsStr();
            String endTime = list.get(list.size() - 1).getCreateTsStr();
            Integer intervalTime = duration;
            // 创建一个DateTimeFormatter对象，指定日期时间的格式
            List<String> timeList1 = DateUtil.getEndDateTimeIntervalReductionLessStartTimeList(queryStartTime2, startTime, intervalTime.intValue());
            List<String> timeList2 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(startTime, endTime, intervalTime);
            List<String> timeList3 = DateUtil.getStartDateTimeIntervalIncreaseLessEndTimeList(endTime, queryEndTime, intervalTime);
            if (!CollectionUtils.isEmpty(timeList1)) {
                timeList.addAll(timeList1);
            }
            if (!CollectionUtils.isEmpty(timeList2)) {
                timeList.addAll(timeList2);
            }
            if (!CollectionUtils.isEmpty(timeList3)) {
                timeList.addAll(timeList3);
            }
            timeList = timeList.stream().distinct().collect(Collectors.toList());
        } else {
            timeList = timeTemplate(queryStartTime2,queryEndTime, level, duration);
        }
        List<Double> flowIntoSpeedCount = new ArrayList<>(timeList.size());
        List<Double> flowOutSpeedCount = new ArrayList<>(timeList.size());
        List<Double> intoUsageCount = new ArrayList<>(timeList.size());
        List<Double> outUsageCount = new ArrayList<>(timeList.size());

        //入流速
        List<LineMonitoringReportFlowData> flowIntoSpeeds = new LinkedList<>();
        //出流速
        List<LineMonitoringReportFlowData> flowOutSpeeds = new LinkedList<>();
        //入带宽利用率
        List<LineMonitoringReportFlowData> intoUsages = new LinkedList<>();
        //出带宽利用率
        List<LineMonitoringReportFlowData> outUsages = new LinkedList<>();

        BigDecimal sumFlowIntoSpeed = new BigDecimal("0.0"),
                sumFlowOutSpeed = new BigDecimal("0.0"),
                sumIntoUsage = new BigDecimal("0.0"),
                sumOutUsage = new BigDecimal("0.0");

        // 组装数据
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        for (String date : timeList) {
            SnmpFlowVo flowVo = dataCacheMap.get(date);
            if (flowVo != null) {
                Double flowIntoSpeed = flowVo.getFlowIntoSpeed();
                Double flowOutSpeed = flowVo.getFlowOutSpeed();
                Double intoBandwithRate = flowVo.getIntoBandwithRate();
                Double outBandwithRate = flowVo.getOutBandwithRate();

                if (flowIntoSpeed != null) {
                    flowIntoSpeedCount.add(flowIntoSpeed);
                    sumFlowIntoSpeed = sumFlowIntoSpeed.add(new BigDecimal(flowIntoSpeed.toString()));
                    flowIntoSpeeds.add(new LineMonitoringReportFlowData(date, flowIntoSpeed.toString()));
                } else {
                    flowIntoSpeeds.add(new LineMonitoringReportFlowData(date, ""));
                }
                if (flowOutSpeed != null) {
                    flowOutSpeedCount.add(flowOutSpeed);
                    sumFlowOutSpeed = sumFlowOutSpeed.add(new BigDecimal(flowOutSpeed.toString()));
                    flowOutSpeeds.add(new LineMonitoringReportFlowData(date, flowOutSpeed.toString()));
                } else {
                    flowOutSpeeds.add(new LineMonitoringReportFlowData(date, ""));
                }

                if (intoBandwithRate != null) {
                    intoUsageCount.add(intoBandwithRate);
                    sumIntoUsage = sumIntoUsage.add(new BigDecimal(intoBandwithRate.toString()));
                    intoUsages.add(new LineMonitoringReportFlowData(date, intoBandwithRate.toString()));
                } else {
                    intoUsages.add(new LineMonitoringReportFlowData(date, ""));
                }

                if (outBandwithRate != null) {
                    outUsageCount.add(outBandwithRate);
                    sumOutUsage = sumOutUsage.add(new BigDecimal(outBandwithRate.toString()));
                    outUsages.add(new LineMonitoringReportFlowData(date, outBandwithRate.toString()));
                } else {
                    outUsages.add(new LineMonitoringReportFlowData(date, ""));
                }
            } else {
                // 默认补点的数据
                flowIntoSpeeds.add(new LineMonitoringReportFlowData(date, ""));
                flowOutSpeeds.add(new LineMonitoringReportFlowData(date, ""));
                intoUsages.add(new LineMonitoringReportFlowData(date, ""));
                outUsages.add(new LineMonitoringReportFlowData(date, ""));
            }
        }
        Double maxFlowIntoSpeed = CollectionUtils.isEmpty(flowIntoSpeedCount) ? 0d : flowIntoSpeedCount.stream().mapToDouble(value -> value).max().getAsDouble();
        Double maxFlowOutSpeed = CollectionUtils.isEmpty(flowOutSpeedCount) ? 0d : flowOutSpeedCount.stream().mapToDouble(value -> value).max().getAsDouble();
        Double maxIntoUsage = CollectionUtils.isEmpty(intoUsageCount) ? 0d : intoUsageCount.stream().mapToDouble(value -> value).max().getAsDouble();
        Double maxOutUsage = CollectionUtils.isEmpty(outUsageCount) ? 0d : outUsageCount.stream().mapToDouble(value -> value).max().getAsDouble();

        Double minFlowIntoSpeed = CollectionUtils.isEmpty(flowIntoSpeedCount) ? 0d : flowIntoSpeedCount.stream().mapToDouble(value -> value).min().getAsDouble();
        Double minFlowOutSpeed = CollectionUtils.isEmpty(flowOutSpeedCount) ? 0d : flowOutSpeedCount.stream().mapToDouble(value -> value).min().getAsDouble();
        Double minIntoUsage = CollectionUtils.isEmpty(intoUsageCount) ? 0d : intoUsageCount.stream().mapToDouble(value -> value).min().getAsDouble();
        Double minOutUsage = CollectionUtils.isEmpty(outUsageCount) ? 0d : outUsageCount.stream().mapToDouble(value -> value).min().getAsDouble();
        //入流速平均值
        BigDecimal avgFlowIntoSpeed = null;
        if (flowIntoSpeedCount.size() > 0) {
            avgFlowIntoSpeed = sumFlowIntoSpeed.divide(BigDecimal.valueOf(flowIntoSpeedCount.size()), RoundingMode.HALF_UP);
        }
        lineMonitoringReportFlow.setAvgFlowIntoSpeed(avgFlowIntoSpeed == null ? null : NumberUtils.toScaledBigDecimal(avgFlowIntoSpeed, 2, RoundingMode.HALF_UP).doubleValue());
        //出流速平均值
        BigDecimal avgFlowOutSpeed = null;
        if (flowOutSpeedCount.size() > 0) {
            avgFlowOutSpeed = sumFlowOutSpeed.divide(BigDecimal.valueOf(flowOutSpeedCount.size()), RoundingMode.HALF_UP);
        }
        lineMonitoringReportFlow.setAvgFlowOutSpeed(avgFlowOutSpeed == null ? null : NumberUtils.toScaledBigDecimal(avgFlowOutSpeed, 2, RoundingMode.HALF_UP).doubleValue());

        //入带宽利用率平均值
        BigDecimal avgIntoUsage = null;
        if (intoUsageCount.size() > 0) {
            avgIntoUsage = sumIntoUsage.divide(BigDecimal.valueOf(intoUsageCount.size()), RoundingMode.HALF_UP);
        }
        lineMonitoringReportFlow.setAvgIntoUsage(avgIntoUsage == null ? null : NumberUtils.toScaledBigDecimal(avgIntoUsage, 2, RoundingMode.HALF_UP).doubleValue());
        //出带宽利用率平均值
        BigDecimal avgOutUsage = null;
        if (outUsageCount.size() > 0) {
            avgOutUsage = sumOutUsage.divide(BigDecimal.valueOf(outUsageCount.size()), RoundingMode.HALF_UP);
        }
        lineMonitoringReportFlow.setAvgOutUsage(avgOutUsage == null ? null : NumberUtils.toScaledBigDecimal(avgOutUsage, 2, RoundingMode.HALF_UP).doubleValue());
        //最小值
        //入流速最小值
        lineMonitoringReportFlow.setMinFlowIntoSpeed(minFlowIntoSpeed == null ? null : NumberUtils.keepPrecisionDouble(minFlowIntoSpeed, 2));
        //出流速最小值
        lineMonitoringReportFlow.setMinFlowOutSpeed(minFlowOutSpeed == null ? null : NumberUtils.keepPrecisionDouble(minFlowOutSpeed, 2));
        //入带宽利用率最小值
        lineMonitoringReportFlow.setMinIntoUsage(minIntoUsage == null || maxIntoUsage < 0 ? null : NumberUtils.keepPrecisionDouble(minIntoUsage, 2));
        //出带宽利用率最小值
        lineMonitoringReportFlow.setMinOutUsage(minOutUsage == null || maxOutUsage < 0 ? null : NumberUtils.keepPrecisionDouble(minOutUsage, 2));

        //最大值
        //入流速最大值
        lineMonitoringReportFlow.setMaxFlowIntoSpeed(maxFlowIntoSpeed == null ? null : NumberUtils.keepPrecisionDouble(maxFlowIntoSpeed, 2));
        //出流速最大值
        lineMonitoringReportFlow.setMaxFlowOutSpeed(maxFlowOutSpeed == null ? null : NumberUtils.keepPrecisionDouble(maxFlowOutSpeed, 2));
        //入带宽利用率最大值
        lineMonitoringReportFlow.setMaxIntoUsage(maxIntoUsage == null || maxIntoUsage < 0 ? null : NumberUtils.keepPrecisionDouble(maxIntoUsage, 2));
        //出带宽利用率最大值
        lineMonitoringReportFlow.setMaxOutUsage(maxOutUsage == null || maxOutUsage < 0 ? null : NumberUtils.keepPrecisionDouble(maxOutUsage, 2));
        //趋势图数据
        //入流速趋势图数据
        lineMonitoringReportFlow.setFlowIntoSpeeds(flowIntoSpeeds);
        //出流速趋势图数据
        lineMonitoringReportFlow.setFlowOutSpeeds(flowOutSpeeds);
        //入带宽利用率趋势图数据
        lineMonitoringReportFlow.setIntoUsages(intoUsages);
        //出带宽利用率趋势图数据
        lineMonitoringReportFlow.setOutUsages(outUsages);
        return lineMonitoringReportFlow;
    }
    private List<String> timeTemplate(String startTime,String endTime, Integer level, Integer levelDuration) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        List<String> dataPoint = new LinkedList<>();
        // level : 1 秒，2 分钟，3 小时，0 天
        if (level == FIGURE_2) {
            // 1:秒，2：分，3：小时，4：天，5：周
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 2, levelDuration);
        } else if (level == FIGURE_3) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 3, levelDuration);
        } else if (level == FIGURE_0) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 4, levelDuration);
        } else if (level == FIGURE_1) {
            dataPoint = DateUtil.getDateTimeList(startTime, endTime, 1, levelDuration);
        }
        return dataPoint;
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
     * 递归删除目录及其内容
     * @param directory 要删除的目录
     * @return 是否删除成功
     */
    private boolean deleteDirectory(File directory) {
        if (directory.exists()) {
            File[] files = directory.listFiles();
            if (files != null) {
                for (File file : files) {
                    if (file.isDirectory()) {
                        // 递归删除子目录
                        deleteDirectory(file);
                    } else {
                        // 删除文件
                        if (!file.delete()) {
                            logger.warn("无法删除文件: {}", file.getAbsolutePath());
                        }
                    }
                }
            }
            // 删除空目录
            return directory.delete();
        }
        return false;
    }

    /**
     * 根据数据源生成PDF文件
     *
     * @param lineMonitoringReport 数据源
     * @param lineMonitoringReportPorts 数据源
     * @param lineMonitoringReportFlow 数据源
     * @param fileName 文件名
     * @param currTimeStamp 文件时间戳路径
     * @return 文件路径
     */
    private String exportPDFData(LineMonitoringReport lineMonitoringReport, List<LineMonitoringReportPort> lineMonitoringReportPorts,
                                LineMonitoringReportFlow lineMonitoringReportFlow, String fileName, Long currTimeStamp,String templateBMapPath) {
        logger.info("开始生成PDF文件: {}", fileName);

//        // 创建PDF文件存放路径
//        String dirPath = specialLineReportPath + categorizePath + File.separator + currTimeStamp;
//        File dir = new File(dirPath);
//        if (!dir.exists()) {
//            dir.mkdirs();
//        }
//
//        // PDF文件路径
//        String pdfFilePath = dirPath + File.separator + fileName + ".pdf";
//
//        try {
//            // 创建PDF文档，使用横向A4纸张大小 (297mm x 210mm)
//            // 将毫米转换为点 (1mm = 2.83464点)
//            Rectangle pageSize = new Rectangle(297 * 2.83464f, 210 * 2.83464f);
//            Document document = new Document(pageSize);
//
//            // 设置页边距 (左, 右, 上, 下) - 单位为点
//            // 左边距: 2.55cm = 72.27点 (1cm 约等于 28.35点)
//            // 右边距: 2.57cm = 72.85点
//            // 上边距: 0.71cm = 20.13点
//            // 下边距: 0cm = 0点
//            document.setMargins(72.27f, 72.85f, 20.13f, 0f);
//
//            // 创建PDF文件输出流
//            FileOutputStream outputStream = new FileOutputStream(pdfFilePath);
//            PdfWriter writer = PdfWriter.getInstance(document, outputStream);
//            document.open();
//            logger.info("成功创建PDF文档并打开");
//
//            // 设置中文字体
//            BaseFont baseFont;
//            try {
//                // 使用内置的中文字体
//                baseFont = BaseFont.createFont("STSong-Light", "UniGB-UCS2-H", BaseFont.NOT_EMBEDDED);
//                logger.info("成功加载中文字体 STSong-Light");
//            } catch (Exception e) {
//                logger.error("加载中文字体失败，将使用默认字体", e);
//                // 如果加载失败，使用默认字体
//                baseFont = BaseFont.createFont(BaseFont.HELVETICA, BaseFont.CP1252, BaseFont.NOT_EMBEDDED);
//            }
//
//            // 为不同元素创建字体
//            Font companyNameFont = new Font(baseFont, 28, Font.BOLD); // 公司名称字体
//            Font reportTitleFont = new Font(baseFont, 18, Font.BOLD);  // 报告标题字体
//            Font providerFont = new Font(baseFont, 16, Font.NORMAL);   // 服务提供商字体
//            Font subtitleFont = new Font(baseFont, 21.5f, Font.BOLD);  // 巡检信息和巡检结果标题字体（等线21.5）
//            Font normalFont = new Font(baseFont, 16, Font.NORMAL);     // 正文字体（等线小三）
//            Font smallFont = new Font(baseFont, 8, Font.NORMAL);       // 小字体
//            Font boldFont = new Font(baseFont, 8, Font.BOLD);       // 小字体
//            Font tableContentSmallFont = new Font(baseFont, 8, Font.NORMAL); // 表格内容字体
//
//            // 根据用户要求调整第一页布局
//            // 添加空白空间，前面位置有空格八行
//            // 使用固定高度的空白段落代替简单的换行符
//            for (int i = 0; i < 4; i++) {
//                Paragraph spacer = new Paragraph(" ");
//                spacer.setSpacingAfter(15f); // 设置段落后的间距为15点
//                document.add(spacer);
//            }
//
//            // 添加标题 - 公司名称，使用黑体一号字体
//            String companyName = StringUtils.isNotBlank(lineMonitoringReport.getCustomerName()) ?
//                    lineMonitoringReport.getCustomerName() : "中国平安保险股份有限公司";
//            Paragraph title = new Paragraph(companyName, companyNameFont);
//            title.setAlignment(Element.ALIGN_CENTER);
//            document.add(title);
//            document.add(Chunk.NEWLINE);
//
//            // 添加水平线
//            LineSeparator lineSeparator = new LineSeparator();
//            lineSeparator.setPercentage(80f); // 设置线的宽度为页面宽度的85%
//            lineSeparator.setAlignment(Element.ALIGN_CENTER);
//            lineSeparator.setLineWidth(3);
//            document.add(lineSeparator);
//            document.add(Chunk.NEWLINE);
//            // 添加报告标题
//            Paragraph reportTitle = new Paragraph("巡检报告", reportTitleFont);
//            reportTitle.setAlignment(Element.ALIGN_CENTER);
//            document.add(reportTitle);
//            document.add(Chunk.NEWLINE);
//            document.add(Chunk.NEWLINE);
//
//            // 添加服务提供商，使用等线17.5字体
//            String providerText = StringUtils.isNotBlank(lineMonitoringReport.getReportProvider()) ?
//                    lineMonitoringReport.getReportProvider() : "中国电信";
//            Paragraph provider = new Paragraph(providerText, providerFont);
//            provider.setAlignment(Element.ALIGN_CENTER);
//            document.add(provider);
//
//            document.newPage(); // 第一页内容结束，创建新页
//            document.add(Chunk.NEWLINE);
//            document.add(Chunk.NEWLINE);
//            // 添加通检信息 - 图1底部内容
//            Paragraph infoTitle = new Paragraph("• 巡检信息", subtitleFont);
//            document.add(infoTitle);
//            document.add(Chunk.NEWLINE);
//
//            // 添加线路编号
//            String reportSpecialNum = StringUtils.isNotBlank(lineMonitoringReport.getSpecialNum())?lineMonitoringReport.getSpecialNum():"";
//            Paragraph lineNum = new Paragraph("线路编号: " + reportSpecialNum, normalFont);
//            document.add(lineNum);
//
//            // 添加机构名称
//            String reportOrgName = StringUtils.isNotBlank(lineMonitoringReport.getOrgName())?lineMonitoringReport.getOrgName():"";
//            Paragraph orgName = new Paragraph("机构名称: " + reportOrgName, normalFont);
//            document.add(orgName);
//
//            // 添加带宽
//            String reportBandwidth = StringUtils.isNotBlank(lineMonitoringReport.getBandwidth())?lineMonitoringReport.getBandwidth():"";
//            Paragraph bandwidth = new Paragraph("带宽: " + reportBandwidth, normalFont);
//            document.add(bandwidth);
//
//            // 添加CEIP地址
//            String reportIpAddress = StringUtils.isNotBlank(lineMonitoringReport.getIpAddress())?lineMonitoringReport.getIpAddress()+"/30":"";
//            Paragraph ipAddress = new Paragraph("CE IP 地址: " + reportIpAddress, normalFont);
//            document.add(ipAddress);
//
//            // 添加安装地址
//            String reportInstallationAddress = StringUtils.isNotBlank(lineMonitoringReport.getInstallationAddress())?lineMonitoringReport.getInstallationAddress():"";
//            Paragraph installAddress = new Paragraph("安装地址: " + reportInstallationAddress, normalFont);
//            document.add(installAddress);
//
//
//            // 添加设备型号
//            String reportDeviceModel = StringUtils.isNotBlank(lineMonitoringReport.getDeviceModel())?lineMonitoringReport.getDeviceModel():"";
//            Paragraph deviceModel = new Paragraph("设备型号: " + reportDeviceModel, normalFont);
//            document.add(deviceModel);
//
//            if(StringUtils.isBlank(reportDeviceModel)){
//                document.add(Chunk.NEWLINE);
//                document.add(Chunk.NEWLINE);
//            }
//            // 添加巡检总结
//            Paragraph resultTitle = new Paragraph("• 巡检结果", subtitleFont);
//            document.add(resultTitle);
//            document.add(Chunk.NEWLINE);
//
//            // 添加通检时间
//            SimpleDateFormat sdf = new SimpleDateFormat("yyyy 年 MM 月 dd 日");
//            Paragraph inspectionTime = new Paragraph("巡检时间: " + sdf.format(new Date()), normalFont);
//            document.add(inspectionTime);
//
//            // 添加线路通检结果
//            String inspectionResult = StringUtils.isNotBlank(lineMonitoringReport.getInspectionResult())?lineMonitoringReport.getInspectionResult():"线路运行正常，无异常报警";
//            Paragraph result = new Paragraph("线路通检结果: " + inspectionResult, normalFont);
//            document.add(result);
//
//
//
//            document.add(Chunk.NEWLINE);
//            document.newPage(); // 第二页内容结束，创建新页
//
//            // 添加详情标题
//            Paragraph detailTitle = new Paragraph("• 详情", subtitleFont);
//            document.add(detailTitle);
//            document.add(Chunk.NEWLINE);
//
//            // 添加电路流量信息
//            Paragraph flowTitle = new Paragraph("电路流量", normalFont);
//            document.add(flowTitle);
//            document.add(Chunk.NEWLINE);
//
//            try {
//                    JSONArray lineOne = new JSONArray();
//                    if (lineMonitoringReportFlow.getFlowIntoSpeeds() != null) {
//                        lineMonitoringReportFlow.getFlowIntoSpeeds().forEach(data -> {
//                            lineOne.add(new JSONArray().fluentAdd(data.getCreateTs()).fluentAdd(data.getValue()));
//                        });
//                    }
//                    JSONArray lineTwo = new JSONArray();
//                    if (lineMonitoringReportFlow.getFlowOutSpeeds() != null) {
//                        lineMonitoringReportFlow.getFlowOutSpeeds().forEach(data -> {
//                            lineTwo.add(new JSONArray().fluentAdd(data.getCreateTs()).fluentAdd(data.getValue()));
//                        });
//                    }
//                    JSONArray inUseRateList = new JSONArray();
//                    if (lineMonitoringReportFlow.getIntoUsages() != null) {
//                        lineMonitoringReportFlow.getIntoUsages().forEach(data -> {
//                            inUseRateList.add(new JSONArray().fluentAdd(data.getCreateTs()).fluentAdd(data.getValue()));
//                        });
//                    }
//                    JSONArray outUseRateList = new JSONArray();
//                    if (lineMonitoringReportFlow.getOutUsages() != null) {
//                        lineMonitoringReportFlow.getOutUsages().forEach(data -> {
//                            outUseRateList.add(new JSONArray().fluentAdd(data.getCreateTs()).fluentAdd(data.getValue()));
//                        });
//                    }
//                    Map<String, Object> replaceMap = new HashMap<>();
//                    replaceMap.put("${inUseRateList}", inUseRateList);
//                    replaceMap.put("${outUseRateList}", outUseRateList);
//                    replaceMap.put("${lineOne}", lineOne);
//                    replaceMap.put("${lineTwo}", lineTwo);
//                    String destFolder = dirPath + File.separator + "flowTrend";
//                    FileUtils.copyAndReplaceFolder(new File(templateBMapPath), new File(destFolder), replaceMap);
//
//                    ImageUtils.generateImage(destFolder + File.separator + "flowTrend_zh" + ".html", destFolder + File.separator + fileName+".jpg", destFolder + File.separator + fileName+"_cut" + ".jpg", true, toolPath);
//                    // 1. 把生成的图片插入到PDF中
//                    try {
//                        // 插入生成的趋势图
//                        com.itextpdf.text.Image flowTrendImage = com.itextpdf.text.Image.getInstance(destFolder + File.separator + fileName + "_cut" + ".jpg");
//                        flowTrendImage.scaleToFit(450, 250); // 调整图片大小
//                        flowTrendImage.setAlignment(Element.ALIGN_LEFT);
//
//                        // 创建一个表格来布局图片和数据表
//                        PdfPTable layoutTable = new PdfPTable(2);
//                        layoutTable.setWidthPercentage(100);
//                        float[] layoutWidths = {1.5f, 1f};
//                        layoutTable.setWidths(layoutWidths);
//
//                        // 将图片添加到左侧单元格
//                        PdfPCell imageCell = new PdfPCell();
//                        imageCell.addElement(flowTrendImage);
//                        imageCell.setBorder(Rectangle.NO_BORDER);
//                        layoutTable.addCell(imageCell);
//
//                        // 2. 在图片的右边生成表格数据
//                        PdfPCell dataTableCell = new PdfPCell();
//                        dataTableCell.setBorder(Rectangle.NO_BORDER);
//                        dataTableCell.setPadding(5f);
//                        // 设置垂直对齐方式为居中
//                        dataTableCell.setVerticalAlignment(Element.ALIGN_MIDDLE);
//                        // 添加上方的空白区域，使表格向下移动
//                        dataTableCell.setPaddingTop(30f);
//
//                        // 创建数据表格
//                        PdfPTable dataTable = new PdfPTable(5); // 5列：指标名称、入流速、出流速、入利用率、出利用率
//                        dataTable.setWidthPercentage(100);
//
//                        // 设置列宽
//                        float[] columnWidths = {0.8f, 1.3f, 1.3f, 1.3f, 1.3f};
//                        dataTable.setWidths(columnWidths);
//
//                        // 表头
//                        PdfPCell headerCell1 = new PdfPCell(new Phrase("", boldFont));
//                        PdfPCell headerCell2 = new PdfPCell(new Phrase("入流速", boldFont));
//                        PdfPCell headerCell3 = new PdfPCell(new Phrase("出流速", boldFont));
//                        PdfPCell headerCell4 = new PdfPCell(new Phrase("入利用率", boldFont));
//                        PdfPCell headerCell5 = new PdfPCell(new Phrase("出利用率", boldFont));
//
//                        // 设置表头单元格内边框 - 去掉竖向边框，只保留底部边框
//                        headerCell1.setBorder(Rectangle.BOTTOM);
//                        headerCell2.setBorder(Rectangle.BOTTOM);
//                        headerCell3.setBorder(Rectangle.BOTTOM);
//                        headerCell4.setBorder(Rectangle.BOTTOM);
//                        headerCell5.setBorder(Rectangle.BOTTOM);
//
//                        // 设置边框宽度 - 加粗横向边框
//                        headerCell1.setBorderWidthBottom(1.4f);
//                        headerCell2.setBorderWidthBottom(1.4f);
//                        headerCell3.setBorderWidthBottom(1.4f);
//                        headerCell4.setBorderWidthBottom(1.4f);
//                        headerCell5.setBorderWidthBottom(1.4f);
//
//                        // 设置边框颜色为灰色
//                        BaseColor borderColor = new BaseColor(180, 180, 180); // 灰色
//                        headerCell1.setBorderColor(borderColor);
//                        headerCell2.setBorderColor(borderColor);
//                        headerCell3.setBorderColor(borderColor);
//                        headerCell4.setBorderColor(borderColor);
//                        headerCell5.setBorderColor(borderColor);
//
//                        // 设置单元格内边距
//                        headerCell1.setPadding(4f);
//                        headerCell2.setPadding(4f);
//                        headerCell3.setPadding(4f);
//                        headerCell4.setPadding(4f);
//                        headerCell5.setPadding(4f);
//
//                        headerCell1.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        headerCell2.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        headerCell3.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        headerCell4.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        headerCell5.setHorizontalAlignment(Element.ALIGN_CENTER);
//
//                        // 添加表头
//                        dataTable.addCell(headerCell1);
//                        dataTable.addCell(headerCell2);
//                        dataTable.addCell(headerCell3);
//                        dataTable.addCell(headerCell4);
//                        dataTable.addCell(headerCell5);
//
//                        // 格式化数字，保留两位小数
//                        // 添加最大值行
//                        PdfPCell maxLabelCell = new PdfPCell(new Phrase("最大值", smallFont));
//                        PdfPCell maxFlowIntoCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMaxFlowIntoSpeed() != null ? DataUnitUtils.flowSpeedConvertUnit(lineMonitoringReportFlow.getMaxFlowIntoSpeed()) : "0.00 Kbps", smallFont));
//                        PdfPCell maxFlowOutCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMaxFlowOutSpeed() != null ? DataUnitUtils.flowSpeedConvertUnit(lineMonitoringReportFlow.getMaxFlowOutSpeed()): "0.00 Kbps", smallFont));
//                        PdfPCell maxIntoUsageCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMaxIntoUsage() != null ? lineMonitoringReportFlow.getMaxIntoUsage() + " %" : "0.00 %", smallFont));
//                        PdfPCell maxOutUsageCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMaxOutUsage() != null ? lineMonitoringReportFlow.getMaxOutUsage() + " %" : "0.00 %", smallFont));
//
//                        // 设置最大值行单元格内边框 - 去掉竖向边框，只保留底部边框
//                        maxLabelCell.setBorder(Rectangle.BOTTOM);
//                        maxFlowIntoCell.setBorder(Rectangle.BOTTOM);
//                        maxFlowOutCell.setBorder(Rectangle.BOTTOM);
//                        maxIntoUsageCell.setBorder(Rectangle.BOTTOM);
//                        maxOutUsageCell.setBorder(Rectangle.BOTTOM);
//
//                        // 设置边框宽度 - 加粗横向边框
//                        maxLabelCell.setBorderWidthBottom(1.4f);
//                        maxFlowIntoCell.setBorderWidthBottom(1.4f);
//                        maxFlowOutCell.setBorderWidthBottom(1.4f);
//                        maxIntoUsageCell.setBorderWidthBottom(1.4f);
//                        maxOutUsageCell.setBorderWidthBottom(1.4f);
//
//                        // 设置边框颜色为灰色
//                        maxLabelCell.setBorderColor(borderColor);
//                        maxFlowIntoCell.setBorderColor(borderColor);
//                        maxFlowOutCell.setBorderColor(borderColor);
//                        maxIntoUsageCell.setBorderColor(borderColor);
//                        maxOutUsageCell.setBorderColor(borderColor);
//
//                        // 设置单元格内边距
//                        maxLabelCell.setPadding(4f);
//                        maxFlowIntoCell.setPadding(4f);
//                        maxFlowOutCell.setPadding(4f);
//                        maxIntoUsageCell.setPadding(4f);
//                        maxOutUsageCell.setPadding(4f);
//
//                        maxLabelCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        maxFlowIntoCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        maxFlowOutCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        maxIntoUsageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        maxOutUsageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//
//                        // 添加表头
//                        dataTable.addCell(maxLabelCell);
//                        dataTable.addCell(maxFlowIntoCell);
//                        dataTable.addCell(maxFlowOutCell);
//                        dataTable.addCell(maxIntoUsageCell);
//                        dataTable.addCell(maxOutUsageCell);
//
//                        // 添加平均值行
//                        PdfPCell avgLabelCell = new PdfPCell(new Phrase("平均值", smallFont));
//                        PdfPCell avgFlowIntoCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getAvgFlowIntoSpeed() != null ? DataUnitUtils.flowSpeedConvertUnit(lineMonitoringReportFlow.getAvgFlowIntoSpeed()) : "0.00 Kbps", smallFont));
//                        PdfPCell avgFlowOutCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getAvgFlowOutSpeed() != null ? DataUnitUtils.flowSpeedConvertUnit(lineMonitoringReportFlow.getAvgFlowOutSpeed()): "0.00 Kbps", smallFont));
//                        PdfPCell avgIntoUsageCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getAvgIntoUsage() != null ? lineMonitoringReportFlow.getAvgIntoUsage() + " %" : "0.00 %", smallFont));
//                        PdfPCell avgOutUsageCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getAvgOutUsage() != null ? lineMonitoringReportFlow.getAvgOutUsage() + " %" : "0.00 %", smallFont));
//
//                        // 设置平均值行单元格内边框 - 去掉竖向边框，只保留底部边框
//                        avgLabelCell.setBorder(Rectangle.BOTTOM);
//                        avgFlowIntoCell.setBorder(Rectangle.BOTTOM);
//                        avgFlowOutCell.setBorder(Rectangle.BOTTOM);
//                        avgIntoUsageCell.setBorder(Rectangle.BOTTOM);
//                        avgOutUsageCell.setBorder(Rectangle.BOTTOM);
//
//                        // 设置边框宽度 - 加粗横向边框
//                        avgLabelCell.setBorderWidthBottom(1.4f);
//                        avgFlowIntoCell.setBorderWidthBottom(1.4f);
//                        avgFlowOutCell.setBorderWidthBottom(1.4f);
//                        avgIntoUsageCell.setBorderWidthBottom(1.4f);
//                        avgOutUsageCell.setBorderWidthBottom(1.4f);
//
//                        // 设置边框颜色为灰色
//                        avgLabelCell.setBorderColor(borderColor);
//                        avgFlowIntoCell.setBorderColor(borderColor);
//                        avgFlowOutCell.setBorderColor(borderColor);
//                        avgIntoUsageCell.setBorderColor(borderColor);
//                        avgOutUsageCell.setBorderColor(borderColor);
//
//                        // 设置单元格内边距
//                        avgLabelCell.setPadding(4f);
//                        avgFlowIntoCell.setPadding(4f);
//                        avgFlowOutCell.setPadding(4f);
//                        avgIntoUsageCell.setPadding(4f);
//                        avgOutUsageCell.setPadding(4f);
//
//                        avgLabelCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        avgFlowIntoCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        avgFlowOutCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        avgIntoUsageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        avgOutUsageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//
//                        // 不设置背景色
//
//                        dataTable.addCell(avgLabelCell);
//                        dataTable.addCell(avgFlowIntoCell);
//                        dataTable.addCell(avgFlowOutCell);
//                        dataTable.addCell(avgIntoUsageCell);
//                        dataTable.addCell(avgOutUsageCell);
//
//                        //最小值行
//                        PdfPCell currentLabelCell = new PdfPCell(new Phrase("最小值", smallFont));
//                        PdfPCell minFlowIntoCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMinFlowIntoSpeed() != null ? DataUnitUtils.flowSpeedConvertUnit(lineMonitoringReportFlow.getMinFlowIntoSpeed()): "0.00 Kbps", smallFont));
//                        PdfPCell minFlowOutCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMinFlowOutSpeed() != null ? DataUnitUtils.flowSpeedConvertUnit(lineMonitoringReportFlow.getMinFlowOutSpeed()) : "0.00 Kbps", smallFont));
//                        PdfPCell minIntoUsageCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMinIntoUsage() != null ? lineMonitoringReportFlow.getMinIntoUsage() + " %" : "0.00 %", smallFont));
//                        PdfPCell minOutUsageCell = new PdfPCell(new Phrase(lineMonitoringReportFlow.getMinOutUsage() != null ? lineMonitoringReportFlow.getMinOutUsage() + " %" : "0.00 %", smallFont));
//
//                        // 设置最小值行单元格内边框 - 去掉所有边框，因为这是最后一行
//                        currentLabelCell.setBorder(Rectangle.NO_BORDER);
//                        minFlowIntoCell.setBorder(Rectangle.NO_BORDER);
//                        minFlowOutCell.setBorder(Rectangle.NO_BORDER);
//                        minIntoUsageCell.setBorder(Rectangle.NO_BORDER);
//                        minOutUsageCell.setBorder(Rectangle.NO_BORDER);
//
//                        // 设置边框颜色为灰色
//                        currentLabelCell.setBorderColor(borderColor);
//                        minFlowIntoCell.setBorderColor(borderColor);
//                        minFlowOutCell.setBorderColor(borderColor);
//                        minIntoUsageCell.setBorderColor(borderColor);
//
//                        // 设置单元格内边距
//                        currentLabelCell.setPadding(4f);
//                        minFlowIntoCell.setPadding(4f);
//                        minFlowOutCell.setPadding(4f);
//                        minIntoUsageCell.setPadding(4f);
//                        minOutUsageCell.setPadding(4f);
//
//
//                        currentLabelCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        minFlowIntoCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        minFlowOutCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        minIntoUsageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//                        minOutUsageCell.setHorizontalAlignment(Element.ALIGN_CENTER);
//
//                        dataTable.addCell(currentLabelCell);
//                        dataTable.addCell(minFlowIntoCell);
//                        dataTable.addCell(minFlowOutCell);
//                        dataTable.addCell(minIntoUsageCell);
//                        dataTable.addCell(minOutUsageCell);
//
//                        // 将数据表格添加到右侧单元格
//                        dataTableCell.addElement(dataTable);
//                        layoutTable.addCell(dataTableCell);
//
//                        // 将布局表格添加到文档
//                        document.add(layoutTable);
//                        document.add(Chunk.NEWLINE);
//                    } catch (Exception ex) {
//                        logger.error("添加流量趋势图到PDF失败", ex);
//                    }
//            } catch (Exception e) {
//                logger.error("创建流量趋势图失败", e);
//            }
//
//
//            // 添加设备端口列表标题 - 图3内容
//            Paragraph portTitle = new Paragraph("设备端口列表", normalFont);
//            document.add(portTitle);
//            document.add(Chunk.NEWLINE);
//            // 添加端口数据表格
//            PdfPTable portTable = new PdfPTable(11);
//            portTable.setWidthPercentage(100); // 设置表格宽度为页面宽度的100%
//            // 设置表格列宽比例
//            float[] columnWidths = {0.6f, 1.2f, 1.0f, 0.6f, 1.0f, 0.8f, 1.0f, 1.2f, 1.2f, 0.8f, 1.0f};
//            portTable.setWidths(columnWidths);
//            // 去掉表格外边框
//            portTable.getDefaultCell().setBorder(Rectangle.NO_BORDER);
//            // 设置表格间距
//            portTable.setSpacingBefore(10);
//            portTable.setSpacingAfter(10);
//            // 添加表头
//            portTable.addCell(createCell("状态", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("名称", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("Alias", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("Index", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("NetMask", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("Type", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("adminstaus", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("name", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("Descr", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("Speed", boldFont, Element.ALIGN_CENTER));
//            portTable.addCell(createCell("Address", boldFont, Element.ALIGN_CENTER));
//            if (!lineMonitoringReportPorts.isEmpty()) {
//                // 添加端口数据
//                for (LineMonitoringReportPort port : lineMonitoringReportPorts) {
//                    portTable.addCell(createCell(port.getRunningState() != null ? port.getRunningState() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getName() != null ? port.getName() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getAlias() != null ? port.getAlias() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getIndex() != null ? port.getIndex() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getNetmask() != null ? port.getNetmask() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getType() != null ? port.getType() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getAdminstaus() != null ? port.getAdminstaus() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getName() != null ? port.getName() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getDescr() != null ? port.getDescr() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getSpeed() != null ? port.getSpeed() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                    portTable.addCell(createCell(port.getAddress() != null ? port.getAddress() : "-", tableContentSmallFont, Element.ALIGN_CENTER));
//                }
//
//                // 添加表格到文档
//                document.add(portTable);
//            } else {
//                document.add(new Paragraph("无端口数据", normalFont));
//            }
//            document.add(Chunk.NEWLINE);
//            document.add(Chunk.NEWLINE);
//            // 关闭文档
//            document.close();
//            writer.close();
//            logger.debug("成功关闭PDF文档和写入器");
//
//            // 验证生成的文件
//            File pdfFile = new File(pdfFilePath);
//            if (pdfFile.exists() && pdfFile.length() > 0) {
//                logger.info("成功生成PDF文件: {}, 文件大小: {}", pdfFilePath, formatFileSize(pdfFile.length()));
//                return pdfFilePath;
//            } else {
//                logger.error("生成的PDF文件不存在或大小为0: {}", pdfFilePath);
//                return null;
//            }
             return null;
//        } catch (Exception e) {
//            logger.error("生成PDF文件失败: {}", fileName, e);
//            return null;
//        }
    }

//    /**
//     * 创建PDF表格单元格
//     */
//    /**
//     * 创建PDF表格单元格
//     */
//    private PdfPCell createCell(String content, Font font, int alignment) {
//        PdfPCell cell = new PdfPCell(new Phrase(content, font));
//        cell.setHorizontalAlignment(alignment);
//        cell.setPadding(5);
//        // 设置内边框颜色为灰色
//        BaseColor borderColor = new BaseColor(180, 180, 180);
//        cell.setBorderColor(borderColor);
//
//        // 去掉所有的竖向边框，只保留横向边框
//        cell.setBorder(Rectangle.BOTTOM);
//        cell.setBorderWidthBottom(0.5f);
//
//        return cell;
//    }

    /**
     * 格式化浮点数
     */
    private String formatDouble(Double value) {
        if (value == null) {
            return "0.00";
        }
        return String.format("%.2f", value);
    }
}
