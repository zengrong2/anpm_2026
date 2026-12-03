package com.wdkj.plugs.devicediscover.service;

import com.wdkj.plugs.devicediscover.service.impl.DeviceImportVerifyServiceImpl;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2026/4/17
 * 描述：
 */
public interface DeviceImportVerifyService {

    DeviceImportVerifyServiceImpl.QueryDeviceDTO queryData(List<Integer> orgIds);

}
