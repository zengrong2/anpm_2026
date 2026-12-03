package com.wdkj.plugs.peertopeertopology.web;
import cn.hutool.core.map.MapUtil;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.web.MController;

import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.TraceRouteData;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.peertopeertopology.service.IPeertopeerTopologyService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.enu.sort.ProbeSortFieldEnum;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;


/**
 * Description:
 * Created by zengrong ON 2023/06/15.
 */
@RestController
@RequestMapping("/peertopeertopology")

public class PeertopeerTopologyController extends MController {
	@Autowired
	private LocaleMessage localeMessage;
    @Autowired
    public IOrgQueryService orgQueryService;
    private static final Logger logger = LoggerFactory.getLogger(PeertopeerTopologyController.class);

    @Autowired
    private IPeertopeerTopologyService peertopeerTopologyService;
    @Autowired
    private IUserQueryService userQueryService;

    /**
     * 列表查询
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @return
     */
    @PostMapping("/list")
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, PeertopeerTopologyQuery peertopeerTopologyQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (peertopeerTopologyQuery.getOrgId() != null) {
                peertopeerTopologyQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(peertopeerTopologyQuery.getOrgId(), user));
            }else{
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        peertopeerTopologyQuery.setOrgIds(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        peertopeerTopologyQuery.setCreatorId(user.getId());
                    }
                }
            }
            Map<String, Object> pageMap = peertopeerTopologyService.getPageList(null,peertopeerTopologyQuery, pageNo, pageSize,request);
            return new Result<>(MessageEnum.SUCCESS, pageMap);
        } catch (Exception e) {
            logger.error("Query qualityReportQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/add")
    
    public Result<?> insert(@Validated({ValidationOrder.class, DefaultGroups.class}) @ModelAttribute PeertopeerTopology peertopeerTopology, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            peertopeerTopology.setCreatorId(user.getId());
            Result<?> result = peertopeerTopologyService.checkParam(peertopeerTopology);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return peertopeerTopologyService.insert(peertopeerTopology);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }


    @PostMapping("/update")
    
    public Result<?> update(@Validated({ValidationOrder.class,DefaultGroups.class, UpdateGroups.class}) @ModelAttribute PeertopeerTopology peertopeerTopology, HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = peertopeerTopologyService.checkParam(peertopeerTopology);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return peertopeerTopologyService.update(peertopeerTopology);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/delete")
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
            }
            List<Integer> peertopeerTopologyIds = ListUtils.StringToList(ids);
            List<PeertopeerTopologyVo> peertopeerTopologys = peertopeerTopologyService.findPeertopeerTopologyVoByIds(peertopeerTopologyIds);
            if (null == peertopeerTopologys || peertopeerTopologys.size() != peertopeerTopologyIds.size()){
                return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
            }
            return peertopeerTopologyService.delete(peertopeerTopologyIds, null);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }



    /**
     * 获取端对端拓扑图
     * @param
     * @return
     */
    @PostMapping("/getRouteTopology")
    
    public Result<GongHangIndexDataVo> getRouteTopology(HttpServletRequest request,PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if(null == peertopeerMontageTopologyQuery.getId()){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
        }
        GongHangIndexDataVo gongHangIndexDataVo  =  peertopeerTopologyService.getRouteTopology(user,peertopeerMontageTopologyQuery);
        return new Result<>(MessageEnum.SUCCESS, gongHangIndexDataVo);
    }


    /**
     * 任务策略列表
     *
     * @return
     */
    @PostMapping("/findPeertopeerSysDialConfigVo")
    public Result<?> findPeertopeerSysDialConfigVo(Integer orgId, Integer probeId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = new ArrayList<>();
            if (orgId != null) {
                orgIds.addAll(orgQueryService.findChildrenOrgAndDepartById(orgId, user));
            }else{
                orgIds.add(orgId);
            }
            List<PeertopeerSysDialConfigVo> recordList= peertopeerTopologyService.findSysDialConfigVo(orgIds, probeId);
            return new Result<>(MessageEnum.SUCCESS, recordList);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 任务策略列表
     *
     * @return
     */
    @PostMapping("/findPeertopeerSysDialConfigVoPage")
    public Result<?> findPeertopeerSysDialConfigVoPage(@RequestBody PeertopeerTaskQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (query.getOrgId() != null) {
                query.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user));
            }else{
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        query.setOrgIds(user.getOrg().getChildrenIds());
                    }
                }
            }
            PageList<PeertopeerTaskVo> list = peertopeerTopologyService.findSysDialConfigVoPage(query);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 新版端对端拓扑列表查询
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @return
     */
    @PostMapping("/newList")
    
    
    public Result<?> newList(Integer pageNo, Integer pageSize, PeertopeerTopologyQuery peertopeerTopologyQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (peertopeerTopologyQuery.getOrgId() != null) {
                peertopeerTopologyQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(peertopeerTopologyQuery.getOrgId(), user));
            }else{
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        peertopeerTopologyQuery.setOrgIds(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        peertopeerTopologyQuery.setCreatorId(user.getId());
                    }
                }
            }
            Map<String, Object> pageMap = peertopeerTopologyService.getNewPageList(user,peertopeerTopologyQuery, pageNo, pageSize,request);
            return new Result<>(MessageEnum.SUCCESS, pageMap);
        } catch (Exception e) {
            logger.error("Query qualityReportQuery List Error=>", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/newAdd")
    
    public Result<?> newAdd(@RequestBody NewPeertopeerTopology peertopeerTopology, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            peertopeerTopology.setCreatorId(user.getId());
            Result<?> result = peertopeerTopologyService.newCheckParam(peertopeerTopology,true);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return peertopeerTopologyService.newInsert(peertopeerTopology);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }


    @PostMapping("/newUpdate")
    
    public Result<?> newUpdate(@RequestBody NewPeertopeerTopology peertopeerTopology, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = peertopeerTopologyService.newCheckParam(peertopeerTopology,false);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return peertopeerTopologyService.newUpdate(peertopeerTopology);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/newDelete")
    
    public Result<?> newDelete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
            }
            List<Integer> peertopeerTopologyIds = ListUtils.StringToList(ids);
            return peertopeerTopologyService.newDelete(peertopeerTopologyIds, null);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 获取端对端拓扑图
     * @param
     * @return
     */
    @PostMapping("/newGetRouteTopology")
    
    public Result<GongHangIndexDataVo> newGetRouteTopology(HttpServletRequest request,PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if(null == peertopeerMontageTopologyQuery.getId()){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
        }
        GongHangIndexDataVo gongHangIndexDataVo  =  peertopeerTopologyService.newGetRouteTopology(peertopeerMontageTopologyQuery);
        return new Result<>(MessageEnum.SUCCESS, gongHangIndexDataVo);
    }

    /**
     * 获取端对端拓扑图
     * @param
     * @return
     */
    @PostMapping("/newGetRouteTopologys")
    
    public Result<List<GongHangIndexDataVo>> newGetRouteTopologys(@RequestBody PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery) {

        String ids = peertopeerMontageTopologyQuery.getIds();
        if(null == ids){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
        }
        // 批量查询
        String[] split = ids.split(",");
        // 创建线程池
        TreadPoolUtil treadPoolUtil = TreadPoolUtil.getInstance();
        ThreadPoolExecutor executor = treadPoolUtil.getExecutor();
        List<GongHangIndexDataVo> posts = new ArrayList<>();
        // 创建一个CountDownLatch，初始计数值为任务数量
        final CountDownLatch latch = new CountDownLatch(split.length);
        try {
            for (String id : split) {
                PeertopeerMontageTopologyQuery query = new PeertopeerMontageTopologyQuery();
                query.setId(Integer.valueOf(id));
                executor.submit(() -> {
                    try {
                        GongHangIndexDataVo gongHangIndexDataVo = peertopeerTopologyService.newGetRouteTopology(query);
                        synchronized (PeertopeerTopologyController.class) {
                            posts.add(gongHangIndexDataVo);
                        }
                    } catch (Exception e) {
                        logger.error("Error fetching topology for ID: {}, Error: {}", id, e.getMessage(), e);
                    } finally {
                        latch.countDown(); // 每个任务完成时countDown
                    }
                });
            }
            // 等待所有任务完成
            latch.await(2,TimeUnit.MINUTES);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("端到端线程中断=>", e);
        }
        return new Result<>(MessageEnum.SUCCESS, posts);
    }

    @PostMapping("/findPeertopeerTopologyByIds")
    
    public Result<List<NewPeertopeerTopologyVo>> findPeertopeerTopologyByIds(@RequestBody PeertopeerTopologyQuery peertopeerTopologyQuery, HttpServletRequest request) {
        try {
            if(null == peertopeerTopologyQuery.getPeertopeerTopologyIds()){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
            }
            List<NewPeertopeerTopologyVo> list = peertopeerTopologyService.findPeertopeerTopologyByIds(peertopeerTopologyQuery);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query qualityReportQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 获取端对端拓扑图
     * @param
     * @return
     */
    @PostMapping("/getUpdateRouteTopology")
    
    public Result<NewPeertopeerTopologyVo> getUpdateRouteTopology(Integer id,HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if(null == id){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
        }
        NewPeertopeerTopologyVo gongHangIndexDataVo  =  peertopeerTopologyService.getUpdateRouteTopology(id);
        return new Result<>(MessageEnum.SUCCESS, gongHangIndexDataVo);
    }
}
