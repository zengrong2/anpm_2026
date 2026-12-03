//package com.wdkj.plugs.pathrun.web;
//import java.util.ArrayList;
//import java.util.List;
//
//import jakarta.servlet.http.HttpServletRequest;
//
//import org.slf4j.Logger;
//import org.slf4j.LoggerFactory;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RestController;
//
//import com.alibaba.fastjson.JSONObject;
//import com.github.miemiedev.mybatis.paginator.domain.PageList;
//import com.wdkj.plugs.core.model.po.User;
//import com.wdkj.plugs.core.model.to.Result;
//import com.wdkj.plugs.core.support.Context;
//import com.wdkj.plugs.core.web.MController;
//import com.wdkj.plugs.model.bo.LogDegEventGraphICBCQuery;
//import com.wdkj.plugs.model.bo.LogDegEventICBCQuery;
//import com.wdkj.plugs.model.bo.LogDegEventInfoICBCQuery;
//import com.wdkj.plugs.model.vo.VDegEventNumber;
//import com.wdkj.plugs.model.vo.VLogDegEventLink;
//import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
//import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
//import com.wdkj.plugs.pathrun.service.ILogDegradateEventService;
//import com.wdkj.plugs.utils.enu.MessageEnum;
//
//
//
//
//
////
///**
// * @作者: liupan
// * @创建时间: 2021/3/31 14:12 <br>
// * @描述: 劣化链路分析<br>
// */
//@RestController
//
//@RequestMapping("/logdeg")
//public class LogDegsEventController extends MController{
//	private static Logger log = LoggerFactory.getLogger(LogDegsEventController.class);
//
//    @Autowired
//    private ILogDegradateEventService logDegradationService;
//
//    @PostMapping(value = "/getDegEventLinkICBCNumber")
//    
//    public Result<?> getDegEventLinkICBCNumber(LogDegEventICBCQuery logDegEventICBCQuery, HttpServletRequest request){
//    	log.info("logdeg/getDegEventLinkICBCNumber param is："+JSONObject.toJSONString(logDegEventICBCQuery));
//        try
//        {
//        	User user = Context.getCurrentUser(request);
//			if (user == null)
//			{
//				return new Result<>(MessageEnum.LOGIN_NO);
//			}
//			if (user.getOrgId() == null)
//			{
//				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
//			}
//            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//            List<VDegEventNumber> list = logDegradationService.getDegEventLinkICBCNumber(orgIds,logDegEventICBCQuery);
//            return new Result<>(MessageEnum.SUCCESS,list);
//        }catch (Exception e) {
//            log.error("getBrokenEventLinkICBCNumber is error:" + e.getMessage(), e);
//            return new Result<>(MessageEnum.FAIL, e.getMessage());
//        }
//    }
//
//    @PostMapping(value = "/getDegEventICBCList")
//    
//    
//    public Result<?> getDegEventICBCList(Integer pageNo, Integer pageSize, LogDegEventICBCQuery logDegEventICBCQuery
//    		, HttpServletRequest request){
//    	log.info("logdeg/getDegEventICBCList param is："+JSONObject.toJSONString(logDegEventICBCQuery));
//        try
//        {
//        	User user = Context.getCurrentUser(request);
//			if (user == null)
//			{
//				return new Result<>(MessageEnum.LOGIN_NO);
//			}
//			if (user.getOrgId() == null)
//			{
//				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
//			}
//            //获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//			PageList<VLogDegEventLink> list = logDegradationService.getDegEventICBCList(orgIds,logDegEventICBCQuery,pageNo,pageSize);
//            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VLogDegEventLink>(list), pageSize));
//        }catch (Exception e) {
//            log.error("getDegEventICBCList is error:" + e.getMessage(), e);
//            return new Result<>(MessageEnum.FAIL, e.getMessage());
//        }
//    }
//
//    @PostMapping(value = "/getDegEventICBC")
//    
//    
//    public Result<?> getDegEventICBC(Integer pageNo, Integer pageSize,LogDegEventInfoICBCQuery logDegEventInfoICBCQuery
//    		, HttpServletRequest request){
//    	log.info("logdeg/getDegEventICBC param is："+JSONObject.toJSONString(logDegEventInfoICBCQuery));
//        try
//        {
//        	User user = Context.getCurrentUser(request);
//			if (user == null)
//			{
//				return new Result<>(MessageEnum.LOGIN_NO);
//			}
//			if (user.getOrgId() == null)
//			{
//				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
//			}
//			//获得组织id集合
//			List<Integer> orgIds = super.currentUserOrgIds(request);
//			PageList<VLogDegEventLinkInfo> list = logDegradationService.getDegEventICBC(orgIds,logDegEventInfoICBCQuery,pageNo,pageSize);
//            for (VLogDegEventLinkInfo logDegEventLinkInfoVo:list){
//            	VLogDegEventLinkInfo.Delay delay = logDegradationService.getDegEventDelayMinMaxICBC(logDegEventInfoICBCQuery,logDegEventLinkInfoVo);
//            	VLogDegEventLinkInfo.Loss loss = logDegradationService.getDegEventLossMinMaxICBC(logDegEventInfoICBCQuery,logDegEventLinkInfoVo);
//                logDegEventLinkInfoVo.setDelay(delay);
//                logDegEventLinkInfoVo.setLoss(loss);
//            }
//            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VLogDegEventLinkInfo>(list), pageSize));
//        }catch (Exception e) {
//        	e.printStackTrace();
//            log.error("getDegEventICBC is error:" + e.getMessage(), e);
//            return new Result<>(MessageEnum.FAIL, e.getMessage());
//        }
//    }
//
//    @PostMapping(value = "/getDegEventLinkGraphICBC")
//    
//    
//    public Result<?> getDegEventLinkGraphICBC(LogDegEventGraphICBCQuery logDegEventGraphICBCQuery, HttpServletRequest request){
//    	log.info("logdeg/getDegEventLinkGraphICBC param is："+JSONObject.toJSONString(logDegEventGraphICBCQuery));
//        try
//        {
//        	User user = Context.getCurrentUser(request);
//			if (user == null)
//			{
//				return new Result<>(MessageEnum.LOGIN_NO);
//			}
//			if (user.getOrgId() == null)
//			{
//				return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
//			}
//            List<VLogDegEventLinkGraph> data = logDegradationService.getDegEventLinkGraphICBC(logDegEventGraphICBCQuery);
//            return new Result<>(MessageEnum.SUCCESS, data);
//        }catch (Exception e) {
//            log.error("getDegEventLinkGraphICBC is error:" + e.getMessage(), e);
//            return new Result<>(MessageEnum.FAIL, e.getMessage());
//        }
//
//    }
//
//
//
//}
