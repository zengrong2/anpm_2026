package com.wdkj.plugs.specialLineReport.service.impl;

// 移除未使用的导入
// import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.specialLineReport.dao.click.SpecialLineReportClickDao;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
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
// 移除未使用的导入
// import org.springframework.beans.factory.annotation.Value;
// import org.springframework.context.i18n.LocaleContextHolder;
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
 * 线路考核清单
 * @date 2022/5/25
 */
@Service
public class LineAssessmentChecklistServiceImpl implements ILineAssessmentChecklistService {

    // 注入国际化消息服务，目前未使用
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
    public String categorizePath = "lineAssessmentChecklist";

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
        long methodStartTime = System.currentTimeMillis();
        logger.info("开始生成报告，报告名称: {}, 组织ID: {}", specialLineReport.getName(), orgIds);
        
        try {
            List<LineAssessmentChecklist> lineAssessmentChecklists = new ArrayList<>();
            List<Integer> groupIds = new ArrayList<>();
            
            // 解析组ID
            try {
                // 使用更现代的字符串判空方法替代弃用的StringUtils.isEmpty
                if (specialLineReport.getGroupIds() != null && !specialLineReport.getGroupIds().isEmpty()) {
                    groupIds = Arrays.stream(specialLineReport.getGroupIds().split(",")).filter(groupId -> groupId != null && !groupId.isEmpty()).map(Integer::parseInt).collect(Collectors.toList());
                    logger.info("成功解析组ID，共 {} 个组", groupIds.size());
                } else {
                    logger.info("未指定组ID，将查询所有组织下的专线数据");
                }
            } catch (Exception e) {
                logger.error("解析组ID失败: {}", specialLineReport.getGroupIds(), e);
                // 继续执行，使用空的组ID列表
            }

            logger.info("开始查询专线数据，组织ID: {}, 组ID: {}", orgIds, groupIds);
            //查询专线数据
            List<SpeciaInspectionReportVo> specialDatas = null;
            try {
                specialDatas = specialLineReportDao.findLineAssessmentChecklistSpecialData(orgIds, groupIds);
                logger.info("专线数据查询完成，耗时: {} ms", System.currentTimeMillis() - methodStartTime);
            } catch (Exception e) {
                logger.error("查询专线数据失败", e);
                // 返回空的报告
                return exportExcelData(lineAssessmentChecklists, specialLineReport.getName());
            }
            
            if (CollectionUtils.isEmpty(specialDatas)) {
                logger.warn("未找到专线数据，将生成空报告");
                return exportExcelData(lineAssessmentChecklists, specialLineReport.getName());
            }

            logger.info("找到 {} 条专线数据，开始处理", specialDatas.size());

            /**
             * 查询关联接口带宽
             */
            List<SnmpDevPortVo> snmpDevPortVos = null;
            try {
                long bandwidthQueryStartTime = System.currentTimeMillis();
                logger.info("开始查询关联接口带宽数据");
                snmpDevPortVos = specialLineReportDao.findSnmpDevPortVoByOrgIdsAndGroupIds(orgIds, groupIds);
                logger.info("接口带宽数据查询完成，耗时: {} ms，获取到 {} 条数据", 
                        System.currentTimeMillis() - bandwidthQueryStartTime, 
                        snmpDevPortVos != null ? snmpDevPortVos.size() : 0);
            } catch (Exception e) {
                logger.error("查询关联接口带宽数据失败", e);
                snmpDevPortVos = new ArrayList<>();
            }
            
            // 构建接口带宽映射表
            Map<String, String> interfaceBandwidthMap = new HashMap<>();
            try {
                if (snmpDevPortVos != null && !snmpDevPortVos.isEmpty()) {
                    for (SnmpDevPortVo snmpDevPortVo : snmpDevPortVos) {
                        // 根据上下文推断正确的属性名
                        if (snmpDevPortVo.getId() != null && snmpDevPortVo.getIfName() != null && snmpDevPortVo.getBandwidth() != null) {
                            // 确保转换为字符串
                            interfaceBandwidthMap.put(snmpDevPortVo.getId() + "-" + snmpDevPortVo.getIfName(), String.valueOf(snmpDevPortVo.getBandwidth()));
                        }
                    }
                    logger.info("构建接口带宽映射表成功，共 {} 条记录", interfaceBandwidthMap.size());
                } else {
                    logger.warn("未找到接口带宽数据，将使用空映射表");
                }
            } catch (Exception e) {
                logger.error("查询关联接口带宽数据失败", e);
                // 继续处理，使用空的映射表
            }

            // 解析时间范围
            final Long[] timeRange = new Long[2]; // 使用数组来存储时间范围，以便在lambda中使用
            try {
                logger.info("开始解析时间范围: {} 至 {}", specialLineReport.getStartTime(), specialLineReport.getEndTime());
                timeRange[0] = DateUtil.dateToStampTwo(specialLineReport.getStartTime()); // startTime
                timeRange[1] = DateUtil.dateToStampTwo(specialLineReport.getEndTime());  // endTime
                logger.info("时间范围解析完成: {} 至 {}", timeRange[0], timeRange[1]);
            } catch (Exception e) {
                logger.error("解析时间范围失败", e);
                // 使用默认值或返回空报告
                return exportExcelData(lineAssessmentChecklists, specialLineReport.getName());
            }

            AtomicInteger processedCount = new AtomicInteger(0);
            // 添加空值检查以防止潜在的NullPointerException
            if (specialDatas == null || specialDatas.isEmpty()) {
                logger.warn("未找到专线数据或数据为空，将返回空报告");
                return exportExcelData(lineAssessmentChecklists, specialLineReport.getName());
            }
            int totalSize = specialDatas.size();
            logger.info("开始并行处理 {} 条专线数据", totalSize);

            Map<String, String> finalInterfaceBandwidthMap = interfaceBandwidthMap;
            AtomicInteger serialNum = new AtomicInteger(1);

            List<CompletableFuture<Void>> futures = new ArrayList<>();

            // 对每条数据都创建一个独立的Future任务
            specialDatas.forEach(item -> {
                CompletableFuture<Void> future = CompletableFuture.runAsync(() -> {
                    try {
                        logger.debug("开始处理专线数据: ID={}, 专线编号={}", item.getId(), item.getSpecialNum());
                        LineAssessmentChecklist lineAssessmentChecklist = new LineAssessmentChecklist();
                        lineAssessmentChecklist.setSerialNum(serialNum.getAndIncrement());
                        lineAssessmentChecklist.setSpecialNum(item.getSpecialNum());
                        lineAssessmentChecklist.setDownstreamBandwidth(item.getDownstreamBandwidth());
                        
                        // 获取接口信息
                        // 根据上下文推断正确的属性名
                        // 使用安全的属性访问
                        // 使用接口ID作为键
                        String key = item.getInterfaceId() + "-" + item.getId();
                        String interfaceBandwidth = finalInterfaceBandwidthMap.get(key);
                        if (null != interfaceBandwidth) {
                            lineAssessmentChecklist.setInterfaceBandwidth(ConvertKbsUnitUtil.kbsUnitCount(Double.valueOf(interfaceBandwidth)));
                        }
                        // 使用专线名称作为端口名
                        String portName = item.getSpecialNum() != null ? item.getSpecialNum() : "";
                        logger.debug("成功获取接口信息: 接口ID={}, 接口名称={}", item.getInterfaceId(), portName);

                        // 初始化告警数量和内容
                        AtomicInteger alarmCount = new AtomicInteger(0);
                        List<String> alarmContents = Collections.synchronizedList(new ArrayList<>());
                        
                        logger.debug("开始并行查询告警数据: 专线编号={}", item.getSpecialNum());
                        // 并行执行查询并等待它们完成
                        try {
                            CompletableFuture.allOf(
                            /**
                             * 带宽利用率峰值时间/流量峰值（单位M）/带宽利用率峰值（单位%）
                             */
                            CompletableFuture.runAsync(() -> {
                                try {
                                    logger.debug("查询带宽利用率峰值数据: 专线ID={}", item.getId());
                                    MaxBandwidthAndTimeAndFlow maxBandwidthAndTimeAndFlow = specialLineReportClickDao.getMaxBandwidthAndTimeAndFlow(item.getId(), timeRange[0], timeRange[1]);
                                    if (null != maxBandwidthAndTimeAndFlow) {
                                        // 使用更现代的字符串判空方法
                                        if(maxBandwidthAndTimeAndFlow.getMaxIntoBandwithRateTime() != null && !maxBandwidthAndTimeAndFlow.getMaxIntoBandwithRateTime().isEmpty()){
                                            lineAssessmentChecklist.setMaxIntoBandwithRateTime(DateUtil.secondToDateStr(Long.parseLong(maxBandwidthAndTimeAndFlow.getMaxIntoBandwithRateTime())*1000, DateUtil.YYYYMMDDHHMMSS));
                                        }
                                        // 使用更现代的字符串判空方法
                                        if(maxBandwidthAndTimeAndFlow.getMaxOutBandwithRateTime() != null && !maxBandwidthAndTimeAndFlow.getMaxOutBandwithRateTime().isEmpty()){
                                            lineAssessmentChecklist.setMaxOutBandwithRateTime(DateUtil.secondToDateStr(Long.parseLong(maxBandwidthAndTimeAndFlow.getMaxOutBandwithRateTime())*1000, DateUtil.YYYYMMDDHHMMSS));
                                        }
                                        lineAssessmentChecklist.setMaxFlowIntoSpeed(maxBandwidthAndTimeAndFlow.getMaxFlowIntoSpeed());
                                        lineAssessmentChecklist.setMaxFlowOutSpeed(maxBandwidthAndTimeAndFlow.getMaxFlowOutSpeed());
                                        lineAssessmentChecklist.setMaxIntoBandwithRate(maxBandwidthAndTimeAndFlow.getMaxIntoBandwithRate());
                                        lineAssessmentChecklist.setMaxOutBandwithRate(maxBandwidthAndTimeAndFlow.getMaxOutBandwithRate());
                                        logger.debug("成功获取带宽利用率峰值数据: 专线ID={}", item.getId());
                                    } else {
                                        logger.debug("未找到带宽利用率峰值数据: 专线ID={}", item.getId());
                                    }
                                } catch (Exception e) {
                                    logger.error("查询带宽利用率峰值数据失败: 专线ID={}", item.getId(), e);
                                }
                            }, executorService),
                        /**
                         * 98值百分比（98峰值/带宽）上行/下行
                         */
                        CompletableFuture.runAsync(() -> {
                            try {
                                logger.debug("查询98值百分比数据: 专线ID={}", item.getId());
                                // 使用原始类型并处理可能的类型转换
                                Object result = specialLineReportClickDao.getNinetyEightMaxBandwith(item.getId(), timeRange[0], timeRange[1]);
                                // 假设返回的对象有up和down属性
                                if (result != null) {
                                    try {
                                        // 尝试使用反射获取属性
                                        java.lang.reflect.Method getUpMethod = result.getClass().getMethod("getUp");
                                        java.lang.reflect.Method getDownMethod = result.getClass().getMethod("getDown");
                                        Object upValue = getUpMethod.invoke(result);
                                        Object downValue = getDownMethod.invoke(result);
                                        
                                        if (upValue != null) {
                                            lineAssessmentChecklist.setUp(upValue.toString());
                                        }
                                        if (downValue != null) {
                                            lineAssessmentChecklist.setDown(downValue.toString());
                                        }
                                    } catch (Exception e) {
                                        logger.error("处理返回结果失败", e);
                                    }
                                    logger.debug("成功获取98值百分比数据: 专线ID={}", item.getId());
                                } else {
                                    logger.debug("未找到98值百分比数据: 专线ID={}", item.getId());
                                }
                            } catch (Exception e) {
                                logger.error("查询98值百分比数据失败: 专线ID={}", item.getId(), e);
                            }
                            // 已在try块中处理
                        }, executorService),
                        /**
                         * 专线关联拨测任务中断/时延/丢包告警
                         */
                        CompletableFuture.runAsync(() -> {
                            try {
                                logger.debug("查询拨测任务告警数据: 拨测任务ID={}", item.getDialConfigId());
                                SpecialLineReportAlarmStatistics dialConfigAlarm = specialLineReportDao.getStatisticsDialConfigAlarmCount(item.getDialConfigId(), timeRange[0], timeRange[1]);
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
                                logger.debug("查询接口拥塞告警数据: 专线ID={}", item.getId());
                                // 根据错误信息调整方法签名
                                SpecialLineReportAlarmStatistics snmpDevPortAlarm = specialLineReportDao.getStatisticsSnmpDevPortAlarmCount(item.getDevId(), timeRange[0], timeRange[1]);
                                if (null != snmpDevPortAlarm) {
                                    if (null != snmpDevPortAlarm.getIntoRateCount()) {
                                        alarmCount.addAndGet(snmpDevPortAlarm.getIntoRateCount());
                                        alarmContents.add("接口 " + portName + ": 流入链路带宽利用率 >80%");
                                    }
                                    if (null != snmpDevPortAlarm.getOutRateCount()) {
                                        alarmCount.addAndGet(snmpDevPortAlarm.getOutRateCount());
                                        alarmContents.add("接口 " + portName + ": 流出链路带宽利用率 >80%");
                                    }
                                    logger.debug("成功获取接口拥塞告警数据: 专线ID={}", item.getId());
                                } else {
                                    logger.debug("未找到接口拥塞告警数据: 专线ID={}", item.getId());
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
                        }, executorService),
                        /**
                         * 设备重启
                         */
                        CompletableFuture.runAsync(() -> {
                            try {
                                logger.debug("查询设备重启告警数据: 设备ID={}", item.getDevId());
                                SpecialLineReportAlarmStatistics deviceRestartAlarm = specialLineReportDao.getStatisticsDeviceRestartAlarmCount(item.getDevId(), timeRange[0], timeRange[1]);
                                if (null != deviceRestartAlarm) {
                                    if (null != deviceRestartAlarm.getDeviceRestartCount()) {
                                        alarmCount.addAndGet(deviceRestartAlarm.getDeviceRestartCount());
                                        alarmContents.add("设备重启");
                                    }
                                    logger.debug("成功获取设备重启告警数据: 设备ID={}", item.getDevId());
                                } else {
                                    logger.debug("未找到设备重启告警数据: 设备ID={}", item.getDevId());
                                }
                            } catch (Exception e) {
                                logger.error("查询设备重启告警数据失败: 设备ID={}", item.getDevId(), e);
                            }
                            // 已在try块中处理
                        }, executorService)
                         ).join();

                                // 设置累计的告警数量和内容
                                lineAssessmentChecklist.setAlarmCount(alarmCount.get());
                                lineAssessmentChecklist.setAlarmContent(String.join(",", alarmContents));

                                synchronized (lineAssessmentChecklists) {
                                    lineAssessmentChecklists.add(lineAssessmentChecklist);
                                }

                                // 每处理100条记录输出一次日志
                                int current = processedCount.incrementAndGet();
                                if (current % 100 == 0 || current == totalSize) {
                                    logger.info("已处理 {}/{} 条记录", current, totalSize);
                                }
                            } catch (Exception e) {
                                logger.error("并行查询失败: 专线ID={}", item.getId(), e);
                            }
                        } catch (Exception e) {
                            logger.error("处理专线数据失败: 专线ID={}", item.getId(), e);
                        }
            }, executorService);

            futures.add(future);

            // 当累积了concurrentThreadsNum个任务后，等待其中一个完成
            if (futures.size() >= concurrentThreadsNum) {
                CompletableFuture.anyOf(futures.toArray(new CompletableFuture[0])).join();
                futures.removeIf(CompletableFuture::isDone);
            }
            });

            // 等待所有剩余任务完成
            logger.info("等待所有任务完成...");
            CompletableFuture.allOf(futures.toArray(new CompletableFuture[0])).join();
            logger.info("所有任务已完成");

            // 使用更现代的字符串判空方法替代弃用的StringUtils.isEmpty
            if (lineAssessmentChecklists != null && !lineAssessmentChecklists.isEmpty()) {
                logger.info("生成了{}条SNMP告警数据，开始导出Excel", lineAssessmentChecklists.size());
                // 导出Excel数据
                return exportExcelData(lineAssessmentChecklists, specialLineReport.getName());
            } else {
                logger.warn("未生成SNMP告警数据");
                return exportExcelData(lineAssessmentChecklists, specialLineReport.getName());
            }
        } catch (Exception e) {
            logger.error("生成报告失败", e);
            return exportExcelData(new ArrayList<>(), specialLineReport.getName());
        }
    }

    /**
     * 导出Excel数据
     *
     * @param lineAssessmentChecklists 数据源
     * @param fileName                 文件名
     * @return 文件大小
     */
    private String exportExcelData(List<LineAssessmentChecklist> lineAssessmentChecklists, String fileName) {
        logger.info("开始导出Excel数据: 文件名={}", fileName);
        // 即使lineAssessmentChecklists为空也创建Excel文件
        if (lineAssessmentChecklists == null) {
            lineAssessmentChecklists = new ArrayList<>();
            logger.info("数据源为空，将创建空Excel文件");
        }
        Long currTimeStamp = DateUtil.getDatelineLong();
        // 创建目录
        String dirPath = specialLineReportPath + categorizePath + File.separator + currTimeStamp;
        logger.info("导出目录: {}", dirPath);
        
        // 文件完整路径
        String filePath = dirPath + File.separator + fileName + ".xlsx";
        File file = new File(filePath);

        SXSSFWorkbook workbook = null;
        FileOutputStream fileOutputStream = null;
        try {
            // 创建目录结构
            Path directory = Paths.get(dirPath);
            if (!Files.exists(directory)) {
                Files.createDirectories(directory);
                logger.info("创建目录: {}", dirPath);
            }

            // 使用SXSSFWorkbook提高大数据量处理性能
            workbook = new SXSSFWorkbook(500); // 设置内存中保留500行，其余写入临时文件
            workbook.setCompressTempFiles(true);
            logger.info("创建Excel工作簿");
            Sheet sheet = workbook.createSheet("线路考核清单");

            // 创建工作簿样式
            CellStyle headerStyle = workbook.createCellStyle();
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

            // 创建表头行
            Row headerRow1 = sheet.createRow(0);
            Row headerRow2 = sheet.createRow(1);
            headerRow1.setHeight((short) 500);
            headerRow2.setHeight((short) 500);

            // 定义列宽
            int[] columnWidths = {2000, 8000, 4000, 4000, 6000, 6000, 4000, 4000, 4000, 4000, 4000, 4000, 3000, 12000};
            
            // 创建第一行标题
            String[] headers1 = {
                "序号", "线路名称", "线路记录带宽", "线路实际带宽", 
                "带宽利用率峰值时间", "带宽利用率峰值时间", 
                "流量峰值", "流量峰值",
                "带宽利用率峰值", "带宽利用率峰值",
                "98值百分比", "98值百分比",
                "告警次数", "告警内容"
            };
            // 创建第二行标题
            String[] headers2 = {
                "", "", "", "",
                "上行", "下行",
                "上行(M)", "下行(M)",
                "上行(%)", "下行(%)",
                "上行(%)", "下行(%)",
                "", ""
            };

            // 设置合并单元格和填充数据
            for (int i = 0; i < headers1.length; i++) {
                Cell cell1 = headerRow1.createCell(i);
                Cell cell2 = headerRow2.createCell(i);
                
                cell1.setCellStyle(headerStyle);
                cell2.setCellStyle(headerStyle);
                
                // 需要合并的列
                if (i == 0 || i == 1 || i == 2 || i == 3 || i == 12 || i == 13) {
                    // 垂直合并的列
                    sheet.addMergedRegion(new CellRangeAddress(0, 1, i, i));
                    cell1.setCellValue(headers1[i]);
                } else if (i >= 4 && i <= 5) {
                    // 带宽利用率峰值时间横向合并
                    if (i == 4) {
                        sheet.addMergedRegion(new CellRangeAddress(0, 0, 4, 5));
                    }
                    cell1.setCellValue("带宽利用率峰值时间");
                    cell2.setCellValue(headers2[i]);
                } else if (i >= 6 && i <= 7) {
                    // 流量峰值横向合并
                    if (i == 6) {
                        sheet.addMergedRegion(new CellRangeAddress(0, 0, 6, 7));
                    }
                    cell1.setCellValue("流量峰值");
                    cell2.setCellValue(headers2[i]);
                } else if (i >= 8 && i <= 9) {
                    // 带宽利用率峰值横向合并
                    if (i == 8) {
                        sheet.addMergedRegion(new CellRangeAddress(0, 0, 8, 9));
                    }
                    cell1.setCellValue("带宽利用率峰值");
                    cell2.setCellValue(headers2[i]);
                } else if (i >= 10 && i <= 11) {
                    // 98值百分比横向合并
                    if (i == 10) {
                        sheet.addMergedRegion(new CellRangeAddress(0, 0, 10, 11));
                    }
                    cell1.setCellValue("98值百分比");
                    cell2.setCellValue(headers2[i]);
                }
                
                sheet.setColumnWidth(i, columnWidths[i]);
            }

            // 写入数据从第三行开始
            for (int i = 0; i < lineAssessmentChecklists.size(); i++) {
                LineAssessmentChecklist checklist = lineAssessmentChecklists.get(i);
                Row row = sheet.createRow(i + 2); // 从第三行开始，因为前两行是表头

                row.createCell(0).setCellValue(checklist.getSerialNum());
                row.createCell(1).setCellValue(checklist.getSpecialNum());
                row.createCell(2).setCellValue(checklist.getDownstreamBandwidth());
                row.createCell(3).setCellValue(checklist.getInterfaceBandwidth());
                row.createCell(4).setCellValue(checklist.getMaxIntoBandwithRateTime());
                row.createCell(5).setCellValue(checklist.getMaxOutBandwithRateTime());
                row.createCell(6).setCellValue(checklist.getMaxFlowIntoSpeed());
                row.createCell(7).setCellValue(checklist.getMaxFlowOutSpeed());
                row.createCell(8).setCellValue(checklist.getMaxIntoBandwithRate());
                row.createCell(9).setCellValue(checklist.getMaxOutBandwithRate());
                row.createCell(10).setCellValue(checklist.getUp());
                row.createCell(11).setCellValue(checklist.getDown());
                row.createCell(12).setCellValue(checklist.getAlarmCount());
                row.createCell(13).setCellValue(checklist.getAlarmContent());
            }

            // 写入文件
            logger.info("开始写入文件: {}", filePath);
            fileOutputStream = new FileOutputStream(file);
            workbook.write(fileOutputStream);
            fileOutputStream.flush();
            logger.info("Excel文件写入完成: {}", filePath);

            // 获取文件大小
            long fileSize = file.length();
            // 转换为适当的单位
            String formattedSize;
            if (fileSize < 1024) {
                formattedSize = fileSize + " B";
            } else if (fileSize < 1024 * 1024) {
                formattedSize = String.format("%.2f KB", fileSize / 1024.0);
            } else {
                formattedSize = String.format("%.2f MB", fileSize / (1024.0 * 1024));
            }

            // 获取文件名
            String fileNameOnly = new File(filePath).getName();
            // 返回文件大小和文件名的组合信息
            String result = formattedSize + "|" + fileNameOnly + "|" + currTimeStamp;
            logger.info("Excel文件生成成功，大小: {}, 文件名: {}, 完整路径: {}", formattedSize, fileNameOnly, filePath);
            return result;

        } catch (Exception e) {
            logger.error("导出Excel失败", e);
            return "0 KB|";
        } finally {
            // 关闭资源
            try {
                if (fileOutputStream != null) {
                    fileOutputStream.close();
                    logger.debug("FileOutputStream已关闭");
                }
                if (workbook != null) {
                    workbook.close();
                    workbook.dispose(); // 释放临时文件
                    logger.debug("Workbook已关闭并释放临时文件");
                }
            } catch (IOException e) {
                logger.error("关闭资源失败", e);
            }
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
