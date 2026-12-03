package com.wdkj.plugs.biziprport.service.impl;

import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import com.wdkj.plugs.biziprport.dao.IBizIPRPortDao;
import com.wdkj.plugs.biziprport.service.IBizIPRPortService;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.po.BizIpRPort;

@Service
public class BizIPRPortServiceImpl implements IBizIPRPortService
{
	protected static final Logger logger = LoggerFactory.getLogger(BizIPRPortServiceImpl.class);

	@Autowired
	private IBizIPRPortDao bizIPRPortDao;

	@Override
	public Result<?> saveOrupdate(BizIpRPort bizIpRPort, User user)
	{
		BizIpRPort bean=bizIPRPortDao.findByIpAndOrgId(bizIpRPort.getIp(),bizIpRPort.getOrgId());
		if(bean==null) 
		{
			bizIPRPortDao.save(bizIpRPort);
		}else
		{
			bizIPRPortDao.update(bizIpRPort);
		}
		return new Result<>();
	}
	
	@Override
	public List<BizIpRPort> query(BizIPRPortQuery query)
	{
		return bizIPRPortDao.query(query);
	}

}
