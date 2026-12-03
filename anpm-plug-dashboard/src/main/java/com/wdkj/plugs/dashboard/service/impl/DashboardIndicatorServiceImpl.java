package com.wdkj.plugs.dashboard.service.impl;


import com.wdkj.plugs.dashboard.dao.IDashboardIndicatorDao;
import com.wdkj.plugs.dashboard.service.IDashboardIndicatorService;
import com.wdkj.plugs.model.po.DashboardAggregation;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.List;

@Service
public class DashboardIndicatorServiceImpl implements IDashboardIndicatorService {

    @Resource
    private IDashboardIndicatorDao dashboardIndicatorDao;


    @Override
    public List<DashboardAggregation> getIndicatorData(String componentId) {
        List<DashboardAggregation> list = dashboardIndicatorDao.getIndicatorIdByAggregationId(componentId);
        if (CollectionUtils.isEmpty(list)) {
            return Collections.EMPTY_LIST;
        }
        return list;
    }
}
