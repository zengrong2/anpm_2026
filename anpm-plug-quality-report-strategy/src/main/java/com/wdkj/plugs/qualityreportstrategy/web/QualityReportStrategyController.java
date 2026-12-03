package com.wdkj.plugs.qualityreportstrategy.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import cn.hutool.core.map.MapUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.DiagnosisConstant;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.GlobalExceptionHandler;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.QualityReportStrategyQuery;
import com.wdkj.plugs.model.po.QualityReportStrategy;
import com.wdkj.plugs.qualityreportstrategy.service.IQualityReportStrategyService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/qualityReportStrategy")

public class QualityReportStrategyController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(QualityReportStrategyController.class);
    @Autowired
    private IQualityReportStrategyService qualityReportStrategyService;
    @Autowired
    public IOrgQueryService orgQueryService;



    /**
     * 列表查询
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @return
     */
    @PostMapping("/list")
//    
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, QualityReportStrategyQuery qualityReportStrategyQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (qualityReportStrategyQuery.getOrgId() != null) {
                qualityReportStrategyQuery.setOrgIdList(orgQueryService.findChildrenOrgAndDepartById(qualityReportStrategyQuery.getOrgId(), user));
            }
            PageList<QualityReportStrategy> list = qualityReportStrategyService.getPageList(user,qualityReportStrategyQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query qualityReportStrategyQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/insert")
//    
    
    public Result<?> insert(@Validated({ValidationOrder.class,DefaultGroups.class}) @ModelAttribute QualityReportStrategy qualityReportStrategy, HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            qualityReportStrategy.setCreatorId(user.getId());
//            qualityReportStrategy.setOrgId(user.getOrgId());
            Result<?> result = qualityReportStrategyService.checkParam(qualityReportStrategy);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return qualityReportStrategyService.insert(qualityReportStrategy);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/getProviderName")
    
    public Result<?> getProviderName(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String providerName = qualityReportStrategyService.getProviderName(user.getOrgId());
            return new Result<>(MessageEnum.SUCCESS, providerName);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }
    @PostMapping("/getDetail")
//    
    
    public Result<?> getDetail(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            return new Result<>(MessageEnum.SUCCESS,qualityReportStrategyService.queryDataById(id));
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/update")
//    
    
    public Result<?> update(@Validated({ValidationOrder.class,DefaultGroups.class, UpdateGroups.class}) @ModelAttribute QualityReportStrategy qualityReportStrategy, HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = qualityReportStrategyService.checkParam(qualityReportStrategy);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return qualityReportStrategyService.update(qualityReportStrategy);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/stopOrStart")
//    
    
    public Result<?> updateStatus(String ids, Integer status,HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids) || status == null){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.TICBEATMSCBE"));
            }
            return qualityReportStrategyService.updateStatus(ids,status);
        } catch (Exception e) {
            logger.error("update stopOrStart  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/enable")
    
    public Result<?> enable(String ids, Integer status,HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids) || status == null){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.TICBEATMSCBE"));
            }
            return qualityReportStrategyService.updateStatus(ids,status);
        } catch (Exception e) {
            logger.error("update stopOrStart  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/disable")
    
    public Result<?> disable(String ids, Integer status,HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids) || status == null){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("qualityReportStrategy.TICBEATMSCBE"));
            }
            return qualityReportStrategyService.updateStatus(ids,status);
        } catch (Exception e) {
            logger.error("update stopOrStart  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/delete")
//    
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PICBE"));
            }

            List<Integer> idList= ListUtils.StringToList(ids);
            for (Integer id : idList) {
                Map<String, Object> map = qualityReportStrategyService.queryDataById(id);
                if (MapUtil.isEmpty(map)){
                    return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
                }
            }

            return qualityReportStrategyService.delete(ids, user);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

}
