package com.wdkj.plugs.datacacherefresh.service.impl;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDataCacheRefreshDao;
import com.wdkj.plugs.datacacherefresh.service.IDataCacheRefreshService;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.VirtHostInfoPO;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.constant.BaseConstant;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class DataCacheRefreshServiceImpl implements IDataCacheRefreshService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(DataCacheRefreshServiceImpl.class);

    @Autowired
    private IDataCacheRefreshDao dataCacheRefreshDao;


    @Override
    public Map<String, NodeIpDeviceName> batchQueryVirtualHostNode() {
        List<VirtHostInfoPO> virtHostInfoPOs = dataCacheRefreshDao.queryVirtHostInfoPO();
        if (CollectionUtils.isEmpty(virtHostInfoPOs)) {
            return Collections.EMPTY_MAP;
        }
        List<SysGether> sysGethers = dataCacheRefreshDao.queryGether();
        if (CollectionUtils.isEmpty(sysGethers)) {
            return Collections.EMPTY_MAP;
        }
        Map<String, NodeIpDeviceName> routeIdAndNodeIpDeviceNameMap = new LinkedHashMap<>();//key值是路径id,value值是节点ip信息
        Map<String, List<Integer>> sysGetherCodeAndIpMap = new LinkedHashMap<>();//key值是采集器code+ip,value值是采集器信息
        for (SysGether sysGether : sysGethers) {
            String key = sysGether.getCode() + sysGether.getIp();
            if (null != sysGetherCodeAndIpMap.get(key)) {
                if (!sysGetherCodeAndIpMap.get(key).contains(sysGether.getRouteId())) {
                    sysGetherCodeAndIpMap.get(key).add(sysGether.getRouteId());
                }
            } else {
                List<Integer> routeIds = new ArrayList<>();
                routeIds.add(sysGether.getRouteId());
                sysGetherCodeAndIpMap.put(key, routeIds);
            }
        }
        // 查询全部用缩写的Ip进行查询
        // 这里不能用ip去kile查询，应为会批量查询，效率慢
        // 直接把所有的 ip 查询出来，在程序中进行处理
        for (Map.Entry<String, List<Integer>> entry : sysGetherCodeAndIpMap.entrySet()) {
            String key = entry.getKey();
            List<Integer> routeIds = entry.getValue();
            virhostFor:
            for (VirtHostInfoPO virtHostInfoPO : virtHostInfoPOs) {
                if (StringUtils.isNotBlank(virtHostInfoPO.getGentherCodes())) {
                    String[] gentherCodesArr = virtHostInfoPO.getGentherCodes().split(",");
                    List<String> gentherCodesList = Arrays.asList(gentherCodesArr);
                    for (String code : gentherCodesList) {
                        String ipStr = virtHostInfoPO.getIp();
                        if (StringUtils.isBlank(ipStr)) {
                            continue;
                        }
                        // 用;分隔,一个一个判断
                        String[] ips = StringUtils.split(ipStr, BaseConstant.COMMA);
                        for (String ip : ips) {
                            String codeAndIpKey = code + ip;
                            if (key.equals(codeAndIpKey)) {
                                NodeIpDeviceName nodeIpDeviceName = new NodeIpDeviceName();
                                // 这里的IP，因为雷巡采集上来的数据就是简写形式的IPv6
                                nodeIpDeviceName.setIp(ip);
                                nodeIpDeviceName.setDeviceName(virtHostInfoPO.getVirSwitchNames());
                                nodeIpDeviceName.setDeviceIp(ip);
                                nodeIpDeviceName.setRouteIds(entry.getValue());
                                for (Integer routeId : routeIds) {
                                    routeIdAndNodeIpDeviceNameMap.put(String.valueOf(routeId), nodeIpDeviceName);
                                }
                                break virhostFor;
                            }
                        }
                    }
                }
            }
        }
        return routeIdAndNodeIpDeviceNameMap;
    }

}
