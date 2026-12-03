package com.wdkj.plugs.biziprport.service;

import java.util.List;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.po.BizIpRPort;

public interface IBizIPRPortService {

	Result<?> saveOrupdate(BizIpRPort bizIpRPort, User user);

	public List<BizIpRPort> query(BizIPRPortQuery query);
}
