package com.wdkj.plugs.devicediscover.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.devicediscover.service.IDeviceFactoryService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;

/**
 * @class: DeviceFactoryController
 * @description: 设备厂商
 * @author: penglei
 * @create: 2023-03-07
 **/

@RestController
@RequestMapping("/deviceFactory")
public class DeviceFactoryController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    @Autowired
    private HttpServletRequest request;

    @Autowired
    private IDeviceFactoryService service;

    
    @PostMapping("/list")
    public Result<?> list(Integer pageNo , Integer pageSize, String keyWord){

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        PageList<DeviceFactory> list = service.list(pageNo,pageSize,keyWord);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list,new ArrayList<>(list),pageSize));

    }

    
    @PostMapping("/add")
    public Result<?> add( @RequestBody DeviceFactory deviceFactory){

        User user = Context.getCurrentUser(request);
        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try{
            return service.add(deviceFactory);
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }

    }

    
    @PostMapping("/update")
    public Result<?> update(@RequestBody DeviceFactory deviceFactory){

        User user = Context.getCurrentUser(request);
        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try{
            return service.update(deviceFactory);
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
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


    
    @PostMapping("/delete")
    public Result<?> delete(String ids){

        User user = Context.getCurrentUser(request);

        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try {

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()){
                return new Result<>(MessageEnum.FAIL,resultCk.getMsg());
            }
            return service.delete(ids);
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    /**
     * 查询设备厂商所有数据
     * @return
     */
    
    @PostMapping("/queryList")
    public Result<?> queryList(){
        return new Result<>(MessageEnum.SUCCESS, service.queryList());
    }
}
