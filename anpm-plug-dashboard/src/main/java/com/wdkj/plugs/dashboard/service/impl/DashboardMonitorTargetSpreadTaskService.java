package com.wdkj.plugs.dashboard.service.impl;

import com.wdkj.plugs.core.resttemplate.AbstractCustomRestTemplate;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.enu.TrendUrlEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/11
 * 描述：
 */
@Component
public class DashboardMonitorTargetSpreadTaskService extends AbstractCustomRestTemplate<NodeIpDeviceName> {

    protected static final Logger logger = LoggerFactory.getLogger(DashboardMonitorTargetSpreadTaskService.class);

    public Map<String, NodeIpDeviceName> findDestIpDeviceName(Object queryParam) {
        String url = TrendUrlEnum.FIND_DEST_IP_DEVICE_NAME_URL.getUrl();
        return postMapReq(queryParam, url);
    }

    public List<NodeIpDeviceName> queryTaskDestIpName(Object queryParam) {
        return batchPost(queryParam, TrendUrlEnum.BATCH_QUERY_TASK_DEST_IP_NAME_URL.getUrl());
    }

    public List<NodeIpDeviceName> findTaskDestIpNameByTaskId(Object queryParam) {
        return batchPost(queryParam, TrendUrlEnum.QUERY_TASK_DEST_IP_NAME_URL.getUrl());
    }





}