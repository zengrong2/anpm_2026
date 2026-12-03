package com.wdkj.plugs.dashboard.web;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.dashboard.service.IDashboardEngineAlarmService;
import com.wdkj.plugs.dashboard.service.IDashboardMonitorService;
import com.wdkj.plugs.model.bo.ComponentRealAlarmQuery;
import com.wdkj.plugs.model.bo.DashboardMonitorQuery;
import com.wdkj.plugs.model.bo.dashboard.DashboardEngineAlarmQuery;
import com.wdkj.plugs.model.vo.MonitorObjVo;
import com.wdkj.plugs.model.vo.dashboard.DashboardEngineAlarmVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.string.StringUtils;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;


@RestController
@RequestMapping(value = "/dashboard")
public class DashboardController extends MController {

    private static Logger logger = LoggerFactory.getLogger(DashboardController.class);

    @Resource
    private IDashboardEngineAlarmService dashboardEngineAlarmService;
    @Resource
    private IDashboardMonitorService dashboardMonitorService;

    //数据缓存过期时间过期时间 半个小时=60000*30
    @Value("${dataCacheRefreshExpirationTime: 1800000}")
    private Integer dataCacheRefreshExpirationTime;

    @Autowired
    private RedisUtil redisUtil;
    /**
     * 告警列表
     */
    @PostMapping("/getFaultList")
    
    
    public Result<?> getFaultList(Integer limitNum, HttpServletRequest request,String groupIds) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            limitNum = Objects.isNull(limitNum) || limitNum < 0 ? 10 : limitNum;
            List<Integer> orgIds = null;
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds = Lists.newArrayList(user.getOrgId());
                }
            }
            DashboardEngineAlarmQuery query = new DashboardEngineAlarmQuery();
            query.setOrgIds(orgIds);
            query.setPageSize(limitNum);
            if(StringUtils.isNotEmpty(groupIds)){
                query.setGroupIds(ListUtils.StringToList(groupIds));
            }
            List<DashboardEngineAlarmVo> list = dashboardEngineAlarmService.getAlarmList(query,null);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query getFaultList List Error =>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 告警列表
     */
    @PostMapping("/getFaultListByQuery")
    
    public Result<?> getFaultListByQuery(@RequestBody ComponentRealAlarmQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = null;
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds = Lists.newArrayList(user.getOrgId());
                }
            }
            Map<String, Object> dataMap = dashboardEngineAlarmService.getFaultListByQueryTemp(query,orgIds,false);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
            /*Map<String, Object> dataMap = dashboardEngineAlarmService.getFaultListByQuery(query,orgIds);
            return new Result<>(MessageEnum.SUCCESS, dataMap);*/
        } catch (Exception e) {
            logger.error("Query getFaultList List Error =>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 实时监控对象列表
     *
     * @return
     */
    @PostMapping("/monitorObjList")
    
    
    public Result<?> monitorObjList(@RequestBody DashboardMonitorQuery query, HttpServletRequest request) {
        try {
            if (Objects.isNull(query.getPageNo())) {
                query.setPageNo(1);
            }
            if (Objects.isNull(query.getPageSize())) {
                query.setPageSize(10);
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<MonitorObjVo> list = dashboardMonitorService.queryMonitorObjList(user, query);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<MonitorObjVo>(list), query.getPageSize()));
        } catch (Exception e) {
            logger.error("仪表盘 --> Query monitorObjList Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
