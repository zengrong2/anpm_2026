package com.wdkj.plugs.specialLineReport.web;

import cn.hutool.core.collection.CollectionUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SpecialLineReportQuery;
import com.wdkj.plugs.model.po.SpecialLineReport;
import com.wdkj.plugs.model.vo.SpecialLineReportVo;
import com.wdkj.plugs.specialLineReport.dao.mysql.SpecialLineReportDao;
import com.wdkj.plugs.specialLineReport.service.IAddSnmpAlarmService;
import com.wdkj.plugs.specialLineReport.service.ISpecialLineReportService;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.apache.kafka.common.utils.CollectionUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * @author zengrong
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/addSnmpAlarm")

public class AddSnmpAlarmController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(LineMonitoringReportController.class);
    @Autowired
    private ISpecialLineReportService specialLineReportService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @Autowired
    private IAddSnmpAlarmService addSnmpAlarmService;

    @Autowired
    private SpecialLineReportDao specialLineReportDao;

    @PostMapping("/list")
    public Result<?> list(@RequestBody SpecialLineReportQuery specialLineReportQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<SpecialLineReportVo> list = specialLineReportService.getPageList(specialLineReportQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), specialLineReportQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/insert")
    
    public Result<?> insert(SpecialLineReport specialLineReport, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = specialLineReportService.checkParam(specialLineReport);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            List<Integer> orgIds = new ArrayList<>();
            if(null != specialLineReport.getOrgId()){
                orgIds = orgQueryService.findChildrenOrgAndDepartById(specialLineReport.getOrgId(), user);
            }
            return specialLineReportService.insert(specialLineReport,orgIds,request);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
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
            return specialLineReportService.delete(ids);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @GetMapping("/download")
    
    public void downloadFile(@RequestParam("id") Integer id, HttpServletRequest request,HttpServletResponse response) {
        try {
            // 验证用户登录状态
            User user = Context.getCurrentUser(request);
            if (user == null) {
                response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
                return;
            }
            // 调用服务层的下载方法
            addSnmpAlarmService.downloadFile(id, response, user);
        } catch (IOException e) {
            logger.error("文件下载失败", e);
            try {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("下载文件失败: " + e.getMessage());
            } catch (IOException ex) {
                logger.error("写入错误响应失败", ex);
            }
        } catch (Exception e) {
            logger.error("文件下载处理异常", e);
            try {
                response.setStatus(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
                response.getWriter().write("处理请求失败: " + e.getMessage());
            } catch (IOException ex) {
                logger.error("写入错误响应失败", ex);
            }
        }
    }

    @PostMapping("/findProgressBarlist")
    
    public Result<?> findProgressBarlist(@RequestBody SpecialLineReportQuery specialLineReportQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<SpecialLineReportVo> list = new ArrayList<>();
            if(StringUtils.isNotBlank(specialLineReportQuery.getIds())){
                List<Integer> ids = Arrays.asList(specialLineReportQuery.getIds().split(",")).stream().map(id->Integer.parseInt(id)).collect(Collectors.toList());
                specialLineReportQuery.setIdsInt(ids);
                list = specialLineReportService.findProgressBarlist(specialLineReportQuery);
            }
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


}
