package com.wdkj.plugs.devicediscover.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.devicediscover.service.IDeviceModelService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.model.vo.DeviceModelVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;

import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;

/**
 * @class: DeviceModelController
 * @description: 设备型号
 * @author: penglei
 * @create: 2023-03-07
 **/

@RestController
@RequestMapping("/deviceModel")
public class DeviceModelController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    @Autowired
    private HttpServletRequest request;

    @Autowired
    private IDeviceModelService service;

    
    @PostMapping("/list")
    public Result<?> list(DeviceModelQuery deviceModelQuery){

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        PageList<DeviceModelVo> list = service.list(deviceModelQuery);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list,new ArrayList<>(list),deviceModelQuery.getPageSize()));

    }

    
    @PostMapping("/add")
    public Result<?> add( @RequestBody DeviceModel deviceModel){

        User user = Context.getCurrentUser(request);
        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try{
            return service.add(deviceModel);
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }

    }

    
    @PostMapping("/update")
    public Result<?> update(@RequestBody DeviceModel deviceModel){

        User user = Context.getCurrentUser(request);
        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try{
            return service.update(deviceModel);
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
     * 查询设备型号列表
     * @param deviceModelQuery
     * @return
     */
    @PostMapping("/queryList")
    public Result<?> queryList(DeviceModelQuery deviceModelQuery){

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<DeviceModel> list = service.queryList(deviceModelQuery);
        return new Result<>(MessageEnum.SUCCESS, list);

    }

    @PostMapping("/readExcel")
    
    public Result<?> readExcel(MultipartFile file, HttpServletRequest request) {
        try {

            //文件校验
            fileFormatCheck("xlsx", file);

            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }

            service.readExcel(file, request);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : MessageEnum.SYS_ERROR.lable());
        }
    }
}
