package com.wdkj.plugs.monitor.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.DiagnosisConstant;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.po.MonitorServer;
import com.wdkj.plugs.model.po.MonitorServerSubserver;
import com.wdkj.plugs.model.vo.MonitorServerVo;
import com.wdkj.plugs.monitor.service.IMonitorServerService;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.string.StringUtils;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @作者: liupan
 * @创建时间: 2022/3/21<br>
 */
@RestController
@RequestMapping(value = "/monitorServer")

public class MonitorServerController extends MController{
	@Autowired
	private LocaleMessage localeMessage;
	
	private static Logger logger = LoggerFactory.getLogger(MonitorServerController.class);
    @Autowired
    private IMonitorServerService monitorServerService;
	@Autowired
	private ISysAuditLogQueryService sysAuditLogQueryService;
    /**
     * 服务器监控信息列表查询
     */
    @PostMapping("/monitorList")
    
    
    public Result<?> monitorList( Integer pageNo,  Integer pageSize, String startTime, String endTime, HttpServletRequest request)
    {
        try 
        {
			User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (pageNo == null || pageSize == null){
				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.PNOPQCBE"));
			}
			String dateCheck = dateCheck(startTime, endTime);
			if (StringUtils.isNotEmpty(dateCheck)){
				return new Result<>(MessageEnum.FAIL, dateCheck);
			}
			PageList<Map<String,Object>> list = monitorServerService.list(pageNo, pageSize, startTime, endTime);
			return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        }catch (Exception e) {
    			logger.error("Query monitor server List Error={}", e.getMessage());
			    e.printStackTrace();
    			return new Result<>(MessageEnum.FAIL, e.getMessage());
    	}
    }

    @PostMapping("/getPartitionStorage")
	
	
	public Result<?> getPartitionStorage(HttpServletRequest request,  Integer id, String startTime, String endTime){
		try
		{
			User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (id == null){
				return new Result<>(MessageEnum.FAIL, MessageEnum.ID_NOT_NULL);
			}
			String dateCheck = dateCheck(startTime, endTime);
			if (StringUtils.isNotEmpty(dateCheck)){
				return new Result<>(MessageEnum.FAIL, dateCheck);
			}
			MonitorServer bean=monitorServerService.getById(id);
			if(bean==null) {
				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.TSDHBDPRASA"));
			}
			List<Map<String, Object>> partitionStorage = monitorServerService.getPartitionStorage(startTime, endTime, id);
			return new Result<>(MessageEnum.SUCCESS, partitionStorage);
		}catch (Exception e) {
			logger.error("Query monitor server List Error={}", e.getMessage());
			e.printStackTrace();
			return new Result<>(MessageEnum.FAIL, e.getMessage());
		}
	}

	@PostMapping("/getSeverUseRate")
	
	
	public Result<?> getSeverUseRate(HttpServletRequest request,  Integer id, String startTime, String endTime){
		try
		{
			User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (id == null){
				return new Result<>(MessageEnum.FAIL, MessageEnum.ID_NOT_NULL);
			}
			String dateCheck = dateCheck(startTime, endTime);
			if (StringUtils.isNotEmpty(dateCheck)){
				return new Result<>(MessageEnum.FAIL, dateCheck);
			}
			MonitorServer bean=monitorServerService.getById(id);
			if(bean==null) {
				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.TSDHBDPRASA"));
			}
			Map<String, Object> severUseRate = monitorServerService.getSeverUseRate(startTime, endTime, id);
			return new Result<>(MessageEnum.SUCCESS, severUseRate);
		}catch (Exception e) {
			logger.error("Query monitor server useRate Error={}", e.getMessage());
			e.printStackTrace();
			return new Result<>(MessageEnum.FAIL, e.getMessage());
		}
	}
   
    @PostMapping("/serverList")
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, HttpServletRequest request)
    {
        try 
        {
			User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (pageNo == null || pageSize == null){
				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.PNOPQCBE"));
			}
			PageList<MonitorServerVo> list = monitorServerService.serverList(pageNo,pageSize);
			return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        }catch (Exception e) {
    			logger.error("Query server List Error={}", e.getMessage());
			    e.printStackTrace();
    			return new Result<>(MessageEnum.FAIL, e.getMessage());
    	}
    }
    
//    
    
   	@PostMapping("/addServer")
    
   	public Result<?> addServer(@RequestBody MonitorServer monitorServer,HttpServletRequest request)
   	{
   		try
   		{
   			User user = Context.getCurrentUser(request);
   			if (user == null)
   			{
   				return new Result<>(MessageEnum.LOGIN_NO);
   			}
   			//接口参数验证
   			Result<?> checkResult = monitorServerService.parameterCheck(monitorServer);
   			if(checkResult.getCode()!=MessageEnum.SUCCESS.code()) {
   				return checkResult;
   			}
   			monitorServerService.saveServer(monitorServer);
			LogContent data = new LogContent();
			data.setId(monitorServer.getId() !=null ? String.valueOf(monitorServer.getId()) : "");
			data.setName(monitorServer.getName());
   			return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
   		} catch (Exception e) {
   			logger.error("addServer is Error={}", e.getMessage());
   			e.printStackTrace();
   			return new Result<>(MessageEnum.FAIL, e.getMessage());
   		}
   	}

//    
    
   	@PostMapping("/updateServer")
    
   	public Result<?> updateServer(@RequestBody MonitorServer monitorServer, HttpServletRequest request)
   	{
   		try
   		{
   			User user = Context.getCurrentUser(request);
   			if (user == null)
   			{
   				return new Result<>(MessageEnum.LOGIN_NO);
   			}
   			if(monitorServer.getId()==null) {
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.SICBE"));
   			}
   			MonitorServer bean=monitorServerService.getById(monitorServer.getId());
   			if(bean==null) {
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.SDHBDOF"));
   			}
   			if (StringUtils.isNotEmpty(monitorServer.getIp()) && !bean.getIp().equals(monitorServer.getIp())){
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.SIINATBM"));
			}
   			//接口参数验证
   			Result<?> checkResult = monitorServerService.parameterCheck(monitorServer);
   			if(checkResult.getCode()!=MessageEnum.SUCCESS.code()) {
   				return checkResult;
   			}
   			monitorServerService.updateServer(monitorServer);
			LogContent data = new LogContent();
			data.setId(monitorServer.getId() !=null ? String.valueOf(monitorServer.getId()) : "");
			data.setName(monitorServer.getName());
   			return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
   		} catch (Exception e) {
   			logger.error("updateServer is Error={}", e.getMessage());
   			e.printStackTrace();
   			return new Result<>(MessageEnum.FAIL, e.getMessage());
   		}
   	}

	@PostMapping("/verifyServer")
	public Result<?> verifyServer(@RequestBody MonitorServer monitorServer,HttpServletRequest request)
	{
		try
		{
			User user = Context.getCurrentUser(request);
			if (user == null)
			{
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			//接口参数验证
			Result<?> checkResult = monitorServerService.parameterCheck(monitorServer);
			if(checkResult.getCode()!=MessageEnum.SUCCESS.code()) {
				return checkResult;
			}
			Result<?> result = monitorServerService.verifyServer(monitorServer);
			if(result.getCode()!=1){
				return result;
			}
			LogContent data = new LogContent();
			data.setId(monitorServer.getId() !=null ? String.valueOf(monitorServer.getId()) : "");
			data.setName(monitorServer.getName());
			return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
		} catch (Exception e) {
			logger.error("addServer is Error={}", e.getMessage());
			e.printStackTrace();
			return new Result<>(MessageEnum.FAIL, e.getMessage());
		}
	}
    
//    
    
   	@PostMapping("/deleteServer")
    
   	public Result<?> deleteServer(Integer id,HttpServletRequest request)
   	{
   		try
   		{
   			User user = Context.getCurrentUser(request);
   			if (user == null)
   			{
   				return new Result<>(MessageEnum.LOGIN_NO);
   			}
   			if(id==null) {
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
   			}
   			MonitorServer bean=monitorServerService.getById(id);
   			if(bean==null) {
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
   			}
			LogContent data = new LogContent();
			data.setId(id !=null ? String.valueOf(id) : "");
			data.setName(sysAuditLogQueryService.queryNameById("monitor_server","name","id",id+""));
   			monitorServerService.deleteServer(id);
   			return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
   		} catch (Exception e) {
   			logger.error("deleteServer is Error={}", e.getMessage());
   			return new Result<>(MessageEnum.FAIL, e.getMessage());
   		}
   	}
    
    
   	@PostMapping("/getServerById")
    
   	public Result<?> getServerById(Integer id,HttpServletRequest request)
   	{
   		try
   		{
   			User user = Context.getCurrentUser(request);
   			if (user == null)
   			{
   				return new Result<>(MessageEnum.LOGIN_NO);
   			}
   			if(id==null) {
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.SICBE"));
   			}
   			MonitorServer bean=monitorServerService.getById(id);
   			if(bean==null) {
   				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.TSDHBDPSA"));
   			}
   			return new Result<>(MessageEnum.SUCCESS,bean);
   		} catch (Exception e) {
   			logger.error("getServerById is Error={}", e.getMessage());
   			return new Result<>(MessageEnum.FAIL, e.getMessage());
   		}
   	}

	@PostMapping("/getProcess")
//	
	
	
	public Result<?> getProcess(HttpServletRequest request,  Integer pageNo, Integer pageSize) {
		try {
			User user = Context.getCurrentUser(request);
			if (user == null) {
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (pageNo == null || pageSize == null){
				return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.PNOPQCBE"));
			}
			PageList<Map<String, Object>> list = monitorServerService.getProcess(pageNo, pageSize);
			return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
		} catch (Exception e) {
			logger.error("getProcess is Error={}", e.getMessage());
			return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.GPI") + e.getMessage());
		}
	}

	@PostMapping("/getProcessData")
//	
	
	
	public Result<?> getProcessData(HttpServletRequest request,  Integer id, String startTime, String endTime) {
		try {
			User user = Context.getCurrentUser(request);
			if (user == null) {
				return new Result<>(MessageEnum.LOGIN_NO);
			}
			if (id == null){
				return new Result<>(MessageEnum.FAIL, MessageEnum.ID_NOT_NULL);
			}
			String dateCheck = dateCheck(startTime, endTime);
			if (StringUtils.isNotEmpty(dateCheck)){
				return new Result<>(MessageEnum.FAIL, dateCheck);
			}
			Map<String, Object> processData = monitorServerService.getProcessData(startTime, endTime, id);
			return new Result<>(MessageEnum.SUCCESS, processData);
		} catch (Exception e) {
			logger.error("getProcess is Error={}", e.getMessage());
			return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("monitorServer.GPI") + e.getMessage());
		}
	}

	/**
	 * 检查输入时间不能为空并格式正确
	 */
	private String dateCheck(String start, String end){
    	if(StringUtils.isEmpty(start)){
    		return localeMessage.getMessage("backup.PleaseEnterStart");
		}
		if(StringUtils.isEmpty(end)){
			return localeMessage.getMessage("backup.PleaseEnterEnd");
		}
		ResultCk resultCk = CheckUtil.checkDate(start);
		if (!resultCk.isSuccess()){
			return localeMessage.getMessage("monitorServer.PETCST");
		}
		ResultCk resultCk2 = CheckUtil.checkDate(end);
		if (!resultCk2.isSuccess()){
			return localeMessage.getMessage("backup.PETCET");
		}
		if (start.compareTo(end) > 0){
			return localeMessage.getMessage("monitorServer.STMBLTET");
		}
		return null;
	}
    
}
