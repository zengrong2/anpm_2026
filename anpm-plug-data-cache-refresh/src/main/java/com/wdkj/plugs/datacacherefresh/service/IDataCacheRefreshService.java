package com.wdkj.plugs.datacacherefresh.service;

import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;

import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/5/20
 */
public interface IDataCacheRefreshService {

    Map<String, NodeIpDeviceName> batchQueryVirtualHostNode();

}
