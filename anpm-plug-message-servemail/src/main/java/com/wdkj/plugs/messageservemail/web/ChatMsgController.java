package com.wdkj.plugs.messageservemail.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.messageservemail.service.IServeChatMsgService;
import com.wdkj.plugs.model.po.ServeChat;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.wechat.EnterpriseWechatUtils;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * @class: DingDingController
 * @description: 企业微信服务
 * @author: lh
 * @create: 2023-02-08 11:04
 **/


@RestController
@RequestMapping("/serverChat")

public class ChatMsgController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(ChatMsgController.class);

    @Autowired
    private HttpServletRequest request;

    @Autowired
    private IServeChatMsgService chatMsgService;

    @Resource
    public IOrgQueryService orgQueryService;


    @Resource
    private ISecretKeyService secretKeyService;

    @PostMapping("/list")
    
    public Result<?> list(Integer pageNo, Integer pageSize, String orgId, String keyWords) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }

        try {

            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else {
                    creatorId = user.getId();
                }
            }
            if (orgId != null && !"".equals(orgId)) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(Integer.parseInt(orgId), user);
            }

            PageList<ServeChat> list = chatMsgService.list(orgIds, creatorId, keyWords, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("dingding-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/add")
    
    public Result<?> save(ServeChat serveChat) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getId() != null) {
            serveChat.setCreatorId(user.getId());
        }
        try {
            int save = chatMsgService.save(serveChat);
            if (save > 0) {
                LogContent data = new LogContent();
                data.setId(serveChat.getId() != null ? String.valueOf(serveChat.getId()) : "");
                data.setName(serveChat.getName());
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (Exception e) {
            logger.error("serverChat-add error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/update")
    
    public Result<?> update(ServeChat serveChat) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try {
            int update = chatMsgService.update(serveChat);
            if (update > 0) {
                LogContent data = new LogContent();
                data.setId(serveChat.getId() != null ? String.valueOf(serveChat.getId()) : "");
                data.setName(serveChat.getName());
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (Exception e) {
            logger.error("serverChat-update{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getServeDingDing")
    
    public Result<?> getServeDingDing(Integer id) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        if (id == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.ParameterError"));
        }
        return new Result<>(MessageEnum.SUCCESS, chatMsgService.getServeChat(id));
    }

    @PostMapping("/delete")
    
    public Result<?> delete(Integer[] ids) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        if (ids == null || ids.length == 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PSTDTBD"));
        }

        int delete = chatMsgService.delete(ids);
        LogContent data = new LogContent();
        data.setId(ids.toString());
        if (delete > 0) {
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        }

        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/testPhone")
    
    public Result<?> testPhone(ServeChat vo) throws Exception {


        try {
            if (StringUtils.isEmpty(vo.getTestPhone())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.TMPNCBE"));
            }
            String testPhone = secretKeyService.getRealValueByWeb(vo.getTestPhone());

            Boolean phone = CheckUtil.validatedPhone(testPhone);
            if (!phone) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.TTMNII"));
            }
            if (Objects.isNull(vo.getAgentId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.agentIdCannot"));
            }
            if (StringUtils.isEmpty(vo.getCorpId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.corpIdNotEmpty"));
            }
            if (StringUtils.isEmpty(vo.getCorpSecret())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.corpSecretNotEmpty"));
            }

            String corpSecret = secretKeyService.getRealValueByWeb(vo.getCorpSecret());
            //发送消息通知
            String text = localeMessage.getMessage("messageServemail.EWTEST") + DateUtil.formatTime(new Date(), DateUtil.YYYYMMDDHHMMSS);
            com.wdkj.plugs.bean.Result<?> result = EnterpriseWechatUtils.sendChatMsg(vo.getAgentId(), vo.getCorpId(), corpSecret, testPhone, text);
            Result res = new Result<>();
            res.setCode(result.getCode());
            res.setData(result.getData());
            res.setMsg(result.getMsg());
            res.setInfo(result.getInfo());
            return res;
        } catch (Exception e) {
            logger.error("serverChat-testPhone error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
