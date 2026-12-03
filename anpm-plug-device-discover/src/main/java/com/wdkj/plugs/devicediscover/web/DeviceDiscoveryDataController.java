package com.wdkj.plugs.devicediscover.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.devicediscover.service.DeviceDiscoveryDataService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.po.device.DeviceDiscoveryData;
import com.wdkj.plugs.model.po.device.DiscoveryDataQuery;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @class: DeviceDiscoveryDataController
 * @description:
 * @author: lh
 * @create: 2023-02-22 14:06
 **/

@RestController
@RequestMapping("/deviceDiscoveryData")
public class DeviceDiscoveryDataController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    @Autowired
    private HttpServletRequest request;

    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private DeviceDiscoveryDataService service;

    
    @PostMapping("/list")
    public Result<?> list(@Valid @ModelAttribute DiscoveryDataQuery vo){

        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(vo.getPageNo() == null){
                vo.setPageNo(1);
            }
            if(vo.getPageSize() == null){
                vo.setPageSize(10);
            }

            //校验组织id,不为空，获取所有子集
            List<Integer> orgIds = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange||Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                }
            }

            if (vo.getOrgId() != null){
                orgIds = orgQueryService.findChildrenOrgAndDepartById(vo.getOrgId(), user);
            }

            PageList<DeviceDiscoveryData> list = service.list(vo,orgIds);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list,new ArrayList<>(list),vo.getPageSize()));

        }catch (Exception e){
            e.printStackTrace();
        }

        return new Result<>(MessageEnum.FAIL);
    }

    
    @GetMapping("/get")
    public Result<?> get(Integer id){

        User user = Context.getCurrentUser(request);

        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        if (id == null){
            return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("backup.PleaseEnterId"));
        }

        return new Result<>(MessageEnum.SUCCESS,service.getById(id));
    }


    
    @PostMapping("/update")
    public Result<?> update(Integer id ,Integer deviceType){

        try{

            User user = Context.getCurrentUser(request);

            if(user == null){
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            int i = service.updateDeviceType(id,deviceType);
            if (i > 0){
                return new Result<>(MessageEnum.SUCCESS,new LogContent(0,String.valueOf(id)),EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }

        }catch (ParamException e) {
         return new Result<>(MessageEnum.FAIL,e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }

    
    @PostMapping("/delete")
    public Result<?> delete(@RequestBody Integer[] ids){

        User user = Context.getCurrentUser(request);

        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try {

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()){
                return new Result<>(MessageEnum.FAIL,resultCk.getMsg());
            }
            LogContent data = new LogContent();
            data.setId(StringUtils.join(ids));
            int i = service.delete(ids);
            if (i > 0){
                return new Result<>(MessageEnum.SUCCESS,data,EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }

    
    @PostMapping("/getByDevRuleList")
    public Result<?> getByDevRuleList(){

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<Map<String,Object>> list = service.getByDevRuleList(orgIds);
            return new Result<>(MessageEnum.SUCCESS, list);

        }catch (Exception e){
            e.printStackTrace();
        }

        return new Result<>(MessageEnum.FAIL);
    }
}
