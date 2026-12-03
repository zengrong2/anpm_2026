package com.wdkj.plugs.messageservemail.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.messageservemail.dao.ChatMsgDao;
import com.wdkj.plugs.messageservemail.service.IServeChatMsgService;
import com.wdkj.plugs.model.po.ServeChat;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.string.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import jakarta.annotation.Resource;
import java.util.List;


/**
 * @class: DingDingServiceImpl
 * @description: 钉钉服务逻辑实现
 * @author: lh
 * @create: 2023-02-08 14:37
 **/

@Service
public class ChatMsgServiceImpl implements IServeChatMsgService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private ChatMsgDao chatMsgDao;

    @Resource
    private ISecretKeyService secretKeyService;

    @Override
    public PageList<ServeChat> list(List<Integer> orgIds, Integer creatorId, String keyWords, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return chatMsgDao.list(orgIds, creatorId, keyWords, pageBounds);
    }

    @Override
    public int save(ServeChat serveChat) throws Exception {

        //数据校验
        validatedData(serveChat);

        // 加密
        serveChat.setCorpSecret(secretKeyService.enAnddeByServer(serveChat.getCorpSecret(), 1));

        //数据添加
        return chatMsgDao.addServeChatMsg(serveChat);
    }

    @Override
    public int update(ServeChat serveChat) throws Exception {

        ServeChat serveChatMsgById = chatMsgDao.getServeChatMsgById(serveChat.getId());
        if (serveChatMsgById == null) {
            throw new ParamException(localeMessage.getMessage("messageServemail.TDHBD"));
        }

        serveChat.setId(serveChatMsgById.getId());

        //数据校验
        validatedData(serveChat);

        serveChat.setCorpSecret(secretKeyService.enAnddeByServer(serveChat.getCorpSecret(), 1));

        //数据添加
        return chatMsgDao.update(serveChat);
    }

    @Override
    public int delete(Integer[] ids) {
        return chatMsgDao.delete(ids);
    }

    @Override
    public ServeChat getServeChat(Integer id) {
        return chatMsgDao.getServeChatMsgById(id);
    }


    /**
     * 数据校验
     *
     * @param serveChat
     */
    private void validatedData(ServeChat serveChat) throws ServiceException {

        String corpSecret = secretKeyService.getRealValueByWeb(serveChat.getCorpSecret());

        if (serveChat.getOrgId() == null) {
            throw new ParamException(localeMessage.getMessage("messageServemail.orgIdCannotBe"));
        }
        if (serveChat.getAgentId() == null) {
            throw new ParamException(localeMessage.getMessage("messageServemail.agentIdCannot"));
        }
        if (StringUtils.isEmpty(serveChat.getCorpId())) {
            throw new ParamException(localeMessage.getMessage("messageServemail.corpIdCannot"));
        }
        if (StringUtils.isEmpty(corpSecret)) {
            throw new ParamException(localeMessage.getMessage("messageServemail.corpSecret"));
        }
        // 还原成 解密后的值
        serveChat.setCorpSecret(corpSecret);

        // 手机号
        if (org.apache.commons.lang3.StringUtils.isNotBlank(serveChat.getTestPhone())) {
            String testPhone = secretKeyService.getRealValueByWeb(serveChat.getTestPhone());
            if (!CheckUtil.checkEasyPhone(testPhone)) {
                throw new ServiceException(localeMessage.getMessage("user.PEAVPN"));
            }
            // 还原成 解密后的值
            serveChat.setTestPhone(testPhone);
        }
        if (serveChat.getId() == null) {
            //新增
            List<ServeChat> ddList = chatMsgDao.getServeChatMsgByOrOrgId(serveChat.getOrgId());
            if (ddList.size() > 0) {
                throw new ParamException(localeMessage.getMessage("messageServemail.CHAT"));
            }
        }
    }
}
