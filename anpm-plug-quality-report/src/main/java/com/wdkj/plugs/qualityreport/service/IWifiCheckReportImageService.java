package com.wdkj.plugs.qualityreport.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.WifiCheckReportImagePO;
import com.wdkj.plugs.model.vo.WifiCheckReportImageVo;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

/**
 * wifi检测报告图片记录 服务类
 *
 * @author 郑兴泉
 * @since 2022-05-30
 */
public interface IWifiCheckReportImageService {

    WifiCheckReportImagePO getInfoById(Integer id);

    WifiCheckReportImagePO getInfoByFileName(String fileName);
}
