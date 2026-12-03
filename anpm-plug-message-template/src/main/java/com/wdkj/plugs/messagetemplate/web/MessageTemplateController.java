package com.wdkj.plugs.messagetemplate.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.alibaba.fastjson.JSON;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.messagetemplate.service.IMessageTemplateService;
import com.wdkj.plugs.model.bo.MessageTemplateQuery;
import com.wdkj.plugs.model.vo.MessageTemplateVO;
import com.wdkj.plugs.model.vo.MessageTemplateVarliableVO;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * 消息模板控制器
 *
 * @author WuJuncheng
 * @date 2021/07/19
 */
@RestController()
@RequestMapping("/message/template")

public class MessageTemplateController extends MController {
	@Autowired
	private LocaleMessage localeMessage;
    private static final Logger logger = LoggerFactory.getLogger(MessageTemplateController.class);

    @Autowired
    private IMessageTemplateService messageTemplateService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    //    
    
    @PostMapping("/list")
    public Result<?> list(MessageTemplateQuery messageTemplateQuery, HttpServletRequest request) {
        try {
            if (messageTemplateQuery.getPageNo() < 0 || messageTemplateQuery.getPageSize() <= 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (messageTemplateQuery.getOrgId() != null) {
                messageTemplateQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(messageTemplateQuery.getOrgId(), user));
            }
            PageList<MessageTemplateVO> messageTemplates = messageTemplateService.listMessageTemplate(user,
                    messageTemplateQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(messageTemplates, new ArrayList<>(messageTemplates),
                    messageTemplateQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("消息模板-获取消息模板列表出错-> 请求参数[{}]", JSON.toJSONString(messageTemplateQuery), e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    
    @GetMapping("/info/{id}")
    public Result<MessageTemplateVO> getMessageTemplateInfo(@PathVariable("id") Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (id == null || id <= 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            MessageTemplateVO messageTemplateInfo = messageTemplateService.getMessageTemplateInfo(id);
            return new Result<>(MessageEnum.SUCCESS, messageTemplateInfo);
        } catch (Exception e) {
            logger.error("消息模板-获取指定消息模板信息出错-> 请求参数[{}]", id, e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    //    
    
    @PostMapping("/add")
    public Result<?> add(@Validated({ValidationOrder.class}) @ModelAttribute MessageTemplateVO messageTemplate, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            Result result = validateMessageTemplateParam(messageTemplate);
            if (result != null) {
                return result;
            }

            if (messageTemplate.getAlarmType().equals(1)) {
                //表示邮件-消息内容
                if (messageTemplate.getContent().length() > FIGURE_600) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.EMCE6W"));
                }
                //表示邮件-消息标题
                if (messageTemplate.getTitle().length() > FIGURE_600) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.EMTITLE6W"));
                }
            }
            if (messageTemplate.getAlarmType().equals(FIGURE_2)) {
                //表示短信-消息内容
                if (messageTemplate.getContent().length() > FIGURE_100) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.SMCE1C"));
                }
                //表示短信-消息标题
                if (messageTemplate.getTitle().length() > FIGURE_100) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.SMTITLE1C"));
                }
            }

            if (StringUtils.isAnyBlank(messageTemplate.getName(), messageTemplate.getContent())
                    || messageTemplate.getMessageType() == null || messageTemplate.getTemplateType() == null
                    || messageTemplate.getAlarmType() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            messageTemplate.setName(messageTemplate.getName().trim());
            if (StringUtils.isNotEmpty(messageTemplate.getTitle())) {
                messageTemplate.setTitle(messageTemplate.getTitle().trim());
            }
            if (StringUtils.isNotEmpty(messageTemplate.getSender())) {
                messageTemplate.setSender(messageTemplate.getSender().trim());
            }
            if (StringUtils.isNotEmpty(messageTemplate.getRemark())) {
                messageTemplate.setRemark(messageTemplate.getRemark().trim());
            }
            MessageTemplateQuery messageTemplateQuery = new MessageTemplateQuery();
            messageTemplateQuery.setMessageType(messageTemplate.getMessageType());
            messageTemplateQuery.setTemplateType(messageTemplate.getTemplateType());
            messageTemplateQuery.setAlarmType(messageTemplate.getAlarmType());
            messageTemplateQuery.setOrgId(user.getOrgId());
            // 判断是否存在相同类型记录
            boolean isExist = messageTemplateService.exist(user, messageTemplateQuery);
            if (isExist) {
                return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("messageTemplate.TSTAE"));
            }
            int resultCount = messageTemplateService.add(user, messageTemplate);
            LogContent data = new LogContent();
            data.setId(messageTemplate.getId() != null ? String.valueOf(messageTemplate.getId()) : "");
            data.setName(messageTemplate.getName());
            return new Result<>(resultCount > 0 ? MessageEnum.SUCCESS_ADD : MessageEnum.FAIL, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("消息模板-添加消息模板出错-> 请求参数[{}]", JSON.toJSONString(messageTemplate), e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    private Result validateMessageTemplateParam(MessageTemplateVO messageTemplate) {

        String error = CheckParamsUtils.checkString2(messageTemplate.getName(), localeMessage.getMessage("messageTemplate.MessageTemplate"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        error = CheckParamsUtils.checkStringHtml(messageTemplate.getName(), localeMessage.getMessage("messageTemplate.MessageTemplate"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        error = CheckParamsUtils.checkStringSql(messageTemplate.getName(), localeMessage.getMessage("messageTemplate.MessageTemplate"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        if (StringUtils.isNotBlank(messageTemplate.getTitle())) {

            error = CheckParamsUtils.checkString2(messageTemplate.getTitle(), localeMessage.getMessage("messageTemplate.MessageTitle"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            error = CheckParamsUtils.checkStringHtml(messageTemplate.getTitle(), localeMessage.getMessage("messageTemplate.MessageTitle"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(messageTemplate.getTitle(), localeMessage.getMessage("messageTemplate.MessageTitle"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

        }


//        error = CheckParamsUtils.checkString2(messageTemplate.getContent(), "消息内容");
//        if (StringUtils.isNotBlank(error)) {
//            return new Result<>(MessageEnum.FAIL, error);
//        }

        error = CheckParamsUtils.checkStringHtml(messageTemplate.getContent(), localeMessage.getMessage("messageTemplate.MessageContent"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        error = CheckParamsUtils.checkStringSql(messageTemplate.getContent(), localeMessage.getMessage("messageTemplate.MessageContent"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }


        error = CheckParamsUtils.checkString2(messageTemplate.getRemark(), localeMessage.getMessage("checkoutReport.Remark"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        error = CheckParamsUtils.checkStringHtml(messageTemplate.getRemark(), localeMessage.getMessage("checkoutReport.Remark"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        error = CheckParamsUtils.checkStringSql(messageTemplate.getRemark(), localeMessage.getMessage("checkoutReport.Remark"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        if (StringUtils.isNotBlank(messageTemplate.getSender())) {

            error = CheckParamsUtils.checkString2(messageTemplate.getSender(), localeMessage.getMessage("messageTemplate.sender"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            error = CheckParamsUtils.checkStringHtml(messageTemplate.getSender(), localeMessage.getMessage("messageTemplate.sender"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(messageTemplate.getSender(), localeMessage.getMessage("messageTemplate.sender"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
        }


        return null;
    }

    //    
    
    @PostMapping("/update")
    public Result<?> update(@Validated({ValidationOrder.class, UpdateGroups.class}) @ModelAttribute MessageTemplateVO messageTemplate, HttpServletRequest request) {
        try {
            if (messageTemplate.getId() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            if (messageTemplate.getId() < 0) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("messageTemplate.PETCDI"));
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            Result result = validateMessageTemplateParam(messageTemplate);
            if (result != null) {
                return result;
            }

            if (messageTemplate.getTemplateType().equals(1)) {
                //表示邮件-消息内容
                if (messageTemplate.getContent().length() > FIGURE_600) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.EMCE6W"));
                }
                //表示邮件-消息标题
                if (messageTemplate.getTitle().length() > FIGURE_600) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.EMTITLE6W"));
                }
            }
            if (messageTemplate.getTemplateType().equals(FIGURE_2)) {
                //表示短信-消息内容
                if (messageTemplate.getContent().length() > FIGURE_100) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.SMCE1C"));
                }
                //表示短信-消息标题
                if (messageTemplate.getTitle().length() > FIGURE_100) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.SMTITLE1C"));
                }
            }

            if (StringUtils.isAnyBlank(messageTemplate.getName(), messageTemplate.getContent())
                    || messageTemplate.getMessageType() == null || messageTemplate.getTemplateType() == null
                    || messageTemplate.getAlarmType() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            messageTemplate.setName(messageTemplate.getName().trim());
            if (StringUtils.isNotEmpty(messageTemplate.getTitle())) {
                messageTemplate.setTitle(messageTemplate.getTitle().trim());
            }
            if (StringUtils.isNotEmpty(messageTemplate.getSender())) {
                messageTemplate.setSender(messageTemplate.getSender().trim());
            }
            if (StringUtils.isNotEmpty(messageTemplate.getRemark())) {
                messageTemplate.setRemark(messageTemplate.getRemark().trim());
            }
            MessageTemplateQuery messageTemplateQuery = new MessageTemplateQuery();
            messageTemplateQuery.setMessageType(messageTemplate.getMessageType());
            messageTemplateQuery.setTemplateType(messageTemplate.getTemplateType());
            messageTemplateQuery.setAlarmType(messageTemplate.getAlarmType());
            messageTemplateQuery.setOrgId(messageTemplate.getOrgId());
            MessageTemplateVO messageTemplateInfo = messageTemplateService.getMessageTemplateInfo(messageTemplate.getId());
            int resultCount = 0;
            if (messageTemplateInfo != null) {
                // 根据消息类型、模板类型、告警类型及组织ID判断数据跟原记录是否相同
                boolean isSameRecord = Objects.equals(messageTemplate.getMessageType(), messageTemplateInfo.getMessageType())
                        && Objects.equals(messageTemplate.getTemplateType(), messageTemplateInfo.getTemplateType())
                        && Objects.equals(messageTemplate.getAlarmType(), messageTemplateInfo.getAlarmType())
                        && Objects.equals(messageTemplate.getOrgId(), messageTemplateInfo.getOrgId());
                if (!isSameRecord) {
                    // 跟原记录不同，判断是否相同类型的记录
                    boolean isExist = messageTemplateService.exist(user, messageTemplateQuery);
                    if (isExist) {
                        return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("messageTemplate.TSTAE"));
                    }
                }
                resultCount = messageTemplateService.update(user, messageTemplate);
            }
            LogContent data = new LogContent();
            data.setId(messageTemplate.getId() != null ? String.valueOf(messageTemplate.getId()) : "");
            data.setName(messageTemplate.getName());
            return new Result<>(resultCount > 0 ? MessageEnum.SUCCESS_UPDATE : MessageEnum.DATA_IS_DELETE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("消息模板-修改消息模板出错-> 请求参数[{}]", JSON.toJSONString(messageTemplate), e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    //    
    
    
    @PostMapping("/delete")
    public Result<?> delete(@RequestParam(value = "ids") List<Integer> ids,
                            HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (CollectionUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.PETCDI"));
            }
            boolean isSystemTemplate = messageTemplateService.isSystemTemplate(ids);
            if (isSystemTemplate) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("messageTemplate.TLTBDCBTACBD"));
            }
            LogContent data = new LogContent();
            data.setId(ids != null ? String.valueOf(ids) : "");
            data.setName(sysAuditLogQueryService.queryNameByIdsList("message_template", "name", "id", ids));
            int resultCount = messageTemplateService.delete(ids);
            logger.info("消息模板-删除操作-> 用户[id={}, name={}]删除{},操作成功[{}]条", user.getId(), user.getUserName(), ids, resultCount);
            return new Result<>(resultCount > 0 ? MessageEnum.SUCCESS : MessageEnum.DATA_IS_DELETE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("消息模板-删除消息模板出错-> 请求参数[{}]", ids, e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    
    
    @GetMapping("/variables")
    public Result<List<MessageTemplateVarliableVO>> variables(HttpServletRequest request, Integer type) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (type == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            List<MessageTemplateVarliableVO> variableList = messageTemplateService.variables(type);
            return new Result<>(MessageEnum.SUCCESS, variableList);
        } catch (Exception e) {
            logger.error("消息模板-获取消息模板变量列表出错", e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    
    @PostMapping("/checkName")
    public Result<Boolean> checkName(MessageTemplateQuery messageTemplateQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            boolean isExistName = messageTemplateService.checkName(user, messageTemplateQuery);
            return new Result<>(isExistName ? MessageEnum.NAME_REPEAT : MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("消息模板-检查名称是否存在出错-> 请求参数[{}]", JSON.toJSONString(messageTemplateQuery), e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }
}
