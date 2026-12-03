package com.wdkj.plugs.iconManage.web;

import cn.hutool.core.map.MapUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.iconManage.service.IIconManageService;

import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.po.IconManageConfigure;
import com.wdkj.plugs.model.po.LegalResourcePool;
import com.wdkj.plugs.model.vo.*;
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


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/iconmanage")
public class IconManageController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(IconManageController.class);
    @Autowired
    private IIconManageService iconManageService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @PostMapping("/list")
        public Result<?> list(@RequestBody IconManageQuery iconManageQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<IconManageVo> list = iconManageService.getPageList(iconManageQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), iconManageQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/insert")
    
    public Result<?> insert(IconManage iconManage, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = iconManageService.checkParam(iconManage);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return iconManageService.insert(iconManage);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/update")
    
    public Result<?> update(@Validated({ValidationOrder.class, DefaultGroups.class, UpdateGroups.class}) @ModelAttribute IconManage iconManage, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = iconManageService.checkParam(iconManage);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return iconManageService.update(iconManage);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/updateIconManageConfigure")
    
    public Result<?> updateIconManageConfigure(@RequestBody IconManageConfigure iconManageConfigure, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = iconManageService.checkParamIconManageConfigure(iconManageConfigure);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }

            return iconManageService.updateIconManageConfigure(iconManageConfigure,request);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/deleteIconManageConfigureByIconManageConfigureId")
    
    public Result<?> deleteIconManageConfigure(Integer iconManageConfigureId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(iconManageConfigureId == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }

            return iconManageService.deleteIconManageConfigureByIconManageConfigureId(iconManageConfigureId);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/getIconManageVoDetailById")
    
    public Result<?> getIconManageVoDetailById(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            IconManageVo iconManage = iconManageService.getIconManageVoDetailById(id);
            return new Result<>(MessageEnum.SUCCESS,iconManage);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/getCopyIconManageVoDetailById")
    
    public Result<?> getCopyIconManageVoDetailById(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            IconManageVo iconManage = iconManageService.getIconManageVoDetailById(id);
            iconManage.setCopyStatus(1);
            return new Result<>(MessageEnum.SUCCESS,iconManage);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/getIconManageConfigureVoByIconManageId")
    
    public Result<?> getIconManageConfigureVoByIconManageId(Integer id,String keywords, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            IconManageConfigureVo iconManage = iconManageService.getIconManageConfigureVoByIconManageId(id,keywords);
            return new Result<>(MessageEnum.SUCCESS,iconManage);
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
            return iconManageService.delete(ids);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/deleteIconManageConfigureById")
    
    public Result<?> deleteIconManageConfigureById(Integer iconManageConfigureId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(iconManageConfigureId == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            return iconManageService.deleteIconManageConfigureById(iconManageConfigureId);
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
    @PostMapping("/findIconManageVoByType")
    
    
    public Result<?> findIconManageVoByType(Integer type,Integer currentSkin,HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<IconManageVo> recordList= iconManageService.findIconManageVoByType(type,currentSkin);
            return new Result<>(MessageEnum.SUCCESS, recordList);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getUseStatusIconManageVoByType")
    
    
    public Result<?> getUseStatusIconManageVoByType(Integer type,Integer currentSkin, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            IconManageVo iconManage = iconManageService.getUseStatusIconManageVoByType(type,currentSkin);
            return new Result<>(MessageEnum.SUCCESS,iconManage);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/setIconManageUseStatus")
    
    
    public Result<?> setIconManageUseStatus(Integer id ,HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            return iconManageService.setIconManageUseStatus(id);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }


    @PostMapping("/findInUseIconManageConfigureVoByType")
    public Result<?> findInUseIconManageConfigureVoByType(Integer type,Integer currentSkin, HttpServletRequest request) {
        try {
//            User user = Context.getCurrentUser(request);
//            if (user == null) {
//                return new Result<>(MessageEnum.LOGIN_NO);
//            }
            InUseIconManageVo iconManage = iconManageService.findInUseIconManageConfigureVoByType(type,currentSkin);
            return new Result<>(MessageEnum.SUCCESS,iconManage);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

}
