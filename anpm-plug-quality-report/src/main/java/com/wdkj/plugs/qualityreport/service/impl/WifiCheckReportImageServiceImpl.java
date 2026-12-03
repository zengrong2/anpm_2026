package com.wdkj.plugs.qualityreport.service.impl;

import com.wdkj.plugs.model.po.WifiCheckReportImagePO;
import com.wdkj.plugs.qualityreport.dao.mysql.WifiCheckReportImageMapper;
import com.wdkj.plugs.qualityreport.service.IWifiCheckReportImageService;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.Objects;

/**
 * wifi检测报告图片记录 服务实现类
 *
 * @author 郑兴泉
 * @since 2022-05-30
 */
@Service
public class WifiCheckReportImageServiceImpl implements IWifiCheckReportImageService {

    @Resource
    private WifiCheckReportImageMapper wifiCheckReportImageMapper;

    @Override
    public WifiCheckReportImagePO getInfoById(Integer id) {
        WifiCheckReportImagePO po = wifiCheckReportImageMapper.selectByPrimaryKey(id);
        if (Objects.isNull(po)) {
            return null;
        }
        return po;
    }

    @Override
    public WifiCheckReportImagePO getInfoByFileName(String fileName) {
        WifiCheckReportImagePO po = wifiCheckReportImageMapper.selectByPrimaryByFileName(fileName);
        if (Objects.isNull(po)) {
            return null;
        }
        return po;
    }
}
