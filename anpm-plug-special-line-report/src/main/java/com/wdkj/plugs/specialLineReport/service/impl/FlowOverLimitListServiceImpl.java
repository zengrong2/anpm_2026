package com.wdkj.plugs.specialLineReport.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.vo.SpecialLineReportVo;
import com.wdkj.plugs.specialLineReport.dao.click.SpecialLineReportClickDao;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
import com.wdkj.plugs.specialLineReport.service.IAddSnmpAlarmService;
import com.wdkj.plugs.specialLineReport.service.IFlowOverLimitListService;
import com.wdkj.plugs.specialLineReport.utils.FileDownloadUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import jakarta.servlet.http.HttpServletResponse;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;

/**
 * @author zengrong
 * @date 2022/5/25
 * 新增SNMP告警
 */
@Service
public class FlowOverLimitListServiceImpl implements IFlowOverLimitListService {

    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(FlowOverLimitListServiceImpl.class);

    @Autowired
    private SpecialLineReportDao specialLineReportDao;
    @Autowired
    private SpecialLineReportClickDao specialLineReportClickDao;


    @Autowired
    public IOrgQueryService orgQueryService;

    @Value("${anpm.specialLineReport-path:/web/specialLineReport/}")
    public String specialLineReportPath = "";
    public String categorizePath = "flowOverLimitList";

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
