package com.wdkj.plugs.devicediscover.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import com.wdkj.plugs.model.vo.VRpingExcel;
import com.wdkj.plugs.model.vo.VVoucherExcel;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.devicediscover.service.IDeviceVoucherService;
import com.wdkj.plugs.utils.enu.MessageEnum;
//import io.swagger.annotations.ApiOperation;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @class: DeviceVoucherController
 * @description: 凭证管理接口
 * @author: lh
 * @create: 2023-02-17 15:14
 **/

@RestController
@RequestMapping("/deviceVoucher")
public class DeviceVoucherController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(DeviceVoucherController.class);

    @Autowired
    private HttpServletRequest request;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private IDeviceVoucherService service;
    @Autowired
    private IOrgQueryService orgQueryService;


    @PostMapping("/list")
    public Result<?> list(Integer pageNo , Integer pageSize, String name,Integer voucherType){

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (Objects.isNull(pageNo)) {
            pageNo = 1;
        }
        if (Objects.isNull(pageSize)) {
            pageSize = 10;
        }
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        PageList<DeviceVoucher> list = service.list(pageNo,pageSize,name,orgIds,voucherType);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list,new ArrayList<>(list),pageSize));

    }


    @PostMapping("/add")
    public Result<?> add(@Validated({ValidationOrder.class}) @RequestBody DeviceVoucher voucher){

        User user = Context.getCurrentUser(request);
        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        voucher.setCreatorId(user.getId());

        try{
           int i = service.add(voucher);
           if (i > 0){
               return new Result<>(MessageEnum.SUCCESS,new LogContent(voucher.getName()),EventTypeEnum.EVENT_TYPE_SEVEN.code());
           }
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }


    @PostMapping("/update")
    public Result<?> update(@Validated({ValidationOrder.class, UpdateGroups.class}) @RequestBody DeviceVoucher voucher){

        User user = Context.getCurrentUser(request);
        if(user == null){
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        voucher.setCreatorId(user.getId());

        try{
            int i = service.update(voucher);
            if (i > 0){
                return new Result<>(MessageEnum.SUCCESS,new LogContent(voucher.getName()),EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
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
            data.setName(sysAuditLogQueryService.queryNameByIdsArr1("device_voucher","name","id",ids));
            int i = service.delete(ids);
            if (i > 0){
                return new Result<>(MessageEnum.SUCCESS,data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        }catch (ParamException e){
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }


    @PostMapping("/getVoucher")
    public Result<?> getVoucher(){

        try{
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<Map<String,String>> list = service.getVoucher(orgIds);
            return new Result<>(MessageEnum.SUCCESS,list);
        }catch (Exception e){
            e.printStackTrace();
        }

        return new Result<>(MessageEnum.FAIL);
    }

//    @ApiOperation(value = "api.QVM",tags = "api.CredentialManagement",httpMethod = "POST",notes = "api.Inquire")
    @PostMapping("/getVoucherByType")
    public Result<?> getVoucherByType(Integer voucherType){

        try{
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<Map<String,String>> list = service.getVoucherByType(orgIds,voucherType);
            return new Result<>(MessageEnum.SUCCESS,list);
        }catch (Exception e){
            e.printStackTrace();
        }

        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 凭证任务导出Excel文件
     */
//    @ApiOperation(value = "api.Export", tags = "api.CredentialManagement", httpMethod = "POST", notes = "api.Export")
    @PostMapping("/excelExport")
    public void excelExport(@RequestBody DeviceVoucher voucher) {

        logger.error(" 导出");
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new ParamException(localeMessage.getMessage("backup.NotLoggedIn"));
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            service.exportByTemplate(service.list(1, 500000, voucher.getName(), orgIds, voucher.getVoucherType()));

        } catch (Exception e) {
            logger.error("凭证任务导出Excel文件 Error={}", e.getMessage());
        }

    }

    /**
     * 模板下载
     */
    @PostMapping("/download")
//    @ApiOperation(value = "api.download", tags = "api.CredentialManagement", httpMethod = "POST", notes = "api.download")
    public void download(HttpServletResponse response) {
        try {
            service.download(response);
        } catch (Exception e) {
            logger.error("download templeate voucher.xlsx  Error={}", e.getMessage());
        }
    }

    @PostMapping("/readExcel")
//    @ApiOperation(value = "api.import", tags = "api.CredentialManagement", httpMethod = "POST", notes = "api.import")
    public Result<?> readExcel(MultipartFile file, HttpServletRequest request) {
        try {

            //文件校验
            fileFormatCheck("xlsx", file);

            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            VVoucherExcel excelPojo = service.readExcel(file, request);
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("readExcel Error：", e);
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

   /**
    * 保存
    */
    @PostMapping("/readExcelSave")
//    @ApiOperation(value = "api.SaveExcelData", tags = "api.CredentialManagement", httpMethod = "POST", notes = "api.SaveExcelData")
    public Result<?> readExcelSave(String jsonStr, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            JSONObject jsonObject = JSON.parseObject(jsonStr);
            VVoucherExcel excelPojo = JSONObject.toJavaObject(jsonObject, VVoucherExcel.class);

            service.excelSave(excelPojo.getExcleList(), request, user);

            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("readExcelSave Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

  /**
     * 重复excel数据导出
     *
     * @param response
     * @param jsonStr
     * @return
     */
    @PostMapping("/repeatExcelExport")
//    @ApiOperation(value = "api.Export", tags = "api.CredentialManagement", httpMethod = "POST", notes = "api.Export")
    public void repeatExcelExport(HttpServletResponse response, String jsonStr) {
        try {
            service.repeatExcelExport(response, jsonStr);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error(" voucher repeatExcel  Error={}", e.getMessage());
        }
    }


}
