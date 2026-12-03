package com.wdkj.plugs.netdiscover.service;

import com.wdkj.plugs.model.po.NetDataDiscover;
import com.wdkj.plugs.model.po.SysDataTable;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.device.DeviceType;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/13
 * 描述：
 */
public interface INetDataDiscoverDeviceService {


    DeviceType saveNetDeviceType(NetDataDiscover netDataDiscover);

}
