package com.wdkj.plugs.messageservemail.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.messageservemail.service.IServeMailService;
import com.wdkj.plugs.model.po.ServeMail;
import com.wdkj.plugs.model.vo.EmailVo;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;


import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;


/**
 * @ClassName ServeMailController
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/7/22 15:10
 */
@RestController
@RequestMapping("/serveMail")

public class ServeMailController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(ServeMailController.class);

    @Autowired
    private IServeMailService serveMailService;
    @Resource
    private RestTemplate restTemplate;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    ISecretKeyService secretKeyService;
    @Value("${anpm.service.msgserverip:127.0.0.1}")
    private String msgserverip;
    @Value("${anpm.service.msgserverport:2011}")
    private String msgserverport;

    /**
     * page
     */
    @PostMapping("/getPage")
    
    public Result<?> getPage(HttpServletRequest request, Integer pageNo, Integer pageSize, String orgId, String datas) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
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
            PageList<ServeMail> serveMail = serveMailService.getPage(orgIds, creatorId, datas, orgId, pageNo, pageSize);

            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(serveMail, new ArrayList<>(serveMail), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 新增或者更新
     *
     * @param
     */
    @PostMapping("/save")
    
    public Result<?> save(@Validated({ValidationOrder.class}) @ModelAttribute ServeMail mail, HttpServletRequest request) throws ServiceException {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        String userName = secretKeyService.getRealValueByWeb(mail.getEmailUser());
        String pwd = secretKeyService.getRealValueByWeb(mail.getEmailPwd());

        Boolean aBoolean = CheckUtil.checkName(userName);
        if (StringUtils.isNotEmpty(userName)) {
            if (!aBoolean) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PETCEU"));
            }
            boolean flag2 = userName.length() < 1 || userName.length() > 30;
            if (StringUtils.isNotEmpty(userName) && flag2) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.EUIOATE0"));
            }
        }


        if (StringUtils.isNotEmpty(mail.getTestEmail())) {
            ResultCk resultCk = CheckUtil.checkEmail(mail.getTestEmail());
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PETCTEA"));
            }
        }

        //校验服务器名和ip地址
        boolean flag = valitedServerIp(mail.getServerIp());
        if (!flag) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PETCSNA"));
        }
        //判断orgId不存在
        Org org = orgQueryService.findOrgById(mail.getOrgId());
        if (org == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PSTCA"));
        }
        mail.setEmailUser(userName);
        mail.setEmailPwd(pwd);
        LogContent data = new LogContent();
        if (user.getId() != null) mail.setCreatorId(user.getId());
        try {
            if (mail.getName() != null && (!"".equals(mail.getName()))) {
                List<ServeMail> mails = serveMailService.getMailsByName(mail.getName(), mail.getOrgId());
                if (mail.getId() == null && mails.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.TheNameAlready"));
                }
                if (mail.getId() != null) {
                    for (ServeMail m : mails) {
                        if (m.getName() != null && (!m.getId().equals(mail.getId()))) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.TheNameAlready"));
                        }
                    }
                }
            }
            if (mail.getId() == null) {
                //新增时判断该用户所在机构是否已存在邮件服务
                List<ServeMail> m = serveMailService.getByOrg(mail.getOrgId());
                if (m.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.MSAEUTO"));
                }
            } else {
                //修改时判断该邮件服务是否存在
                String[] ids = {mail.getId() + ""};
                Integer m = serveMailService.getByIds(ids);
                if (m == 0) {
                    return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("messageServemail.TSDCIDPTA"));
                }
            }
            serveMailService.saveOrUpdate(mail, user);
            data.setId(mail.getId() != null ? String.valueOf(mail.getId()) : "");
            data.setName(mail.getName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    private boolean valitedServerIp(String serverIp) {
//        boolean matches = serverIp.matches(BaseConstant.IPV4_ADDR);
        boolean matches = IPPoolUtil.isIp(serverIp);
        boolean matches1 = serverIp.matches(BaseConstant.YUMING);
        if (!matches && !matches1) {
            return false;
        }

        return true;
    }

    /**
     * 新增或者更新
     *
     * @param
     */
    @PostMapping("/update")
    
    public Result<?> update(@Validated({ValidationOrder.class, UpdateGroups.class}) @ModelAttribute ServeMail mail, HttpServletRequest request) throws ServiceException {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        String userName = secretKeyService.getRealValueByWeb(mail.getEmailUser());
        String pwd = secretKeyService.getRealValueByWeb(mail.getEmailPwd());

        Boolean aBoolean = CheckUtil.checkName(userName);
        if (StringUtils.isNotEmpty(userName)) {
            if (!aBoolean) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PETCEU"));
            }
            boolean flag1 = userName.length() < 1 || userName.length() > 30;
            if (StringUtils.isNotEmpty(userName) && flag1) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.EUIOATE0"));
            }
        }

        if (StringUtils.isNotEmpty(mail.getTestEmail())) {
            ResultCk resultCk = CheckUtil.checkEmail(mail.getTestEmail());
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PETCTEA"));
            }
        }

        //校验服务器名和ip地址
        boolean flag = valitedServerIp(mail.getServerIp());
        if (!flag) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PETCSNA"));
        }
        //判断orgId不存在
        Org org = orgQueryService.findOrgById(mail.getOrgId());
        if (org == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.PSTCA"));
        }
        mail.setEmailUser(userName);
        mail.setEmailPwd(pwd);
        LogContent data = new LogContent();

        if (user.getId() != null) mail.setCreatorId(user.getId());
        try {
            if (mail.getName() != null && (!"".equals(mail.getName()))) {
                List<ServeMail> mails = serveMailService.getMailsByName(mail.getName(), mail.getOrgId());
                if (mail.getId() == null && mails.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.TheNameAlready"));
                }
                if (mail.getId() != null) {
                    for (ServeMail m : mails) {
                        if (m.getName() != null && (!m.getId().equals(mail.getId()))) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.TheNameAlready"));
                        }
                    }
                }
            }
            if (mail.getId() == null) {
                //新增时判断该用户所在机构是否已存在邮件服务
                List<ServeMail> m = serveMailService.getByOrg(mail.getOrgId());
                if (m.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.MSAEUTO"));
                }
            } else {
                //修改时判断该邮件服务是否存在
                String[] ids = {mail.getId() + ""};
                Integer m = serveMailService.getByIds(ids);
                if (m == 0) {
                    return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("messageServemail.TSDCIDPTA"));
                }
            }
            data.setId(mail.getId() != null ? String.valueOf(mail.getId()) : "");
            data.setName(mail.getName());
            serveMailService.saveOrUpdate(mail, user);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    /**
     * 删除
     *
     * @param
     */
    @PostMapping("/delete")
    
    public Result<?> delete(HttpServletRequest request, String ids) {
        User user = Context.getCurrentUser(request);
        LogContent data = new LogContent();

        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("message_serve_mail", "name", "id", ids));
            String[] idss = ids.split(",");
            Integer ent = serveMailService.getByIds(idss);
            if (ent != idss.length) return new Result<>(MessageEnum.IS_NOT_EXIST, MessageEnum.DATA_NULL_AGAIN.lable());
            serveMailService.delete(idss);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @PostMapping("/testEmail")
    
    public Result<?> testEmail(EmailVo emailVo) {
        try {
            MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<String, Object>();
            paramMap.add("serverIp", emailVo.getServerIp());
            paramMap.add("senderName", emailVo.getSenderName());
            paramMap.add("sendEmail", emailVo.getSendEmail());
            paramMap.add("emailPwd", secretKeyService.getRealValueByWeb(emailVo.getEmailPwd()));
            paramMap.add("receiveEmail", emailVo.getReceiveEmail());
            paramMap.add("prot", emailVo.getProt());
            paramMap.add("title", emailVo.getTitle());
            paramMap.add("ssl", emailVo.getSsl());
            paramMap.add("content", emailVo.getContent());
            String url = "http://" + msgserverip + ":" + msgserverport + "/message/testEmail";
            ResponseEntity<Result> entity = restTemplate.postForEntity(url, paramMap, Result.class);
            Result result = new Result<>();
            result.setData(entity.getBody().getData());
            result.setCode(entity.getBody().getCode());
            result.setMsg(entity.getBody().getMsg());
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("测试发送邮箱失败={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
