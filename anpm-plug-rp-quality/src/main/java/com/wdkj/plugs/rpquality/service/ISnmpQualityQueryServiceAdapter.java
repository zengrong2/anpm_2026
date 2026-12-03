package com.wdkj.plugs.rpquality.service;

import com.wdkj.plugs.model.bo.SnmpQualityQuery;

public interface ISnmpQualityQueryServiceAdapter {

    void execQuery(SnmpQualityQuery snmpQualityQuery);
}
