package com.wdkj.plugs.netdiscover.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.NetRuleDiscoverQuery;
import com.wdkj.plugs.model.po.NetRuleDiscover;
import com.wdkj.plugs.model.to.NetRuleDiscoverResult;
import com.wdkj.plugs.netdiscover.service.INetRuleDiscoverService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * @author xiewenjie
 * @date 2022/4/25  11:13
 */
@RestController
@RequestMapping("/netDiscoverRule")

public class NetRuleDiscoverController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(NetRuleDiscoverController.class);
    @Autowired
    private INetRuleDiscoverService netRuleDiscoverService;
    @Autowired
    public IOrgQueryService orgQueryService;


    /**
     * 列表查询
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @return
     */
    @PostMapping("/list")
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, NetRuleDiscoverQuery netRuleDiscoverQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }

            String error = CheckParamsUtils.checkStringSql(netRuleDiscoverQuery.getKeyword(), null);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            }

            pageNo = pageNo == null ? 1 : pageNo;
            pageSize = pageSize == null ? 10 : pageSize;
            Integer roleRange = user.getRoleRange();
            Integer creatorId = null;
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    netRuleDiscoverQuery.setOrgIds(user.getOrg().getChildrenIds());
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<NetRuleDiscoverResult> list = netRuleDiscoverService.getPageList(netRuleDiscoverQuery, pageNo, pageSize, creatorId);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query netRuleDiscoverQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/add")
//    
    
    public Result<?> add(NetRuleDiscover netRuleDiscover, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            // 保存用户输入的值
            netRuleDiscover.copyAttributeToShow();
            //数据有效性校验
            Result<?> result = netRuleDiscoverService.validationFlag(netRuleDiscover, false, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return netRuleDiscoverService.add(netRuleDiscover);
        } catch (Exception e) {
            logger.error("add netRuleDiscover Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/update")
//    
    
    public Result<?> update(NetRuleDiscover netRuleDiscover, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (null == netRuleDiscover.getId()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("backup.idCannotBeEmpty"));
            }
            // 保存用户输入的值
            netRuleDiscover.copyAttributeToShow();
            //数据有效性校验
            Result<?> result = netRuleDiscoverService.validationFlag(netRuleDiscover, false, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return netRuleDiscoverService.update(netRuleDiscover);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/disable")
    
    public Result<?> disable(String ids, Integer status, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isEmpty(ids) || status == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            return netRuleDiscoverService.updateStatus(ids, status, user.getId());
        } catch (Exception e) {
            logger.error("disable  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/enable")
    
    public Result<?> enable(String ids, Integer status, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isEmpty(ids) || status == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            return netRuleDiscoverService.updateStatus(ids, status, user.getId());
        } catch (Exception e) {
            logger.error("enable  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/getDetail")
//    
    
    public Result<?> getDetail(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (null == id) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            NetRuleDiscover netRuleDiscover = netRuleDiscoverService.queryDataById(id);
            if (null == netRuleDiscover) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NOT_DATA_REFRESH.lable());
            }
            return new Result<>(MessageEnum.SUCCESS, netRuleDiscover);
        } catch (Exception e) {
            logger.error("update delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
    }

    @PostMapping("/delete")
//    
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            String error = CheckParamsUtils.nullFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            List<Integer> idList = null;
            try {
                idList = ListUtils.StringToList(ids);
                if (!CollectionUtils.isEmpty(idList)) {
                    Integer data = idList.stream().filter(id -> id < 0).findFirst().orElse(null);
                    if (Objects.nonNull(data)) {
                        throw new ServiceException("");
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            return netRuleDiscoverService.delete(ids, user);
        } catch (Exception e) {
            logger.error("update delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
    }

}
