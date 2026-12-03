package com.wdkj.plugs.probetask.dao;

import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.po.BizIpRPort;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BizIPRPortMappper {

    List<BizIpRPort> query(BizIPRPortQuery query);

    int save(BizIpRPort ipRPort);

    int update(BizIpRPort ipRPort);

    BizIpRPort findByIp(@Param("ip") String ip);

    BizIpRPort findByIpAndOrgId(@Param("ip") String ip, @Param("orgId") Integer orgId);

}
