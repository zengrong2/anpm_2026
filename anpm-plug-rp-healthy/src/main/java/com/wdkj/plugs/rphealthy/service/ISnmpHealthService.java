package com.wdkj.plugs.rphealthy.service;

import com.wdkj.plugs.model.bo.SnmpHealthQuery;

import java.util.Map;

/**
 * Description:
 * Created by zoujian ON 2020/8/20.
 */
public interface ISnmpHealthService {

    /**
     * 获取snmp报表数据
     * @param snmpHealthQuery
     * @return
     */
    Map<String,Object> getSnmpHealthDataPage(SnmpHealthQuery snmpHealthQuery);
}
