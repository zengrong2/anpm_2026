package com.wdkj.plugs.dashboard.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.dashboard.dao.IDashboardComponentDao;
import com.wdkj.plugs.dashboard.dao.IDashboardDao;
import com.wdkj.plugs.dashboard.dao.click.IDashboardTargetMapper;
import com.wdkj.plugs.dashboard.service.IDashboardService;
import com.wdkj.plugs.model.bo.DashboardMonitorQuery;
import com.wdkj.plugs.model.bo.DashboardTargetQuery;
import com.wdkj.plugs.model.po.DashboardComponent;
import com.wdkj.plugs.model.po.DashboardMonitorObj;
import com.wdkj.plugs.model.to.TencentBigVersionReportResult;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import com.wdkj.plugs.model.vo.VDelayAndLosePointInfo;
import com.wdkj.plugs.utils.json.JsonUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class DashboardServiceImpl implements IDashboardService {
	@Autowired
	private LocaleMessage localeMessage;

    @Resource
    private IDashboardDao dashboardDao;

    @Override
    public List<TencentBigVersionReportResult> getFaultList(User user, Integer limitNum) {
        List<TencentBigVersionReportResult> list = null;
        List<Integer> orgIds = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {

        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                orgIds = Lists.newArrayList(user.getOrgId());
            }
        }
        list = dashboardDao.getFaultList(orgIds.toArray(new Integer[]{}), null, limitNum);

        for (TencentBigVersionReportResult tencent : list) {
            // 未处理未派单
            if (Objects.nonNull(tencent.getDealStatus()) && tencent.getDealStatus() == 7) {
                tencent.setDealStatus(1);
            }
            // 处理业务类型
            if (Objects.nonNull(tencent.getSdId())) {
                tencent.setBussType(localeMessage.getMessage("alarmList.dedicatedLine"));
            } else {
                tencent.setBussType(localeMessage.getMessage("alarmList.EnterpriseNetwork"));
                tencent.setOpt(7);
            }
            // 处理故障类型 ******新增路由波动、紧急告警，与原先fault_type匹配不上，需代码判断
            boolean flag1 = tencent.getDataSource() == 7 || tencent.getDataSource() == 8;
            if (tencent.getDataSource() != null && flag1) {
                tencent.setFaultType(tencent.getDataSource());
            } else {
                // 此id仅在紧急告警时使用，其它数据清空无用数据
                tencent.setTencentIds(null);
            }
        }
        return list;
    }

    @Override
    public Integer getAlarmType(DashboardTargetQuery query) {
        return dashboardDao.getAlarmType(query);
    }

    @Override
    public Integer getTaskType(Integer objectId) {
        return dashboardDao.getTaskType(objectId);
    }
}
