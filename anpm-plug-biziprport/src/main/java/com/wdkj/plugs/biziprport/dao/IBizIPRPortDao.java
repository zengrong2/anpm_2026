package com.wdkj.plugs.biziprport.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.po.BizIpRPort;

@Mapper
public interface IBizIPRPortDao
{

	public List<BizIpRPort> query(BizIPRPortQuery query);

	public int save(BizIpRPort ipRPort);
	
	public int update(BizIpRPort ipRPort);
	
	public BizIpRPort findByIp(@Param("ip") String ip);

	public BizIpRPort findByIpAndOrgId(@Param("ip")String ip,@Param("orgId") Integer orgId);

}
