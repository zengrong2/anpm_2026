package com.wdkj.plugs.iconManage.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.iconManage.service.IBackgroundImageService;
import com.wdkj.plugs.iconManage.service.IIconManageService;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.IconManageVo;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/backgroundimage")

public class BackgroundImageController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(IconManageController.class);
    @Autowired
    private IBackgroundImageService backgroundImageService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @PostMapping("/list")
    
      public Result<?> list(@RequestBody BackgroundImageQuery backgroundImageQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<BackgroundImageVo> list = backgroundImageService.getPageList(backgroundImageQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), backgroundImageQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/insert")
    
    public Result<?> insert(@RequestBody BackgroundImage backgroundImage, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = backgroundImageService.checkParam(backgroundImage);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return backgroundImageService.insert(backgroundImage,request);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/update")
    
    public Result<?> update(@RequestBody BackgroundImage backgroundImage, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = backgroundImageService.checkParam(backgroundImage);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return backgroundImageService.update(backgroundImage,request);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/getDetail")
    
    public Result<?> getDetail(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            BackgroundImageVo backgroundImageVo = backgroundImageService.getDetailById(id);
            return new Result<>(MessageEnum.SUCCESS,backgroundImageVo);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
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
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PICBE"));
            }
            return backgroundImageService.delete(ids);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 图标管理列表
     *
     * @return
     */
    @PostMapping("/findBackgroundImageVo")
    
    public Result<?> findBackgroundImageVo( HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<BackgroundImageVo> recordList= backgroundImageService.findBackgroundImageVo();
            return new Result<>(MessageEnum.SUCCESS, recordList);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
