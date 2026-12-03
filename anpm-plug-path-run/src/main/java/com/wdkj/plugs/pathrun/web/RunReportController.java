package com.wdkj.plugs.pathrun.web;

import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.RunReportQuery;
import com.wdkj.plugs.model.vo.VOrgTarget;
import com.wdkj.plugs.model.vo.VOverviewResult;
import com.wdkj.plugs.model.vo.VReportBrokenResult;
import com.wdkj.plugs.pathrun.service.IRunReportService;
import com.wdkj.plugs.utils.enu.MessageEnum;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

/**
 * @ClassName RunReportController
 * @Author liupan
 * @Date 2021/3/29 14:51
 */
@RestController
@RequestMapping(value = "/runReport")

public class RunReportController extends MController{
    private static Logger log = LoggerFactory.getLogger(RunReportController.class);
    @Autowired
    private IRunReportService runReportService;
	@Autowired
	public IOrgQueryService orgQueryService;

	@Autowired
	public IUserQueryService userQueryService ;
@PostMapping("/getLinkPercent")
    
    public Result<?> getLinkPercent(RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getLinkPercent param is："+JSONObject.toJSONString(param));
        try
        {
        	if(param.getDateType()==null) {
        		return new Result<>(MessageEnum.FAIL, "param dateType is null");
        	}
        	if(param.getLinkType()==null) {
        		return new Result<>(MessageEnum.FAIL, "param linkType is null");
        	}
        	User user = Context.getCurrentUser(request);
			if (user == null){
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (user.getOrgId() == null){
				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
			}
			int roleRange=user.getRoleRange().intValue();
			if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange){
				param.setOrgs(user.getOrg().getChildrenIds());
			} else if (Role.AUTH_PERM_SELF == roleRange){
				param.setUserId(user.getId());
			}
            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
			param.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId()==null?user.getOrgId():param.getOrgId(),user));
//			if(param.getOrgIds().size()==0){
//				param.setUserId(user.getId());
//			}

            return new Result<>(MessageEnum.SUCCESS,runReportService.getLinkPercent(param));
        } catch (Exception e) {
            log.error("getLinkPercent is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getLinkOverview")
    
    public Result<?> getLinkOverview(RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getLinkOverview param is："+JSONObject.toJSONString(param));
        try
        {
//        	if(param.getDateType()==null)
//        	{
//        		return new Result<>(MessageEnum.FAIL, "param dateType is null");
//        	}
//        	if(param.getLinkType()==null)
//        	{
//        		return new Result<>(MessageEnum.FAIL, "param linkType is null");
//        	}
        	User user = Context.getCurrentUser(request);
//	        User user = userQueryService.findByUserId(2);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (user.getOrgId() == null)
			{
				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
			}
            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//			param.setOrgIds(orgIds);
			int roleRange=user.getRoleRange().intValue();
			if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange){
				param.setOrgs(user.getOrg().getChildrenIds());
			} else if (Role.AUTH_PERM_SELF == roleRange){
				param.setUserId(user.getId());
			}
			param.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId()==null?user.getOrgId():param.getOrgId(),user));
			VOverviewResult overviewResult = runReportService.getLinkOverview(param);
			return new Result<>(MessageEnum.SUCCESS,overviewResult);
        } catch (Exception e) {
        	e.printStackTrace();
            log.error("getLinkOverview is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDelayLossTrend")
    
    public Result<?> getDelayLossTrend(RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getDelayLossTrend param is："+JSONObject.toJSONString(param));
        try
        {
        	if(param.getDateType()==null)
        	{
        		return new Result<>(MessageEnum.FAIL, "param dateType is null");
        	}
        	User user = Context.getCurrentUser(request);
//	        User user = userQueryService.findByUserId(2);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (user.getOrgId() == null)
			{
				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
			}
            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//			param.setOrgIds(orgIds);
			int roleRange=user.getRoleRange().intValue();
			if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange){
				param.setOrgs(user.getOrg().getChildrenIds());
			} else if (Role.AUTH_PERM_SELF == roleRange){
				param.setUserId(user.getId());
			}
			param.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId()==null?user.getOrgId():param.getOrgId(),user));
//			if(param.getOrgIds().size()==0){
//				param.setUserId(user.getId());
//			}
            List<Map<String,Object>> list = runReportService.getDelayLossTrend(param);
            return new Result<>(MessageEnum.SUCCESS,list);
        } catch (Exception e) {
            log.error("getDelayLossTrend is error" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getGoodRateTrend")
    
    public Result<?> getGoodRateTrend(@RequestBody RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getGoodRateTrend param is："+JSONObject.toJSONString(param));
        try
        {
        	if(param.getDateType()==null)
        	{
        		return new Result<>(MessageEnum.FAIL, "param dateType is null");
        	}
        	User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (user.getOrgId() == null)
			{
				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
			}
			int roleRange=user.getRoleRange().intValue();
			if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange){
				param.setOrgs(user.getOrg().getChildrenIds());
			} else if (Role.AUTH_PERM_SELF == roleRange){
				param.setUserId(user.getId());
			}
            //获得组织id集合
			param.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId()==null?user.getOrgId():param.getOrgId(),user));
//			if(param.getOrgIds().size()==0){
//				param.setUserId(user.getId());
//			}
            List<Map<String,Object>> list = runReportService.getGoodRateTrend(param);
            return new Result<>(MessageEnum.SUCCESS,list);
        } catch (Exception e) {
            log.error("getGoodRateTrend is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getBrokenList")
    
    public Result<?> getBrokenList(@RequestBody RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getBrokenList param is："+JSONObject.toJSONString(param));
        try
        {
        	if(param.getDateType()==null)
        	{
        		return new Result<>(MessageEnum.FAIL, "param dateType is null");
        	}
        	User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (user.getOrgId() == null)
			{
				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
			}
            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//			param.setOrgIds(orgIds);
			param.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId()==null?user.getOrgId():param.getOrgId(),user));
			if(param.getOrgIds().size()==0){
				param.setUserId(user.getId());
			}
            List<VReportBrokenResult> list = runReportService.getBrokenAndDegradTaskTop(param,1);
//            List<VReportBrokenResult> list = runReportService.getBrokenList(param);

            return new Result<>(MessageEnum.SUCCESS,list);
        } catch (Exception e) {
            log.error("getBrokenList is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDegradationList")
    
    public Result<?> getDegradationList(@RequestBody RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getDegradationList param is："+JSONObject.toJSONString(param));
        try
        {
        	if(param.getDateType()==null)
        	{
        		return new Result<>(MessageEnum.FAIL, "param dateType is null");
        	}
        	User user = Context.getCurrentUser(request);
			if (user == null){
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (user.getOrgId() == null)
			{
				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
			}
            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//			param.setOrgIds(orgIds);
			param.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId()==null?user.getOrgId():param.getOrgId(),user));
			if(param.getOrgIds().size()==0){
				param.setUserId(user.getId());
			}
//            List<VReportDegrResult> list = runReportService.getDegradationList(param);
			List<VReportBrokenResult> list = runReportService.getBrokenAndDegradTaskTop(param,2);
            return new Result<>(MessageEnum.SUCCESS,list);
        } catch (Exception e) {
        	log.error("getDegradationList is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getLinkDetailList")
    
    public Result<?> getLinkDetailList(@RequestBody RunReportQuery param, HttpServletRequest request) {
    	log.info("runReport/getLinkDetailList param is："+JSONObject.toJSONString(param));
        try {
        	if(param.getDateType()==null){return new Result<>(MessageEnum.FAIL, MessageEnum.DATE_TYPE_NULL.lable());}
        	if(param.getListType()==null) {return new Result<>(MessageEnum.FAIL, MessageEnum.LIST_TYPE_NULL.lable());}
        	User user = Context.getCurrentUser(request);
			if (user == null){return new Result<>(MessageEnum.LOGIN_NO);}
			if (user.getOrgId() == null){return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());}
            List<VOrgTarget> list = runReportService.getLinkDetailList(param,user);
            return new Result<>(MessageEnum.SUCCESS,list);
        } catch (Exception e) {
        	log.error("getLinkDetailList is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
