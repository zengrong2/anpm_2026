package com.wdkj.plugs.dashboard.web;

import com.alibaba.fastjson.JSON;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.dashboard.service.IDashboardComponentService;
import com.wdkj.plugs.model.po.DashboardComponent;
import com.wdkj.plugs.model.po.DashboardComponentCoordinate;
import com.wdkj.plugs.model.po.DashboardMonitorTargetSpreadTaskResult;
import com.wdkj.plugs.model.po.MonitorTargetSpreadTaskQuery;
import com.wdkj.plugs.model.vo.VDashboardComponent;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;

import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(value = "/dashboard/component")
public class DashboardComponentController extends MController {

    private static Logger logger = LoggerFactory.getLogger(DashboardComponentController.class);

    @Resource
    private IDashboardComponentService dashboardComponentService;

    @PostMapping("/list")

    public Result<?> list(Integer viewId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            List<Integer> orgIds = null;
            if (user != null) {
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                    }
                }
            }
            List<VDashboardComponent> list = dashboardComponentService.list(viewId,orgIds);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query dashboard component List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/add")
    public Result<?> save(String componentArr, Integer viewId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<DashboardComponent> componentList = JSON.parseArray(componentArr, DashboardComponent.class);
            return dashboardComponentService.save(user, componentList, viewId);
        } catch (Exception e) {
            logger.error("Save dashboardComponent Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    
    @PostMapping("/update")
    public Result<?> update(@RequestBody List<DashboardComponent> componentArr, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            return dashboardComponentService.update(componentArr);
        } catch (Exception e) {
            logger.error("update dashboardComponent Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            String[] idList = ids.split(",");
            for (String id : idList) {
                DashboardComponent bean = dashboardComponentService.getById(Integer.parseInt(id));
                if (bean == null) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
                }
            }
            dashboardComponentService.delete(ids,user);
            LogContent data = new LogContent();
            data.setId(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete dashboardComponent Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/typeList")
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DASHBOARD_TYPE)
    public Result<?> typeList() {
        try {
            List<Map<String, String>> list = dashboardComponentService.typeList();
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query type List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/provinceList")
    public Result<?> provinceList() {
        try {
            List<Map<String, String>> list = dashboardComponentService.provinceList();
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query provinceList  Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 修改坐标
     * @param dashboardComponentCoordinate
     * @param request
     * @return
     */
    @PostMapping("/saveDashboardComponentCoordinates")
    
    public Result<?> saveDashboardComponentCoordinates(@RequestBody @Validated DashboardComponentCoordinate dashboardComponentCoordinate, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            dashboardComponentCoordinate.setUserId(user.getId());
            List<DashboardComponentCoordinate> objects = new ArrayList<>();
            objects.add(dashboardComponentCoordinate);
            dashboardComponentService.saveDashboardComponentCoordinates(objects,user.getId());
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @PostMapping("/getDashboardComponentCoordinates")
    
    
    public Result<?> getDashboardComponentCoordinates(HttpServletRequest request, Integer dashboardComponentId, Boolean flag, Double width, Double height) {
        try {
            if (width == null) {
                width = 1445d;
            }
            if (height == null) {
                height = 556d;
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO.lable());
            }
            List<Integer> orgIds = null;
            DashboardMonitorTargetSpreadTaskResult pathTopologyResult = dashboardComponentService.getDashboardComponentCoordinates(orgIds, dashboardComponentId, flag, user, width, height);
            return new Result<>(MessageEnum.SUCCESS, pathTopologyResult);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopologyResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    @PostMapping("/showDashboardComponentCoordinates")
    

    public Result<?> showDashboardComponentCoordinates(HttpServletRequest request, @RequestBody @Validated MonitorTargetSpreadTaskQuery monitorTargetSpreadTaskQuery) {
        try {
            if (monitorTargetSpreadTaskQuery.getWidth() == null) {
                monitorTargetSpreadTaskQuery.setWidth(1445d);
            }
            if (monitorTargetSpreadTaskQuery.getHeight() == null) {
                monitorTargetSpreadTaskQuery.setHeight(556d);
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO.lable());
            }
            List<Integer> orgIds = null;

            DashboardMonitorTargetSpreadTaskResult pathTopologyResult = dashboardComponentService.showDashboardComponentCoordinates(orgIds, monitorTargetSpreadTaskQuery, user);
            return new Result<>(MessageEnum.SUCCESS, pathTopologyResult);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopologyResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }
}
