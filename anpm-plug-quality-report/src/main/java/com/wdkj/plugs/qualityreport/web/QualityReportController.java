package com.wdkj.plugs.qualityreport.web;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.QualityReportQuery;
import com.wdkj.plugs.model.po.QualityReport;
import com.wdkj.plugs.model.po.WifiCheckReportImagePO;
import com.wdkj.plugs.qualityreport.service.IQualityReportService;
import com.wdkj.plugs.qualityreport.service.IWifiCheckReportImageService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/qualityReport")

public class QualityReportController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(QualityReportController.class);
    @Autowired
    private IQualityReportService qualityReportService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Resource
    private IWifiCheckReportImageService wifiCheckReportImageService;
    @Resource
    private ISysAuditLogQueryService sysAuditLogQueryService;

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
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, QualityReportQuery qualityReportQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            Integer orgId = qualityReportQuery.getOrgId();
            if (orgId != null) {
                qualityReportQuery.setOrgIdList(orgQueryService.findChildrenOrgAndDepartById(orgId, user));
            }
            PageList<QualityReport> list = qualityReportService.getPageList(user, qualityReportQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query qualityReportQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    
    @PostMapping("/delete")
    
    public Result<?> delete(@RequestParam("ids") String ids, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        ResultCk resultCk = CheckUtil.checkIds(ids);
        if (!resultCk.isSuccess()) {
            return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
        }
        LogContent data = new LogContent();
        qualityReportService.delete(ListUtils.StringToList(ids));
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }


    /*@PostMapping("/entout/getReport")
    
    
    public Result<?> getEntoutReport(HttpServletRequest request,QualityReportQuery qualityReportQuery) {
        try {
           *//* User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*//*
            Map<String,Object> entoutReport = qualityReportService.getEntoutReport(qualityReportQuery);
            return new Result<>(MessageEnum.SUCCESS, entoutReport == null ? new JSONObject() : entoutReport);
        } catch (Exception e) {
            logger.error("Query entinUsAnalysisQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }*/

    /*@PostMapping("/entin/getReport")
    
    
    public Result<?> getEntinReport(HttpServletRequest request, QualityReportQuery qualityReportQuery) {
        try {
            *//*User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*//*
            Map<String,Object> entinReport = qualityReportService.getEntinReport(qualityReportQuery);
            return new Result<>(MessageEnum.SUCCESS,  entinReport == null ? new JSONObject() : entinReport);
        } catch (Exception e) {
            logger.error("Query entinUsAnalysisQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }*/

    @PostMapping("/intranet/getReport")
    
    /**/
    public Result<?> getIntranetReport(HttpServletRequest request, @RequestBody QualityReportQuery qualityReportQuery) {
        try {
          /*  User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*/
            Map<String, Object> intranetReport = qualityReportService.getIntranetReport(qualityReportQuery.getReportCode());
            return new Result<>(MessageEnum.SUCCESS, intranetReport == null ? new JSONObject() : intranetReport);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取内网报告数据失败,{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/special/getReport")
    
    /**/
    public Result<?> getSpecialReport(HttpServletRequest request, @RequestBody QualityReportQuery qualityReportQuery) {
        try {
            /*User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*/
            Map<String, Object> specialReport = qualityReportService.getSpecialReport(qualityReportQuery.getReportCode());
            return new Result<>(MessageEnum.SUCCESS, specialReport == null ? new JSONObject() : specialReport);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取专线报告数据失败,{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/repeat/getReport")
    
    /**/
    public Result<?> getRepeatReport(HttpServletRequest request, @RequestBody QualityReportQuery qualityReportQuery) {
        try {
            /*User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*/
            Map<String, Object> repeatReport = qualityReportService.getRepeatReport(qualityReportQuery.getReportCode());
            return new Result<>(MessageEnum.SUCCESS, repeatReport == null ? new JSONObject() : repeatReport);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取中继报告数据失败,{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/wifi/getReport")
    
    /**/
    public Result<?> getWiFiReport(HttpServletRequest request, @RequestBody QualityReportQuery qualityReportQuery) {
        try {
            User user = Context.getCurrentUser(request);
           /* if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*/
            Map<String, Object> wifiReport = qualityReportService.getWiFiReport(qualityReportQuery.getReportCode());
            return new Result<>(MessageEnum.SUCCESS, wifiReport == null ? new JSONObject() : wifiReport);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取WiFi报告数据失败,{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @GetMapping("/wifi-report/image/download")
    
    
    public ResponseEntity<byte[]> appearPictureDownload(@RequestParam(value = "id", required = false) Integer id,
                                                        @RequestParam(value = "fileName", required = false) String fileName) {
        try {
            if (Objects.isNull(id) && StringUtils.isBlank(fileName)) {
                throw new RuntimeException(localeMessage.getMessage("qualityReport.YMPTFIOFNTD"));
            }
            WifiCheckReportImagePO imagePO = null;
            if (Objects.nonNull(id)) {
                imagePO = wifiCheckReportImageService.getInfoById(id);
            }
            if (StringUtils.isNotBlank(fileName)) {
                imagePO = wifiCheckReportImageService.getInfoByFileName(fileName);
            }
            if (Objects.isNull(imagePO)) {
                throw new RuntimeException(MessageEnum.NO_FILE.lable());
            }
            String filename = imagePO.getFileName();
            //创建http头信息的对象
            HttpHeaders header = new HttpHeaders();
            // 标记以流的方式做出响应
            header.setContentType(MediaType.APPLICATION_OCTET_STREAM);
            //设置以弹窗的方式提示用户下载
            //attachment 表示以附件的形式响应给客户端
            header.setContentDispositionFormData("attachment", URLEncoder.encode(filename, "utf-8"));
            return new ResponseEntity(imagePO.getImage(), header, HttpStatus.CREATED);
        } catch (Exception e) {
            logger.error("appearPictureDownload - error : 文件下载失败", e);
            throw new RuntimeException(localeMessage.getMessage("lisence.FileDownload"));
        }
    }

    @PostMapping("/main/getReport")
    
    
    public Result<?> getMainReport(HttpServletRequest request, QualityReportQuery qualityReportQuery) {
        try {
           /* User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*/
            Map<String, Object> mainReport = qualityReportService.getMainReport(qualityReportQuery.getReportCode());
            return new Result<>(MessageEnum.SUCCESS, mainReport == null ? new JSONObject() : mainReport);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取整体报告数据失败,{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/first/getReport")
    
    
    public Result<?> getFirstReport(HttpServletRequest request, QualityReportQuery qualityReportQuery) {
        try {
            /*User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }*/
            Map<String, Object> firstReport = qualityReportService.getFirstReport(qualityReportQuery.getReportCode());
            return new Result<>(MessageEnum.SUCCESS, firstReport == null ? new JSONObject() : firstReport);
        } catch (Exception e) {
            logger.error("获取整体报告数据失败,{}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }
}
