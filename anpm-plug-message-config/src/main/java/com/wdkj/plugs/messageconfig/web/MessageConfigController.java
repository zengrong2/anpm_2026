package com.wdkj.plugs.messageconfig.web;

import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.messageconfig.service.IMessageConfigService;
import com.wdkj.plugs.model.po.MessageConfig;
import com.wdkj.plugs.model.vo.VMessageDialConfig;
import com.wdkj.plugs.model.vo.VMessageGroup;
import com.wdkj.plugs.model.vo.VMessageSnmpDev;
import com.wdkj.plugs.model.vo.VMessageUser;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;


/**
 * @ClassName AlarmPushController
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:10
 */
@RestController
@RequestMapping("/msgConfig")

public class MessageConfigController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(MessageConfigController.class);

    @Autowired
    private IMessageConfigService messageConfigService;

    @Value("${anpm.service.address}")
    private String serverAddress;


    @PostMapping("/addMessageConfig")
//    
    
    
    public Result<?> addMessageConfig(@Validated MessageConfig messageConfig, HttpServletRequest request, String condition) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isNotBlank(messageConfig.getPushToUser())) {
                String pushToUser = messageConfig.getPushToUser();
                if (StringUtils.isNotBlank(pushToUser)) {
                    String[] users = pushToUser.split(",");
                    Set<String> userAll = new HashSet<>();
                    for (String userId : users) {
                        userAll.add(userId);
                    }
                    messageConfig.setPushToUser(StringUtils.join(userAll, ","));
                }
            }
            messageConfig.setCreateTime(new Date());
            messageConfig.setCreatorId(user.getId());
            messageConfig.setOrgId(user.getOrgId());
            messageConfig.setStatus(0);
            //校验推送用户是否之前被添加
            /*List<MessageConfig> configs = messageConfigService.checkPushUser(messageConfig.getPushToUser(), null);
            if (configs.size() != 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageConfig.PRAEFTPU"));
            }*/
            messageConfigService.addMessageConfig(messageConfig, condition);
            LogContent data = new LogContent();
            data.setId(messageConfig.getId() != null ? String.valueOf(messageConfig.getId()) : "");
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("msgConfig-addMessageConfig Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/update")
//  
    
    
    public Result<?> update(@Validated MessageConfig messageConfig, HttpServletRequest request, String condition) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (messageConfig.getId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //校验推送用户是否之前被添加
            /*List<MessageConfig> configs = messageConfigService.checkPushUser(messageConfig.getPushToUser(), messageConfig.getId());
            if (configs.size() != 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageConfig.PRAEFTPU"));
            }*/
            List<MessageConfig> list = messageConfigService.getByIds(String.valueOf(messageConfig.getId()));

            if (list != null && list.size() > 0) {
                messageConfigService.update(messageConfig, condition);
                LogContent data = new LogContent();
                data.setId(messageConfig.getId() != null ? String.valueOf(messageConfig.getId()) : "");
                return new Result<>(MessageEnum.SUCCESS_UPDATE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            } else {
                return new Result<>(MessageEnum.DATA_IS_DELETE);
            }

        } catch (Exception e) {
            logger.error("msgConfig-update Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/deleteMessageConfig")
//    
    
    
    public Result<?> deleteMessageConfig(HttpServletRequest request, String ids) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            List<MessageConfig> list = messageConfigService.getByIds(ids);
            String[] conIds = ids.split(",");

            if (list != null && list.size() == conIds.length) {
                messageConfigService.deleteMessageConfig(ids);

                LogContent data = new LogContent();
                data.setId(ids);
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            } else {
                return new Result<>(MessageEnum.INVALID_DATA);
            }

        } catch (Exception e) {
            logger.error("msgConfig-deleteMessageConfig Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/updateState")
//    
    
    
    public Result<?> updateState(HttpServletRequest request, String ids, Integer status) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isBlank(ids) || status == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            List<MessageConfig> list = messageConfigService.getByIds(ids);
            String[] conIds = ids.split(",");

            if (list != null && list.size() == conIds.length) {
                messageConfigService.updateState(ids, status);
                LogContent data = new LogContent();
                data.setId(ids);
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            } else {
                return new Result<>(MessageEnum.INVALID_DATA);
            }

        } catch (Exception e) {
            logger.error("msgConfig-updateState Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/activation")
//    
    
    
    public Result<?> activation(HttpServletRequest request, String ids, Integer status) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isBlank(ids) || status == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            List<MessageConfig> list = messageConfigService.getByIds(ids);
            String[] conIds = ids.split(",");

            if (list != null && list.size() == conIds.length) {
                messageConfigService.updateState(ids, status);
                LogContent data = new LogContent();
                data.setId(ids);
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            } else {
                return new Result<>(MessageEnum.INVALID_DATA);
            }

        } catch (Exception e) {
            logger.error("msgConfig-updateState Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getUserList")
    
    
    public Result<?> getUserList(HttpServletRequest request, Integer orgId, String keywords, Integer pageNo, Integer pageSize) {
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
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<VMessageUser> list = messageConfigService.getUserList(orgIds, creatorId, orgId, keywords, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("msgConfig-getUserList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getMsgConfigById")
    
    
    public Result<?> getMsgConfigById(HttpServletRequest request, Integer id) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (id == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            MessageConfig messageConfig = messageConfigService.getMsgById(id);
            if (messageConfig == null) {
                return new Result<>(MessageEnum.DATA_IS_DELETE);
            }

            Map<String, Object> map = messageConfigService.getMsgConfigById(id, orgIds, creatorId);
            return new Result<>(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            logger.error("msgConfig-getMsgConfigById Error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getMsgConfigList")
//    
    
    
    public Result<?> getMsgConfigList(HttpServletRequest request, String keywords, Integer pageNo, Integer pageSize) {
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
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<MessageConfig> list = messageConfigService.getMsgConfigList(keywords, pageNo, pageSize, orgIds, creatorId);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("msgConfig-getMsgConfigList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getGroupPulldown")
    
    
    public Result<?> getGroupPulldown(HttpServletRequest request, String keywords, Integer pageNo, Integer pageSize) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isNotBlank(keywords)) {
                keywords = "%" + keywords + "%";
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<VMessageGroup> list = messageConfigService.getGroupPulldown(keywords, orgIds, creatorId, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("msgConfig-getGroupPulldown Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getDialPulldown")
    
    
    public Result<?> getDialPulldown(HttpServletRequest request, String keywords, Integer configType, Integer taskType, Integer pageNo, Integer pageSize) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isNotBlank(keywords)) {
                keywords = "%" + keywords + "%";
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            int roleRange = user.getRoleRange().intValue();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<VMessageDialConfig> list = messageConfigService.getDialPulldown(taskType, configType, keywords, orgIds, creatorId, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("msgConfig-getDialPulldown Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getSnmpPulldown")
    
    
    public Result<?> getSnmpPulldown(HttpServletRequest request, String keywords, Integer pageNo, Integer pageSize, Integer orgId) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isNotBlank(keywords)) {
                keywords = "%" + keywords + "%";
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<VMessageSnmpDev> list = messageConfigService.getSnmpPulldown(keywords, orgIds, creatorId, pageNo, pageSize, orgId);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("msgConfig-getSnmpPulldown Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

}
