package com.wdkj.plugs.flowAnalysis.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.flowAnalysis.service.IFlowAnalysisService;
import com.wdkj.plugs.model.bo.FlowAnalysisFlowQuery;
import com.wdkj.plugs.model.bo.FlowAnalysisQuery;
import com.wdkj.plugs.model.vo.FlowAnalysisDeviceVo;
import com.wdkj.plugs.model.vo.FlowAnalysisFlowStatisticsVo;
import com.wdkj.plugs.model.vo.FlowAnalysisInterfaceVo;
import com.wdkj.plugs.model.vo.FlowAnalysisTrendVo;
import com.wdkj.plugs.utils.enu.MessageEnum;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.HashMap;
import java.util.List;
import java.util.Map;


/**
 * @author zengr
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/flowanalysis")

public class FlowAnalysisController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(FlowAnalysisController.class);
    @Autowired
    private IFlowAnalysisService flowAnalysisService;
    @Autowired
    public IOrgQueryService orgQueryService;

    public static final int FIGURE_90 = 90;

    /**
     * 流量分析-流量-列表
     * @param flowAnalysisQuery
     * @param request
     * @return
     */
    @PostMapping("/list")
    
      public Result<?> list(@RequestBody FlowAnalysisQuery flowAnalysisQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Integer orgId = flowAnalysisQuery.getOrgId();
            if (flowAnalysisQuery.getOrgId() == null) {
                orgId = user.getOrgId();
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            if(!CollectionUtils.isEmpty(orgIds)){
                flowAnalysisQuery.setOrgIds(orgIds);
            }
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = flowAnalysisService.getPageList(flowAnalysisQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-流量-删除
     * @param deviceIds
     * @param request
     * @return
     */
    @PostMapping("/delete")
    
    public Result<?> delete(String deviceIds, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(deviceIds)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PICBE"));
            }
            return flowAnalysisService.delete(deviceIds);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-流量-整体页面数据
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/findFlowanalysisByDevIdAndInterfaceId")
    
    public Result<?> findFlowanalysisByDevIdAndInterfaceId(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery , HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            FlowAnalysisFlowStatisticsVo flowAnalysisFlowStatisticsVo = flowAnalysisService.findFlowanalysisByDevIdAndInterfaceId(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS,flowAnalysisFlowStatisticsVo);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    /**
     * 流量分析-应用-列表
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/applyList")
    
        public Result<?> applyList(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = flowAnalysisService.getPageApplyList(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-应用-趋势图
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/findApplyFlowSpendTrend")
    
    public Result<?> findApplyFlowSpendTrend(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            FlowAnalysisTrendVo flowAnalysisFlowVos = flowAnalysisService.findApplyFlowSpendTrend(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS,flowAnalysisFlowVos);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-源-列表
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/getSourceList")
    
       public Result<?> getSourceList(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = flowAnalysisService.getPageSourceList(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    /**
     * 流量分析-源ip-趋势图
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/findSourceFlowSpendTrend")
    
    public Result<?> findSourceFlowSpendTrend(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            FlowAnalysisTrendVo flowAnalysisFlowVos = flowAnalysisService.findSourceFlowSpendTrend(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS,flowAnalysisFlowVos);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-目标-列表
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/getDestList")
    
       public Result<?> getDestList(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = flowAnalysisService.getPageDestList(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-目标ip-趋势图
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/findDestFlowSpendTrend")
    
    public Result<?> findDestFlowSpendTrend(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            FlowAnalysisTrendVo flowAnalysisFlowVos = flowAnalysisService.findDestFlowSpendTrend(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS,flowAnalysisFlowVos);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-会话-列表
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/getDialogList")
    
    public Result<?> getDialogList(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = flowAnalysisService.getPageDialogList(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    /**
     * 流量分析-会话-趋势图
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/findDialogFlowSpendTrend")
    
    public Result<?> findDialogFlowSpendTrend(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            Result<?> result = flowAnalysisService.checkParameter(flowAnalysisFlowQuery, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            FlowAnalysisTrendVo flowAnalysisFlowVos = flowAnalysisService.findDialogFlowSpendTrend(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS,flowAnalysisFlowVos);

        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }



    /**
     * 流量分析-下拉选择-设备列表
     * @param request
     * @return
     */
    @PostMapping("/findDeviceList")
    
    public Result<?> deviceList(HttpServletRequest request) {
        try {
            FlowAnalysisQuery flowAnalysisQuery = new FlowAnalysisQuery();
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Integer orgId = flowAnalysisQuery.getOrgId();
            if (flowAnalysisQuery.getOrgId() == null) {
                orgId = user.getOrgId();
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            if(!CollectionUtils.isEmpty(orgIds)){
                flowAnalysisQuery.setOrgIds(orgIds);
            }
            List<FlowAnalysisDeviceVo> list = flowAnalysisService.findDeviceList(flowAnalysisQuery);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 流量分析-下拉选择-接口列表
     * @param flowAnalysisFlowQuery
     * @param request
     * @return
     */
    @PostMapping("/findDeviceInterfaceList")
    
    public Result<?> findDeviceInterfaceList(@RequestBody FlowAnalysisFlowQuery flowAnalysisFlowQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //数据有效性校验
            if(flowAnalysisFlowQuery.getDeviceId() == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            List<FlowAnalysisInterfaceVo> list = flowAnalysisService.findDeviceInterfaceList(flowAnalysisFlowQuery);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

}
