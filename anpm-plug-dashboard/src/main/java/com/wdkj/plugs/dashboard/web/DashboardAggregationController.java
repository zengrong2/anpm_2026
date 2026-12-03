package com.wdkj.plugs.dashboard.web;

import com.alibaba.fastjson.JSON;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.dashboard.service.IDashboardAggregationService;
import com.wdkj.plugs.model.po.DashboardAggregation;
import com.wdkj.plugs.model.vo.VDashboardAggregation;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;


@RestController
@RequestMapping(value = "/dashboard/aggregation")
public class DashboardAggregationController extends MController {

    private static Logger logger = LoggerFactory.getLogger(DashboardAggregationController.class);

    @Autowired
    private IDashboardAggregationService dashboardAggregationService;

    @PostMapping("/list")
    
    
    public Result<?> list(Integer componentId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<VDashboardAggregation> list = dashboardAggregationService.list(componentId);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query dashboard component List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    
    @PostMapping("/add")
    public Result<?> save(String componentArr, Integer componentId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<DashboardAggregation> componentList = JSON.parseArray(componentArr, DashboardAggregation.class);
            return dashboardAggregationService.save(user, componentList, componentId);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Save dashboardComponent Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    
    @PostMapping("/update")
    public Result<?> update(@RequestBody List<DashboardAggregation> componentArr, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            return dashboardAggregationService.update(componentArr);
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
                DashboardAggregation bean = dashboardAggregationService.getById(id);
                if (bean == null) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
                }
            }
            dashboardAggregationService.delete(ids);
            LogContent data = new LogContent();
            data.setId(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete dashboardComponent Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
