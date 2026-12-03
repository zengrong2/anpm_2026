package com.wdkj.plugs.message.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.MessageQuery;
import com.wdkj.plugs.model.po.MessagePo;

import java.util.Map;

public interface IMessageService {

	/**
	 * : 获取列表
	 * 
	 * @return
	 */
	PageList<MessagePo>  list(User user, MessageQuery messageQuery);

	/**
	 * 删除
	 * 
	 * @param ids
	 */
	Result<?> delete(String ids);

	void resend(String id);

    MessagePo getById(Integer id);

	Map<String, Object> listMapPage(User user, MessageQuery messageQuery);
}
