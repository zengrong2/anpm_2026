package com.wdkj.plugs.dashboard.web;


import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.dashboard.service.IDashboardIndicatorService;
import com.wdkj.plugs.model.po.DashboardAggregation;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;


@RestController
@RequestMapping(value = "/dashboard/indicator")
public class DashboardIndicatorController extends MController {

    private static Logger logger = LoggerFactory.getLogger(DashboardIndicatorController.class);

    @Autowired
    private IDashboardIndicatorService dashboardIndicatorService;

    /**
     * 获取
     */
    @PostMapping("getIndicatorData")
    
    
    public Result<?> getIndicatorData(String componentId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isBlank(componentId)) {
                return new Result<>(MessageEnum.FAIL, "parameter name 'componentId' is not null");
            }
            List<DashboardAggregation> list = dashboardIndicatorService.getIndicatorData(componentId);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query getFaultList List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
