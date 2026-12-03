package com.wdkj.plugs.dashboard.web;

import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.dashboard.service.IDashboardViewService;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.DashboardViewQuery;
import com.wdkj.plugs.model.po.DashboardView;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Objects;


@RestController
@RequestMapping(value = "/dashboard/view")
public class DashboardViewController extends MController {

    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(DashboardViewController.class);

    @Resource
    private IDashboardViewService dashboardViewService;
    @Resource
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @PostMapping("/list")
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DASHBOARD_VIEW)
    public Result<?> list(DashboardViewQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<DashboardView> list = dashboardViewService.list(query, user);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query dashboard view List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    
    @PostMapping("/add")
    public Result<?> save(@Validated({ValidationOrder.class}) @ModelAttribute DashboardView dashboardView, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.LOGIN_NO.lable());
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.NO_PERMISSIONS, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = null;
            if (user != null) {
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                    }
                }
            }

            //如果用户当前组织类型是部门，那么必须取部门组织的id
            //部门
            if (user.getOrg().getOrgType() == TypeEnum.TYPE2.code()) {
                dashboardView.setOrgId(user.getOrg().getParentId());
            } else {
                dashboardView.setOrgId(user.getOrgId());
            }
            //判断当前组织最多只能添加8个自定义视图
            boolean addFlag = dashboardViewService.addFlag(user.getOrgId(), user);
            if (!addFlag) {
                return new Result<>(MessageEnum.ADD_VIEW_NUM_ERROR, MessageEnum.ADD_VIEW_NUM_ERROR.lable());
            }
            boolean isHasName = dashboardViewService.isHasName(dashboardView.getName(), null, dashboardView.getOrgId());
            if (isHasName) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("dashboard.TSVNAE"));
            }
            // 判断模板是否存在
            Integer templateId = dashboardView.getTemplateId();
            if (Objects.nonNull(templateId)) {
                DashboardView templateView = dashboardViewService.getById(templateId);
                if (Objects.isNull(templateView)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("dashboard.template_not_exists"));
                }
            }
            // 验证参数是否合法
            dashboardView.checkParam();
            dashboardViewService.save(dashboardView, orgIds);
            LogContent data = new LogContent();
            data.setId(dashboardView.getId() != null ? String.valueOf(dashboardView.getId()) : "");
            data.setName(dashboardView.getName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save dashboardView Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    
    @PostMapping("/update")
    public Result<?> update(@Validated({ValidationOrder.class, DefaultGroups.class, UpdateGroups.class}) @ModelAttribute DashboardView dashboardView) {
        try {
            if (dashboardView.getId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            DashboardView bean = dashboardViewService.getById(dashboardView.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
            }
            boolean isHasName = dashboardViewService.isHasName(dashboardView.getName(), dashboardView.getId(), bean.getOrgId());
            if (isHasName) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("dashboard.TSVNAE"));
            }
            // 验证参数是否合法
            dashboardView.checkParam();
            dashboardViewService.update(dashboardView);
            LogContent data = new LogContent();
            data.setId(dashboardView.getId() != null ? String.valueOf(dashboardView.getId()) : "");
            data.setName(dashboardView.getName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update dashboardView Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")
    
    
    public Result<?> delete(String ids) {
        try {
            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            List<Integer> idList = ListUtils.StringToList(ids);
            for (Integer id : idList) {
                DashboardView bean = dashboardViewService.getById(id);
                if (bean == null) {
                    return new Result<>(MessageEnum.DATA_IS_DELETE, localeMessage.getMessage("backup.PETCI"));
                }
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("dashboard_view", "name", "id", ids));
            dashboardViewService.delete(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete dashboardView Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    
    @PostMapping("/sort")
    
    public Result<?> sort(Integer id, Integer sortType, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            DashboardView bean = dashboardViewService.getById(id);
            if (bean == null) {
                return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
            }
            dashboardViewService.sort(bean, sortType,user);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("sort dashboardView Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/findTemplateList")
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DASHBOARD_VIEW)
    public Result<?> findTemplateList() {
        try {
            List<DashboardView> list = dashboardViewService.findTemplateList();
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query dashboard view List Error=> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
