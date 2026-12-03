package com.wdkj.plugs.message.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.message.dao.MessageMapper;
import com.wdkj.plugs.message.service.IMessageService;
import com.wdkj.plugs.model.bo.MessageQuery;
import com.wdkj.plugs.model.po.MessagePo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DelimitEnum;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.ObjectUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.COMMA;


@Service
public class MessageServiceImpl implements IMessageService {
    @Autowired
    private MessageMapper messageMapper;

    @Override
    public PageList<MessagePo> list(User user, MessageQuery messageQuery) {

        PageList<MessagePo> pageList = null;

        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
//			} else if (Role.AUTH_PERM_ORG == roleRange) {
//				orgIds = new ArrayList<>();
//				orgIds.add(user.getOrgId());
            } else {
                creatorId = user.getId();
            }
        }
        PageBounds pageBounds = new PageBounds(messageQuery.getPageNo(), messageQuery.getPageSize());
        pageList = messageMapper.queryByPage(orgIds, creatorId, messageQuery, pageBounds);
        return pageList;
    }

    @Override
    public Map<String, Object> listMapPage(User user, MessageQuery messageQuery) {

        Map<String, Object> listPages = new HashMap<>(12);
        listPages.put("total", 0);
        listPages.put("size", messageQuery.getPageSize());
        listPages.put("pages", messageQuery.getPageNo());
        listPages.put("current", messageQuery.getPageNo());
        listPages.put("records", new ArrayList<>());

        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
//			} else if (Role.AUTH_PERM_ORG == roleRange) {
//				orgIds = new ArrayList<>();
//				orgIds.add(user.getOrgId());
            } else {
                creatorId = user.getId();
            }
        }
        if (Objects.nonNull(messageQuery.getFaultType())) {
           if(FaultTypeEnum.DEVICE_PORT_STATUS_ALARM.code() == messageQuery.getFaultType()){
                //端口监控包含设备端口状态监控和设备端口工作模式
                messageQuery.setFaultTypes(Lists.newArrayList(FaultTypeEnum.DEVICE_PORT_STATUS_ALARM.code(), FaultTypeEnum.DEVICE_PORT_WORKING_MODE_ALARM.code()));
                messageQuery.setFaultType(null);
            }
        }
        Integer pageStart = (messageQuery.getPageNo() - 1) * messageQuery.getPageSize();//开始条目
        Integer pageSize = messageQuery.getPageSize();//分页数量
        long totalNum = messageMapper.queryByMapPageTotalNum(orgIds, creatorId, messageQuery);
        List<MessagePo> listMapPage = messageMapper.queryByMapPage(orgIds, creatorId, messageQuery, pageSize, pageStart);
        for (MessagePo messagePo : listMapPage) {
            if (null != messagePo.getCreateTime()) {
                messagePo.setCreateTimeStr(DateUtil.getTimeStr(messagePo.getCreateTime()));
            }
            messagePo.setFaultDelimit(ObjectUtils.isEmpty(messagePo.getFaultDelimit()) ? null : DelimitEnum.lable(Integer.parseInt(messagePo.getFaultDelimit())));
        }
        listPages.put("total", totalNum);
        listPages.put("records", listMapPage);
        return listPages;
    }

    @Override
    public Result<?> delete(String ids) {
        List<Integer> idList = ListUtils.StringToList(ids);
        StringBuilder deleteIdsSB = new StringBuilder();
        for (int i = 0; i < idList.size(); i++) {
            MessagePo messagePo = messageMapper.selectByPrimaryKey(idList.get(i));
            if (messagePo == null) {
                deleteIdsSB.append(idList.get(i)).append(",");
            }
        }
        messageMapper.delete(idList);
        String deleteIds = deleteIdsSB.toString();
        if (deleteIds.endsWith(COMMA)) deleteIds = deleteIds.substring(0, deleteIds.length() - 1);
//		return new Result<>(MessageEnum.SUCCESS, StringUtils.isNotEmpty(deleteIds) ? "id[" + deleteIds + "]已不存在，其余数据删除成功":"删除成功");
        LogContent data = new LogContent();
        data.setId(ids);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public void resend(String id) {
        messageMapper.resend(id);
    }

    @Override
    public MessagePo getById(Integer id) {

        return messageMapper.selectByPrimaryKey(id);
    }

}
