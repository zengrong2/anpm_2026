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
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.messageservemail.service.IServeDingDingService;
import com.wdkj.plugs.model.po.ServeDingDing;
import com.wdkj.plugs.model.vo.TestDingDingVO;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.dingding.DingDingUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.string.StringUtils;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Objects;

/**
 * @class: DingDingController
 * @description: 钉钉服务
 * @author: lh
 * @create: 2023-02-08 11:04
 **/


@RestController
@RequestMapping("/serverDingDing")

public class DingDingController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(DingDingController.class);

    @Autowired
    private HttpServletRequest request;

    @Autowired
    private IServeDingDingService dingDingService;

    @Autowired
    public IOrgQueryService orgQueryService;

//    @Autowired
//    private DingDingUtil dingUtil;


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

            PageList<ServeDingDing> list = dingDingService.list(orgIds, creatorId, keyWords, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("dingding-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/add")
    
    public Result<?> save(ServeDingDing dingDing) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        if (user.getId() != null) {
            dingDing.setCreatorId(user.getId());
        }

        try {
            int save = dingDingService.save(dingDing);
            if (save > 0) {
                LogContent data = new LogContent();
                data.setId(dingDing.getId() != null ? String.valueOf(dingDing.getId()) : "");
                data.setName(dingDing.getName());
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (Exception e) {
            logger.error("dingding-add{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/update")
    
    public Result<?> update(ServeDingDing dingDing) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try {
            int update = dingDingService.update(dingDing);
            if (update > 0) {
                LogContent data = new LogContent();
                data.setId(dingDing.getId() != null ? String.valueOf(dingDing.getId()) : "");
                data.setName(dingDing.getName());
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (Exception e) {
            logger.error("dingding-update{}", e.getMessage());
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
        return new Result<>(MessageEnum.SUCCESS, dingDingService.getServeDingDing(id));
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

        int delete = dingDingService.delete(ids);
        LogContent data = new LogContent();
        data.setId(ids.toString());
        if (delete > 0) {
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        }

        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/testPhone")
    
    public Result<?> testPhone(TestDingDingVO vo) {

        try {
            if (StringUtils.isEmpty(vo.getTestPhone())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.TMPNCBE"));
            }
            Boolean phone = CheckUtil.validatedPhone(vo.getTestPhone());
            if (!phone) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.TTMNII"));
            }
            if (Objects.isNull(vo.getAgentId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.agentIdCannot"));
            }
            if (StringUtils.isEmpty(vo.getAppKey())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.appKeyCannot"));
            }
            if (StringUtils.isEmpty(vo.getAppSecret())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageServemail.ACBE"));
            }
            //获取token
            String accessToken = DingDingUtil.getAccessToken(vo.getAppKey(), vo.getAppSecret());
            //获取用户id
            String userId = DingDingUtil.getUserId(vo.getTestPhone(), accessToken);
            //发送消息通知
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            DingDingUtil.sendDingDing(userId, localeMessage.getMessage("messageServemail.DingTalkPush"), localeMessage.getMessage("messageServemail.TDPTWSSST") + sdf.format(new Date()), vo.getAgentId(), accessToken);
        } catch (Exception e) {
            logger.error("dingding-testPhone{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.SUCCESS);
    }
}
