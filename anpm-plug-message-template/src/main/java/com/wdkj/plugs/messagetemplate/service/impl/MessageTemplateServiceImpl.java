package com.wdkj.plugs.messagetemplate.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.messagetemplate.dao.MessageTemplateMapper;
import com.wdkj.plugs.messagetemplate.service.IMessageTemplateService;
import com.wdkj.plugs.model.bo.MessageTemplateQuery;
import com.wdkj.plugs.model.po.InternationalizationControl;
import com.wdkj.plugs.model.po.MessageTemplatePo;
import com.wdkj.plugs.model.vo.MessageTemplateVO;
import com.wdkj.plugs.model.vo.MessageTemplateVarliableVO;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

/**
 * 消息模板业务接口实现
 *
 * @author WuJuncheng
 * @date 2021/07/19
 */
@Service
public class MessageTemplateServiceImpl implements IMessageTemplateService {
	@Autowired
	private LocaleMessage localeMessage;
    @Autowired
    private MessageTemplateMapper messageTemplateMapper;

    @Autowired
    private InternationalizationControlService internationalizationControlService;

    @Override
//    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.MESSAGE_TEMPLATE)
    public PageList<MessageTemplateVO> listMessageTemplate(User user, MessageTemplateQuery messageTemplateQuery) {
        int roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                // 权限为所有或组织时，查询所有子组织（部门）数据
                List<Integer> orgIds = user.getOrg().getChildrenIds();
                messageTemplateQuery.setOrgIds(orgIds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                // 权限为自身时，只查询当前用户数据
                messageTemplateQuery.setUserId(user.getId());
            }
        }
        if (messageTemplateQuery.getKeyword() != null) {
            messageTemplateQuery.setKeyword(messageTemplateQuery.getKeyword().trim());
        }
        PageBounds pageBounds = new PageBounds(messageTemplateQuery.getPageNo(), messageTemplateQuery.getPageSize());
        // 根据浏览器的语言切换
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        messageTemplateQuery.setLanguageType(0);
        if(LanguageEnum.ENGLISH.equals(localeEnum)){
            messageTemplateQuery.setLanguageType(1);
        }
//        InternationalizationControl internationalizationControl = internationalizationControlService.selectByPrimaryKey("default_language");
//        messageTemplateQuery.setLanguageType(0);
//        if(null != internationalizationControl && "1".equals(internationalizationControl.getValue())){
//            messageTemplateQuery.setLanguageType(1);
//        }
        return messageTemplateMapper.selectBySelective(messageTemplateQuery, pageBounds);
    }

    @Override
    public MessageTemplateVO getMessageTemplateInfo(Integer id) {
        MessageTemplatePo messageTemplatePo = messageTemplateMapper.selectByPrimaryKey(id);
        if (messageTemplatePo == null) {
            return null;
        }
        MessageTemplateVO messageTemplateVo = new MessageTemplateVO();
        BeanUtils.copyProperties(messageTemplatePo, messageTemplateVo);
        return messageTemplateVo;
    }

    @Override
    public int add(User user, MessageTemplateVO messageTemplate) {
        InternationalizationControl internationalizationControl = internationalizationControlService.selectByPrimaryKey("default_language");
        MessageTemplatePo messageTemplatePo = new MessageTemplatePo();
        BeanUtils.copyProperties(messageTemplate, messageTemplatePo);
        Integer operatorId = user.getId();
        Date operatorTime = new Date();
        messageTemplatePo.setOrgId(user.getOrgId());
        messageTemplatePo.setCreatorId(operatorId);
        messageTemplatePo.setCreateTime(operatorTime);
        messageTemplatePo.setUpdateId(operatorId);
        messageTemplatePo.setUpdateTime(operatorTime);
        messageTemplatePo.setStatus(0);
        messageTemplatePo.setLanguageType(0);
        if(null != internationalizationControl && "1".equals(internationalizationControl.getValue())){
            messageTemplatePo.setLanguageType(1);
        }
        return messageTemplateMapper.insert(messageTemplatePo);
    }

    @Override
    public int update(User user, MessageTemplateVO messageTemplate) {
        MessageTemplatePo messageTemplatePo = new MessageTemplatePo();
        BeanUtils.copyProperties(messageTemplate, messageTemplatePo);
        Integer operatorId = user.getId();
        Date operatorTime = new Date();
        messageTemplatePo.setUpdateId(operatorId);
        messageTemplatePo.setUpdateTime(operatorTime);
        return messageTemplateMapper.updateByPrimaryKey(messageTemplatePo);
    }

    @Override
    public int delete(List<Integer> ids) {
        return messageTemplateMapper.deleteByPrimaryKey(ids);
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.MESSAGE_TEMPLATE_VARIABLE)
    public List<MessageTemplateVarliableVO> variables(Integer type) {
        return messageTemplateMapper.selectVariables(type);
    }

    @Override
    public boolean exist(User user, MessageTemplateQuery messageTemplateQuery) {
        PageBounds pageBounds = new PageBounds(1, 1);
        List<Integer> orgIds = new ArrayList<>();
        messageTemplateQuery.setOrgIds(orgIds);
        if (messageTemplateQuery.getOrgId() == null) {
            orgIds.add(user.getOrgId());
        } else {
            orgIds.add(messageTemplateQuery.getOrgId());
        }

        PageList<MessageTemplateVO> messageTemplateList = messageTemplateMapper.selectBySelective(messageTemplateQuery, pageBounds);
        return !CollectionUtils.isEmpty(messageTemplateList);
    }

    @Override
    public boolean checkName(User user, MessageTemplateQuery messageTemplateQuery) {
        if (messageTemplateQuery.getOrgId() == null) {
            messageTemplateQuery.setOrgId(user.getOrgId());
        }
        int count = messageTemplateMapper.checkName(messageTemplateQuery);
        return count > 0;
    }

    @Override
    public boolean isSystemTemplate(List<Integer> ids) throws Exception {
        MessageTemplateVO messageTemplateInfo;
        for (Integer id : ids) {
            messageTemplateInfo = this.getMessageTemplateInfo(id);
            if (messageTemplateInfo == null) {
                throw new ServiceException(localeMessage.getMessage("messageTemplate.TDDNE"));
            }
            Integer isBuiltin = messageTemplateInfo.getIsBuiltin();
            if (isBuiltin != null && isBuiltin == 1) {
                return true;
            }
        }

        return false;
    }
}
